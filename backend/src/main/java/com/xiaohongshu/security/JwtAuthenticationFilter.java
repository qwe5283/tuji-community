package com.xiaohongshu.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.user.entity.User;
import com.xiaohongshu.user.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT认证过滤器。
 * 只负责在请求携带有效Token时建立认证上下文；路径授权统一交给SecurityConfig。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTHENTICATION_ERROR =
            JwtAuthenticationFilter.class.getName() + ".error";

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String authorization = request.getHeader(jwtUtil.getHeader());
        String prefix = jwtUtil.getTokenPrefix() + " ";

        if (authorization != null && authorization.regionMatches(true, 0, prefix, 0, prefix.length())
                && StringUtils.hasText(authorization.substring(prefix.length()))) {
            try {
                Claims claims = jwtUtil.getClaims(authorization.substring(prefix.length()).trim());
                Long userId = claims.get("userId", Long.class);
                if (userId == null) {
                    throw new MalformedJwtException("Missing userId");
                }
                User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                        .select(User::getStatus, User::getRole).eq(User::getId, userId));
                if (user == null) {
                    request.setAttribute(AUTHENTICATION_ERROR, ResultCode.USER_NOT_LOGIN);
                } else if (!Integer.valueOf(1).equals(user.getStatus())) {
                    request.setAttribute(AUTHENTICATION_ERROR, ResultCode.USER_DISABLED);
                } else {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userId, null,
                                    List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
                    authentication.setDetails(claims.getSubject());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (ExpiredJwtException e) {
                request.setAttribute(AUTHENTICATION_ERROR, ResultCode.USER_TOKEN_EXPIRED);
            } catch (JwtException | IllegalArgumentException e) {
                request.setAttribute(AUTHENTICATION_ERROR, ResultCode.USER_TOKEN_INVALID);
            }
        }

        filterChain.doFilter(request, response);
    }
}
