package com.community.repair.dto;

import com.community.repair.enums.TicketPriority;
import com.community.repair.enums.TicketSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 建单请求。业主端只传位置与描述；客服代报修时可指定来源、报修人和业主。
 */
@Data
public class CreateTicketRequest {

    @NotBlank(message = "不能为空")
    @Size(max = 2000, message = "不能超过 2000 字")
    private String description;

    @Size(max = 50, message = "楼栋最多 50 字")
    private String building;

    @Size(max = 20, message = "单元最多 20 字")
    private String unit;

    @Size(max = 20, message = "房号最多 20 字")
    private String room;

    /** 二维码点位编码 */
    @Size(max = 50, message = "点位码最多 50 字")
    private String locationCode;

    @Size(max = 200, message = "具体位置最多 200 字")
    private String locationDetail;

    /** 工种 */
    @Size(max = 50, message = "工种最多 50 字")
    private String category;

    /** 问题分类 */
    @Size(max = 50, message = "问题分类最多 50 字")
    private String problemType;

    private TicketPriority priority;

    /** 仅客服代报修时使用 */
    private TicketSource source;

    private Long ownerId;

    @Size(max = 50, message = "报修人最多 50 字")
    private String reporterName;

    @Pattern(regexp = "^$|^1\\d{10}$", message = "联系电话格式不正确")
    private String reporterPhone;

    @Size(max = 3, message = "报修照片最多 3 张")
    private List<String> mediaUrls;
}
