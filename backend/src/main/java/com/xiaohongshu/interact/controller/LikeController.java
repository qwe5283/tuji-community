package com.xiaohongshu.interact.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.interact.service.UserActionService;
import com.xiaohongshu.post.service.PostService;
import com.xiaohongshu.post.vo.PostVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 点赞控制器
 */
@Tag(name = "点赞管理")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/like")
@RequiredArgsConstructor
public class LikeController {

    private final UserActionService userActionService;
    private final PostService postService;

    /**
     * 点赞/取消点赞笔记
     */
    @Operation(summary = "设置笔记点赞状态", description = "相同状态重复提交不会重复计数")
    @PutMapping("/post/{postId}")
    public Result<Map<String, Object>> setLikePost(
            @AuthenticationPrincipal Long viewerId,
            @PathVariable Long postId, @RequestParam boolean liked) {
        userActionService.setLikePost(viewerId, postId, liked);

        Map<String, Object> data = new HashMap<>();
        data.put("liked", liked);
        data.put("message", liked ? "点赞成功" : "取消点赞成功");
        return Result.success(data);
    }

    /**
     * 点赞/取消点赞评论
     */
    @Operation(summary = "点赞/取消点赞评论", description = "切换对指定评论的点赞状态，已点赞则取消，未点赞则点赞")
    @PostMapping("/comment/{commentId}")
    public Result<Map<String, Object>> toggleLikeComment(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "评论ID", required = true, example = "1")
            @PathVariable Long commentId) {
        boolean liked = userActionService.toggleLikeComment(viewerId, commentId);

        Map<String, Object> data = new HashMap<>();
        data.put("liked", liked);
        data.put("message", liked ? "点赞成功" : "取消点赞成功");
        return Result.success(data);
    }

    /**
     * 获取笔记点赞状态
     */
    @Operation(summary = "获取笔记点赞状态", description = "查询当前登录用户是否已点赞指定笔记")
    @GetMapping("/status/post/{postId}")
    public Result<Map<String, Boolean>> getLikeStatusPost(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "笔记ID", required = true, example = "1")
            @PathVariable Long postId) {
        boolean liked = userActionService.isLikedPost(viewerId, postId);

        Map<String, Boolean> data = new HashMap<>();
        data.put("liked", liked);
        return Result.success(data);
    }

    /**
     * 获取评论点赞状态
     */
    @Operation(summary = "获取评论点赞状态", description = "查询当前登录用户是否已点赞指定评论")
    @GetMapping("/status/comment/{commentId}")
    public Result<Map<String, Boolean>> getLikeStatusComment(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "评论ID", required = true, example = "1")
            @PathVariable Long commentId) {
        boolean liked = userActionService.isLikedComment(viewerId, commentId);

        Map<String, Boolean> data = new HashMap<>();
        data.put("liked", liked);
        return Result.success(data);
    }

    /**
     * 获取指定用户的点赞笔记列表（需登录）
     */
    @Operation(summary = "获取点赞笔记列表", description = "分页查询指定用户点赞的笔记列表，需要登录")
    @GetMapping("/posts/{userId}")
    public Result<IPage<PostVO>> getLikedPosts(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "用户ID", required = true, example = "1")
            @PathVariable Long userId,
            @Valid PageRequest query) {
        IPage<Long> ids = userActionService.getLikedPostIds(userId, query.getPageNumSafe(), query.getPageSizeSafe());
        Page<PostVO> page = new Page<>(ids.getCurrent(), ids.getSize(), ids.getTotal());
        page.setRecords(postService.getPostsByIds(ids.getRecords(), viewerId));
        return Result.success(page);
    }
}
