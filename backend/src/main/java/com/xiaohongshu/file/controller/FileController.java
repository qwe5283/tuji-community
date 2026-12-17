package com.xiaohongshu.file.controller;

import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.file.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 文件上传控制器
 * (缺文件的情况进入业务层，统一返回文件上传错误，而不是由 Spring 直接抛参数异常)
 */
@Tag(name = "文件上传")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/upload")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    /**
     * 上传图片
     */
    @Operation(summary = "上传图片", description = "上传图片（最大10MB），返回文件URL")
    @PostMapping("/image")
    public Result<Map<String, String>> uploadImage(
            @Parameter(description = "图片文件", required = true)
            @RequestParam(value = "file", required = false) MultipartFile file) {
        return Result.success("上传成功", Map.of("url", fileService.uploadFile(file)));
    }
}
