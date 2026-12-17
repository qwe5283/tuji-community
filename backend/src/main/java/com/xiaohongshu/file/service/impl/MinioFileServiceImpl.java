package com.xiaohongshu.file.service.impl;

import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.file.service.FileService;
import com.xiaohongshu.config.MinioConfig;
import io.minio.*;
import io.minio.errors.ErrorResponseException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.BufferedInputStream;
import java.net.URI;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.InputStreamResource;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * MinIO文件上传服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinioFileServiceImpl implements FileService {

    private static final long IMAGE_LIMIT = 10L * 1024 * 1024;
    private static final String WIDTH_METADATA = "width";
    private static final String HEIGHT_METADATA = "height";

    private final MinioClient minioClient;
    private final MinioConfig minioConfig;

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final Set<String> IMAGE_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp"
    );
    private static final String PATH = "/api/media/";
    private static final java.util.regex.Pattern OBJECT = java.util.regex.Pattern.compile(
            "images/[0-9]{4}/[0-9]{2}/[0-9]{2}/[a-f0-9]{32}\\.(jpg|jpeg|png|gif|webp)");

    @Override
    public String uploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.FILE_UPLOAD_ERROR, "图片不能为空");
        }
        if (file.getSize() > IMAGE_LIMIT) {
            throw new BusinessException(ResultCode.FILE_SIZE_ERROR, "图片不能超过10MB");
        }
        try (InputStream input = file.getInputStream()) {
            long size = file.getSize();
            String contentType = Objects.toString(file.getContentType(), "").toLowerCase(Locale.ROOT);
            BufferedInputStream stream = new BufferedInputStream(input);
            stream.mark((int) size + 1);
            String extension = validateFile(file.getOriginalFilename(), contentType, stream.readNBytes(16));
            stream.reset();
            Map<String, String> metadata = imageMetadata(stream);
            stream.reset();

            String bucket = minioConfig.getBucketName();
            createBucketIfMissing(bucket);
            String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String objectName = "images/" + datePath + "/"
                    + UUID.randomUUID().toString().replace("-", "") + "." + extension;
            minioClient.putObject(PutObjectArgs.builder().bucket(bucket).object(objectName)
                    .stream(stream, size, -1).contentType(contentType).userMetadata(metadata).build());
            return publicUrl(PATH + objectName);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("文件上传失败：{}", e.getMessage(), e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_ERROR);
        }
    }

    private void createBucketIfMissing(String bucket) throws Exception {
        if (minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            return;
        }
        try {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        } catch (ErrorResponseException e) {
            if (!"BucketAlreadyOwnedByYou".equals(e.errorResponse().code())) {
                throw e;
            }
        }
    }

    private String validateFile(String originalFilename, String contentType, byte[] header) {
        String extension = StringUtils.getFilenameExtension(originalFilename);
        if (!StringUtils.hasText(extension) || !StringUtils.hasText(contentType)) {
            throw new BusinessException(ResultCode.FILE_TYPE_ERROR);
        }

        extension = extension.toLowerCase(Locale.ROOT);
        contentType = contentType.toLowerCase(Locale.ROOT);

        if (!IMAGE_EXTENSIONS.contains(extension) || !IMAGE_CONTENT_TYPES.contains(contentType)
                || !hasImageSignature(header, contentType)) {
            throw new BusinessException(ResultCode.FILE_TYPE_ERROR);
        }
        return extension;
    }

    private Map<String, String> imageMetadata(InputStream input) {
        try (ImageInputStream image = ImageIO.createImageInputStream(input)) {
            if (image == null) {
                return Map.of();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(image);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    reader.setInput(image, true, true);
                    return Map.of(WIDTH_METADATA, Integer.toString(reader.getWidth(0)),
                            HEIGHT_METADATA, Integer.toString(reader.getHeight(0)));
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException e) {
            log.debug("无法读取图片尺寸：{}", e.getMessage());
        }
        return Map.of();
    }

    @Override
    public int[] imageDimensions(String url) {
        String objectName = storagePath(url).substring(PATH.length());
        try {
            Map<String, String> metadata = minioClient.statObject(StatObjectArgs.builder()
                    .bucket(minioConfig.getBucketName()).object(objectName).build()).userMetadata();
            if (!metadata.containsKey(WIDTH_METADATA) || !metadata.containsKey(HEIGHT_METADATA)) return null;
            int width = Integer.parseInt(metadata.get(WIDTH_METADATA));
            int height = Integer.parseInt(metadata.get(HEIGHT_METADATA));
            return width > 0 && height > 0 ? new int[]{width, height} : null;
        } catch (Exception e) {
            throw new BusinessException(ResultCode.POST_INVALID_MEDIA, "图片不存在或暂时无法访问");
        }
    }

    @Override
    public String storagePath(String url) {
        if (!StringUtils.hasText(url)) return "";
        try {
            String path = URI.create(url).getPath();
            if (path != null && path.startsWith(PATH) && OBJECT.matcher(path.substring(PATH.length())).matches()) {
                return path;
            }
        } catch (IllegalArgumentException ignored) {
            // Fall through to the same client error for malformed URLs.
        }
        throw new BusinessException(ResultCode.POST_INVALID_MEDIA, "请使用本站上传的图片");
    }

    // 只保存相对路径，同一份图片可从手机、模拟器和管理员页面分别访问。
    @Override
    public String publicUrl(String value) {
        if (!StringUtils.hasText(value)) return "";
        String base = Objects.toString(minioConfig.getPublicEndpoint(), "").strip().replaceAll("/+$", "");
        if (base.isEmpty()) {
            base = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        }
        return base + storagePath(value);
    }

    @Override
    public ResponseEntity<InputStreamResource> image(String key) {
        if (!OBJECT.matcher(key).matches()) return ResponseEntity.notFound().build();
        try {
            GetObjectResponse stream = minioClient.getObject(GetObjectArgs.builder()
                    .bucket(minioConfig.getBucketName()).object(key).build());
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(stream.headers().get("Content-Type")))
                    .body(new InputStreamResource(stream));
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code())) return ResponseEntity.notFound().build();
            log.warn("读取对象失败", e);
        } catch (Exception e) {
            log.warn("读取图片失败", e);
        }
        return ResponseEntity.status(503).build();
    }

    private boolean hasImageSignature(byte[] header, String contentType) {
        return switch (contentType) {
            case "image/png" -> startsWith(header, new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
            case "image/jpeg" -> startsWith(header, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            case "image/gif" -> startsWith(header, new byte[]{0x47, 0x49, 0x46, 0x38});
            case "image/webp" -> startsWith(header, new byte[]{0x52, 0x49, 0x46, 0x46})
                    && header.length >= 12
                    && header[8] == 0x57 && header[9] == 0x45 && header[10] == 0x42 && header[11] == 0x50;
            default -> false;
        };
    }

    private boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (value[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
