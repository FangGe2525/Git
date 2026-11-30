package com.community.repair.controller;

import com.community.repair.common.ApiResponse;
import com.community.repair.dto.QrBatchRequest;
import com.community.repair.dto.QrPoint;
import com.community.repair.service.QrCodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@RestController
@RequestMapping("/api/settings/qrcodes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CS','COMMUNITY')")
public class QrCodeController {

    private final QrCodeService qrCodeService;

    /** 批量下载：ZIP 内含 PNG 与 index.csv */
    @PostMapping
    public ResponseEntity<byte[]> batch(@Valid @RequestBody QrBatchRequest request) {
        byte[] zip = qrCodeService.zip(request.getPoints());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("qrcodes.zip", StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(zip);
    }

    /** 单点预览：返回 base64，避免图片请求无法携带 JWT */
    @PostMapping("/preview")
    public ApiResponse<Map<String, Object>> preview(@Valid @RequestBody QrPoint point) {
        byte[] png = qrCodeService.png(point);
        String dataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
        return ApiResponse.ok(Map.of(
                "content", qrCodeService.reportUrl(point.getCode()),
                "image", dataUrl));
    }
}
