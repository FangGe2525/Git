package com.community.repair.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.community.repair.enums.DictType;
import lombok.Data;

import java.time.LocalDateTime;

/** 通用字典项：楼栋 / 单元 / 工种 / 问题类型 */
@Data
@TableName("dict_items")
public class DictItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private DictType type;

    private String value;

    private Integer sortNo;

    private Boolean enabled;

    private LocalDateTime createdAt;
}
