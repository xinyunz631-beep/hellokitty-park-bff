package com.example.hellokitty.promotion.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeRecords;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeRepository.RecordType;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeService;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PromotionMarketingRuntimeControllerTest {

    @Test
    void claimActivityShouldDecorateGiftItemsWithCurrentMemberClaimedState() {
        MarketingRuntimeService marketingRuntimeService = mock(MarketingRuntimeService.class);
        PromotionMarketingRuntimeController controller = new PromotionMarketingRuntimeController(marketingRuntimeService);
        when(marketingRuntimeService.detail(RecordType.CLAIM_ACTIVITY, "claim_activity_001"))
                .thenReturn(new MarketingRuntimeRecords.MarketingRecord(activityRecord()));
        when(marketingRuntimeService.claimActivityMemberClaimedCount("claim_activity_001", "OPENID-001"))
                .thenReturn(1);
        when(marketingRuntimeService.claimActivityMemberRecords(
                eq("claim_activity_001"),
                eq("OPENID-001"),
                argThat(query -> "TPL_A".equals(query.get("couponTemplateId")))
        )).thenReturn(new PageResult<>(1, List.of()));
        when(marketingRuntimeService.claimActivityMemberRecords(
                eq("claim_activity_001"),
                eq("OPENID-001"),
                argThat(query -> "TPL_B".equals(query.get("couponTemplateId")))
        )).thenReturn(new PageResult<>(0, List.of()));

        ApiResponse<Map<String, Object>> response = controller.claimActivity("claim_activity_001", "OPENID-001");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("canClaim", true);
        assertThat(response.data().get("giftItems")).asList()
                .element(0)
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("giftId", "gift_a")
                .containsEntry("claimedByCurrentMember", 1)
                .containsEntry("canClaim", false)
                .containsEntry("cannotClaimReason", "当前会员已领取");
        assertThat(response.data().get("giftItems")).asList()
                .element(1)
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("giftId", "gift_b")
                .containsEntry("claimedByCurrentMember", 0)
                .containsEntry("canClaim", true);
    }

    private static Map<String, Object> activityRecord() {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("activityId", "claim_activity_001");
        record.put("activityName", "免费领券活动");
        record.put("placement", "couponCenter");
        record.put("displayTab", "recommend");
        record.put("claimMethod", "manualClaim");
        record.put("publishStatus", "published");
        record.put("activityStatus", "running");
        record.put("claimLimitPerMember", 3);
        record.put("giftItems", List.of(
                Map.of(
                        "giftId", "gift_a",
                        "giftType", "coupon",
                        "giftObjectId", "TPL_A",
                        "giftObjectName", "已领券",
                        "giftTotalCount", 10,
                        "stockOccupyCount", 1
                ),
                Map.of(
                        "giftId", "gift_b",
                        "giftType", "coupon",
                        "giftObjectId", "TPL_B",
                        "giftObjectName", "未领券",
                        "giftTotalCount", 10,
                        "stockOccupyCount", 0
                )
        ));
        return record;
    }
}
