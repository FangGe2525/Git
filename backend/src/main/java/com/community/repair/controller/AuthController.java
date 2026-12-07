package com.community.repair.controller;

import com.community.repair.common.ApiResponse;
import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.common.SecurityUtils;
import com.community.repair.dto.ChangePasswordRequest;
import com.community.repair.dto.CurrentUserResponse;
import com.community.repair.dto.LoginRequest;
import com.community.repair.dto.LoginResponse;
import com.community.repair.dto.RegisterOwnerRequest;
import com.community.repair.security.JwtTokenProvider;
import com.community.repair.security.LoginUser;
import com.community.repair.service.LoginAttemptService;
import com.community.repair.service.RegisterRateLimitService;
import com.community.repair.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final UserService userService;
    private final LoginAttemptService loginAttemptService;
    private final RegisterRateLimitService registerRateLimitService;

    /** 支持用户名或手机号登录 */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                            HttpServletRequest httpRequest) {
        String username = request.getUsername().trim();
        String ip = clientIp(httpRequest);
        if (loginAttemptService.isBlocked(username, ip)) {
            long seconds = loginAttemptService.retryAfterSeconds(username, ip);
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS,
                    "登录失败次数过多，请 " + Math.max(1, (seconds + 59) / 60) + " 分钟后再试");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.getPassword()));
        } catch (AuthenticationException ex) {
            loginAttemptService.onFailure(username, ip);
            if (loginAttemptService.isBlocked(username, ip)) {
                long seconds = loginAttemptService.retryAfterSeconds(username, ip);
                throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS,
                        "登录失败次数过多，请 " + Math.max(1, (seconds + 59) / 60) + " 分钟后再试");
            }
            // 不区分“用户不存在”“密码错误”“账号停用”，避免账号枚举
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号或密码错误，或账号已停用");
        }
        loginAttemptService.onSuccess(username, ip);
        LoginUser user = (LoginUser) authentication.getPrincipal();
        String token = tokenProvider.generate(user);
        return ApiResponse.ok(new LoginResponse(
                token,
                tokenProvider.getExpireMinutes() * 60,
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getRole()));
    }

    /** 业主自助注册，成功后直接返回令牌 */
    @PostMapping("/register")
    public ApiResponse<LoginResponse> register(@Valid @RequestBody RegisterOwnerRequest request,
                                               HttpServletRequest httpRequest) {
        registerRateLimitService.check(clientIp(httpRequest));
        return ApiResponse.ok(userService.register(request));
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(request, SecurityUtils.current());
        return ApiResponse.ok();
    }

    @GetMapping("/me")
    public ApiResponse<CurrentUserResponse> me(Authentication authentication) {
        LoginUser user = (LoginUser) authentication.getPrincipal();
        return ApiResponse.ok(new CurrentUserResponse(
                user.getId(), user.getUsername(), user.getRealName(), user.getRole()));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
