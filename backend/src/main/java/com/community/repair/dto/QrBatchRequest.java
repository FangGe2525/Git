package com.community.repair.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 批量生成二维码 */
@Data
public class QrBatchRequest {

    @Valid
    @NotEmpty(message = "请至少选择一个点位")
    @Size(max = 300, message = "单次最多生成 300 个二维码")
    private List<QrPoint> points;
}
