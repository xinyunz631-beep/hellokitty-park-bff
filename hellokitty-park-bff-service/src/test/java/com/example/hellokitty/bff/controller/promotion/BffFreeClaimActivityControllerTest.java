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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffFreeClaimActivityControllerTest {

    @Test
    void claimShouldUseCurrentUserAndIgnoreFrontendIdentityFields() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        BffFreeClaimActivityController controller = new BffFreeClaimActivityController(
                promotionClient,
                mock(MiniProgramAuthService.class),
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
        when(promotionClient.freeClaimActivity("claim_activity_001", "OPENID-001")).thenReturn(ApiResponse.ok(Map.of(
                "activityId", "claim_activity_001",
                "activityName", "免费领券活动",
                "claimable", true,
                "claimMethod", "manualClaim",
                "claimedByCurrentMember", 0,
                "giftItems", List.of(Map.of(
                        "giftId", "gift_001",
                        "giftType", "coupon",
                        "giftObjectId", "TPL_FREE",
                        "sendNumber", 1
                ))
        )));
        when(promotionClient.claimCoupon(argThat(payload ->
                "OPENID-001".equals(payload.get("userId"))
                        && !payload.containsKey("memberNo")
                        && !payload.containsKey("openId")
                        && "claim_activity_001".equals(payload.get("activityId"))
                        && "TPL_FREE".equals(payload.get("templateNo"))
                        && "mp-key-001:gift_001".equals(payload.get("idempotentKey"))
        ))).thenReturn(ApiResponse.ok(Map.of(
                "coupon", Map.of(
                        "couponNo", "CP202606290001",
                        "templateNo", "TPL_FREE"
                )
        )));

        ApiResponse<Map<String, Object>> response = controller.claim(
                user,
                "claim_activity_001",
                Map.of(
                        "memberNo", "MEMBER-FRONTEND",
                        "openId", "OPENID-FRONTEND",
                        "giftId", "gift_001",
                        "idempotentKey", "mp-key-001"
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("claimRecordId", "mp-key-001");
        assertThat(response.data()).containsEntry("activityId", "claim_activity_001");
        assertThat(response.data().get("couponInstances")).asList().singleElement()
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("couponNo", "CP202606290001");
        verify(promotionClient).freeClaimActivity("claim_activity_001", "OPENID-001");
    }

    @Test
    void claimSingleGiftShouldIssueOnlySelectedGiftOnceAndReturnStructuredResult() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        BffFreeClaimActivityController controller = new BffFreeClaimActivityController(
                promotionClient,
                mock(MiniProgramAuthService.class),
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
        when(promotionClient.freeClaimActivity("claim_activity_001", "OPENID-001")).thenReturn(ApiResponse.ok(Map.of(
                "activityId", "claim_activity_001",
                "activityName", "免费领券活动",
                "claimable", true,
                "claimMethod", "manualClaim",
                "claimedByCurrentMember", 0,
                "giftItems", List.of(
                        Map.of(
                                "giftId", "gift_001",
                                "giftType", "coupon",
                                "giftObjectId", "TPL_FREE_A",
                                "sendNumber", 3,
                                "canClaim", true
                        ),
                        Map.of(
                                "giftId", "gift_002",
                                "giftType", "coupon",
                                "giftObjectId", "TPL_FREE_B",
                                "sendNumber", 1,
                                "canClaim", true
                        )
                )
        )));
        when(promotionClient.claimCoupon(argThat(payload ->
                "OPENID-001".equals(payload.get("userId"))
                        && "claim_activity_001".equals(payload.get("activityId"))
                        && "TPL_FREE_A".equals(payload.get("templateNo"))
                        && "mp-key-001:gift_001".equals(payload.get("idempotentKey"))
        ))).thenReturn(ApiResponse.ok(Map.of(
                "coupon", Map.of(
                        "couponNo", "CP202606290001",
                        "templateNo", "TPL_FREE_A"
                )
        )));

        ApiResponse<Map<String, Object>> response = controller.claim(
                user,
                "claim_activity_001",
                Map.of(
                        "claimMode", "singleGift",
                        "giftId", "gift_001",
                        "quantity", 9,
                        "idempotentKey", "mp-key-001"
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("claimMode", "singleGift");
        assertThat(response.data()).containsEntry("claimedGiftId", "gift_001");
        assertThat(response.data()).containsEntry("issuedCount", 1);
        assertThat(response.data().get("claimedGiftItems")).asList().singleElement()
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("giftId", "gift_001")
                .containsEntry("templateNo", "TPL_FREE_A")
                .containsEntry("couponNo", "CP202606290001");
        assertThat(response.data().get("failedGiftItems")).asList().isEmpty();
        verify(promotionClient, times(1)).claimCoupon(argThat(payload -> "TPL_FREE_A".equals(payload.get("templateNo"))));
    }

    @Test
    void claimShouldUseResolvedCouponTemplateWhenGiftObjectIdIsCouponBatch() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        BffFreeClaimActivityController controller = new BffFreeClaimActivityController(
                promotionClient,
                mock(MiniProgramAuthService.class),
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
        when(promotionClient.freeClaimActivity("claim_activity_001", "OPENID-001")).thenReturn(ApiResponse.ok(Map.of(
                "activityId", "claim_activity_001",
                "activityName", "免费领券活动",
                "claimable", true,
                "claimMethod", "manualClaim",
                "claimedByCurrentMember", 0,
                "giftItems", List.of(Map.of(
                        "giftId", "gift_001",
                        "giftType", "coupon",
                        "giftObjectId", "batch_family_center_001",
                        "batchId", "batch_family_center_001",
                        "issueBatchId", "batch_family_center_001",
                        "couponTemplateId", "coupon_family_center_001",
                        "templateNo", "coupon_family_center_001",
                        "giftObjectName", "亲子领券中心六月投放批次",
                        "sendNumber", 1,
                        "canClaim", true
                ))
        )));
        when(promotionClient.claimCoupon(argThat(payload ->
                "OPENID-001".equals(payload.get("userId"))
                        && "claim_activity_001".equals(payload.get("activityId"))
                        && "coupon_family_center_001".equals(payload.get("templateNo"))
                        && "batch_family_center_001".equals(payload.get("batchId"))
                        && "gift_001".equals(payload.get("giftId"))
                        && "coupon_family_center_001".equals(payload.get("couponTemplateId"))
        ))).thenReturn(ApiResponse.ok(Map.of(
                "coupon", Map.of(
                        "couponNo", "CP202606290001",
                        "templateNo", "coupon_family_center_001"
                )
        )));

        ApiResponse<Map<String, Object>> response = controller.claim(
                user,
                "claim_activity_001",
                Map.of(
                        "claimMode", "singleGift",
                        "giftId", "gift_001",
                        "idempotentKey", "mp-key-001"
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().get("claimedGiftItems")).asList().singleElement()
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("giftId", "gift_001")
                .containsEntry("giftObjectId", "batch_family_center_001")
                .containsEntry("batchId", "batch_family_center_001")
                .containsEntry("issueBatchId", "batch_family_center_001")
                .containsEntry("couponTemplateId", "coupon_family_center_001")
                .containsEntry("templateNo", "coupon_family_center_001");
        verify(promotionClient, times(1)).claimCoupon(argThat(payload -> "coupon_family_center_001".equals(payload.get("templateNo"))));
    }

    @Test
    void claimShouldRejectWhenMemberLoggedOut() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffFreeClaimActivityController controller = new BffFreeClaimActivityController(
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
        when(authService.isMemberLoggedOut(user)).thenReturn(true);

        ApiResponse<Map<String, Object>> response = controller.claim(
                user,
                "claim_activity_001",
                Map.of("idempotentKey", "mp-key-001")
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("BFF_MEMBER_LOGGED_OUT");
        verify(promotionClient, never()).freeClaimActivity(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()
        );
        verify(promotionClient, never()).claimCoupon(org.mockito.ArgumentMatchers.anyMap());
    }
}
