package com.example.hellokitty.common.crm;

import java.util.List;

/**
 * 小程序会员中心聚合模型。
 */
public record CrmMemberCenterView(
        CrmMemberProfileView profile,
        List<CrmMemberLevelRuleView> levels,
        List<CrmMemberBenefitView> benefits
) {
}
