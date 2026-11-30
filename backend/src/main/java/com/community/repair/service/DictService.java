package com.community.repair.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.dto.DictItemRequest;
import com.community.repair.dto.DictItemVO;
import com.community.repair.entity.DictItem;
import com.community.repair.enums.DictType;
import com.community.repair.mapper.DictItemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 主数据字典：楼栋、单元、工种、问题类型。
 * 前台只读启用的项，管理端可增改与启停。
 */
@Service
@RequiredArgsConstructor
public class DictService {

    private final DictItemMapper dictItemMapper;

    public List<DictItemVO> list(String type, boolean enabledOnly) {
        DictType dictType = parseType(type);
        LambdaQueryWrapper<DictItem> wrapper = new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getType, dictType)
                .orderByAsc(DictItem::getSortNo)
                .orderByAsc(DictItem::getId);
        if (enabledOnly) {
            wrapper.eq(DictItem::getEnabled, true);
        }
        return dictItemMapper.selectList(wrapper).stream().map(this::toVO).toList();
    }

    @Transactional
    public DictItemVO create(DictItemRequest request) {
        DictType type = parseType(request.getType());
        String value = request.getValue().trim();
        assertValueUnique(type, value, null);

        DictItem item = new DictItem();
        item.setType(type);
        item.setValue(value);
        item.setSortNo(request.getSortNo() == null ? nextSort(type) : request.getSortNo());
        item.setEnabled(request.getEnabled() == null || request.getEnabled());
        dictItemMapper.insert(item);
        return toVO(item);
    }

    @Transactional
    public DictItemVO update(Long id, DictItemRequest request) {
        DictItem item = dictItemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "字典项不存在");
        }
        String value = request.getValue().trim();
        assertValueUnique(item.getType(), value, id);
        item.setValue(value);
        if (request.getSortNo() != null) {
            item.setSortNo(request.getSortNo());
        }
        if (request.getEnabled() != null) {
            item.setEnabled(request.getEnabled());
        }
        dictItemMapper.updateById(item);
        return toVO(item);
    }

    private void assertValueUnique(DictType type, String value, Long excludeId) {
        LambdaQueryWrapper<DictItem> wrapper = new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getType, type)
                .eq(DictItem::getValue, value);
        if (excludeId != null) {
            wrapper.ne(DictItem::getId, excludeId);
        }
        Long count = dictItemMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException("该" + type.getLabel() + "已存在");
        }
    }

    private int nextSort(DictType type) {
        Long count = dictItemMapper.selectCount(new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getType, type));
        return (count == null ? 0 : count.intValue()) + 1;
    }

    private DictType parseType(String type) {
        if (!StringUtils.hasText(type)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少字典类型");
        }
        try {
            return DictType.valueOf(type.trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的字典类型：" + type);
        }
    }

    private DictItemVO toVO(DictItem item) {
        return new DictItemVO(item.getId(), item.getType().name(), item.getType().getLabel(),
                item.getValue(), item.getSortNo(), item.getEnabled());
    }
}
