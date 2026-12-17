package com.xiaohongshu.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.interact.service.CommentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "社区管理")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {
    private final AdminService admin;
    private final CommentService comments;

    public record StatusChange(@NotNull @Min(0) @Max(1) Integer status) {}

    @GetMapping("/users")
    public Result<IPage<AdminService.UserRow>> users(@Valid PageRequest page,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(required = false) Integer status) {
        return Result.success(admin.users(page, keyword.strip(), status));
    }

    @PutMapping("/users/{id}/status")
    public Result<Void> userStatus(@PathVariable Long id, @Valid @RequestBody StatusChange change) {
        admin.changeUser(id, change.status());
        return Result.success();
    }

    @GetMapping("/posts")
    public Result<IPage<AdminService.PostRow>> posts(@Valid PageRequest page,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(required = false) Integer status) {
        return Result.success(admin.posts(page, keyword.strip(), status));
    }

    @PutMapping("/posts/{id}/status")
    public Result<Void> postStatus(@PathVariable Long id, @Valid @RequestBody StatusChange change) {
        admin.changePost(id, change.status());
        return Result.success();
    }

    @GetMapping("/comments")
    public Result<IPage<AdminService.CommentRow>> comments(@Valid PageRequest page,
            @RequestParam(defaultValue = "") String keyword) {
        return Result.success(admin.comments(page, keyword.strip()));
    }

    @DeleteMapping("/comments/{id}")
    public Result<Void> deleteComment(@PathVariable Long id) {
        comments.moderateComment(id);
        return Result.success();
    }
}
