package com.example.hellokitty.common.order;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ZhiyoubaoCallbackBusinessTypeTest {

    @Test
    void resolveShouldNotTreatUnCheckOrWaitUseAsVerify() {
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 0, "un_check"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.STATUS_SYNC);
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 0, "WAIT_USE"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.STATUS_SYNC);
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 0, "checking"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.STATUS_SYNC);
    }

    @Test
    void resolveShouldTreatUsedProgressAsVerify() {
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 1, "un_check"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_VERIFY);
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 0, "CHECKED"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_VERIFY);
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 0, "USED"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_VERIFY);
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 0, "SUCCESS"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_VERIFY);
    }

    @Test
    void resolveShouldTreatReturnProgressAsReturn() {
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(1, 0, "un_check"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_RETURN);
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(0, 0, "RETREAT_SUCCESS"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_RETURN);
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(1, 0, "RETREAT_SUCCESS", "success"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_RETURN);
    }

    @Test
    void resolveShouldNotTreatAuditFailureAsReturn() {
        assertThat(ZhiyoubaoCallbackBusinessType.resolve(1, 0, "AUDIT_FAILURE", "failure"))
                .isEqualTo(ZhiyoubaoCallbackBusinessType.STATUS_SYNC);
        assertThat(ZhiyoubaoCallbackBusinessType.auditRejected("AUDIT_FAILURE", "failure")).isTrue();
    }
}
