package com.xiaohongshu.file.controller;

import com.xiaohongshu.file.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class MediaController {
    private final FileService files;

    @Operation(summary = "按图片路径读取已上传的社区图片")
    @GetMapping("/media/{*path}")
    public ResponseEntity<InputStreamResource> get(@PathVariable String path) {
        return files.image(path.startsWith("/") ? path.substring(1) : path);
    }
}
