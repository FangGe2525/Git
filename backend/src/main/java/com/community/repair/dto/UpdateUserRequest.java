package com.community.repair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理端修改账号资料 */
@Data
public class UpdateUserRequest {

    @NotBlank(message = "请填写姓名")
    @Size(max = 50, message = "姓名最多 50 字")
    private String realName;

    @NotBlank(message = "请填写手机号")
    @Pattern(regexp = "^1\\d{10}$", message = "请输入 11 位手机号")
    private String phone;

    /** 可选：调整角色，自己不能改自己的角色 */
    private String role;

    @Size(max = 50, message = "楼栋最多 50 字")
    private String building;

    @Size(max = 20, message = "单元最多 20 字")
    private String unit;

    @Size(max = 20, message = "房号最多 20 字")
    private String room;

    @Size(max = 200, message = "技能标签最多 200 字")
    private String skillTags;
}
