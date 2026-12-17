package com.xiaohongshu.post.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.xiaohongshu.user.vo.UserBriefVO;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record FollowingFeedVO(
        List<PostVO> records,
        long total,
        long size,
        long current,
        long pages,
        @Schema(description = "按最新一条已发布笔记排序，首页最多10位关注作者")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        List<UserBriefVO> followingAuthors
) {
}
