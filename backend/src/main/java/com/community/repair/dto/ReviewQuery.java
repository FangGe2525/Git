package com.community.repair.dto;

import lombok.Data;

/** 评价列表查询参数 */
@Data
public class ReviewQuery {

    private long page = 1;

    private long size = 10;

    /** true 只看待回访（低分未跟进） */
    private Boolean needsFollowUp;
}
