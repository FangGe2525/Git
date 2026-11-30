package com.community.repair.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.common.SecurityUtils;
import com.community.repair.dto.CreateReviewRequest;
import com.community.repair.dto.PageResponse;
import com.community.repair.dto.ReviewQuery;
import com.community.repair.dto.ReviewStats;
import com.community.repair.dto.ReviewVO;
import com.community.repair.entity.Review;
import com.community.repair.entity.Ticket;
import com.community.repair.entity.TicketLog;
import com.community.repair.entity.User;
import com.community.repair.enums.NotificationType;
import com.community.repair.enums.Role;
import com.community.repair.enums.TicketAction;
import com.community.repair.enums.TicketStatus;
import com.community.repair.mapper.ReviewMapper;
import com.community.repair.mapper.TicketLogMapper;
import com.community.repair.mapper.TicketMapper;
import com.community.repair.mapper.UserMapper;
import com.community.repair.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 评价与回访。
 * <p>评价与流程状态正交：工单 COMPLETED 后业主评价一次，低分（综合 <= 2）进入客服回访队列。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final long MAX_PAGE_SIZE = 100;
    /** 综合分低于等于该值需要回访 */
    private static final double FOLLOW_UP_THRESHOLD = 2.0;

    private final ReviewMapper reviewMapper;
    private final TicketMapper ticketMapper;
    private final TicketLogMapper ticketLogMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;

    // ---------------------------------------------------------------- 提交评价

    @Transactional
    public ReviewVO submit(Long ticketId, CreateReviewRequest request, LoginUser me) {
        Ticket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "工单不存在");
        }
        if (!Role.OWNER.name().equals(me.getRole()) || !Objects.equals(ticket.getOwnerId(), me.getId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只有报修业主可以评价");
        }
        if (ticket.getStatus() != TicketStatus.COMPLETED) {
            throw new BusinessException("工单完成后才能评价");
        }
        Long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getTicketId, ticketId));
        if (exists != null && exists > 0) {
            throw new BusinessException("该工单已评价，不能重复提交");
        }

        double avg = (request.getSpeedScore() + request.getQualityScore() + request.getAttitudeScore()) / 3.0;
        Review review = new Review();
        review.setTicketId(ticketId);
        review.setOwnerId(me.getId());
        review.setSpeedScore(request.getSpeedScore());
        review.setQualityScore(request.getQualityScore());
        review.setAttitudeScore(request.getAttitudeScore());
        review.setComment(StringUtils.hasText(request.getComment()) ? request.getComment().trim() : null);
        review.setNeedsFollowUp(avg <= FOLLOW_UP_THRESHOLD);
        review.setCreatedAt(LocalDateTime.now());
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("该工单已评价，不能重复提交");
        }

        writeLog(ticket.getId(), TicketAction.REVIEW,
                "评分 " + request.getSpeedScore() + "/" + request.getQualityScore() + "/" + request.getAttitudeScore());

        String ownerName = displayName(userMapper.selectById(me.getId()));
        if (ticket.getAssignedWorkerId() != null) {
            notificationService.notifyUser(ticket.getAssignedWorkerId(), ticket.getId(), NotificationType.REVIEWED,
                    "收到业主评价", ownerName + " 评价了工单 " + ticket.getTicketNo() + "，综合 " + fmt(avg) + " 分");
        }
        if (Boolean.TRUE.equals(review.getNeedsFollowUp())) {
            notificationService.notifyStaff(ticket.getId(), NotificationType.REVIEWED,
                    "低分评价待回访",
                    ticket.getTicketNo() + " 综合 " + fmt(avg) + " 分，请尽快回访业主" +
                            (StringUtils.hasText(review.getComment()) ? "：" + review.getComment() : ""),
                    null);
        }
        return toVO(review, Map.of(ticket.getId(), ticket), new HashMap<>());
    }

    // ---------------------------------------------------------------- 查询

    public PageResponse<ReviewVO> list(ReviewQuery query) {
        long size = query.getSize() <= 0 ? 10 : Math.min(query.getSize(), MAX_PAGE_SIZE);
        Page<Review> page = new Page<>(Math.max(1, query.getPage()), size);
        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>()
                .orderByDesc(Review::getCreatedAt)
                .orderByDesc(Review::getId);
        if (query.getNeedsFollowUp() != null) {
            wrapper.eq(Review::getNeedsFollowUp, query.getNeedsFollowUp());
        }
        Page<Review> result = reviewMapper.selectPage(page, wrapper);

        Set<Long> ticketIds = result.getRecords().stream().map(Review::getTicketId).collect(Collectors.toSet());
        Map<Long, Ticket> tickets = ticketMap(ticketIds);
        Map<Long, User> users = userMap(collectUserIds(result.getRecords()));

        List<ReviewVO> records = result.getRecords().stream()
                .map(r -> toVO(r, tickets, users))
                .toList();
        return new PageResponse<>(result.getTotal(), result.getPages(), result.getCurrent(), result.getSize(), records);
    }

    public ReviewStats stats() {
        List<Map<String, Object>> rows = reviewMapper.selectMaps(new QueryWrapper<Review>()
                .select("COUNT(*) AS total",
                        "COALESCE(AVG(speed_score), 0) AS avg_speed",
                        "COALESCE(AVG(quality_score), 0) AS avg_quality",
                        "COALESCE(AVG(attitude_score), 0) AS avg_attitude",
                        "COALESCE(AVG((speed_score + quality_score + attitude_score) / 3), 0) AS avg_score",
                        "COALESCE(SUM(needs_follow_up), 0) AS pending_follow_up"));
        if (rows.isEmpty()) {
            return new ReviewStats(0, 0, 0, 0, 0, 0);
        }
        Map<String, Object> row = rows.get(0);
        return new ReviewStats(
                asLong(row.get("total")),
                round(asDouble(row.get("avg_speed"))),
                round(asDouble(row.get("avg_quality"))),
                round(asDouble(row.get("avg_attitude"))),
                round(asDouble(row.get("avg_score"))),
                asLong(row.get("pending_follow_up")));
    }

    /** 工单详情内的评价，未评价返回 null */
    public ReviewVO findByTicket(Long ticketId) {
        Review review = reviewMapper.selectOne(new LambdaQueryWrapper<Review>()
                .eq(Review::getTicketId, ticketId)
                .last("LIMIT 1"));
        if (review == null) {
            return null;
        }
        Map<Long, Ticket> tickets = ticketMap(Set.of(ticketId));
        Map<Long, User> users = userMap(collectUserIds(List.of(review)));
        return toVO(review, tickets, users);
    }

    // ---------------------------------------------------------------- 回访

    @Transactional
    public ReviewVO followUp(Long reviewId, String content, LoginUser me) {
        if (!SecurityUtils.isStaff(me)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只有客服或社区工作人员可以回访");
        }
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "评价不存在");
        }
        review.setFollowUp(content);
        review.setFollowUpBy(me.getId());
        review.setFollowUpAt(LocalDateTime.now());
        review.setNeedsFollowUp(false);
        reviewMapper.updateById(review);

        writeLog(review.getTicketId(), TicketAction.FOLLOW_UP, "客服回访：" + content);
        return findByTicket(review.getTicketId());
    }

    // ---------------------------------------------------------------- 内部

    private void writeLog(Long ticketId, TicketAction action, String remark) {
        TicketLog log = new TicketLog();
        log.setTicketId(ticketId);
        log.setAction(action);
        log.setRemark(remark != null && remark.length() > 500 ? remark.substring(0, 500) : remark);
        ticketLogMapper.insert(log);
    }

    private ReviewVO toVO(Review review, Map<Long, Ticket> tickets, Map<Long, User> users) {
        Ticket ticket = tickets.get(review.getTicketId());
        User owner = users.get(review.getOwnerId());
        if (owner == null && review.getOwnerId() != null) {
            owner = userMapper.selectById(review.getOwnerId());
            if (owner != null) {
                users.put(owner.getId(), owner);
            }
        }
        Long workerId = ticket == null ? null : ticket.getAssignedWorkerId();
        User worker = workerId == null ? null : users.get(workerId);
        if (worker == null && workerId != null) {
            worker = userMapper.selectById(workerId);
            if (worker != null) {
                users.put(worker.getId(), worker);
            }
        }
        User follower = review.getFollowUpBy() == null ? null : users.get(review.getFollowUpBy());
        if (follower == null && review.getFollowUpBy() != null) {
            follower = userMapper.selectById(review.getFollowUpBy());
        }

        double avg = (review.getSpeedScore() + review.getQualityScore() + review.getAttitudeScore()) / 3.0;
        return new ReviewVO(
                review.getId(),
                review.getTicketId(),
                ticket == null ? null : ticket.getTicketNo(),
                review.getOwnerId(),
                displayName(owner),
                workerId,
                displayName(worker),
                locationText(ticket),
                review.getSpeedScore(),
                review.getQualityScore(),
                review.getAttitudeScore(),
                round(avg),
                review.getComment(),
                Boolean.TRUE.equals(review.getNeedsFollowUp()),
                review.getFollowUp(),
                displayName(follower),
                review.getFollowUpAt(),
                review.getCreatedAt());
    }

    private Map<Long, Ticket> ticketMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return ticketMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Ticket::getId, t -> t, (a, b) -> a));
    }

    private Set<Long> collectUserIds(List<Review> reviews) {
        Set<Long> ids = new java.util.HashSet<>();
        for (Review r : reviews) {
            if (r.getOwnerId() != null) {
                ids.add(r.getOwnerId());
            }
            if (r.getFollowUpBy() != null) {
                ids.add(r.getFollowUpBy());
            }
        }
        return ids;
    }

    private Map<Long, User> userMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new HashMap<>();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a, HashMap::new));
    }

    private static String displayName(User user) {
        if (user == null) {
            return null;
        }
        return StringUtils.hasText(user.getRealName()) ? user.getRealName() : user.getUsername();
    }

    private static String locationText(Ticket ticket) {
        if (ticket == null) {
            return null;
        }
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
        return sb.length() == 0 ? null : sb.toString();
    }

    private static String fmt(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static double asDouble(Object value) {
        return value instanceof Number number ? number.doubleValue() : 0;
    }

    private static long asLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0;
    }
}
