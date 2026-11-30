package com.community.repair.dto;

import com.community.repair.enums.TicketPriority;

/** AI 分类结果（字段均经过白名单校验） */
public record AiClassification(
        String category,
        String problemType,
        TicketPriority priority,
        String skill,
        double confidence,
        String summary) {
}
