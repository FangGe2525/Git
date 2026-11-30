package com.community.repair.controller;

import com.community.repair.common.SecurityUtils;
import com.community.repair.security.LoginUser;
import com.community.repair.service.NotificationService;
import com.community.repair.sse.SseHub;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * SSE 订阅入口。
 * <p>EventSource 不能设置请求头，因此 /sse/ 路径由 JwtAuthenticationFilter 支持 ?token= 传参。
 */
@RestController
@RequiredArgsConstructor
public class SseController {

    private final SseHub sseHub;
    private final NotificationService notificationService;

    @GetMapping("/sse/notifications")
    public SseEmitter subscribe() {
        LoginUser me = SecurityUtils.current();
        return sseHub.subscribe(me.getId(), notificationService.unreadCount(me.getId()));
    }
}
