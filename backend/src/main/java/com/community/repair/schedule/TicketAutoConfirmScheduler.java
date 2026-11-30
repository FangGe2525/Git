package com.community.repair.schedule;

import com.community.repair.service.TicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 待确认工单超时自动归档。
 * <p>阈值可配：app.ticket.auto-confirm-hours（默认 72 小时）；
 * 关闭开关：app.ticket.auto-confirm-enabled=false。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TicketAutoConfirmScheduler {

    private final TicketService ticketService;

    @Value("${app.ticket.auto-confirm-enabled:true}")
    private boolean enabled;

    @Value("${app.ticket.auto-confirm-hours:72}")
    private long hours;

    /** 每小时扫一次；启动后延迟 1 分钟，避开启动高峰 */
    @Scheduled(fixedDelay = 3_600_000L, initialDelay = 60_000L)
    public void autoConfirm() {
        if (!enabled) {
            return;
        }
        try {
            int count = ticketService.autoConfirmOverdue(hours);
            if (count > 0) {
                log.info("定时任务：自动确认 {} 张超时工单", count);
            }
        } catch (Exception ex) {
            log.error("超时自动确认任务失败", ex);
        }
    }
}
