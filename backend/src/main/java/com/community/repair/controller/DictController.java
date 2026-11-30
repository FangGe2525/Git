package com.community.repair.controller;

import com.community.repair.common.ApiResponse;
import com.community.repair.dto.DictItemRequest;
import com.community.repair.dto.DictItemVO;
import com.community.repair.service.DictService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class DictController {

    private final DictService dictService;

    /** 前台只读：启用的字典项（登录前注册页也要用，故放行） */
    @GetMapping("/dict/{type}")
    public ApiResponse<List<DictItemVO>> publicList(@PathVariable String type) {
        return ApiResponse.ok(dictService.list(type, true));
    }

    /** 管理端：含停用项 */
    @GetMapping("/settings/dict/{type}")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<List<DictItemVO>> adminList(@PathVariable String type) {
        return ApiResponse.ok(dictService.list(type, false));
    }

    @PostMapping("/settings/dict")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<DictItemVO> create(@Valid @RequestBody DictItemRequest request) {
        return ApiResponse.ok(dictService.create(request));
    }

    @PutMapping("/settings/dict/{id}")
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<DictItemVO> update(@PathVariable Long id, @Valid @RequestBody DictItemRequest request) {
        return ApiResponse.ok(dictService.update(id, request));
    }
}
