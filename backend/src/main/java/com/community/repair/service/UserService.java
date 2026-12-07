package com.community.repair.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.dto.ChangePasswordRequest;
import com.community.repair.dto.CreateUserRequest;
import com.community.repair.dto.LoginResponse;
import com.community.repair.dto.PageResponse;
import com.community.repair.dto.RegisterOwnerRequest;
import com.community.repair.dto.ResetPasswordRequest;
import com.community.repair.dto.UpdateUserRequest;
import com.community.repair.dto.UserVO;
import com.community.repair.dto.WorkerVO;
import com.community.repair.entity.Ticket;
import com.community.repair.entity.User;
import com.community.repair.enums.Role;
import com.community.repair.enums.TicketStatus;
import com.community.repair.enums.UserStatus;
import com.community.repair.mapper.TicketMapper;
import com.community.repair.mapper.UserMapper;
import com.community.repair.security.JwtTokenProvider;
import com.community.repair.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final long MAX_PAGE_SIZE = 100;
    private static final String DEFAULT_PASSWORD = "Wx123456";

    private static final Map<String, String> ROLE_LABEL = Map.of(
            Role.OWNER.name(), "业主",
            Role.CS.name(), "物业客服",
            Role.WORKER.name(), "维修工",
            Role.COMMUNITY.name(), "社区工作人员");

    private final UserMapper userMapper;
    private final TicketMapper ticketMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    // ---------------------------------------------------------------- 派单候选

    /**
     * 维修工列表 + 当前负载（已接单/处理中的工单数），派单时按负载排序。
     */
    public List<WorkerVO> listWorkers() {
        List<User> workers = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, Role.WORKER.name())
                .eq(User::getStatus, UserStatus.ACTIVE)
                .orderByAsc(User::getId));
        if (workers.isEmpty()) {
            return List.of();
        }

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

        return workers.stream()
                .map(w -> new WorkerVO(w.getId(), w.getUsername(), w.getRealName(), w.getPhone(),
                        w.getSkillTags(), load.getOrDefault(w.getId(), 0L)))
                .sorted((a, b) -> Long.compare(a.activeCount(), b.activeCount()))
                .toList();
    }

    // ---------------------------------------------------------------- 账号列表与管理

    public PageResponse<UserVO> list(String role, String keyword, long pageNo, long size) {
        long finalSize = size <= 0 ? 10 : Math.min(size, MAX_PAGE_SIZE);
        Page<User> page = new Page<>(Math.max(1, pageNo), finalSize);

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(role)) {
            wrapper.eq(User::getRole, parseRole(role).name());
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw)
                    .or().like(User::getRealName, kw)
                    .or().like(User::getPhone, kw));
        }
        wrapper.orderByDesc(User::getId);

        Page<User> result = userMapper.selectPage(page, wrapper);
        List<UserVO> records = result.getRecords().stream().map(this::toVO).toList();
        return new PageResponse<>(result.getTotal(), result.getPages(), result.getCurrent(), result.getSize(), records);
    }

    @Transactional
    public UserVO create(CreateUserRequest request) {
        Role role = parseRole(request.getRole());
        String phone = request.getPhone().trim();
        String username = StringUtils.hasText(request.getUsername())
                ? request.getUsername().trim() : phone;
        String realName = request.getRealName().trim();

        if (!StringUtils.hasText(username)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请填写账号或手机号");
        }
        assertUsernameAvailable(username, null);
        assertPhoneAvailable(phone, null);
        if (role == Role.OWNER && (!StringUtils.hasText(request.getBuilding())
                || !StringUtils.hasText(request.getRoom()))) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "业主账号需要填写楼栋与房号");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(realName);
        user.setRole(role.name());
        user.setStatus(UserStatus.ACTIVE);
        user.setPhone(phone);
        user.setBuilding(trimToNull(request.getBuilding()));
        user.setUnit(trimToNull(request.getUnit()));
        user.setRoom(trimToNull(request.getRoom()));
        user.setSkillTags(trimToNull(request.getSkillTags()));
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("账号或手机号已存在");
        }
        return toVO(user);
    }

    @Transactional
    public UserVO update(Long id, UpdateUserRequest request, LoginUser me) {
        User user = requireUser(id);
        String phone = request.getPhone().trim();
        Role role = StringUtils.hasText(request.getRole()) ? parseRole(request.getRole()) : null;

        if (Objects.equals(me.getId(), id) && role != null && !role.name().equals(user.getRole())) {
            throw new BusinessException("不能修改自己的角色");
        }
        assertPhoneAvailable(phone, id);
        if (role == Role.OWNER && (!StringUtils.hasText(request.getBuilding())
                || !StringUtils.hasText(request.getRoom()))) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "业主账号需要填写楼栋与房号");
        }

        user.setRealName(request.getRealName().trim());
        user.setPhone(phone);
        if (role != null) {
            user.setRole(role.name());
        }
        user.setBuilding(trimToNull(request.getBuilding()));
        user.setUnit(trimToNull(request.getUnit()));
        user.setRoom(trimToNull(request.getRoom()));
        user.setSkillTags(trimToNull(request.getSkillTags()));
        LambdaUpdateWrapper<User> update = new LambdaUpdateWrapper<User>()
                .eq(User::getId, id)
                .set(User::getRealName, user.getRealName())
                .set(User::getPhone, phone)
                .set(User::getBuilding, user.getBuilding())
                .set(User::getUnit, user.getUnit())
                .set(User::getRoom, user.getRoom())
                .set(User::getSkillTags, user.getSkillTags());
        if (role != null) {
            update.set(User::getRole, role.name());
        }
        try {
            // updateById 会忽略 null 字段，这里显式 set 才能清空楼栋/单元/房号/技能
            userMapper.update(null, update);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("手机号已被其他账号使用");
        }
        return toVO(user);
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest request) {
        User user = requireUser(id);
        String password = StringUtils.hasText(request.getPassword())
                ? request.getPassword() : DEFAULT_PASSWORD;
        user.setPassword(passwordEncoder.encode(password));
        userMapper.updateById(user);
    }

    @Transactional
    public UserVO setStatus(Long id, UserStatus status, LoginUser me) {
        if (Objects.equals(me.getId(), id)) {
            throw new BusinessException("不能停用自己的账号");
        }
        User user = requireUser(id);
        if (status == UserStatus.DISABLED && Role.WORKER.name().equals(user.getRole())) {
            Long active = ticketMapper.selectCount(new LambdaQueryWrapper<Ticket>()
                    .eq(Ticket::getAssignedWorkerId, id)
                    .in(Ticket::getStatus, TicketStatus.ACCEPTED, TicketStatus.REPAIRING));
            if (active != null && active > 0) {
                throw new BusinessException("该维修工还有进行中的工单，请先转派后再停用");
            }
        }
        user.setStatus(status);
        userMapper.updateById(user);
        return toVO(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request, LoginUser me) {
        User user = requireUser(me.getId());
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "原密码不正确");
        }
        if (request.getOldPassword().equals(request.getNewPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(user);
    }

    /**
     * 业主自助注册：手机号即账号，注册后直接返回登录令牌。
     */
    @Transactional
    public LoginResponse register(RegisterOwnerRequest request) {
        String phone = request.getPhone().trim();

        User user = new User();
        user.setUsername(phone);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName().trim());
        user.setRole(Role.OWNER.name());
        user.setStatus(UserStatus.ACTIVE);
        user.setPhone(phone);
        user.setBuilding(request.getBuilding().trim());
        user.setUnit(trimToNull(request.getUnit()));
        user.setRoom(request.getRoom().trim());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            // 不直接暴露“已注册”，降低手机号枚举价值；注册频率另由 RegisterRateLimitService 限制
            throw new BusinessException("注册失败，该手机号暂不可用，请尝试直接登录或联系物业");
        }

        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getPassword(),
                user.getRealName(), user.getRole(), true);
        String token = tokenProvider.generate(loginUser);
        return new LoginResponse(token, tokenProvider.getExpireMinutes() * 60,
                user.getId(), user.getUsername(), user.getRealName(), user.getRole());
    }

    // ---------------------------------------------------------------- 内部

    private User requireUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "账号不存在");
        }
        return user;
    }

    private void assertUsernameAvailable(String username, Long excludeId) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>().eq(User::getUsername, username);
        if (excludeId != null) {
            wrapper.ne(User::getId, excludeId);
        }
        Long count = userMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException("该账号已存在");
        }
    }

    private void assertPhoneAvailable(String phone, Long excludeId) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>().eq(User::getPhone, phone);
        if (excludeId != null) {
            wrapper.ne(User::getId, excludeId);
        }
        Long count = userMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException("该手机号已被使用");
        }
    }

    private Role parseRole(String role) {
        try {
            return Role.valueOf(role.trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的角色：" + role);
        }
    }

    private UserVO toVO(User user) {
        UserStatus status = user.getStatus() == null ? UserStatus.ACTIVE : user.getStatus();
        return new UserVO(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getRole(),
                ROLE_LABEL.getOrDefault(user.getRole(), user.getRole()),
                user.getPhone(),
                user.getBuilding(),
                user.getUnit(),
                user.getRoom(),
                user.getSkillTags(),
                status,
                status.getLabel(),
                user.getCreatedAt());
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
