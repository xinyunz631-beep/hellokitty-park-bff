package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.CrmBenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.CrmEntryConfigItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.CrmLevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.repository.CrmConfigRepository;
import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CRM 后台配置业务入口。
 */
@Service
public class CrmConfigService {

    private final CrmConfigRepository crmConfigRepository;

    public CrmConfigService(CrmConfigRepository crmConfigRepository) {
        this.crmConfigRepository = crmConfigRepository;
    }

    public List<CrmMemberLevelRuleView> listLevels(boolean activeOnly) {
        return crmConfigRepository.findLevels(activeOnly);
    }

    public CrmMemberLevelRuleView level(String levelCode) {
        return crmConfigRepository.findLevel(levelCode)
                .orElseThrow(() -> new BizException("ADMIN_CRM_LEVEL_NOT_FOUND", "CRM 会员等级不存在"));
    }

    public CrmMemberLevelRuleView upsertLevel(CrmLevelRuleUpsertRequest request) {
        return crmConfigRepository.upsertLevel(
                request.levelCode(),
                request.levelName(),
                request.levelNo(),
                request.growthThreshold(),
                request.badgeColor(),
                request.iconUrl(),
                request.sortOrder(),
                request.status(),
                request.description(),
                request.updatedBy()
        );
    }

    public void deleteLevel(String levelCode) {
        crmConfigRepository.deleteLevel(levelCode);
    }

    public List<CrmMemberBenefitView> listBenefits(String levelCode, boolean activeOnly) {
        return crmConfigRepository.findBenefits(levelCode, activeOnly);
    }

    public CrmMemberBenefitView benefit(String benefitNo) {
        return crmConfigRepository.findBenefit(benefitNo)
                .orElseThrow(() -> new BizException("ADMIN_CRM_BENEFIT_NOT_FOUND", "CRM 会员权益不存在"));
    }

    public CrmMemberBenefitView upsertBenefit(CrmBenefitUpsertRequest request) {
        return crmConfigRepository.upsertBenefit(
                request.benefitNo(),
                request.levelCode(),
                request.benefitType(),
                request.benefitTitle(),
                request.benefitSummary(),
                request.iconUrl(),
                request.highlightText(),
                request.sortOrder(),
                request.status(),
                request.startAt(),
                request.endAt(),
                request.description(),
                request.updatedBy()
        );
    }

    public void deleteBenefit(String benefitNo) {
        crmConfigRepository.deleteBenefit(benefitNo);
    }

    public List<CrmEntryConfigItemView> listEntryConfigItems(String itemType, boolean activeOnly) {
        return crmConfigRepository.findEntryConfigItems(itemType, activeOnly);
    }

    public CrmEntryConfigItemView entryConfigItem(String itemNo) {
        return crmConfigRepository.findEntryConfigItem(itemNo)
                .orElseThrow(() -> new BizException("ADMIN_CRM_ENTRY_ITEM_NOT_FOUND", "CRM 会员功能入口配置不存在"));
    }

    public CrmEntryConfigItemView upsertEntryConfigItem(CrmEntryConfigItemUpsertRequest request) {
        return crmConfigRepository.upsertEntryConfigItem(
                request.itemNo(),
                request.itemType(),
                request.itemName(),
                request.subtitle(),
                request.imageUrl(),
                request.linkType(),
                request.linkTarget(),
                request.priceCent(),
                request.originalPriceCent(),
                request.pointsCost(),
                request.stockTotal(),
                request.stockAvailable(),
                request.badgeText(),
                request.tagText(),
                request.sortOrder(),
                request.status(),
                request.startAt(),
                request.endAt(),
                request.extraPayload(),
                request.description(),
                request.updatedBy()
        );
    }

    public void deleteEntryConfigItem(String itemNo) {
        crmConfigRepository.deleteEntryConfigItem(itemNo);
    }
}
