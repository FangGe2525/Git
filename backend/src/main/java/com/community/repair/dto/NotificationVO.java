package com.community.repair.dto;

import com.community.repair.enums.NotificationType;

import java.time.LocalDateTime;

/** 站内通知视图 */
public record NotificationVO(
        Long id,
        NotificationType type,
        String typeLabel,
        String title,
        String content,
        Long ticketId,
        String ticketNo,
        boolean read,
        LocalDateTime createdAt) {
}
