package com.community.repair.enums;

/** 站内通知类型 */
public enum NotificationType {
    NEW_TICKET("新工单"),
    ASSIGNED("已派单"),
    ACCEPTED("已接单"),
    STARTED("已到场"),
    FINISHED("待验收"),
    CONFIRMED("已确认"),
    REWORKED("返修"),
    RETURNED("已退回"),
    CANCELED("已作废"),
    URGED("催办"),
    REVIEWED("已评价"),
    AUTO_CONFIRMED("超时确认"),
    SYSTEM("系统通知");

    private final String label;

    NotificationType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
