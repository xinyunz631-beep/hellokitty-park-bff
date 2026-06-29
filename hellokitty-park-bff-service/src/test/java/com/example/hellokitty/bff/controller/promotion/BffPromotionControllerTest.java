package com.example.hellokitty.bff.controller.promotion;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffPromotionControllerTest {

    @Test
    void claimActivityCouponsShouldUseTemplateFieldBeforeBatchGiftObjectId() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        BffPromotionController controller = new BffPromotionController(
                promotionClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-001",
                MiniProgramPlatform.WECHAT,
                "OPENID-001",
                "wx-app",
                "token-001",
                Instant.parse("2026-06-29T12:00:00Z")
        );
        when(promotionClient.miniProgramClaimActivity("claim_activity_001")).thenReturn(ApiResponse.ok(Map.of(
                "activityId", "claim_activity_001",
                "activityName", "免费领券活动",
                "claimable", true,
                "claimMethod", "manualClaim",
                "giftItems", List.of(Map.of(
                        "giftId", "gift_family_center_001",
                        "giftType", "coupon",
                        "giftObjectId", "batch_family_center_001",
                        "issueBatchId", "batch_family_center_001",
                        "batchId", "batch_family_center_001",
                        "couponTemplateId", "coupon_family_center_001",
                        "templateNo", "coupon_family_center_001",
                        "sendNumber", 1
                ))
        )));
        when(promotionClient.claimCoupon(argThat(payload ->
                "OPENID-001".equals(payload.get("userId"))
                        && "claim_activity_001".equals(payload.get("activityId"))
                        && "coupon_family_center_001".equals(payload.get("templateNo"))
                        && "batch_family_center_001".equals(payload.get("batchId"))
                        && "gift_family_center_001".equals(payload.get("giftId"))
                        && "coupon_family_center_001".equals(payload.get("couponTemplateId"))
        ))).thenReturn(ApiResponse.ok(Map.of(
                "coupon", Map.of(
                        "couponNo", "CP202606290001",
                        "templateNo", "coupon_family_center_001"
                )
        )));

        ApiResponse<Map<String, Object>> response = controller.claimCoupon(
                user,
                Map.of(
                        "activityId", "claim_activity_001",
                        "idempotentKey", "mp-key-001"
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("successCount", 1);
        assertThat(response.data().get("couponNos")).asList().containsExactly("CP202606290001");
        verify(promotionClient).claimCoupon(argThat(payload ->
                "coupon_family_center_001".equals(payload.get("templateNo"))
                        && "batch_family_center_001".equals(payload.get("batchId"))
                        && "gift_family_center_001".equals(payload.get("giftId"))
        ));
    }
}
