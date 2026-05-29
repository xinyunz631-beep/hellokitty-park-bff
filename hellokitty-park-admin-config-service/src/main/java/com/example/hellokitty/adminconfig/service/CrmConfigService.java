package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.CrmBenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.CrmLevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.CrmP1ConfigItemUpsertRequest;
import com.example.hellokitty.adminconfig.repository.CrmConfigRepository;
import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.crm.CrmP1ConfigItemView;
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

    public List<CrmP1ConfigItemView> listP1ConfigItems(String itemType, boolean activeOnly) {
        return crmConfigRepository.findP1ConfigItems(itemType, activeOnly);
    }

    public CrmP1ConfigItemView p1ConfigItem(String itemNo) {
        return crmConfigRepository.findP1ConfigItem(itemNo)
                .orElseThrow(() -> new BizException("ADMIN_CRM_P1_ITEM_NOT_FOUND", "CRM P1 配置不存在"));
    }

    public CrmP1ConfigItemView upsertP1ConfigItem(CrmP1ConfigItemUpsertRequest request) {
        return crmConfigRepository.upsertP1ConfigItem(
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

    public void deleteP1ConfigItem(String itemNo) {
        crmConfigRepository.deleteP1ConfigItem(itemNo);
    }
}
