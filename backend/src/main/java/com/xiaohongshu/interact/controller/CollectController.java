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
 * 收藏控制器
 */
@Tag(name = "收藏管理")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/collect")
@RequiredArgsConstructor
public class CollectController {

    private final UserActionService userActionService;
    private final PostService postService;

    /**
     * 收藏/取消收藏笔记
     */
    @Operation(summary = "设置笔记收藏状态", description = "相同状态重复提交不会重复计数")
    @PutMapping("/post/{postId}")
    public Result<Map<String, Object>> setCollectPost(
            @AuthenticationPrincipal Long viewerId,
            @PathVariable Long postId, @RequestParam boolean collected) {
        userActionService.setCollectPost(viewerId, postId, collected);

        Map<String, Object> data = new HashMap<>();
        data.put("collected", collected);
        data.put("message", collected ? "收藏成功" : "取消收藏成功");
        return Result.success(data);
    }

    /**
     * 获取笔记收藏状态
     */
    @Operation(summary = "获取笔记收藏状态", description = "查询当前登录用户是否已收藏指定笔记")
    @GetMapping("/status/post/{postId}")
    public Result<Map<String, Boolean>> getCollectStatusPost(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "笔记ID", required = true, example = "1")
            @PathVariable Long postId) {
        boolean collected = userActionService.isCollectedPost(viewerId, postId);

        Map<String, Boolean> data = new HashMap<>();
        data.put("collected", collected);
        return Result.success(data);
    }

    /**
     * 获取指定用户的收藏笔记列表（需登录，可查看他人收藏）
     */
    @Operation(summary = "获取收藏笔记列表", description = "分页查询指定用户收藏的笔记列表，需要登录")
    @GetMapping("/posts/{userId}")
    public Result<IPage<PostVO>> getCollectedPosts(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "用户ID", required = true, example = "1")
            @PathVariable Long userId,
            @Valid PageRequest query) {
        IPage<Long> ids = userActionService.getCollectedPostIds(userId, query.getPageNumSafe(), query.getPageSizeSafe());
        Page<PostVO> page = new Page<>(ids.getCurrent(), ids.getSize(), ids.getTotal());
        page.setRecords(postService.getPostsByIds(ids.getRecords(), viewerId));
        return Result.success(page);
    }
}
