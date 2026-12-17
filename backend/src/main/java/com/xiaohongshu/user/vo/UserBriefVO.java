package com.xiaohongshu.user.vo;

import com.xiaohongshu.user.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Objects;

/**
 * 用于用户列表的精简 record
 */
@Schema(description = "用户搜索或关注作者列表条目")
public record UserBriefVO(Long id, String nickname, String avatar, String bio, String redId,
                          long followersCount, boolean followed) {

    public static UserBriefVO from(User user, boolean followed, String avatar) {
        return new UserBriefVO(user.getId(), Objects.toString(user.getNickname(), ""),
                Objects.toString(avatar, ""), Objects.toString(user.getBio(), ""),
                user.getId().toString(), Objects.requireNonNullElse(user.getFansCount(), 0), followed);
    }
}
