package com.example.hellokitty.common.crm;

import java.util.List;

/**
 * 小程序成长值页聚合模型。
 */
public record CrmMemberGrowthView(
        String backgroundImageSrc,
        String avatarImageSrc,
        CrmMemberGrowthMemberView member,
        List<CrmMemberGrowthLevelView> levels,
        List<String> levelRuleIntro,
        List<CrmMemberGrowthRuleSectionView> growthRuleSections,
        List<CrmMemberGrowthRecordView> growthRecords
) {
}
