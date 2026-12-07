package com.community.repair.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.community.repair.common.BusinessException;
import com.community.repair.entity.Ticket;
import com.community.repair.entity.TicketLog;
import com.community.repair.entity.User;
import com.community.repair.enums.NotificationType;
import com.community.repair.enums.Role;
import com.community.repair.enums.TicketAction;
import com.community.repair.enums.TicketStatus;
import com.community.repair.enums.UserStatus;
import com.community.repair.mapper.TicketLogMapper;
import com.community.repair.mapper.TicketMapper;
import com.community.repair.mapper.UserMapper;
import com.community.repair.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 派单：人工派单与规则自动派单共用同一套落库、日志、通知逻辑。
 * <p>自动派单只处理“待接单且未指派”的工单；找不到技能匹配的维修工时保持待派单，转人工。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssignmentService {

    private final TicketMapper ticketMapper;
    private final TicketLogMapper ticketLogMapper;
    private final UserMapper userMapper;
    private final TicketStateMachine stateMachine;
    private final NotificationService notificationService;
    private final SmsService smsService;

    // ---------------------------------------------------------------- 人工派单

    @Transactional
    public Ticket assign(Long ticketId, Long workerId, String remark, LoginUser me) {
        Ticket ticket = requireTicket(ticketId);
        if (ticket.getStatus().isTerminal()) {
            throw new BusinessException("工单已" + ticket.getStatus().getLabel() + "，无法派单");
        }
        User worker = userMapper.selectById(workerId);
        if (worker == null || !Role.WORKER.name().equals(worker.getRole())) {
            throw new BusinessException("指定的用户不是维修工");
        }
        if (worker.getStatus() == UserStatus.DISABLED) {
            throw new BusinessException("该维修工已停用，无法派单");
        }

        TicketStatus from = ticket.getStatus();
        boolean reassign = ticket.getAssignedWorkerId() != null;
        ticket.setAssignedWorkerId(worker.getId());
        if (from == TicketStatus.ACCEPTED) {
            // 已接单后转派：回到待接单，由新维修工重新接单
            stateMachine.assertCanTransit(from, TicketStatus.PENDING);
            int updated = ticketMapper.update(null, new LambdaUpdateWrapper<Ticket>()
                    .eq(Ticket::getId, ticketId)
                    .eq(Ticket::getStatus, TicketStatus.ACCEPTED)
                    .set(Ticket::getStatus, TicketStatus.PENDING)
                    .set(Ticket::getAcceptedAt, null)
                    .set(Ticket::getAssignedWorkerId, worker.getId()));
            if (updated == 0) {
                throw new BusinessException("工单状态已变化，请刷新后重试");
            }
            ticket.setStatus(TicketStatus.PENDING);
            ticket.setAcceptedAt(null);
        } else {
            ticketMapper.updateById(ticket);
        }

        String finalRemark = StringUtils.hasText(remark)
                ? remark
                : ("指派给 " + displayName(worker));
        writeLog(ticket.getId(), reassign ? TicketAction.REASSIGN : TicketAction.ASSIGN,
                from, ticket.getStatus(), me.getId(), finalRemark);
        notifyAssigned(ticket, worker, me.getId());
        return ticket;
    }

    // ---------------------------------------------------------------- 自动派单

    /**
     * 按技能匹配 + 当前负载最低自动派单。
     *
     * @param skill AI 建议技能或工单分类；为空时只在有且仅有一个维修工的情况下兜底
     * @return 是否成功派单
     */
    @Transactional
    public boolean autoAssign(Long ticketId, String skill) {
        Ticket ticket = requireTicket(ticketId);
        if (ticket.getStatus() != TicketStatus.PENDING || ticket.getAssignedWorkerId() != null) {
            return false;
        }
        List<User> workers = activeWorkers();
        if (workers.isEmpty()) {
            return false;
        }

        List<User> matched;
        if (!StringUtils.hasText(skill)) {
            // 没有分类时只在唯一维修工的场景兜底，避免把工单随便派给不相关的人
            matched = workers.size() == 1 ? workers : List.of();
        } else {
            matched = workers.stream()
                    .filter(w -> matchesSkill(w.getSkillTags(), skill))
                    .toList();
        }
        if (matched.isEmpty()) {
            log.info("自动派单跳过：工单 {} 没有匹配技能「{}」的维修工", ticket.getTicketNo(), skill);
            return false;
        }

        Map<Long, Long> load = activeLoad();
        User target = matched.stream()
                .min((a, b) -> {
                    int byLoad = Long.compare(load.getOrDefault(a.getId(), 0L), load.getOrDefault(b.getId(), 0L));
                    return byLoad != 0 ? byLoad : Long.compare(a.getId(), b.getId());
                })
                .orElseThrow();

        ticket.setAssignedWorkerId(target.getId());
        // 条件更新：只有仍处于待接单且未指派时才写入，避免覆盖并发的人工派单
        int updated = ticketMapper.update(null, new LambdaUpdateWrapper<Ticket>()
                .eq(Ticket::getId, ticketId)
                .eq(Ticket::getStatus, TicketStatus.PENDING)
                .isNull(Ticket::getAssignedWorkerId)
                .set(Ticket::getAssignedWorkerId, target.getId()));
        if (updated == 0) {
            log.info("自动派单跳过：工单 {} 已被人工指派或状态已变化", ticket.getTicketNo());
            return false;
        }

        String remark = "自动派单：技能「" + (StringUtils.hasText(skill) ? skill : "不限") + "」，当前负载 "
                + load.getOrDefault(target.getId(), 0L);
        writeLog(ticket.getId(), TicketAction.AUTO_ASSIGN, TicketStatus.PENDING, ticket.getStatus(), null, remark);
        notifyAssigned(ticket, target, null);
        log.info("自动派单成功：{} -> {}（{}）", ticket.getTicketNo(), displayName(target), remark);
        return true;
    }

    // ---------------------------------------------------------------- 内部

    private List<User> activeWorkers() {
        return userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, Role.WORKER.name())
                .eq(User::getStatus, UserStatus.ACTIVE)
                .orderByAsc(User::getId));
    }

    private Map<Long, Long> activeLoad() {
        Map<Long, Long> load = new HashMap<>();
        List<Map<String, Object>> rows = ticketMapper.selectMaps(new QueryWrapper<Ticket>()
                .select("assigned_worker_id AS workerId", "COUNT(*) AS cnt")
                .in("status", TicketStatus.ACCEPTED.name(), TicketStatus.REPAIRING.name())
                .isNotNull("assigned_worker_id")
                .groupBy("assigned_worker_id"));
        for (Map<String, Object> row : rows) {
            Object id = row.get("workerId");
            Object cnt = row.get("cnt");
            if (id instanceof Number idNum && cnt instanceof Number cntNum) {
                load.put(idNum.longValue(), cntNum.longValue());
            }
        }
        return load;
    }

    /**
     * 技能匹配：维修工标签按逗号拆分；水电与水管/水工做一次别名归一，避免分类词与技能词轻微不一致导致永远匹配不上。
     */
    private boolean matchesSkill(String tags, String skill) {
        if (!StringUtils.hasText(skill)) {
            return false;
        }
        String want = skill.trim();
        if (!StringUtils.hasText(tags)) {
            return false;
        }
        for (String raw : tags.split(",")) {
            String tag = raw.trim();
            if (tag.isEmpty()) {
                continue;
            }
            if (tag.equals(want) || tag.contains(want) || want.contains(tag)) {
                return true;
            }
            if (normalize(tag).equals(normalize(want))) {
                return true;
            }
        }
        return false;
    }

    private String normalize(String value) {
        String v = value.trim();
        return switch (v) {
            case "水电", "水工", "水管" -> "水";
            case "电工", "电" -> "电";
            default -> v;
        };
    }

    private void notifyAssigned(Ticket ticket, User worker, Long operatorId) {
        notificationService.notifyUser(worker.getId(), ticket.getId(), NotificationType.ASSIGNED,
                "有新工单派给你", ticket.getTicketNo() + " " + locationText(ticket) + "，请尽快接单");
        if (ticket.getOwnerId() != null && !Objects.equals(ticket.getOwnerId(), operatorId)) {
            notificationService.notifyUser(ticket.getOwnerId(), ticket.getId(), NotificationType.ASSIGNED,
                    "已安排维修工", "维修工 " + displayName(worker) + " 已收到您的工单，请留意处理进度");
        }
        smsService.send(worker.getPhone(), "【物业工单通】新维修工单 " + ticket.getTicketNo() + "，请登录接单。");
    }

    private Ticket requireTicket(Long id) {
        Ticket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        return ticket;
    }

    private void writeLog(Long ticketId, TicketAction action, TicketStatus from, TicketStatus to,
                          Long operatorId, String remark) {
        TicketLog log = new TicketLog();
        log.setTicketId(ticketId);
        log.setAction(action);
        log.setFromStatus(from == null ? null : from.name());
        log.setToStatus(to == null ? null : to.name());
        log.setOperatorId(operatorId);
        log.setRemark(remark != null && remark.length() > 500 ? remark.substring(0, 500) : remark);
        ticketLogMapper.insert(log);
    }

    private String displayName(User user) {
        return StringUtils.hasText(user.getRealName()) ? user.getRealName() : user.getUsername();
    }

    private String locationText(Ticket ticket) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(ticket.getBuilding())) {
            sb.append(ticket.getBuilding());
        }
        if (StringUtils.hasText(ticket.getUnit())) {
            sb.append(' ').append(ticket.getUnit()).append("单元");
        }
        if (StringUtils.hasText(ticket.getRoom())) {
            sb.append(' ').append(ticket.getRoom()).append("室");
        }
        return sb.length() == 0 ? "位置待补充" : sb.toString();
    }
}
