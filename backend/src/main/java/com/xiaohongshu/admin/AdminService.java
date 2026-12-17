package com.xiaohongshu.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.file.service.FileService;
import com.xiaohongshu.interact.entity.Comment;
import com.xiaohongshu.interact.mapper.CommentMapper;
import com.xiaohongshu.post.entity.Post;
import com.xiaohongshu.post.entity.PostImage;
import com.xiaohongshu.post.mapper.PostImageMapper;
import com.xiaohongshu.post.mapper.PostMapper;
import com.xiaohongshu.user.entity.User;
import com.xiaohongshu.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {
    private final UserMapper users;
    private final PostMapper posts;
    private final PostImageMapper images;
    private final CommentMapper comments;
    private final FileService files;
    private final ApplicationEventPublisher events;

    public record UserRow(Long id, String username, String nickname, String avatar, String role,
                          Integer status, LocalDateTime createTime) {}
    public record PostRow(Long id, Long userId, String authorNickname, String title, String content,
                          String coverImage, List<String> imageUrls, Integer status, Integer likeCount,
                          Integer commentCount, LocalDateTime createTime) {}
    public record CommentRow(Long id, Long userId, String authorNickname, Long postId, String postTitle,
                             Long parentId, String content, LocalDateTime createTime) {}
    public record UserDisabled(Long id) {}

    public IPage<UserRow> users(PageRequest req, String keyword, Integer status) {
        Page<User> page = users.selectPage(new Page<>(req.getPageNumSafe(), req.getPageSizeSafe()),
                Wrappers.<User>lambdaQuery()
                        .select(User::getId, User::getUsername, User::getNickname, User::getAvatar,
                                User::getRole, User::getStatus, User::getCreateTime)
                        .eq(status != null, User::getStatus, status)
                        .and(!keyword.isEmpty(), q -> q.like(User::getUsername, keyword)
                                .or().like(User::getNickname, keyword))
                        .orderByDesc(User::getId));
        return page.convert(u -> new UserRow(u.getId(), u.getUsername(), u.getNickname(),
                files.publicUrl(u.getAvatar()), u.getRole(), u.getStatus(), u.getCreateTime()));
    }

    @Transactional
    public void changeUser(Long id, int status) {
        User user = users.selectOne(Wrappers.<User>lambdaQuery().eq(User::getId, id).last("FOR UPDATE"));
        if (user == null) throw new BusinessException(ResultCode.USER_NOT_FOUND);
        if (!"USER".equals(user.getRole())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "不能变更管理员状态");
        }
        if (user.getStatus() == status) return;
        users.update(null, Wrappers.<User>lambdaUpdate().eq(User::getId, id).set(User::getStatus, status));
        if (status == 0) events.publishEvent(new UserDisabled(id));
    }

    public IPage<PostRow> posts(PageRequest req, String keyword, Integer status) {
        Page<Post> page = posts.selectPage(new Page<>(req.getPageNumSafe(), req.getPageSizeSafe()),
                Wrappers.<Post>lambdaQuery()
                        .eq(status != null, Post::getStatus, status)
                        .and(!keyword.isEmpty(), q -> q.like(Post::getTitle, keyword).or().like(Post::getContent, keyword))
                        .orderByDesc(Post::getId));
        List<Long> ids = page.getRecords().stream().map(Post::getId).toList();
        Map<Long, String> authors = authors(page.getRecords().stream().map(Post::getUserId).distinct().toList());
        Map<Long, List<String>> urls = ids.isEmpty() ? Map.of() : images.selectList(
                Wrappers.<PostImage>lambdaQuery().in(PostImage::getPostId, ids).orderByAsc(PostImage::getSortOrder))
                .stream().collect(Collectors.groupingBy(PostImage::getPostId,
                        Collectors.mapping(i -> files.publicUrl(i.getImageUrl()), Collectors.toList())));
        return page.convert(p -> new PostRow(p.getId(), p.getUserId(), authors.getOrDefault(p.getUserId(), ""),
                p.getTitle(), p.getContent(), files.publicUrl(p.getCoverImage()), urls.getOrDefault(p.getId(), List.of()),
                p.getStatus(), p.getLikeCount(), p.getCommentCount(), p.getCreateTime()));
    }

    @Transactional
    public void changePost(Long id, int status) {
        Post post = posts.selectForUpdate(id);
        if (post == null) throw new BusinessException(ResultCode.POST_NOT_FOUND);
        if (post.getStatus() == status) return;
        posts.update(null, Wrappers.<Post>lambdaUpdate().eq(Post::getId, id).set(Post::getStatus, status));
    }

    public IPage<CommentRow> comments(PageRequest req, String keyword) {
        Page<Comment> page = comments.selectPage(new Page<>(req.getPageNumSafe(), req.getPageSizeSafe()),
                Wrappers.<Comment>lambdaQuery().like(!keyword.isEmpty(), Comment::getContent, keyword)
                        .orderByDesc(Comment::getId));
        Map<Long, String> authors = authors(page.getRecords().stream().map(Comment::getUserId).distinct().toList());
        List<Long> ids = page.getRecords().stream().map(Comment::getPostId).distinct().toList();
        Map<Long, String> titles = ids.isEmpty() ? Map.of() : posts.selectList(Wrappers.<Post>lambdaQuery()
                .select(Post::getId, Post::getTitle).in(Post::getId, ids)).stream()
                .collect(Collectors.toMap(Post::getId, Post::getTitle));
        return page.convert(c -> new CommentRow(c.getId(), c.getUserId(), authors.getOrDefault(c.getUserId(), ""),
                c.getPostId(), titles.getOrDefault(c.getPostId(), ""), c.getParentId(), c.getContent(), c.getCreateTime()));
    }

    private Map<Long, String> authors(List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return users.selectList(Wrappers.<User>lambdaQuery().select(User::getId, User::getNickname)
                .in(User::getId, ids)).stream().collect(Collectors.toMap(User::getId, User::getNickname));
    }
}
