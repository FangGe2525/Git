package com.community.repair.dto;

/** 管理端系统设置视图 */
public record SystemSettingsVO(
        boolean dispatchAutoEnabled,
        boolean aiEnabled,
        boolean aiConfigured,
        String aiModel,
        String qrBaseUrl) {
}
