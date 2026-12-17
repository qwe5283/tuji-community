package com.xiaohongshu.interact.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.interact.dto.CommentCreateDTO;
import com.xiaohongshu.interact.dto.CommentQueryDTO;
import com.xiaohongshu.interact.service.CommentService;
import com.xiaohongshu.interact.vo.CommentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 评论控制器
 */
@Tag(name = "评论管理")
@RestController
@RequestMapping("/comment")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    /**
     * 发表评论
     */
    @Operation(summary = "发表评论", description = "对指定笔记发表评论，支持一级评论和回复其他评论")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/create")
    public Result<CommentVO> createComment(
            @AuthenticationPrincipal Long viewerId,
            @Valid @RequestBody CommentCreateDTO createDTO) {
        CommentVO commentVO = commentService.createComment(viewerId, createDTO);
        return Result.success("评论成功", commentVO);
    }

    /**
     * 删除评论
     */
    @Operation(summary = "删除评论", description = "删除自己发表的评论")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/delete/{commentId}")
    public Result<Void> deleteComment(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "评论ID", required = true, example = "1")
            @PathVariable Long commentId) {
        commentService.deleteComment(viewerId, commentId);
        return Result.success("评论删除成功", null);
    }

    /**
     * 获取笔记的评论列表（一级评论）
     */
    @Operation(summary = "获取笔记评论列表", description = "分页查询指定笔记的一级评论")
    @GetMapping("/post/{postId}")
    public Result<IPage<CommentVO>> getCommentsByPostId(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "笔记ID", required = true, example = "1")
            @PathVariable Long postId,
            @Valid CommentQueryDTO queryDTO) {
        IPage<CommentVO> page = commentService.getCommentsByPostId(viewerId, postId, queryDTO);
        return Result.success(page);
    }

    /**
     * 获取评论的回复列表
     */
    @Operation(summary = "获取评论回复列表", description = "分页查询指定评论的所有回复（二级评论）")
    @GetMapping("/replies/{commentId}")
    public Result<IPage<CommentVO>> getRepliesByCommentId(
            @AuthenticationPrincipal Long viewerId,
            @Parameter(description = "父评论ID", required = true, example = "1")
            @PathVariable Long commentId,
            @Valid CommentQueryDTO queryDTO) {
        IPage<CommentVO> page = commentService.getRepliesByCommentId(viewerId, commentId, queryDTO);
        return Result.success(page);
    }

}
