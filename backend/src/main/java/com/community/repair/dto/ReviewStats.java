package com.community.repair.dto;

/** 评价统计：均分与待回访数量，供管理端看板使用 */
public record ReviewStats(
        long total,
        double avgSpeed,
        double avgQuality,
        double avgAttitude,
        double avgScore,
        long pendingFollowUp) {
}
