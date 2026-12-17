package com.xiaohongshu.post.dto;

import com.xiaohongshu.common.result.PageRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 笔记查询DTO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "笔记查询条件")
public class PostQueryDTO extends PageRequest {

    /**
     * 关键词（标题搜索）
     */
    @Schema(description = "关键词（标题搜索）", example = "美食")
    private String keyword;

    /**
     * 作者ID
     */
    @Schema(description = "作者用户ID", example = "1")
    private Long userId;

    /**
     * 排序方式：latest（最新）/ hot（最热）
     */
    @Schema(description = "排序方式：latest（最新）/ hot（最热）", example = "latest", allowableValues = {"latest", "hot"})
    private String sortType = "latest";
}
