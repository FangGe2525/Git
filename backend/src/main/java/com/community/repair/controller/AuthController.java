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
import com.community.repair.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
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

    /** 支持用户名或手机号登录 */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword()));
        } catch (AuthenticationException ex) {
            // 不区分“用户不存在”“密码错误”“账号停用”，避免账号枚举
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号或密码错误，或账号已停用");
        }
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
    public ApiResponse<LoginResponse> register(@Valid @RequestBody RegisterOwnerRequest request) {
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
}
