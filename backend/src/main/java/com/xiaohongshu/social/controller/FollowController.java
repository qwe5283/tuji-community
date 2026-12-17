package com.xiaohongshu.social.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.social.service.FollowService;
import com.xiaohongshu.social.vo.FollowCountVO;
import com.xiaohongshu.social.vo.FollowUserVO;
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
 * 关注控制器
 */
@Tag(name = "关注管理")
@RestController
@RequestMapping("/follow")
@RequiredArgsConstructor
public class FollowController {

    private final FollowService followService;

    /**
     * 关注/取消关注用户
     */
    @Operation(summary = "关注/取消关注用户", description = "切换对指定用户的关注状态，已关注则取消，未关注则关注")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/{userId}")
    public Result<Map<String, Object>> toggleFollow(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "目标用户ID", required = true, example = "2")
            @PathVariable Long userId) {
        boolean followed = followService.toggleFollow(viewerId, userId);

        Map<String, Object> data = new HashMap<>();
        data.put("followed", followed);
        data.put("message", followed ? "关注成功" : "取消关注成功");
        return Result.success(data);
    }

    /**
     * 获取关注状态
     */
    @Operation(summary = "获取关注状态", description = "查询当前登录用户是否已关注指定用户")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/status/{userId}")
    public Result<Map<String, Boolean>> getFollowStatus(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "目标用户ID", required = true, example = "2")
            @PathVariable Long userId) {
        boolean followed = followService.isFollowing(viewerId, userId);

        Map<String, Boolean> data = new HashMap<>();
        data.put("followed", followed);
        return Result.success(data);
    }

    /**
     * 获取用户的关注列表
     */
    @Operation(summary = "获取关注列表", description = "分页查询指定用户关注的人，支持携带Token以获取相互关注状态")
    @GetMapping("/following/{userId}")
    public Result<IPage<FollowUserVO>> getFollowingList(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "用户ID", required = true, example = "1")
            @PathVariable Long userId,
            @Valid PageRequest queryDTO) {
        IPage<FollowUserVO> page = followService.getFollowingList(userId, queryDTO, viewerId);
        return Result.success(page);
    }

    /**
     * 获取用户的粉丝列表
     */
    @Operation(summary = "获取粉丝列表", description = "分页查询指定用户的粉丝，支持携带Token以获取相互关注状态")
    @GetMapping("/followers/{userId}")
    public Result<IPage<FollowUserVO>> getFollowersList(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "用户ID", required = true, example = "1")
            @PathVariable Long userId,
            @Valid PageRequest queryDTO) {
        IPage<FollowUserVO> page = followService.getFollowersList(userId, queryDTO, viewerId);
        return Result.success(page);
    }

    /**
     * 获取用户的关注数和粉丝数
     */
    @Operation(summary = "获取关注和粉丝数量", description = "查询指定用户的关注数和粉丝数")
    @GetMapping("/count/{userId}")
    public Result<FollowCountVO> getFollowCount(
            @Parameter(description = "用户ID", required = true, example = "1")
            @PathVariable Long userId) {
        FollowCountVO countVO = followService.getFollowCount(userId);
        return Result.success(countVO);
    }
}
