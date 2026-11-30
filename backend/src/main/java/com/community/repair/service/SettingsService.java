package com.community.repair.service;

import com.community.repair.entity.SystemSetting;
import com.community.repair.mapper.SystemSettingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;

/**
 * 系统开关：自动派单、AI 分类等可运行时切换的配置。
 */
@Service
@RequiredArgsConstructor
public class SettingsService {

    public static final String KEY_AUTO_DISPATCH = "dispatch.autoEnabled";
    public static final String KEY_AI_ENABLED = "ai.enabled";

    private static final Set<String> ALLOWED_KEYS = Set.of(KEY_AUTO_DISPATCH, KEY_AI_ENABLED);

    private final SystemSettingMapper systemSettingMapper;

    public boolean getBoolean(String key, boolean defaultValue) {
        SystemSetting setting = systemSettingMapper.selectById(key);
        if (setting == null || setting.getSettingValue() == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(setting.getSettingValue());
    }

    @Transactional
    public void setBoolean(String key, boolean value) {
        if (!ALLOWED_KEYS.contains(key)) {
            throw new IllegalArgumentException("不支持的配置项: " + key);
        }
        SystemSetting setting = systemSettingMapper.selectById(key);
        if (setting == null) {
            setting = new SystemSetting();
            setting.setSettingKey(key);
            setting.setSettingValue(String.valueOf(value));
            systemSettingMapper.insert(setting);
        } else {
            setting.setSettingValue(String.valueOf(value));
            systemSettingMapper.updateById(setting);
        }
    }

    public Map<String, String> all() {
        return systemSettingMapper.selectList(null).stream()
                .collect(java.util.stream.Collectors.toMap(
                        SystemSetting::getSettingKey, SystemSetting::getSettingValue));
    }

    public boolean isAutoDispatchEnabled() {
        return getBoolean(KEY_AUTO_DISPATCH, true);
    }

    public boolean isAiEnabled() {
        return getBoolean(KEY_AI_ENABLED, true);
    }
}
