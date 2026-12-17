package com.xiaohongshu.post.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.file.service.FileService;
import com.xiaohongshu.interact.mapper.CommentMapper;
import com.xiaohongshu.interact.mapper.UserActionMapper;
import com.xiaohongshu.post.dto.PostCreateDTO;
import com.xiaohongshu.post.dto.PostUpdateDTO;
import com.xiaohongshu.post.entity.Post;
import com.xiaohongshu.post.mapper.PostMapper;
import com.xiaohongshu.post.service.PostImageService;
import com.xiaohongshu.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PostServiceImplTest {

    @Mock
    private PostImageService postImageService;
    @Mock
    private PostMapper postMapper;
    @Mock
    private FileService fileService;
    @Mock
    private UserService userService;
    @Mock
    private CommentMapper commentMapper;
    @Mock
    private UserActionMapper userActionMapper;
    @Spy
    @InjectMocks
    private PostServiceImpl postService;

    @Test
    void updateRejectsRemovingAllImagesBeforeChangingTheCover() {
        Post post = new Post();
        post.setId(10L);
        post.setUserId(1L);
        post.setCoverImage("http://cdn/old.png");
        doReturn(postMapper).when(postService).getBaseMapper();
        doReturn(post).when(postMapper).selectForUpdate(10L);

        PostUpdateDTO dto = new PostUpdateDTO();
        dto.setId(10L);
        dto.setImageUrls(List.of());

        assertThatThrownBy(() -> postService.updatePost(1L, dto))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getResultCode()).isEqualTo(ResultCode.POST_MEDIA_REQUIRED));
        verify(postImageService, never()).remove(any(LambdaQueryWrapper.class));
        assertThat(post.getCoverImage()).isEqualTo("http://cdn/old.png");
    }

    @Test
    void createRejectsMoreThanNineImages() {
        PostCreateDTO dto = new PostCreateDTO();
        dto.setImageUrls(java.util.Collections.nCopies(10, "http://cdn/cover.png"));

        assertThatThrownBy(() -> postService.createPost(1L, dto))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getResultCode()).isEqualTo(ResultCode.POST_IMAGE_LIMIT_EXCEEDED));
        verify(postService, never()).save(any(Post.class));
    }
}
