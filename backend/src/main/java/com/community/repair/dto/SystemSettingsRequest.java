package com.community.repair.dto;

import lombok.Data;

/** 系统设置修改：只传需要改的字段 */
@Data
public class SystemSettingsRequest {

    private Boolean dispatchAutoEnabled;

    private Boolean aiEnabled;
}
