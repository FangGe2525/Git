package com.community.repair.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理端重置密码，留空则重置为默认初始密码 Wx123456 */
@Data
public class ResetPasswordRequest {

    @Size(min = 8, max = 32, message = "密码长度 8-32 位")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码需同时包含字母和数字")
    private String password;
}
