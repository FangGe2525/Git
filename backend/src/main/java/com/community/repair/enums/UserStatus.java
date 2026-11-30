package com.community.repair.enums;

/** 账号状态 */
public enum UserStatus {
    ACTIVE("启用"),
    DISABLED("停用");

    private final String label;

    UserStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
