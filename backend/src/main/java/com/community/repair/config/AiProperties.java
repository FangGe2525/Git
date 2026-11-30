package com.community.repair.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * DeepSeek 配置。没有 API Key 时自动视为未启用，不会发起请求。
 */
@Getter
@Component
public class AiProperties {

    private final boolean enabled;
    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final int timeoutSeconds;

    public AiProperties(
            @Value("${app.ai.enabled:true}") boolean enabled,
            @Value("${app.ai.api-key:}") String apiKey,
            @Value("${app.ai.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${app.ai.model:deepseek-chat}") String model,
            @Value("${app.ai.timeout-seconds:20}") int timeoutSeconds) {
        this.enabled = enabled;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
        this.timeoutSeconds = timeoutSeconds;
    }

    public boolean isConfigured() {
        return enabled && StringUtils.hasText(apiKey);
    }
}
