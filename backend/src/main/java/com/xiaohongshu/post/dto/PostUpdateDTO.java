package com.xiaohongshu.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 更新笔记请求DTO
 */
@Data
@Schema(description = "更新笔记请求")
public class PostUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 笔记ID
     */
    @NotNull(message = "笔记ID不能为空")
    @Schema(description = "笔记ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    /**
     * 标题
     */
    @Size(max = 200, message = "标题长度不能超过200个字符")
    @Schema(description = "笔记标题（最多200字）", example = "修改后的标题")
    private String title;

    /**
     * 正文内容
     */
    @Size(max = 10000, message = "正文内容长度不能超过10000个字符")
    @Schema(description = "正文内容（最多10000字）", example = "更新后的内容...")
    private String content;

    @Schema(description = "图文笔记的1–9张图")
    private List<String> imageUrls;
}
