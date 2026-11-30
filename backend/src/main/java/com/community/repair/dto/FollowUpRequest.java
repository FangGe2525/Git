package com.community.repair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 客服回访记录 */
@Data
public class FollowUpRequest {

    @NotBlank(message = "请填写回访内容")
    @Size(max = 500, message = "回访内容最多 500 字")
    private String content;
}
