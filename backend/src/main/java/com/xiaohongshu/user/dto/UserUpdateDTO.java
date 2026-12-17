package com.xiaohongshu.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户信息更新请求DTO
 */
@Data
@Schema(description = "用户信息更新请求")
public class UserUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Size(min = 1, max = 20, message = "昵称不能为空且不超过20个字符")
    @Schema(description = "昵称（最多20个字符）", example = "张三")
    private String nickname;

    @Size(max = 255)
    @Schema(description = "头像URL", example = "https://example.com/avatar.jpg")
    private String avatar;

    @Min(0)
    @Max(2)
    @Schema(description = "性别：0-未知，1-男，2-女", example = "1", allowableValues = {"0", "1", "2"})
    private Integer gender;

    @Size(max = 100)
    @Schema(description = "邮箱地址", example = "zhangsan@example.com")
    private String email;

    @Size(max = 200, message = "个人简介长度不能超过200个字符")
    @Schema(description = "个人简介（最多200个字符）", example = "热爱生活，分享美好")
    private String bio;

    @Size(max = 2048)
    @Schema(description = "主页背景图URL")
    private String backgroundImage;

    @Pattern(regexp = "(?:\\d{4}-\\d{2}-\\d{2})?")
    @Schema(description = "生日，空字符串清除", example = "1998-06-01")
    private String birthday;

    @Size(max = 100)
    private String region;

    @Size(max = 100)
    private String occupation;

    @Size(max = 100)
    private String school;
}
