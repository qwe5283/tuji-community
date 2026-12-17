package com.xiaohongshu.notification.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息通知展示对象
 */
@Data
@Schema(description = "消息通知展示对象")
public class NotificationVO {

    @Schema(description = "通知ID")
    private Long id;

    @Schema(description = "接收者ID")
    private Long receiverId;

    @Schema(description = "发送者ID")
    private Long senderId;

    @Schema(description = "发送者昵称")
    private String senderNickname = "";

    @Schema(description = "发送者头像URL")
    private String senderAvatar = "";

    @Schema(description = "1-点赞笔记，2-收藏笔记，3-评论笔记，4-回复评论，5-点赞评论，6-新增关注")
    private Integer type;

    @Schema(description = "通知类型文本描述")
    private String typeText;

    @Schema(description = "关联笔记ID")
    private Long postId;

    @Schema(description = "关联笔记标题")
    private String postTitle = "";

    @Schema(description = "关联笔记封面图URL")
    private String postCoverImage = "";

    @Schema(description = "关联评论ID")
    private Long commentId;

    @Schema(description = "回复所属的一级评论ID，仅回复通知返回，其他通知为0")
    private Long rootCommentId = 0L;

    @Schema(description = "通知内容")
    private String content;

    @Schema(description = "被回复的一级评论正文，仅回复通知返回")
    private String replyContent = "";

    @Schema(description = "是否已读")
    private Boolean read;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
