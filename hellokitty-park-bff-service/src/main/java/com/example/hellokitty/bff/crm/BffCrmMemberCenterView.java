package com.example.hellokitty.bff.crm;

import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;

import java.util.List;

/**
 * Front-facing member center payload with the platform identity removed from profile.
 */
public record BffCrmMemberCenterView(
        BffCrmMemberProfileView profile,
        List<CrmMemberLevelRuleView> levels,
        List<CrmMemberBenefitView> benefits
) {
}
