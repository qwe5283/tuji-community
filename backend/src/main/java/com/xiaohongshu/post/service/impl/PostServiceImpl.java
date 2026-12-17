package com.xiaohongshu.post.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.file.service.FileService;
import com.xiaohongshu.interact.entity.Comment;
import com.xiaohongshu.interact.entity.UserAction;
import com.xiaohongshu.interact.mapper.CommentMapper;
import com.xiaohongshu.interact.mapper.UserActionMapper;
import com.xiaohongshu.notification.service.NotificationService;
import com.xiaohongshu.post.dto.PostCreateDTO;
import com.xiaohongshu.post.dto.PostQueryDTO;
import com.xiaohongshu.post.dto.PostUpdateDTO;
import com.xiaohongshu.post.entity.Post;
import com.xiaohongshu.post.entity.PostImage;
import com.xiaohongshu.user.entity.User;
import com.xiaohongshu.post.mapper.PostMapper;
import com.xiaohongshu.post.service.PostImageService;
import com.xiaohongshu.post.service.PostService;
import com.xiaohongshu.user.service.UserService;
import com.xiaohongshu.post.vo.FollowingFeedVO;
import com.xiaohongshu.post.vo.PostImageVO;
import com.xiaohongshu.post.vo.PostVO;
import com.xiaohongshu.social.entity.UserFollow;
import com.xiaohongshu.social.mapper.UserFollowMapper;
import com.xiaohongshu.user.vo.UserBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 笔记服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PostServiceImpl extends ServiceImpl<PostMapper, Post> implements PostService {

    private final PostImageService postImageService;
    private final UserService userService;
    private final CommentMapper commentMapper;
    // 直接注入 Mapper 查点赞状态，避免 PostService ↔ UserActionService 循环依赖
    private final UserActionMapper userActionMapper;
    private final UserFollowMapper userFollowMapper;
    private final FileService fileService;
    private final NotificationService notificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PostVO createPost(Long userId, PostCreateDTO createDTO) {
        List<String> imageUrls = nonBlankImages(createDTO.getImageUrls());
        Post post = new Post();
        setCover(post, imageUrls);
        post.setUserId(userId);
        post.setTitle(createDTO.getTitle().trim());
        post.setContent(Objects.toString(createDTO.getContent(), ""));
        post.setViewCount(0);
        post.setLikeCount(0);
        post.setCommentCount(0);
        post.setCollectCount(0);
        post.setStatus(1);
        post.setDeleted(0);

        save(post);
        saveImages(post.getId(), imageUrls);
        log.info("笔记创建成功，ID：{}", post.getId());
        return convertToPostVOs(List.of(post), userId).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PostVO updatePost(Long userId, PostUpdateDTO updateDTO) {
        Post post = getBaseMapper().selectForUpdate(updateDTO.getId());
        requireOwner(post, userId);

        String title = updateDTO.getTitle();
        if (title != null && !StringUtils.hasText(title)) {
            throw new BusinessException(ResultCode.PARAM_MISS, "标题不能为空");
        }

        if (updateDTO.getImageUrls() != null) {
            List<String> imageUrls = nonBlankImages(updateDTO.getImageUrls());
            setCover(post, imageUrls);
            postImageService.remove(new LambdaQueryWrapper<PostImage>().eq(PostImage::getPostId, post.getId()));
            saveImages(post.getId(), imageUrls);
        }

        if (title != null) {
            post.setTitle(title.trim());
        }
        if (updateDTO.getContent() != null) {
            post.setContent(updateDTO.getContent());
        }
        updateById(post);
        log.info("笔记更新成功，ID：{}", post.getId());
        return convertToPostVOs(List.of(post), userId).get(0);
    }

    private void setCover(Post post, List<String> imageUrls) {
        if (imageUrls.isEmpty()) {
            throw new BusinessException(ResultCode.POST_MEDIA_REQUIRED);
        }
        if (imageUrls.size() > 9) {
            throw new BusinessException(ResultCode.POST_IMAGE_LIMIT_EXCEEDED);
        }
        post.setCoverImage(fileService.storagePath(imageUrls.get(0)));
    }

    private List<String> nonBlankImages(List<String> imageUrls) {
        return imageUrls == null ? List.of() : imageUrls.stream().filter(StringUtils::hasText).toList();
    }

    private void saveImages(Long postId, List<String> imageUrls) {
        List<PostImage> images = new ArrayList<>(imageUrls.size());
        for (int i = 0; i < imageUrls.size(); i++) {
            String url = imageUrls.get(i);
            PostImage image = new PostImage();
            image.setPostId(postId);
            image.setImageUrl(fileService.storagePath(url));
            image.setSortOrder(i + 1);
            int[] dimensions = fileService.imageDimensions(url);
            if (dimensions != null) {
                image.setWidth(dimensions[0]);
                image.setHeight(dimensions[1]);
            }
            images.add(image);
        }
        postImageService.saveBatch(images);
    }

    private void requireOwner(Post post, Long userId) {
        if (post == null) {
            throw new BusinessException(ResultCode.POST_NOT_FOUND);
        }
        if (!post.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.POST_NO_PERMISSION);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePost(Long userId, Long postId) {
        Post post = getBaseMapper().selectForUpdate(postId);
        requireOwner(post, userId);

        List<Comment> comments = commentMapper.selectList(new LambdaQueryWrapper<Comment>()
                .eq(Comment::getPostId, postId));
        List<Long> commentIds = comments.stream()
                .map(Comment::getId)
                .collect(Collectors.toList());

        update(new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId)
                .set(Post::getLikeCount, 0)
                .set(Post::getCollectCount, 0)
                .set(Post::getCommentCount, 0));

        // 删除笔记（逻辑删除）
        removeById(postId);

        // 删除关联图片
        postImageService.remove(new LambdaQueryWrapper<PostImage>()
                .eq(PostImage::getPostId, postId));

        // 删除笔记下的全部评论（含回复）
        if (!comments.isEmpty()) {
            commentMapper.delete(new LambdaQueryWrapper<Comment>()
                    .eq(Comment::getPostId, postId));
        }

        // 删除笔记的点赞/收藏行为
        userActionMapper.delete(new LambdaQueryWrapper<UserAction>()
                .eq(UserAction::getTargetType, 1)
                .eq(UserAction::getTargetId, postId));

        // 删除评论的点赞行为
        if (!commentIds.isEmpty()) {
            userActionMapper.delete(new LambdaQueryWrapper<UserAction>()
                    .eq(UserAction::getTargetType, 2)
                    .in(UserAction::getTargetId, commentIds));
        }

        int postLikeCount = post.getLikeCount() != null ? post.getLikeCount() : 0;
        int postCollectCount = post.getCollectCount() != null ? post.getCollectCount() : 0;
        if (postLikeCount > 0 || postCollectCount > 0) {
            userService.update(new LambdaUpdateWrapper<User>()
                    .eq(User::getId, post.getUserId())
                    .setSql("liked_count = GREATEST(liked_count - " + postLikeCount + ", 0), " +
                            "collected_count = GREATEST(collected_count - " + postCollectCount + ", 0)"));
        }

        notificationService.deletePostNotifications(postId);
        log.info("笔记删除成功，ID：{}，清理评论：{}，清理评论点赞：{}", postId, comments.size(), commentIds.size());
    }

    @Override
    public PostVO getPostById(Long postId) {
        return convertToPostVOs(List.of(requirePublished(getById(postId))), null).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PostVO viewPost(Long postId, Long viewerId) {
        Post post = lockPublishedPost(postId);
        int viewCount = Objects.requireNonNullElse(post.getViewCount(), 0) + 1;
        update(new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId)
                .set(Post::getViewCount, viewCount)
                .setSql("update_time = update_time"));
        post.setViewCount(viewCount);
        return convertToPostVOs(List.of(post), viewerId).get(0);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Post lockPublishedPost(Long postId) {
        return requirePublished(getBaseMapper().selectForUpdate(postId));
    }

    @Override
    public List<String> searchSuggestions() {
        return list(new LambdaQueryWrapper<Post>().select(Post::getTitle)
                .eq(Post::getStatus, 1).orderByDesc(Post::getId).last("LIMIT 10"))
                .stream().map(Post::getTitle).distinct().toList();
    }

    private Post requirePublished(Post post) {
        if (post == null) {
            throw new BusinessException(ResultCode.POST_NOT_FOUND);
        }
        if (!Integer.valueOf(1).equals(post.getStatus())) {
            throw new BusinessException(ResultCode.POST_ALREADY_DELETED, "笔记已下架");
        }
        return post;
    }

    @Override
    public IPage<PostVO> getPostPage(PostQueryDTO queryDTO) {
        return getPostPage(queryDTO, null);
    }

    @Override
    public IPage<PostVO> getPostPage(PostQueryDTO queryDTO, Long viewerId) {
        LambdaQueryWrapper<Post> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(queryDTO.getKeyword())) {
            String keyword = queryDTO.getKeyword().trim();
            wrapper.and(w -> w.like(Post::getTitle, keyword).or().like(Post::getContent, keyword));
        }
        wrapper.eq(queryDTO.getUserId() != null, Post::getUserId, queryDTO.getUserId())
                .eq(Post::getStatus, 1);

        if ("hot".equals(queryDTO.getSortType())) {
            wrapper.last("ORDER BY (COALESCE(view_count, 0) + 3 * COALESCE(like_count, 0) + "
                    + "2 * COALESCE(collect_count, 0) + 5 * COALESCE(comment_count, 0)) DESC, "
                    + "create_time DESC, id DESC");
        } else {
            wrapper.orderByDesc(Post::getCreateTime).orderByDesc(Post::getId);
        }

        Page<Post> page = new Page<>(queryDTO.getPageNumSafe(), queryDTO.getPageSizeSafe());
        IPage<Post> postPage = page(page, wrapper);
        Page<PostVO> voPage = new Page<>(postPage.getCurrent(), postPage.getSize(), postPage.getTotal());
        voPage.setRecords(convertToPostVOs(postPage.getRecords(), viewerId));
        return voPage;
    }

    @Override
    public IPage<PostVO> getUserPosts(Long userId, PostQueryDTO queryDTO, Long viewerId) {
        if (userService.getById(userId) == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        queryDTO.setUserId(userId);
        return getPostPage(queryDTO, viewerId);
    }

    @Override
    public FollowingFeedVO getFollowingFeed(Long viewerId, PageRequest query) {
        Page<Post> page = getBaseMapper().selectFollowingPosts(
                new Page<>(query.getPageNumSafe(), query.getPageSizeSafe()), viewerId);
        List<UserBriefVO> followingAuthors = null;
        if (page.getCurrent() == 1) {
            List<Long> authorIds = getBaseMapper().selectFollowingAuthorIds(viewerId);
            Map<Long, User> authors = usersById(authorIds);
            followingAuthors = authorIds.stream()
                    .map(authors::get)
                    .filter(Objects::nonNull)
                    .map(author -> UserBriefVO.from(author, true, fileService.publicUrl(author.getAvatar())))
                    .toList();
        }
        return new FollowingFeedVO(convertToPostVOs(page.getRecords(), viewerId), page.getTotal(),
                page.getSize(), page.getCurrent(), page.getPages(), followingAuthors);
    }

    @Override
    public List<PostVO> getPostsByIds(List<Long> postIds, Long viewerId) {
        if (postIds.isEmpty()) {
            return List.of();
        }

        Map<Long, Post> postMap = list(new LambdaQueryWrapper<Post>()
                .in(Post::getId, postIds)
                .eq(Post::getStatus, 1))
                .stream().collect(Collectors.toMap(Post::getId, post -> post));
        List<Post> orderedPosts = postIds.stream()
                .map(postMap::get)
                .filter(Objects::nonNull)
                .toList();
        return convertToPostVOs(orderedPosts, viewerId);
    }

    private Map<Long, User> usersById(List<Long> userIds) {
        return userIds.isEmpty() ? Map.of() : userService.listByIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));
    }

    private void fillViewerStatus(List<PostVO> posts, Long viewerId, List<Long> postIds, List<Long> authorIds) {
        if (viewerId == null) {
            return;
        }
        List<UserAction> actions = userActionMapper.selectList(new LambdaQueryWrapper<UserAction>()
                .eq(UserAction::getUserId, viewerId)
                .eq(UserAction::getTargetType, 1)
                .in(UserAction::getTargetId, postIds));
        Map<Integer, Set<Long>> postIdsByAction = actions.stream().collect(Collectors.groupingBy(
                UserAction::getActionType, Collectors.mapping(UserAction::getTargetId, Collectors.toSet())));
        Set<Long> likedIds = postIdsByAction.getOrDefault(1, Set.of());
        Set<Long> collectedIds = postIdsByAction.getOrDefault(2, Set.of());
        Set<Long> followedIds = userFollowMapper.selectList(new LambdaQueryWrapper<UserFollow>()
                        .eq(UserFollow::getUserId, viewerId)
                        .in(UserFollow::getFollowUserId, authorIds))
                .stream().map(UserFollow::getFollowUserId).collect(Collectors.toSet());

        for (PostVO post : posts) {
            post.setLiked(likedIds.contains(post.getId()));
            post.setCollected(collectedIds.contains(post.getId()));
            post.setFollowed(!viewerId.equals(post.getUserId()) && followedIds.contains(post.getUserId()));
        }
    }

    private List<PostVO> convertToPostVOs(List<Post> posts, Long viewerId) {
        if (posts == null || posts.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> postIds = posts.stream()
                .map(Post::getId)
                .collect(Collectors.toList());

        List<Long> userIds = posts.stream()
                .map(Post::getUserId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, User> userMap = usersById(userIds);

        Map<Long, List<PostImage>> imageEntityMap = postImageService.list(new LambdaQueryWrapper<PostImage>()
                        .in(PostImage::getPostId, postIds)
                        .orderByAsc(PostImage::getPostId)
                        .orderByAsc(PostImage::getSortOrder)
                        .orderByAsc(PostImage::getId))
                .stream()
                .collect(Collectors.groupingBy(PostImage::getPostId));

        List<PostVO> result = new ArrayList<>(posts.size());
        for (Post post : posts) {
            PostVO postVO = new PostVO();
            BeanUtil.copyProperties(post, postVO);
            User author = userMap.get(post.getUserId());
            postVO.setAuthorNickname(author == null ? "" : Objects.toString(author.getNickname(), ""));
            postVO.setAuthorAvatar(author == null ? "" : fileService.publicUrl(author.getAvatar()));
            postVO.setContent(Objects.toString(post.getContent(), ""));
            postVO.setCoverImage(fileService.publicUrl(post.getCoverImage()));
            List<PostImageVO> images = imageEntityMap.getOrDefault(post.getId(), List.of()).stream()
                    .map(this::toImageVO)
                    .toList();
            postVO.setImages(images);
            result.add(postVO);
        }
        fillViewerStatus(result, viewerId, postIds, userIds);
        return result;
    }

    private PostImageVO toImageVO(PostImage image) {
        PostImageVO vo = new PostImageVO();
        BeanUtil.copyProperties(image, vo);
        vo.setImageUrl(fileService.publicUrl(image.getImageUrl()));
        vo.setWidth(Objects.requireNonNullElse(image.getWidth(), 0));
        vo.setHeight(Objects.requireNonNullElse(image.getHeight(), 0));
        return vo;
    }
}
