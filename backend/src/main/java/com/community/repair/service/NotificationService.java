package com.community.repair.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.dto.NotificationVO;
import com.community.repair.dto.PageResponse;
import com.community.repair.entity.Notification;
import com.community.repair.entity.Ticket;
import com.community.repair.entity.User;
import com.community.repair.enums.NotificationType;
import com.community.repair.enums.Role;
import com.community.repair.mapper.NotificationMapper;
import com.community.repair.mapper.TicketMapper;
import com.community.repair.mapper.UserMapper;
import com.community.repair.security.LoginUser;
import com.community.repair.sse.SseHub;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 站内通知：落库 + SSE 实时推送。
 * <p>通知是业务的附属动作，推送或落库失败不应影响工单流转本身，因此这里吞掉异常并记日志。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final long MAX_PAGE_SIZE = 50;

    private final NotificationMapper notificationMapper;
    private final TicketMapper ticketMapper;
    private final UserMapper userMapper;
    private final SseHub sseHub;

    // ---------------------------------------------------------------- 推送入口

    public void notifyUser(Long userId, Long ticketId, NotificationType type, String title, String content) {
        if (userId == null) {
            return;
        }
        try {
            Notification n = new Notification();
            n.setUserId(userId);
            n.setTicketId(ticketId);
            n.setType(type);
            n.setTitle(truncate(title, 100));
            n.setContent(truncate(content, 500));
            notificationMapper.insert(n);

            Map<String, Object> payload = new HashMap<>();
            payload.put("id", n.getId());
            payload.put("type", type.name());
            payload.put("title", n.getTitle());
            payload.put("content", n.getContent());
            payload.put("ticketId", ticketId);
            payload.put("unreadCount", unreadCount(userId));
            sseHub.send(userId, "notification", payload);
        } catch (RuntimeException ex) {
            log.warn("发送站内通知失败 user={} ticket={} type={}: {}", userId, ticketId, type, ex.getMessage());
        }
    }

    /** 通知全部客服/社区工作人员（可排除操作人自己） */
    public void notifyStaff(Long ticketId, NotificationType type, String title, String content, Long excludeUserId) {
        try {
            List<User> staff = userMapper.selectList(new LambdaQueryWrapper<User>()
                    .in(User::getRole, Role.CS.name(), Role.COMMUNITY.name()));
            for (User user : staff) {
                if (!Objects.equals(user.getId(), excludeUserId)) {
                    notifyUser(user.getId(), ticketId, type, title, content);
                }
            }
        } catch (RuntimeException ex) {
            log.warn("发送客服通知失败 ticket={}: {}", ticketId, ex.getMessage());
        }
    }

    // ---------------------------------------------------------------- 查询

    public PageResponse<NotificationVO> list(long pageNo, long size, boolean unreadOnly, LoginUser me) {
        long finalSize = size <= 0 ? 10 : Math.min(size, MAX_PAGE_SIZE);
        Page<Notification> page = new Page<>(Math.max(1, pageNo), finalSize);
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, me.getId())
                .orderByDesc(Notification::getCreatedAt)
                .orderByDesc(Notification::getId);
        if (unreadOnly) {
            wrapper.isNull(Notification::getReadAt);
        }
        Page<Notification> result = notificationMapper.selectPage(page, wrapper);

        Set<Long> ticketIds = result.getRecords().stream()
                .map(Notification::getTicketId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> ticketNos = ticketNos(ticketIds);

        List<NotificationVO> records = result.getRecords().stream()
                .map(n -> new NotificationVO(
                        n.getId(),
                        n.getType(),
                        n.getType() == null ? null : n.getType().getLabel(),
                        n.getTitle(),
                        n.getContent(),
                        n.getTicketId(),
                        n.getTicketId() == null ? null : ticketNos.get(n.getTicketId()),
                        n.getReadAt() != null,
                        n.getCreatedAt()))
                .toList();
        return new PageResponse<>(result.getTotal(), result.getPages(), result.getCurrent(), result.getSize(), records);
    }

    public long unreadCount(Long userId) {
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt));
        return count == null ? 0 : count;
    }

    @Transactional
    public void markRead(Long id, LoginUser me) {
        Notification n = notificationMapper.selectById(id);
        if (n == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "通知不存在");
        }
        if (!Objects.equals(n.getUserId(), me.getId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该通知");
        }
        if (n.getReadAt() == null) {
            n.setReadAt(LocalDateTime.now());
            notificationMapper.updateById(n);
        }
    }

    @Transactional
    public void markAllRead(LoginUser me) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUserId, me.getId())
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, LocalDateTime.now()));
    }

    // ---------------------------------------------------------------- 内部

    private Map<Long, String> ticketNos(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return ticketMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Ticket::getId, Ticket::getTicketNo));
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
