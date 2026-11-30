package com.community.repair.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.community.repair.enums.NotificationType;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内通知。readAt 为空表示未读。
 */
@Data
@TableName("notifications")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long ticketId;

    private NotificationType type;

    private String title;

    private String content;

    private LocalDateTime readAt;

    private LocalDateTime createdAt;
}
