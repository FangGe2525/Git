package com.community.repair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 二维码点位：code 为扫码后带入的 point 值，label 用于打印与文件名 */
@Data
public class QrPoint {

    @NotBlank(message = "点位编码不能为空")
    @Size(max = 50, message = "点位编码最多 50 字")
    private String code;

    @Size(max = 100, message = "点位名称最多 100 字")
    private String label;
}
