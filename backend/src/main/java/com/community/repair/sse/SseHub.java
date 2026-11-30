package com.community.repair.sse;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * SSE 连接登记表。
 * <p>超时设为 0（不主动断开）；三个回调都要移除连接，否则会积攒僵尸连接；
 * 定时发送注释行做心跳，避免 Nginx 等代理因空闲断开。
 */
@Slf4j
@Component
public class SseHub {

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long userId, long unreadCount) {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.computeIfAbsent(userId, key -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(() -> {
            log.debug("SSE 超时: user={}", userId);
            remove(userId, emitter);
        });
        emitter.onError(ex -> {
            log.debug("SSE 异常: user={} {}", userId, ex.getMessage());
            remove(userId, emitter);
        });

        try {
            emitter.send(SseEmitter.event().name("connected")
                    .data(Map.of("unreadCount", unreadCount)));
        } catch (IOException ex) {
            remove(userId, emitter);
        }
        return emitter;
    }

    /** 向指定用户的所有在线连接推送事件；失败即视为断线并清理 */
    public void send(Long userId, String eventName, Object data) {
        List<SseEmitter> list = emitters.get(userId);
        if (list == null || list.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (Exception ex) {
                remove(userId, emitter);
            }
        }
    }

    @Scheduled(fixedRate = 30_000L)
    public void heartbeat() {
        emitters.forEach((userId, list) -> {
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (Exception ex) {
                    remove(userId, emitter);
                }
            }
        });
    }

    private void remove(Long userId, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(userId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                emitters.remove(userId);
            }
        }
    }
}
