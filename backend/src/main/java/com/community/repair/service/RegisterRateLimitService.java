package com.community.repair.service;

import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 轻量请求限流：按 IP 对注册等敏感动作限制频率，降低批量注册风险。
 * 内存实现，单实例部署足够；多实例部署时应替换为 Redis 或网关限流。
 */
@Slf4j
@Service
public class RegisterRateLimitService {

    private static final int MAX_ENTRIES = 10000;

    @Value("${app.register.max-per-hour:10}")
    private int maxPerHour;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public void check(String ip) {
        String key = StringUtils.hasText(ip) ? ip : "-";
        Instant now = Instant.now();
        Window window = windows.compute(key, (k, old) -> {
            if (old == null || old.start.plus(Duration.ofHours(1)).isBefore(now)) {
                return new Window(now, 0);
            }
            return new Window(old.start, old.count + 1);
        });
        if (window.count > maxPerHour) {
            log.warn("注册频率超限：ip={} count={}", key, window.count);
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "操作过于频繁，请稍后再试");
        }
        cleanupIfNeeded();
    }

    private void cleanupIfNeeded() {
        if (windows.size() < MAX_ENTRIES) {
            return;
        }
        Instant now = Instant.now();
        windows.entrySet().removeIf(e -> e.getValue().start.plus(Duration.ofHours(1)).isBefore(now));
    }

    private record Window(Instant start, int count) {
    }
}
