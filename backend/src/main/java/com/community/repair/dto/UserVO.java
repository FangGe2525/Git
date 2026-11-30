package com.community.repair.dto;

import com.community.repair.enums.UserStatus;

import java.time.LocalDateTime;

/** 账号管理列表项，绝不包含密码 */
public record UserVO(
        Long id,
        String username,
        String realName,
        String role,
        String roleLabel,
        String phone,
        String building,
        String unit,
        String room,
        String skillTags,
        UserStatus status,
        String statusLabel,
        LocalDateTime createdAt) {
}
