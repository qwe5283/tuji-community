package com.xiaohongshu.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xiaohongshu.common.result.Result;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.util.matcher.RegexRequestMatcher;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Spring Security配置
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 公开接口 - 登录注册
                        .requestMatchers(HttpMethod.POST, "/api/user/login", "/api/user/register").permitAll()
                        // 公开接口 - 只读查询（GET）
                        .requestMatchers(new RegexRequestMatcher("^/api/(?:user|post)/\\d+(?:\\?.*)?$", HttpMethod.GET.name())).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/user/search", "/api/post/list", "/api/post/user/*",
                                "/api/post/hot-keywords", "/api/media/**").permitAll()
                        // 评论查询（公开）
                        .requestMatchers(HttpMethod.GET, "/api/comment/post/*", "/api/comment/replies/*").permitAll()
                        // 关注列表/粉丝列表/数量查询（公开）
                        .requestMatchers(HttpMethod.GET, "/api/follow/following/*",
                                "/api/follow/followers/*", "/api/follow/count/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/ws/chat").permitAll()
                        // 静态资源
                        .requestMatchers("/doc.html", "/api/doc.html", "/api/swagger-ui.html",
                                "/api/swagger-ui/**", "/api/v3/api-docs/**", "/api/webjars/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // 其他请求需要认证
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .accessDeniedHandler((request, response, denied) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write(objectMapper.writeValueAsString(Result.error(ResultCode.ADMIN_FORBIDDEN)));
                        })
                        .authenticationEntryPoint((request, response, authException) -> {
                            // 读取 JWT 过滤器写入的错误类型
                            ResultCode code = (ResultCode) request.getAttribute(JwtAuthenticationFilter.AUTHENTICATION_ERROR);
                            response.setContentType("application/json;charset=UTF-8");
                            response.setStatus(code == ResultCode.USER_DISABLED
                                    ? HttpServletResponse.SC_BAD_REQUEST : HttpServletResponse.SC_UNAUTHORIZED);
                            Result<?> result = Result.error(code == null ? ResultCode.USER_NOT_LOGIN : code);
                            response.getWriter().write(objectMapper.writeValueAsString(result));
                        })
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:5173", "http://localhost:3000"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
