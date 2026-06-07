package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.client.ZhiyoubaoVerificationClient;
import com.example.hellokitty.adminconfig.client.ZhiyoubaoVerificationResult;
import com.example.hellokitty.adminconfig.dto.verifier.CouponVerificationResponse;
import com.example.hellokitty.adminconfig.dto.verifier.VerifyCouponRequest;
import com.example.hellokitty.adminconfig.mapper.CouponVerificationMapper;
import com.example.hellokitty.adminconfig.repository.model.CouponVerificationRecord;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CouponVerificationServiceTest {

    private final CouponVerificationMapper mapper = mock(CouponVerificationMapper.class);

    private final ZhiyoubaoVerificationClient client = mock(ZhiyoubaoVerificationClient.class);

    private final CouponVerificationService service = new CouponVerificationService(mapper, client);

    private final AdminConsoleUser user = new AdminConsoleUser(
            "ACC-1",
            "operator",
            "核销员",
            "token-id",
            Instant.now().plusSeconds(600),
            false
    );

    @Test
    void verifyPersistsSuccessfulZhiyoubaoResult() {
        when(mapper.insertProcessing(anyString(), eq("Ticket-AbC"), eq("ACC-1"), eq("核销员"),
                eq("SUNMI-T2"), any())).thenReturn(1);
        when(client.verify("Ticket-AbC", "SUNMI-T2")).thenReturn(new ZhiyoubaoVerificationResult(
                "VERIFY_REQ",
                "0",
                "核销成功",
                "<response/>",
                Map.of("ticketName", "乐园门票", "orderCode", "ZYB-1")
        ));
        when(mapper.markSuccess(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), any())).thenReturn(1);
        when(mapper.findByVerificationNo(anyString())).thenAnswer(invocation -> new CouponVerificationRecord(
                invocation.getArgument(0),
                "Ticket-AbC",
                "乐园门票",
                "SUCCESS",
                "ACC-1",
                "核销员",
                "SUNMI-T2",
                "0",
                "核销成功",
                "VERIFY_REQ",
                "ZYB-1",
                "核销成功",
                OffsetDateTime.now()
        ));

        CouponVerificationResponse response = service.verify(
                new VerifyCouponRequest(" Ticket-AbC ", " SUNMI-T2 "),
                user
        );

        assertThat(response.status()).isEqualTo("SUCCESS");
        assertThat(response.couponCode()).isEqualTo("Ticket-AbC");
        verify(client).verify("Ticket-AbC", "SUNMI-T2");
    }

    @Test
    void verifyRejectsAlreadySuccessfulCouponWithoutCallingVendor() {
        when(mapper.insertProcessing(anyString(), eq("USED-1"), eq("ACC-1"), eq("核销员"),
                eq("SUNMI-T2"), any())).thenReturn(0);
        when(mapper.findByCouponCode("USED-1")).thenReturn(record("USED-1", "SUCCESS"));

        assertThatThrownBy(() -> service.verify(new VerifyCouponRequest("USED-1", "SUNMI-T2"), user))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_COUPON_ALREADY_VERIFIED");
    }

    @Test
    void verifyPersistsVendorRejection() {
        when(mapper.insertProcessing(anyString(), eq("INVALID-1"), eq("ACC-1"), eq("核销员"),
                eq("SUNMI-T2"), any())).thenReturn(1);
        when(client.verify("INVALID-1", "SUNMI-T2")).thenReturn(new ZhiyoubaoVerificationResult(
                "VERIFY_REQ",
                "1001",
                "电子码无效",
                "<response/>",
                Map.of()
        ));

        assertThatThrownBy(() -> service.verify(new VerifyCouponRequest("INVALID-1", "SUNMI-T2"), user))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_COUPON_VERIFICATION_REJECTED");

        verify(mapper).markFailed(anyString(), eq("1001"), eq("电子码无效"),
                eq("VERIFY_REQ"), eq("电子码无效"), any());
    }

    private CouponVerificationRecord record(String couponCode, String status) {
        return new CouponVerificationRecord(
                "HX-1",
                couponCode,
                "智游宝电子券",
                status,
                "ACC-1",
                "核销员",
                "SUNMI-T2",
                "",
                "",
                "",
                "",
                "",
                OffsetDateTime.now()
        );
    }
}
