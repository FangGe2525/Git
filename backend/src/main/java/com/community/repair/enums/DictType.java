package com.community.repair.enums;

/** 字典类型 */
public enum DictType {
    BUILDING("楼栋"),
    UNIT("单元"),
    CATEGORY("工种"),
    PROBLEM_TYPE("问题类型");

    private final String label;

    DictType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
