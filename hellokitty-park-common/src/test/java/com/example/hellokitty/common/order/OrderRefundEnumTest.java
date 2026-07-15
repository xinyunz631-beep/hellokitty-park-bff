package com.example.hellokitty.common.order;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrderRefundEnumTest {

    @Test
    void refundSourcesShouldExposeStableDisplayNames() {
        assertThat(OrderRefundSource.MINI_PROGRAM.displayName()).isEqualTo("小程序退单申请");
        assertThat(OrderRefundSource.ADMIN.displayName()).isEqualTo("后台退单");
        assertThat(OrderRefundSource.ZHIYOUBAO.displayName()).isEqualTo("智游宝退单");
    }

    @Test
    void returnNumShouldTakePriorityOverCancelStatus() {
        ZhiyoubaoCallbackBusinessType callbackType = ZhiyoubaoCallbackBusinessType.resolve(
                1,
                0,
                "cancel"
        );

        assertThat(callbackType).isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_RETURN);
        assertThat(callbackType.displayName()).isEqualTo("智游宝退票回调");
    }

    @Test
    void checkNumShouldResolveVerificationCallback() {
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 1, "check"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_VERIFY);
    }
}
