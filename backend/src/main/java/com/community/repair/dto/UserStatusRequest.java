package com.community.repair.dto;

import com.community.repair.enums.UserStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 启用 / 停用账号 */
@Data
public class UserStatusRequest {

    @NotNull(message = "请选择状态")
    private UserStatus status;
}
