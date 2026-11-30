package com.community.repair.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理端重置密码，留空则重置为 123456 */
@Data
public class ResetPasswordRequest {

    @Size(min = 6, max = 32, message = "密码长度 6-32 位")
    private String password;
}
