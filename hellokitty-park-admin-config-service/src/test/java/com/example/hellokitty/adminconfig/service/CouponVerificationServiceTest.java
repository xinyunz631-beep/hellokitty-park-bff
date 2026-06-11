package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.client.ShendaBillClient;
import com.example.hellokitty.adminconfig.client.ShendaBillUploadRequest;
import com.example.hellokitty.adminconfig.client.ShendaMobileApiResponse;
import com.example.hellokitty.adminconfig.dto.verifier.CouponVerificationResponse;
import com.example.hellokitty.adminconfig.dto.verifier.VerifyCouponRequest;
import com.example.hellokitty.adminconfig.mapper.CouponVerificationMapper;
import com.example.hellokitty.adminconfig.repository.model.CouponVerificationRecord;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CouponVerificationServiceTest {

    private final CouponVerificationMapper mapper = mock(CouponVerificationMapper.class);

    private final ShendaBillClient client = mock(ShendaBillClient.class);

    private final CouponVerificationService service = new CouponVerificationService(mapper, client);

    @Test
    void verifyPersistsSuccessfulCrmCouponAndUploadsShendaBill() {
        when(mapper.findCrmCouponCodeForVerify("CRM-1")).thenReturn(coupon("CRM-1", 500, "issued"));
        when(mapper.insertProcessing(anyString(), eq("CRM-1"), eq("SUNMI-T2"), eq("设备-SUNMI-T2"),
                eq("SUNMI-T2"), any())).thenReturn(1);
        when(mapper.markCrmCouponCodeUsed(eq("REC-CRM-1"), anyString(), eq("SUNMI-T2"), any())).thenReturn(1);
        when(client.uploadBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of("errCode", "0")));
        when(mapper.markSuccess(anyString(), eq("满20减5券"), eq("SUCCESS"), eq("深大券订单上报成功"),
                eq("SHENDA_COUPON_BILL"), anyString(), eq("深大券订单上报成功"), any())).thenReturn(1);
        when(mapper.findByVerificationNo(anyString())).thenAnswer(invocation -> record(
                invocation.getArgument(0),
                "CRM-1",
                "满20减5券",
                "SUCCESS",
                "深大券订单上报成功"
        ));

        CouponVerificationResponse response = service.verify(
                new VerifyCouponRequest(" CRM-1 ", " SUNMI-T2 ")
        );

        assertThat(response.status()).isEqualTo("SUCCESS");
        assertThat(response.couponCode()).isEqualTo("CRM-1");
        assertThat(response.couponName()).isEqualTo("满20减5券");

        ArgumentCaptor<ShendaBillUploadRequest> captor = ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(client).uploadBill(captor.capture());
        Map<String, Object> goods = captor.getValue().goodsInfo().get(0);
        Map<String, Object> pay = captor.getValue().payInfo().get(0);
        assertThat(goods.get("goodsCode")).isEqualTo("CRM-1");
        assertThat(goods.get("discountAmount")).isEqualTo(new BigDecimal("5.00"));
        assertThat(pay.get("discountAmount")).isEqualTo(new BigDecimal("5.00"));
    }

    @Test
    void verifyRejectsAlreadySuccessfulCouponWithoutCallingShenda() {
        when(mapper.findCrmCouponCodeForVerify("USED-1")).thenReturn(coupon("USED-1", 300, "issued"));
        when(mapper.insertProcessing(anyString(), eq("USED-1"), eq("SUNMI-T2"), eq("设备-SUNMI-T2"),
                eq("SUNMI-T2"), any())).thenReturn(0);
        when(mapper.findByCouponCode("USED-1")).thenReturn(record(
                "HX-1",
                "USED-1",
                "满20减3券",
                "SUCCESS",
                "核销成功"
        ));

        assertThatThrownBy(() -> service.verify(new VerifyCouponRequest("USED-1", "SUNMI-T2")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_COUPON_ALREADY_VERIFIED");

        verifyNoInteractions(client);
    }

    @Test
    void verifyRejectsMissingCrmCoupon() {
        when(mapper.findCrmCouponCodeForVerify("MISSING-1")).thenReturn(null);

        assertThatThrownBy(() -> service.verify(new VerifyCouponRequest("MISSING-1", "SUNMI-T2")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_COUPON_NOT_FOUND");

        verifyNoInteractions(client);
    }

    @Test
    void verifyKeepsLocalSuccessWhenShendaUploadFails() {
        when(mapper.findCrmCouponCodeForVerify("CRM-2")).thenReturn(coupon("CRM-2", 1200, "issued"));
        when(mapper.insertProcessing(anyString(), eq("CRM-2"), eq("SUNMI-T2"), eq("设备-SUNMI-T2"),
                eq("SUNMI-T2"), any())).thenReturn(1);
        when(mapper.markCrmCouponCodeUsed(eq("REC-CRM-2"), anyString(), eq("SUNMI-T2"), any())).thenReturn(1);
        when(client.uploadBill(any())).thenThrow(new BizException("ADMIN_COUPON_SHENDA_UNAVAILABLE",
                "深大单据服务暂不可用"));
        when(mapper.markSuccess(anyString(), eq("满20减5券"), eq("PENDING_COMPENSATION"),
                eq("深大券订单待补偿：深大单据服务暂不可用"), eq("SHENDA_COUPON_BILL"),
                anyString(), eq("深大券订单待补偿：深大单据服务暂不可用"), any())).thenReturn(1);
        when(mapper.findByVerificationNo(anyString())).thenAnswer(invocation -> record(
                invocation.getArgument(0),
                "CRM-2",
                "满20减5券",
                "SUCCESS",
                "深大券订单待补偿：深大单据服务暂不可用"
        ));

        CouponVerificationResponse response = service.verify(new VerifyCouponRequest("CRM-2", "SUNMI-T2"));

        assertThat(response.status()).isEqualTo("SUCCESS");
        assertThat(response.message()).contains("深大券订单待补偿");
    }

    private CouponVerificationMapper.CrmCouponCodeRow coupon(String couponNo, long amountCent, String status) {
        return new CouponVerificationMapper.CrmCouponCodeRow(
                "REC-" + couponNo,
                couponNo,
                "满20减5券",
                "CASH",
                amountCent,
                status,
                "{}"
        );
    }

    private CouponVerificationRecord record(
            String verificationNo,
            String couponCode,
            String couponName,
            String status,
            String message
    ) {
        return new CouponVerificationRecord(
                verificationNo,
                couponCode,
                couponName,
                status,
                "SUNMI-T2",
                "设备-SUNMI-T2",
                "SUNMI-T2",
                "",
                "",
                "",
                "",
                message,
                OffsetDateTime.now()
        );
    }
}
