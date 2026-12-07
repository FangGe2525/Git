package com.community.repair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 业主自助注册：手机号即账号，同时绑定房号 */
@Data
public class RegisterOwnerRequest {

    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1\\d{10}$", message = "请输入 11 位手机号")
    private String phone;

    @NotBlank(message = "请设置密码")
    @Size(min = 8, max = 32, message = "密码长度 8-32 位")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码需同时包含字母和数字")
    private String password;

    @NotBlank(message = "请填写姓名")
    @Size(max = 50, message = "姓名最多 50 字")
    private String realName;

    @NotBlank(message = "请选择楼栋")
    private String building;

    @Size(max = 20, message = "单元最多 20 字")
    private String unit;

    @NotBlank(message = "请填写房号")
    @Size(max = 20, message = "房号最多 20 字")
    private String room;
}
