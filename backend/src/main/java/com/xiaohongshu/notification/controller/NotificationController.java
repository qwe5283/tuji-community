package com.xiaohongshu.notification.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.notification.service.NotificationService;
import com.xiaohongshu.notification.vo.NotificationUnreadCounts;
import com.xiaohongshu.notification.vo.NotificationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 消息通知控制器
 */
@Tag(name = "消息通知")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/notification")
@RequiredArgsConstructor
@Validated
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "获取未读消息数", description = "返回通知未读数及三个分类计数")
    @GetMapping("/unread-count")
    public Result<NotificationUnreadCounts> getUnreadCount(
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return Result.success(notificationService.getUnreadCounts(userId));
    }

    @Operation(summary = "查看消息通知", description = "分页查看当前登录用户收到的消息，可按分类和类型筛选")
    @GetMapping("/list")
    public Result<IPage<NotificationVO>> getNotificationPage(
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
            @Parameter(description = "消息类型：1-点赞笔记，2-收藏笔记，3-评论笔记，4-回复评论，5-点赞评论，6-新增关注")
            @RequestParam(required = false) String type,
            @Parameter(description = "1-赞和收藏，2-评论和@，3-新增关注。无效值按全部处理")
            @RequestParam(required = false) String category,
            @Valid PageRequest queryDTO) {
        return Result.success(notificationService.getNotificationPage(userId, queryDTO,
                parseFilter(type), parseFilter(category)));
    }

    @Operation(summary = "一键已读", description = "将全部或指定分类的未读通知标记为已读并返回更新数")
    @PutMapping("/read-all")
    public Result<Map<String, Integer>> markAllAsRead(
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
            @Parameter(description = "1-赞和收藏，2-评论和@，3-新增关注。无效值按全部处理")
            @RequestParam(required = false) String category) {
        int updated = notificationService.markAllAsRead(userId, parseFilter(category));
        return Result.success("已全部标记为已读", Map.of("updated", updated));
    }

    @Operation(summary = "阅读单条消息", description = "将指定消息通知标记为已读")
    @PutMapping("/read/{id}")
    public Result<NotificationVO> markAsRead(
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
            @Parameter(description = "通知ID", required = true)
            @PathVariable Long id) {
        return Result.success("已标记为已读", notificationService.markAsRead(id, userId));
    }

    private Integer parseFilter(String value) {
        try {
            return value == null ? null : Integer.valueOf(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
