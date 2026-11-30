package com.community.repair.dto;

/** 字典项视图 */
public record DictItemVO(Long id, String type, String typeLabel, String value, Integer sortNo, Boolean enabled) {
}
