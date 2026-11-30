package com.community.repair.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.entity.User;
import com.community.repair.enums.UserStatus;
import com.community.repair.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * 登录账号查询：支持用户名或手机号登录。
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserMapper userMapper;

    @Override
    public UserDetails loadUserByUsername(String account) throws UsernameNotFoundException {
        User user = findByAccount(account);
        UserStatus status = user.getStatus() == null ? UserStatus.ACTIVE : user.getStatus();
        return new LoginUser(user.getId(), user.getUsername(), user.getPassword(),
                user.getRealName(), user.getRole(), status == UserStatus.ACTIVE);
    }

    public User findByAccount(String account) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .and(w -> w.eq(User::getUsername, account).or().eq(User::getPhone, account))
                .last("limit 1"));
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在");
        }
        return user;
    }

    public LoginUser requireLoginUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户不存在");
        }
        UserStatus status = user.getStatus() == null ? UserStatus.ACTIVE : user.getStatus();
        if (status != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号已停用");
        }
        return new LoginUser(user.getId(), user.getUsername(), user.getPassword(),
                user.getRealName(), user.getRole(), true);
    }
}
