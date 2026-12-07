package com.community.repair.security;

import com.community.repair.entity.User;
import com.community.repair.enums.UserStatus;
import com.community.repair.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 从请求中解析 JWT 并填充 SecurityContext。
 * <p>SSE 场景下浏览器 EventSource 无法自定义请求头，因此 /sse/ 路径额外支持 ?token= 传参。
 * <p>每次请求会回查账号状态，停用账号已签发的令牌也会立即失效。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;
    private final UserMapper userMapper;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String token = resolveToken(request);
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            Claims claims = tokenProvider.parse(token);
            if (claims != null) {
                User user = userMapper.selectById(Long.valueOf(claims.getSubject()));
                UserStatus status = user == null ? UserStatus.DISABLED
                        : (user.getStatus() == null ? UserStatus.ACTIVE : user.getStatus());
                if (status == UserStatus.ACTIVE
                        && tokenProvider.matchesPassword(claims.get("pwd", String.class), user.getPassword())) {
                    LoginUser loginUser = new LoginUser(
                            user.getId(),
                            user.getUsername(),
                            null,
                            user.getRealName(),
                            user.getRole(),
                            true);
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        if (request.getRequestURI().startsWith("/sse/")) {
            String param = request.getParameter("token");
            if (param != null && !param.isBlank()) {
                return param.trim();
            }
        }
        return null;
    }
}
