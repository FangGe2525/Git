package com.community.repair.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.dto.AiClassification;
import com.community.repair.entity.Ticket;
import com.community.repair.entity.TicketLog;
import com.community.repair.entity.User;
import com.community.repair.enums.Role;
import com.community.repair.enums.TicketAction;
import com.community.repair.enums.TicketPriority;
import com.community.repair.enums.TicketStatus;
import com.community.repair.enums.UserStatus;
import com.community.repair.mapper.TicketLogMapper;
import com.community.repair.mapper.TicketMapper;
import com.community.repair.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 新工单的智能分类与自动派单流水线。
 * <p>AI 只负责分类；派单仍由确定性规则（技能匹配 + 负载最低）完成，失败一律回退人工。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TicketAiService {

    private final TicketMapper ticketMapper;
    private final TicketLogMapper ticketLogMapper;
    private final UserMapper userMapper;
    private final DictService dictService;
    private final SettingsService settingsService;
    private final DeepSeekClient deepSeekClient;
    private final AssignmentService assignmentService;

    /** 建单后异步执行，不阻塞业主提交 */
    @Async("aiExecutor")
    public void processAsync(Long ticketId) {
        process(ticketId, false);
    }

    /** 管理端手动触发：即使 AI 开关关闭，也强制走一次模型分类 */
    public void processNow(Long ticketId) {
        if (!deepSeekClient.isConfigured()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "未配置 DeepSeek API Key，无法执行智能分类");
        }
        process(ticketId, true);
    }

    private void process(Long ticketId, boolean forceAi) {
        try {
            Ticket ticket = ticketMapper.selectById(ticketId);
            if (ticket == null) {
                return;
            }
            if (ticket.getStatus() != TicketStatus.PENDING) {
                log.debug("工单 {} 当前状态 {}，跳过智能分类", ticket.getTicketNo(), ticket.getStatus());
                return;
            }

            List<String> categories = dictValues("CATEGORY");
            List<String> problemTypes = dictValues("PROBLEM_TYPE");
            Set<String> skills = collectSkills(categories);

            boolean aiEnabled = deepSeekClient.isConfigured()
                    && (forceAi || settingsService.isAiEnabled());
            AiClassification classification = null;
            if (aiEnabled) {
                classification = deepSeekClient
                        .classify(ticket.getDescription(), categories, problemTypes, List.copyOf(skills))
                        .orElse(null);
                if (classification != null) {
                    applyClassification(ticket, classification);
                } else {
                    log.info("工单 {} 智能分类无结果，按现有分类继续", ticket.getTicketNo());
                }
            }

            if (settingsService.isAutoDispatchEnabled()) {
                List<String> candidates = new java.util.ArrayList<>();
                if (classification != null && StringUtils.hasText(classification.skill())
                        && !"其他".equals(classification.skill())) {
                    candidates.add(classification.skill());
                }
                if (StringUtils.hasText(ticket.getCategory()) && !"其他".equals(ticket.getCategory())
                        && !candidates.contains(ticket.getCategory())) {
                    candidates.add(ticket.getCategory());
                }
                for (String candidate : candidates) {
                    if (assignmentService.autoAssign(ticketId, candidate)) {
                        break;
                    }
                }
            }
        } catch (Exception ex) {
            // 异步线程不能把异常抛给用户，保留人工兜底
            log.error("智能分类/自动派单失败 ticket={}", ticketId, ex);
        }
    }

    private void applyClassification(Ticket ticket, AiClassification classification) {
        boolean changed = false;
        if (!StringUtils.hasText(ticket.getCategory()) && StringUtils.hasText(classification.category())) {
            ticket.setCategory(classification.category());
            changed = true;
        }
        if (!StringUtils.hasText(ticket.getProblemType()) && StringUtils.hasText(classification.problemType())) {
            ticket.setProblemType(classification.problemType());
            changed = true;
        }
        TicketPriority current = ticket.getPriority();
        if (classification.priority() != null) {
            if (current == null) {
                ticket.setPriority(classification.priority());
                changed = true;
            } else if (classification.priority() == TicketPriority.HIGH && current != TicketPriority.HIGH) {
                // 只升级不降级，避免模型把业主标记的紧急单降成普通单
                ticket.setPriority(TicketPriority.HIGH);
                changed = true;
            }
        }
        if (changed) {
            ticketMapper.updateById(ticket);
        }

        String remark = "AI 分类：" + nullToDash(classification.category())
                + " / " + nullToDash(classification.problemType())
                + " / " + (classification.priority() == null ? "-" : classification.priority().name())
                + "，技能：" + nullToDash(classification.skill())
                + "，置信度 " + String.format("%.2f", classification.confidence())
                + (StringUtils.hasText(classification.summary()) ? "，" + classification.summary() : "");
        writeLog(ticket.getId(), remark);
    }

    private List<String> dictValues(String type) {
        return dictService.list(type, true).stream()
                .map(item -> item.value())
                .toList();
    }

    private Set<String> collectSkills(List<String> categories) {
        Set<String> skills = new LinkedHashSet<>(categories);
        List<User> workers = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, Role.WORKER.name())
                .eq(User::getStatus, UserStatus.ACTIVE));
        for (User worker : workers) {
            if (!StringUtils.hasText(worker.getSkillTags())) {
                continue;
            }
            for (String tag : worker.getSkillTags().split(",")) {
                String trimmed = tag.trim();
                if (!trimmed.isEmpty()) {
                    skills.add(trimmed);
                }
            }
        }
        // 别名：分类里的“水电”对应维修工常用的“水工”
        if (skills.contains("水电")) {
            skills.add("水工");
        }
        return skills;
    }

    private void writeLog(Long ticketId, String remark) {
        TicketLog log = new TicketLog();
        log.setTicketId(ticketId);
        log.setAction(TicketAction.AI_CLASSIFY);
        log.setRemark(remark.length() > 500 ? remark.substring(0, 500) : remark);
        ticketLogMapper.insert(log);
    }

    private String nullToDash(String value) {
        return StringUtils.hasText(value) ? value : "-";
    }
}
