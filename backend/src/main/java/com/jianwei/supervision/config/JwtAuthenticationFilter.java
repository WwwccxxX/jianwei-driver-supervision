package com.jianwei.supervision.config;

import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.mapper.SysUserMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final SysUserMapper sysUserMapper;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, SysUserMapper sysUserMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.sysUserMapper = sysUserMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/api/auth/login")
                || uri.startsWith("/api/auth/apply")
                || uri.startsWith("/api/health")
                || uri.startsWith("/api/news")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/swagger-ui")
                || uri.startsWith("/doc.html")
                || uri.startsWith("/webjars")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            writeUnauthorized(response, "未登录或令牌缺失");
            return;
        }
        try {
            String token = authHeader.substring(7);
            Claims claims = jwtTokenProvider.parseToken(token);
            Long userId = Long.parseLong(claims.getSubject());
            SysUser user = sysUserMapper.selectById(userId);
            if (user == null || Integer.valueOf(1).equals(user.getDeleted()) || !user.isEnabledUser()) {
                writeUnauthorized(response, "登录状态已失效");
                return;
            }
            UserContextHolder.set(user);
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            writeUnauthorized(response, "无效的登录令牌");
        } finally {
            UserContextHolder.clear();
        }
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(("{\"code\":401,\"message\":\"" + message + "\",\"data\":null}").getBytes(StandardCharsets.UTF_8));
    }
}
