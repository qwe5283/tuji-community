package com.xiaohongshu.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / SpringDoc OpenAPI 配置
 *
 * <p>访问地址：
 * <ul>
 *   <li>Knife4j UI: <a href="http://localhost:8080/api/doc.html">/api/doc.html</a></li>
 *   <li>OpenAPI JSON: <a href="http://localhost:8080/api/v3/api-docs">/api/v3/api-docs</a></li>
 * </ul>
 */
@Configuration
public class Knife4jConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .info(new Info()
                        .title("图记社区 API")
                        .description("基于 Spring Boot 3 + Knife4j 的 RESTful API 接口文档。"
                                + "包含图文、评论、互动、关注、通知、私信与社区管理接口。")
                        .version("1.0.0")
                );
    }
}
