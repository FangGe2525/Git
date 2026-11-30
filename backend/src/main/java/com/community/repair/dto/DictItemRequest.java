package com.community.repair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新增 / 修改字典项 */
@Data
public class DictItemRequest {

    /** 新增时必填：BUILDING/UNIT/CATEGORY/PROBLEM_TYPE */
    private String type;

    @NotBlank(message = "请填写名称")
    @Size(max = 50, message = "名称最多 50 字")
    private String value;

    private Integer sortNo;

    private Boolean enabled;
}
