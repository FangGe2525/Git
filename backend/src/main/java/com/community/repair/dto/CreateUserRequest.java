package com.community.repair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理端新建账号：员工或业主 */
@Data
public class CreateUserRequest {

    /** 留空时默认用手机号 */
    @Size(max = 50, message = "账号最多 50 字符")
    private String username;

    @NotBlank(message = "请设置初始密码")
    @Size(min = 8, max = 32, message = "密码长度 8-32 位")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码需同时包含字母和数字")
    private String password;

    @NotBlank(message = "请填写姓名")
    @Size(max = 50, message = "姓名最多 50 字")
    private String realName;

    @NotBlank(message = "请选择角色")
    private String role;

    @NotBlank(message = "请填写手机号")
    @Pattern(regexp = "^1\\d{10}$", message = "请输入 11 位手机号")
    private String phone;

    @Size(max = 50, message = "楼栋最多 50 字")
    private String building;

    @Size(max = 20, message = "单元最多 20 字")
    private String unit;

    @Size(max = 20, message = "房号最多 20 字")
    private String room;

    @Size(max = 200, message = "技能标签最多 200 字")
    private String skillTags;
}
