package com.example.hellokitty.member.runtime.crm;

import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CRM 入口配置运行态只读服务。
 */
@Service
public class CrmEntryRuntimeService {

    private final CrmEntryRuntimeRepository crmEntryRuntimeRepository;

    public CrmEntryRuntimeService(CrmEntryRuntimeRepository crmEntryRuntimeRepository) {
        this.crmEntryRuntimeRepository = crmEntryRuntimeRepository;
    }

    public List<CrmEntryConfigItemView> activeItems(String itemType) {
        return crmEntryRuntimeRepository.findEntryConfigItems(itemType, true);
    }

    public CrmEntryConfigItemView item(String itemNo) {
        return crmEntryRuntimeRepository.findEntryConfigItem(itemNo)
                .orElseThrow(() -> new BizException("CRM_ENTRY_ITEM_NOT_FOUND", "CRM 会员功能入口配置不存在"));
    }
}
