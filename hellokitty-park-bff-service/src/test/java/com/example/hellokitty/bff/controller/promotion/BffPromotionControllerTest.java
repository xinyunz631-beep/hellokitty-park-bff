package com.example.hellokitty.bff.controller.promotion;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffPromotionControllerTest {

    @Test
    void claimActivityCouponsShouldUseTemplateFieldBeforeBatchGiftObjectId() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffPromotionController controller = new BffPromotionController(
                promotionClient,
                authService,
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

    @Test
    void quoteShouldDropMemberBenefitsWhenMemberLoggedOut() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffPromotionController controller = new BffPromotionController(
                promotionClient,
                authService,
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = currentUser();
        when(authService.isMemberLoggedOut(user)).thenReturn(true);
        when(promotionClient.quote(argThat(payload ->
                "OPENID-001".equals(payload.get("userId"))
                        && !payload.containsKey("memberLevel")
                        && !payload.containsKey("selectedCouponNos")
                        && payload.get("context") instanceof Map<?, ?> context
                        && "false".equals(context.get("memberCheckout"))
                        && "MEMBER_LOGGED_OUT".equals(context.get("memberIdentitySource"))
        ))).thenReturn(ApiResponse.ok(Map.of("discountAmountCent", 0)));

        ApiResponse<Map<String, Object>> response = controller.quote(
                user,
                Map.of(
                        "sceneType", "TICKET",
                        "memberLevel", "L3",
                        "selectedCouponNos", List.of("CP_STALE_MEMBER"),
                        "items", List.of(Map.of("itemId", "TICKET_001", "amountCent", 1000))
                )
        );

        assertThat(response.success()).isTrue();
        verify(promotionClient).quote(argThat(payload ->
                !payload.containsKey("memberLevel")
                        && !payload.containsKey("selectedCouponNos")
                        && payload.get("context") instanceof Map<?, ?> context
                        && "false".equals(context.get("memberCheckout"))
        ));
    }

    @Test
    void claimCouponShouldRejectWhenMemberLoggedOut() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffPromotionController controller = new BffPromotionController(
                promotionClient,
                authService,
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = currentUser();
        when(authService.isMemberLoggedOut(user)).thenReturn(true);

        ApiResponse<Map<String, Object>> response = controller.claimCoupon(
                user,
                Map.of("templateNo", "TPL_MEMBER_ONLY")
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("BFF_MEMBER_LOGGED_OUT");
        verify(promotionClient, never()).claimCoupon(org.mockito.ArgumentMatchers.anyMap());
    }

    @Test
    void availableCouponsShouldReturnEmptyWhenMemberLoggedOut() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffPromotionController controller = new BffPromotionController(
                promotionClient,
                authService,
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = currentUser();
        when(authService.isMemberLoggedOut(user)).thenReturn(true);

        ApiResponse<Map<String, Object>> response = controller.availableCoupons(
                user,
                "TICKET",
                1000L,
                List.of("TICKET_001"),
                List.of("SKU_001"),
                "2026-07-03",
                null,
                null
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("sceneType", "TICKET");
        assertThat(response.data().get("coupons")).asList().isEmpty();
        verify(promotionClient, never()).availableCoupons(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyList(),
                org.mockito.ArgumentMatchers.anyList(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        );
    }

    private AuthenticatedUser currentUser() {
        return new AuthenticatedUser(
                "subject-001",
                MiniProgramPlatform.WECHAT,
                "OPENID-001",
                "wx-app",
                "token-001",
                Instant.parse("2026-06-29T12:00:00Z")
        );
    }
}
