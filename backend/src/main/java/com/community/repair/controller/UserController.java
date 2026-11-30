package com.community.repair.controller;

import com.community.repair.common.ApiResponse;
import com.community.repair.common.SecurityUtils;
import com.community.repair.dto.CreateUserRequest;
import com.community.repair.dto.PageResponse;
import com.community.repair.dto.ResetPasswordRequest;
import com.community.repair.dto.UpdateUserRequest;
import com.community.repair.dto.UserStatusRequest;
import com.community.repair.dto.UserVO;
import com.community.repair.dto.WorkerVO;
import com.community.repair.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /** 派单候选维修工，按当前在手工单数升序 */
    @GetMapping("/workers")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<List<WorkerVO>> workers() {
        return ApiResponse.ok(userService.listWorkers());
    }

    /** 账号列表：员工 + 业主 */
    @GetMapping
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<PageResponse<UserVO>> list(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(userService.list(role, keyword, page, size));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<UserVO> create(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok(userService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<UserVO> update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.ok(userService.update(id, request, SecurityUtils.current()));
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody(required = false) ResetPasswordRequest request) {
        userService.resetPassword(id, request == null ? new ResetPasswordRequest() : request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<UserVO> setStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request) {
        return ApiResponse.ok(userService.setStatus(id, request.getStatus(), SecurityUtils.current()));
    }
}
