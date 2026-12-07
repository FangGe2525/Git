package com.community.repair.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;

/**
 * JWT 签发与校验。密钥来自 app.jwt.secret，生产环境必须用 JWT_SECRET 覆盖。
 */
@Slf4j
@Component
public class JwtTokenProvider {

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expire-minutes:720}")
    private long expireMinutes;

    private SecretKey key;

    @PostConstruct
    void init() {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT 密钥长度不足 32 字节，拒绝启动");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String generate(LoginUser user) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .claim("role", user.getRole())
                .claim("realName", user.getRealName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expireMinutes, ChronoUnit.MINUTES)));
        if (StringUtils.hasText(user.getPassword())) {
            // 密码变更后旧令牌自动失效（同一账号的密码哈希会变化）
            builder.claim("pwd", passwordStamp(user.getPassword()));
        }
        return builder.signWith(key).compact();
    }

    /** 校验令牌中的密码指纹，旧版本令牌没有该字段时保持兼容 */
    public boolean matchesPassword(String tokenStamp, String currentPassword) {
        if (!StringUtils.hasText(tokenStamp)) {
            return true;
        }
        return tokenStamp.equals(passwordStamp(currentPassword));
    }

    private String passwordStamp(String password) {
        if (!StringUtils.hasText(password)) {
            return null;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(password.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest).substring(0, 16);
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * 校验并解析令牌。无效或过期时返回 null，由调用方决定如何响应。
     */
    public Claims parse(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception ex) {
            log.debug("JWT 校验失败: {}", ex.getMessage());
            return null;
        }
    }

    public long getExpireMinutes() {
        return expireMinutes;
    }
}
