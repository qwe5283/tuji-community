package com.xiaohongshu.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户登录请求DTO
 * (登录参数不由 Bean Validation 提前拦截，由服务层检查并返回统一的业务错误)
 */
@Data
@Schema(description = "用户登录请求")
public class UserLoginDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户名
     */
    @Schema(description = "用户名", example = "zhangsan", requiredMode = Schema.RequiredMode.REQUIRED)
    private String username;

    /**
     * 密码
     */
    @Schema(description = "密码（6-20位）", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
    private String password;
}
