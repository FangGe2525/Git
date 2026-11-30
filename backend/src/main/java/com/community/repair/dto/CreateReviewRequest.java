package com.community.repair.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 业主提交评价：三维评分 1-5，可附文字 */
@Data
public class CreateReviewRequest {

    @NotNull(message = "请评价响应速度")
    @Min(value = 1, message = "响应速度最低 1 分")
    @Max(value = 5, message = "响应速度最高 5 分")
    private Integer speedScore;

    @NotNull(message = "请评价维修质量")
    @Min(value = 1, message = "维修质量最低 1 分")
    @Max(value = 5, message = "维修质量最高 5 分")
    private Integer qualityScore;

    @NotNull(message = "请评价服务态度")
    @Min(value = 1, message = "服务态度最低 1 分")
    @Max(value = 5, message = "服务态度最高 5 分")
    private Integer attitudeScore;

    @Size(max = 500, message = "评价内容最多 500 字")
    private String comment;
}
