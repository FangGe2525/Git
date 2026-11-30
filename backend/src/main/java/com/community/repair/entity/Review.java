package com.community.repair.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单评价。与工单流程状态正交：有记录即已评价。
 */
@Data
@TableName("reviews")
public class Review {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ticketId;

    private Long ownerId;

    /** 响应速度 1-5 */
    private Integer speedScore;

    /** 维修质量 1-5 */
    private Integer qualityScore;

    /** 服务态度 1-5 */
    private Integer attitudeScore;

    private String comment;

    /** 综合分 <= 2 时为 true，进入客服回访队列 */
    private Boolean needsFollowUp;

    private String followUp;

    private Long followUpBy;

    private LocalDateTime followUpAt;

    private LocalDateTime createdAt;
}
