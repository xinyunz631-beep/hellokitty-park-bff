package com.example.hellokitty.promotion.controller;

import com.example.hellokitty.promotion.service.PromotionService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PromotionControllerTest {

    @Test
    void memberCouponShouldReturnStableNotFoundCodeWhenCouponIsInvisible() {
        PromotionService promotionService = mock(PromotionService.class);
        PromotionController controller = new PromotionController(promotionService);
        when(promotionService.memberCoupon("USER-DETAIL", "CP-MISSING")).thenReturn(null);

        var response = controller.memberCoupon("USER-DETAIL", "CP-MISSING");

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("BFF_MEMBER_COUPON_NOT_FOUND");
        assertThat(response.message()).contains("优惠券");
    }
}
