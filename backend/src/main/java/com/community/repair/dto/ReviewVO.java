package com.community.repair.dto;

import java.time.LocalDateTime;

/** 评价列表 / 工单详情里的评价视图 */
public record ReviewVO(
        Long id,
        Long ticketId,
        String ticketNo,
        Long ownerId,
        String ownerName,
        Long workerId,
        String workerName,
        String location,
        Integer speedScore,
        Integer qualityScore,
        Integer attitudeScore,
        double avgScore,
        String comment,
        boolean needsFollowUp,
        String followUp,
        String followUpByName,
        LocalDateTime followUpAt,
        LocalDateTime createdAt) {
}
