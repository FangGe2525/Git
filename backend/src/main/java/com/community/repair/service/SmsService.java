package com.community.repair.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 短信兜底通道。
 * <p>默认关闭（app.sms.enabled=false），只在日志里留痕，避免开发环境误发。
 * 接入阿里云/腾讯云时，把这里替换成对应 SDK 调用即可，调用方无需改动。
 */
@Slf4j
@Service
public class SmsService {

    private final boolean enabled;

    public SmsService(@Value("${app.sms.enabled:false}") boolean enabled) {
        this.enabled = enabled;
    }

    public void send(String phone, String content) {
        if (!StringUtils.hasText(phone) || !StringUtils.hasText(content)) {
            return;
        }
        if (!enabled) {
            log.info("[短信未启用，仅记录] {} -> {}", phone, content);
            return;
        }
        // TODO 接入短信服务商：此处按日志输出，保证未配置密钥时主流程不受影响
        log.info("[短信] {} -> {}", phone, content);
    }
}
