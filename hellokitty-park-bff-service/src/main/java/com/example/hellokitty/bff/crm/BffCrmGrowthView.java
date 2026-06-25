package com.example.hellokitty.bff.crm;

import java.util.List;

/**
 * 小程序成长值页聚合视图。
 */
public record BffCrmGrowthView(
        String backgroundImageSrc,
        String avatarImageSrc,
        BffCrmGrowthMemberView member,
        List<BffCrmGrowthLevelView> levels,
        List<String> levelRuleIntro,
        List<BffCrmGrowthRuleSectionView> growthRuleSections,
        List<BffCrmGrowthRecordView> growthRecords
) {
}
