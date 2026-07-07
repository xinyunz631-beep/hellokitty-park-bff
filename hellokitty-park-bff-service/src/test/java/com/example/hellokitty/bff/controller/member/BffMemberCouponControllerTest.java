package com.example.hellokitty.bff.controller.member;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffMemberCouponControllerTest {

    @Test
    void couponsShouldReturnEmptyAssetsWhenMemberLoggedOut() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffMemberCouponController controller = new BffMemberCouponController(promotionClient, authService);
        AuthenticatedUser user = currentUser();
        when(authService.isMemberLoggedOut(user)).thenReturn(true);

        ApiResponse<Map<String, Object>> response = controller.coupons(user, "TICKET", null, 1, 20);

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("sceneType", "TICKET");
        assertThat(response.data()).containsEntry("status", "AVAILABLE");
        assertThat(response.data()).containsEntry("total", 0);
        assertThat(response.data().get("coupons")).asList().isEmpty();
        assertThat(response.data().get("list")).asList().isEmpty();
        verify(promotionClient, never()).memberCoupons(anyString(), any(), anyString(), anyInt(), anyInt());
    }

    @Test
    void couponDetailShouldReturnLoggedOutFailureWithoutCallingPromotion() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffMemberCouponController controller = new BffMemberCouponController(promotionClient, authService);
        AuthenticatedUser user = currentUser();
        when(authService.isMemberLoggedOut(user)).thenReturn(true);

        ApiResponse<Map<String, Object>> response = controller.coupon(user, "CP-DETAIL-001");

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("BFF_MEMBER_LOGGED_OUT");
        verify(promotionClient, never()).memberCoupon(anyString(), anyString());
    }

    @Test
    void couponDetailShouldUseCurrentTokenUserAndHideUserId() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffMemberCouponController controller = new BffMemberCouponController(promotionClient, authService);
        AuthenticatedUser user = currentUser();
        when(authService.isMemberLoggedOut(user)).thenReturn(false);
        Map<String, Object> coupon = new LinkedHashMap<>();
        coupon.put("couponNo", "CP-DETAIL-001");
        coupon.put("userId", "OPENID-001");
        coupon.put("status", "LOCKED");
        when(promotionClient.memberCoupon("OPENID-001", "CP-DETAIL-001")).thenReturn(ApiResponse.ok(coupon));

        ApiResponse<Map<String, Object>> response = controller.coupon(user, "CP-DETAIL-001");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("couponNo", "CP-DETAIL-001");
        assertThat(response.data()).containsEntry("status", "LOCKED");
        assertThat(response.data()).doesNotContainKey("userId");
        verify(promotionClient).memberCoupon("OPENID-001", "CP-DETAIL-001");
    }

    @Test
    void couponPackagesShouldReturnEmptyPackagesWhenMemberLoggedOut() {
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffMemberCouponController controller = new BffMemberCouponController(promotionClient, authService);
        AuthenticatedUser user = currentUser();
        when(authService.isMemberLoggedOut(user)).thenReturn(true);

        ApiResponse<Map<String, Object>> response = controller.couponPackages(user, "HOTEL");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("sceneType", "HOTEL");
        assertThat(response.data()).containsEntry("total", 0);
        assertThat(response.data().get("packages")).asList().isEmpty();
        assertThat(response.data().get("list")).asList().isEmpty();
        verify(promotionClient, never()).couponPackages(anyString(), any());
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
