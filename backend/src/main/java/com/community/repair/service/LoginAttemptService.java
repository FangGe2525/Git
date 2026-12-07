package com.community.repair.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流：同一 IP + 账号在窗口期内失败达到阈值后短暂锁定，避免在线爆破。
 * 内存实现，单实例部署足够；多实例部署时应替换为 Redis。
 */
@Slf4j
@Service
public class LoginAttemptService {

    private static final int MAX_ENTRIES = 10000;

    @Value("${app.login.max-failures:5}")
    private int maxFailures;

    @Value("${app.login.window-minutes:10}")
    private long windowMinutes;

    @Value("${app.login.lock-minutes:5}")
    private long lockMinutes;

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String username, String ip) {
        Attempt attempt = attempts.get(key(username, ip));
        if (attempt == null) {
            return false;
        }
        if (attempt.lockedUntil != null && attempt.lockedUntil.isAfter(Instant.now())) {
            return true;
        }
        if (attempt.lockedUntil != null && !attempt.lockedUntil.isAfter(Instant.now())) {
            attempts.remove(key(username, ip));
        }
        return false;
    }

    public long retryAfterSeconds(String username, String ip) {
        Attempt attempt = attempts.get(key(username, ip));
        if (attempt == null || attempt.lockedUntil == null) {
            return 0;
        }
        long seconds = Duration.between(Instant.now(), attempt.lockedUntil).getSeconds();
        return Math.max(0, seconds);
    }

    public void onFailure(String username, String ip) {
        cleanupIfNeeded();
        Instant now = Instant.now();
        attempts.compute(key(username, ip), (k, old) -> {
            if (old == null || old.windowStart.plus(Duration.ofMinutes(windowMinutes)).isBefore(now)) {
                return new Attempt(1, now, null);
            }
            int failures = old.failures + 1;
            Instant lockedUntil = failures >= maxFailures ? now.plus(Duration.ofMinutes(lockMinutes)) : null;
            return new Attempt(failures, old.windowStart, lockedUntil);
        });
        Attempt attempt = attempts.get(key(username, ip));
        if (attempt != null && attempt.lockedUntil != null) {
            log.warn("登录失败次数过多，已临时锁定：user={} ip={}", username, ip);
        }
    }

    public void onSuccess(String username, String ip) {
        attempts.remove(key(username, ip));
    }

    private String key(String username, String ip) {
        return (StringUtils.hasText(username) ? username.trim().toLowerCase() : "-")
                + "@" + (StringUtils.hasText(ip) ? ip : "-");
    }

    private void cleanupIfNeeded() {
        if (attempts.size() < MAX_ENTRIES) {
            return;
        }
        Instant now = Instant.now();
        attempts.entrySet().removeIf(e -> {
            Attempt a = e.getValue();
            Instant expire = a.lockedUntil != null ? a.lockedUntil : a.windowStart.plus(Duration.ofMinutes(windowMinutes));
            return expire.isBefore(now);
        });
    }

    private record Attempt(int failures, Instant windowStart, Instant lockedUntil) {
    }
}
