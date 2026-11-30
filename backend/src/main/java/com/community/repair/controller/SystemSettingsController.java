package com.community.repair.controller;

import com.community.repair.common.ApiResponse;
import com.community.repair.config.AiProperties;
import com.community.repair.dto.SystemSettingsRequest;
import com.community.repair.dto.SystemSettingsVO;
import com.community.repair.service.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings/system")
@RequiredArgsConstructor
public class SystemSettingsController {

    private final SettingsService settingsService;
    private final AiProperties aiProperties;

    @Value("${app.qr.base-url:http://127.0.0.1:5180}")
    private String qrBaseUrl;

    @GetMapping
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<SystemSettingsVO> get() {
        return ApiResponse.ok(new SystemSettingsVO(
                settingsService.isAutoDispatchEnabled(),
                settingsService.isAiEnabled(),
                aiProperties.isConfigured(),
                aiProperties.getModel(),
                qrBaseUrl));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('CS','COMMUNITY')")
    public ApiResponse<SystemSettingsVO> update(@RequestBody SystemSettingsRequest request) {
        if (request.getDispatchAutoEnabled() != null) {
            settingsService.setBoolean(SettingsService.KEY_AUTO_DISPATCH, request.getDispatchAutoEnabled());
        }
        if (request.getAiEnabled() != null) {
            settingsService.setBoolean(SettingsService.KEY_AI_ENABLED, request.getAiEnabled());
        }
        return get();
    }
}
