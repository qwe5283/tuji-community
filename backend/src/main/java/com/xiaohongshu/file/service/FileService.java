package com.xiaohongshu.file.service;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;

public interface FileService {
    String uploadFile(MultipartFile file);
    String storagePath(String url);
    String publicUrl(String url);
    int[] imageDimensions(String url);
    ResponseEntity<InputStreamResource> image(String key);
}
