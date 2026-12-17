package com.xiaohongshu.post.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.post.dto.PostCreateDTO;
import com.xiaohongshu.post.dto.PostQueryDTO;
import com.xiaohongshu.post.dto.PostUpdateDTO;
import com.xiaohongshu.post.service.PostService;
import com.xiaohongshu.post.vo.FollowingFeedVO;
import com.xiaohongshu.post.vo.PostVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 笔记控制器
 */
@Tag(name = "笔记管理")
@RestController
@RequestMapping("/post")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    /**
     * 创建笔记
     */
    @Operation(summary = "创建笔记", description = "需要1–9张图片，封面取首图。")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/create")
    public Result<PostVO> createPost(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody PostCreateDTO createDTO) {
        PostVO postVO = postService.createPost(userId, createDTO);
        return Result.success("笔记发布成功", postVO);
    }

    /**
     * 更新笔记
     */
    @Operation(summary = "更新笔记", description = "仅作者可更新，imageUrls 传入时全量替换。至少保留1张图片。")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/update")
    public Result<PostVO> updatePost(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody PostUpdateDTO updateDTO) {
        PostVO postVO = postService.updatePost(userId, updateDTO);
        return Result.success("笔记更新成功", postVO);
    }

    /**
     * 删除笔记
     */
    @Operation(summary = "删除笔记", description = "删除自己已发布的笔记（逻辑删除）")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/delete/{postId}")
    public Result<Void> deletePost(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "笔记ID", required = true, example = "1")
            @PathVariable Long postId) {
        postService.deletePost(userId, postId);
        return Result.success("笔记删除成功", null);
    }

    /**
     * 获取笔记详情
     */
    @Operation(summary = "获取笔记详情", description = "根据笔记ID获取完整笔记信息，同时增加浏览量")
    @GetMapping("/{postId}")
    public Result<PostVO> getPostById(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "笔记ID", required = true, example = "1")
            @PathVariable Long postId) {
        return Result.success(postService.viewPost(postId, viewerId));
    }

    /**
     * 分页查询笔记列表
     */
    @Operation(summary = "分页查询笔记列表", description = "支持关键词搜索、最新/最热排序。携带登录令牌时返回当前用户的互动状态。")
    @GetMapping("/list")
    public Result<IPage<PostVO>> getPostPage(
            @AuthenticationPrincipal Long viewerId,
            @Valid PostQueryDTO queryDTO) {
        return Result.success(postService.getPostPage(queryDTO, viewerId));
    }

    /**
     * 获取用户的笔记列表
     */
    @Operation(summary = "获取指定用户的笔记列表", description = "分页查询某个用户发布的所有笔记")
    @GetMapping("/user/{userId}")
    public Result<IPage<PostVO>> getUserPosts(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "用户ID", required = true, example = "1")
            @PathVariable Long userId,
            @Valid PostQueryDTO queryDTO) {
        IPage<PostVO> page = postService.getUserPosts(userId, queryDTO, viewerId);
        return Result.success(page);
    }

    /**
     * 获取当前用户的笔记列表
     */
    @Operation(summary = "获取我的笔记列表", description = "分页查询当前登录用户发布的所有笔记")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/my")
    public Result<IPage<PostVO>> getMyPosts(
            @AuthenticationPrincipal Long userId,
            @Valid PostQueryDTO queryDTO) {
        IPage<PostVO> page = postService.getUserPosts(userId, queryDTO, userId);
        return Result.success(page);
    }

    @Operation(summary = "获取关注流", description = "按发布时间倒序返回关注作者的笔记，首页附带活跃关注作者列表")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/following-feed")
    public Result<FollowingFeedVO> getFollowingFeed(@AuthenticationPrincipal Long viewerId, @Valid PageRequest query) {
        return Result.success(postService.getFollowingFeed(viewerId, query));
    }

    @Operation(summary = "获取近期公开笔记标题作为搜索建议")
    @GetMapping("/hot-keywords")
    public Result<List<String>> getHotKeywords() {
        return Result.success(postService.searchSuggestions());
    }
}
