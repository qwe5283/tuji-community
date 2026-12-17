package com.xiaohongshu.file.service.impl;

import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.config.MinioConfig;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MinioFileServiceImplTest {

    @Mock
    private MinioClient minioClient;
    @Mock
    private MinioConfig minioConfig;
    @InjectMocks
    private MinioFileServiceImpl fileService;

    @Test
    void uploadImageRejectsSpoofedContentBeforeCallingMinio() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "evil.png",
                "image/png",
                "not a png".getBytes()
        );

        assertThatThrownBy(() -> fileService.uploadFile(file))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getResultCode()).isEqualTo(ResultCode.FILE_TYPE_ERROR));
        verifyNoInteractions(minioClient);
    }

    @Test
    void uploadRejectsOtherFileTypesBeforeCallingMinio() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "movie.exe",
                "video/mp4",
                new byte[]{0, 0, 0, 0x18, 0x66, 0x74, 0x79, 0x70, 0x6D, 0x70, 0x34, 0x32}
        );

        assertThatThrownBy(() -> fileService.uploadFile(file))
                .isInstanceOfSatisfying(BusinessException.class, e ->
                        assertThat(e.getResultCode()).isEqualTo(ResultCode.FILE_TYPE_ERROR));
        verifyNoInteractions(minioClient);
    }

    @Test
    void uploadGeneratedImageKeepsItsDimensionsAndUsesPublicEndpoint() throws Exception {
        when(minioConfig.getBucketName()).thenReturn("community");
        when(minioConfig.getPublicEndpoint()).thenReturn("https://media.example.com/");
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(12, 9, BufferedImage.TYPE_INT_RGB), "png", bytes);

        String url = fileService.uploadFile(new MockMultipartFile("file", "photo.png", "image/png", bytes.toByteArray()));

        ArgumentCaptor<PutObjectArgs> upload = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient).putObject(upload.capture());
        assertThat(url).isEqualTo("https://media.example.com/api/media/" + upload.getValue().object());
        assertThat(upload.getValue().userMetadata().get("x-amz-meta-width")).containsExactly("12");
        assertThat(upload.getValue().userMetadata().get("x-amz-meta-height")).containsExactly("9");
        assertThat(fileService.storagePath(url)).isEqualTo("/api/media/" + upload.getValue().object());
        assertThatThrownBy(() -> fileService.storagePath("https://example.com/untrusted.png"))
                .isInstanceOf(BusinessException.class);
    }
}
