package com.xiaohongshu.notification.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.file.service.FileService;
import com.xiaohongshu.interact.entity.Comment;
import com.xiaohongshu.interact.mapper.CommentMapper;
import com.xiaohongshu.notification.entity.Notification;
import com.xiaohongshu.notification.event.NotificationUnreadChanged;
import com.xiaohongshu.notification.mapper.NotificationMapper;
import com.xiaohongshu.notification.service.NotificationService;
import com.xiaohongshu.notification.vo.NotificationUnreadCounts;
import com.xiaohongshu.notification.vo.NotificationVO;
import com.xiaohongshu.post.entity.Post;
import com.xiaohongshu.post.mapper.PostMapper;
import com.xiaohongshu.user.entity.User;
import com.xiaohongshu.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 消息通知服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements NotificationService {

    private static final List<Integer> LIKE_TYPES = List.of(TYPE_LIKE_POST, TYPE_COLLECT_POST, TYPE_LIKE_COMMENT);
    private static final List<Integer> COMMENT_TYPES = List.of(TYPE_COMMENT_POST, TYPE_REPLY_COMMENT);
    private static final List<Integer> FOLLOW_TYPES = List.of(TYPE_FOLLOW_USER);
    private static final Map<Integer, List<Integer>> CATEGORY_TYPES = Map.of(
            1, LIKE_TYPES, 2, COMMENT_TYPES, 3, FOLLOW_TYPES);

    private final UserMapper userMapper;
    private final PostMapper postMapper;
    private final CommentMapper commentMapper;
    private final FileService fileService;
    private final ApplicationEventPublisher events;

    @Override
    public void createPostLikeNotification(Long senderId, Post post) {
        if (post == null) {
            return;
        }
        createNotification(post.getUserId(), senderId, TYPE_LIKE_POST, post.getId(), 0L, "");
    }

    @Override
    public void createPostCollectNotification(Long senderId, Post post) {
        if (post == null) {
            return;
        }
        createNotification(post.getUserId(), senderId, TYPE_COLLECT_POST, post.getId(), 0L, "");
    }

    @Override
    public void createPostCommentNotification(Long senderId, Post post, Comment comment) {
        if (post == null || comment == null) {
            return;
        }
        createNotification(post.getUserId(), senderId, TYPE_COMMENT_POST, post.getId(), comment.getId(), comment.getContent());
    }

    @Override
    public void createCommentReplyNotification(Long senderId, Comment reply) {
        if (reply == null || reply.getReplyUserId() == null || reply.getReplyUserId() <= 0) {
            return;
        }
        createNotification(reply.getReplyUserId(), senderId, TYPE_REPLY_COMMENT,
                reply.getPostId(), reply.getId(), reply.getContent());
    }

    @Override
    public void createCommentLikeNotification(Long senderId, Comment comment) {
        if (comment == null) {
            return;
        }
        createNotification(comment.getUserId(), senderId, TYPE_LIKE_COMMENT,
                comment.getPostId(), comment.getId(), comment.getContent());
    }

    @Override
    public void createFollowNotification(Long senderId, Long receiverId) {
        createNotification(receiverId, senderId, TYPE_FOLLOW_USER, 0L, 0L, "");
    }

    @Override
    public NotificationUnreadCounts getUnreadCounts(Long receiverId) {
        List<Map<String, Object>> counts = baseMapper.selectMaps(new QueryWrapper<Notification>()
                .select("type", "COUNT(*) AS total")
                .eq("receiver_id", receiverId)
                .eq("is_read", 0)
                .groupBy("type"));
        long likes = 0;
        long comments = 0;
        long follows = 0;
        for (Map<String, Object> count : counts) {
            int type = ((Number) count.get("type")).intValue();
            long total = ((Number) count.get("total")).longValue();
            if (LIKE_TYPES.contains(type)) {
                likes += total;
            } else if (COMMENT_TYPES.contains(type)) {
                comments += total;
            } else if (FOLLOW_TYPES.contains(type)) {
                follows += total;
            }
        }
        return new NotificationUnreadCounts(likes + comments + follows, likes, comments, follows);
    }

    @Override
    public IPage<NotificationVO> getNotificationPage(Long receiverId, PageRequest queryDTO, Integer type,
                                                     Integer category) {
        Page<Notification> page = new Page<>(queryDTO.getPageNumSafe(), queryDTO.getPageSizeSafe());
        List<Integer> types = categoryTypes(category);
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getReceiverId, receiverId)
                .in(!types.isEmpty(), Notification::getType, types)
                .eq(type != null, Notification::getType, type)
                .orderByDesc(Notification::getCreateTime, Notification::getId);
        return page(page, wrapper).convert(this::convertToVO);
    }

    @Override
    @Transactional
    public int markAllAsRead(Long receiverId, Integer category) {
        List<Integer> types = categoryTypes(category);
        int updated = baseMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getReceiverId, receiverId)
                .in(!types.isEmpty(), Notification::getType, types)
                .eq(Notification::getIsRead, 0)
                .set(Notification::getIsRead, 1)
                .set(Notification::getReadTime, LocalDateTime.now()));
        if (updated > 0) {
            events.publishEvent(new NotificationUnreadChanged(receiverId));
        }
        return updated;
    }

    @Override
    @Transactional
    public NotificationVO markAsRead(Long notificationId, Long receiverId) {
        Notification notification = getById(notificationId);
        if (notification == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "通知不存在");
        }
        if (!notification.getReceiverId().equals(receiverId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "无权操作此通知");
        }
        if (Integer.valueOf(0).equals(notification.getIsRead())) {
            boolean updated = update(new LambdaUpdateWrapper<Notification>()
                    .eq(Notification::getId, notificationId)
                    .eq(Notification::getReceiverId, receiverId)
                    .eq(Notification::getIsRead, 0)
                    .set(Notification::getIsRead, 1)
                    .set(Notification::getReadTime, LocalDateTime.now()));
            if (updated) {
                events.publishEvent(new NotificationUnreadChanged(receiverId));
            }
            notification.setIsRead(1);
        }
        return convertToVO(notification);
    }

    @Override
    @Transactional
    public void deletePostNotifications(Long postId) {
        List<Long> unreadReceivers = list(new LambdaQueryWrapper<Notification>()
                .select(Notification::getReceiverId)
                .eq(Notification::getPostId, postId)
                .eq(Notification::getIsRead, 0)).stream().map(Notification::getReceiverId).distinct().toList();
        remove(new LambdaQueryWrapper<Notification>().eq(Notification::getPostId, postId));
        unreadReceivers.forEach(receiver -> events.publishEvent(new NotificationUnreadChanged(receiver)));
    }

    @Override
    public void deleteCommentNotifications(List<Long> ids) {
        if (ids.isEmpty()) return;
        List<Long> affected = list(new LambdaQueryWrapper<Notification>()
                .select(Notification::getReceiverId).in(Notification::getCommentId, ids)
                .eq(Notification::getIsRead, 0)).stream().map(Notification::getReceiverId).distinct().toList();
        remove(new LambdaQueryWrapper<Notification>().in(Notification::getCommentId, ids));
        affected.forEach(id -> events.publishEvent(new NotificationUnreadChanged(id)));
    }

    private List<Integer> categoryTypes(Integer category) {
        return category == null ? List.of() : CATEGORY_TYPES.getOrDefault(category, List.of());
    }

    private void createNotification(Long receiverId, Long senderId, Integer type,
                                    Long postId, Long commentId, String content) {
        if (receiverId == null || senderId == null || receiverId.equals(senderId)) {
            return;
        }

        Notification notification = new Notification();
        notification.setReceiverId(receiverId);
        notification.setSenderId(senderId);
        notification.setType(type);
        notification.setPostId(postId != null ? postId : 0L);
        notification.setCommentId(commentId != null ? commentId : 0L);
        notification.setContent(content != null ? content : "");
        notification.setIsRead(0);
        if (save(notification)) {
            events.publishEvent(new NotificationUnreadChanged(receiverId));
            log.info("消息通知创建成功，接收者ID：{}，触发者ID：{}，类型：{}", receiverId, senderId, type);
        }
    }

    private NotificationVO convertToVO(Notification notification) {
        NotificationVO vo = new NotificationVO();
        BeanUtil.copyProperties(notification, vo);
        vo.setRead(notification.getIsRead() != null && notification.getIsRead() == 1);
        vo.setTypeText(getTypeText(notification.getType()));
        vo.setPostId(Objects.requireNonNullElse(notification.getPostId(), 0L));
        vo.setCommentId(Objects.requireNonNullElse(notification.getCommentId(), 0L));
        vo.setContent(Objects.toString(notification.getContent(), ""));

        User sender = userMapper.selectById(notification.getSenderId());
        if (sender != null) {
            vo.setSenderNickname(Objects.toString(sender.getNickname(), ""));
            vo.setSenderAvatar(fileService.publicUrl(sender.getAvatar()));
        }

        if (vo.getPostId() > 0) {
            Post post = postMapper.selectById(vo.getPostId());
            if (post != null && Integer.valueOf(1).equals(post.getStatus())) {
                vo.setPostTitle(Objects.toString(post.getTitle(), ""));
                vo.setPostCoverImage(fileService.publicUrl(post.getCoverImage()));
            }
        }
        if (Integer.valueOf(TYPE_REPLY_COMMENT).equals(vo.getType()) && vo.getCommentId() > 0) {
            Comment reply = commentMapper.selectById(vo.getCommentId());
            if (reply != null && reply.getParentId() != null && reply.getParentId() > 0) {
                Comment parent = commentMapper.selectById(reply.getParentId());
                if (parent != null) {
                    vo.setRootCommentId(parent.getId());
                    vo.setReplyContent(Objects.toString(parent.getContent(), ""));
                }
            }
        }

        return vo;
    }

    private String getTypeText(Integer type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case TYPE_LIKE_POST -> "赞了你的笔记";
            case TYPE_COLLECT_POST -> "收藏了你的笔记";
            case TYPE_COMMENT_POST -> "评论了你的笔记";
            case TYPE_REPLY_COMMENT -> "回复了你的评论";
            case TYPE_LIKE_COMMENT -> "赞了你的评论";
            case TYPE_FOLLOW_USER -> "关注了你";
            default -> "";
        };
    }
}
