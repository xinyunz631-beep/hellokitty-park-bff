package com.example.hellokitty.pay.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.hellokitty.pay.config.PayProperties;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentRefundRecord;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.domain.PaymentStatus;
import com.example.hellokitty.pay.dto.RefundRequest;
import com.example.hellokitty.pay.dto.RefundResponse;
import com.example.hellokitty.pay.mapper.PaymentRefundMapper;
import com.example.hellokitty.pay.mapper.PaymentRecordMapper;
import com.example.hellokitty.pay.mq.OrderPaymentPublisher;
import com.example.hellokitty.pay.provider.PaymentProvider;
import com.example.hellokitty.pay.provider.PaymentProviderRouter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PayServiceTest {

    @Test
    void refundShouldReuseSuccessfulRefundWhenSamePaymentAlreadyRefunded() {
        PaymentRecordMapper paymentRecordMapper = mock(PaymentRecordMapper.class);
        PaymentRefundMapper paymentRefundMapper = mock(PaymentRefundMapper.class);
        PaymentProviderRouter providerRouter = mock(PaymentProviderRouter.class);
        PayService service = new PayService(
                paymentRecordMapper,
                paymentRefundMapper,
                providerRouter,
                mock(OrderPaymentPublisher.class),
                mock(PaymentOperationLogService.class),
                new PayProperties(),
                JsonMapper.builder().findAndAddModules().build()
        );
        PaymentRecord payment = paymentRecord();
        PaymentRefundRecord existedRefund = successfulRefund();
        when(paymentRefundMapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(paymentRecordMapper.selectOne(any(Wrapper.class))).thenReturn(payment);
        when(paymentRefundMapper.selectList(any(Wrapper.class))).thenReturn(List.of(existedRefund));

        RefundResponse response = service.refund(new RefundRequest(
                "RF202607111900000001NEW",
                payment.getOrderNo(),
                payment.getPayNo(),
                18000,
                "同意"
        ));

        assertThat(response.payRefundNo()).isEqualTo(existedRefund.getPayRefundNo());
        assertThat(response.refundNo()).isEqualTo(existedRefund.getRefundNo());
        assertThat(response.refundStatus()).isEqualTo("SUCCESS");
        assertThat(response.rawPayload()).containsEntry("duplicated", true);
        verify(providerRouter, never()).get(payment.getChannel());
        verify(paymentRefundMapper, never()).insert(any(PaymentRefundRecord.class));
    }

    @Test
    void refundShouldRouteHotelPaymentWithHotelSceneType() {
        PaymentRecordMapper paymentRecordMapper = mock(PaymentRecordMapper.class);
        PaymentRefundMapper paymentRefundMapper = mock(PaymentRefundMapper.class);
        PaymentProviderRouter providerRouter = mock(PaymentProviderRouter.class);
        PaymentProvider provider = mock(PaymentProvider.class);
        PayService service = new PayService(
                paymentRecordMapper,
                paymentRefundMapper,
                providerRouter,
                mock(OrderPaymentPublisher.class),
                mock(PaymentOperationLogService.class),
                new PayProperties(),
                JsonMapper.builder().findAndAddModules().build()
        );
        PaymentRecord payment = hotelPaymentRecord();
        RefundRequest request = new RefundRequest(
                "RF202607161300000001HKP",
                payment.getOrderNo(),
                payment.getPayNo(),
                79900,
                "酒店订单退款"
        );
        when(paymentRefundMapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(paymentRecordMapper.selectOne(any(Wrapper.class))).thenReturn(payment);
        when(paymentRefundMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(providerRouter.get(PaymentChannel.WECHAT)).thenReturn(provider);
        when(provider.refund(any(PaymentRecord.class), eq(request)))
                .thenThrow(new IllegalStateException("HKP_REFUND_ROUTE_PROBE"));

        assertThatThrownBy(() -> service.refund(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("HKP_REFUND_ROUTE_PROBE");

        ArgumentCaptor<PaymentRecord> paymentCaptor = ArgumentCaptor.forClass(PaymentRecord.class);
        verify(provider).refund(paymentCaptor.capture(), eq(request));
        assertThat(paymentCaptor.getValue().getSceneType()).isEqualTo("HOTEL");
    }

    private PaymentRecord paymentRecord() {
        PaymentRecord payment = new PaymentRecord();
        payment.setPayNo("PAY2026071116131641bcbe616316");
        payment.setOrderNo("TKT2026071116131648385222B");
        payment.setChannel(PaymentChannel.WECHAT);
        payment.setStatus(PaymentStatus.PAID);
        payment.setAmountCent(18000L);
        payment.setCurrency("CNY");
        return payment;
    }

    private PaymentRecord hotelPaymentRecord() {
        PaymentRecord payment = new PaymentRecord();
        payment.setPayNo("PAY20260716130000HKP001");
        payment.setOrderNo("HTL20260716130000HKP001");
        payment.setChannel(PaymentChannel.WECHAT);
        payment.setStatus(PaymentStatus.PAID);
        payment.setAmountCent(79900L);
        payment.setCurrency("CNY");
        payment.setRequestPayload("{\"sceneType\":\"HOTEL\"}");
        return payment;
    }

    private PaymentRefundRecord successfulRefund() {
        PaymentRefundRecord refund = new PaymentRefundRecord();
        refund.setPayRefundNo("PFR20260711183614528d815c3ae6");
        refund.setRefundNo("RF2026071118361308985222C");
        refund.setPayNo("PAY2026071116131641bcbe616316");
        refund.setOrderNo("TKT2026071116131648385222B");
        refund.setChannel(PaymentChannel.WECHAT);
        refund.setAmountCent(18000L);
        refund.setCurrency("CNY");
        refund.setRefundStatus("SUCCESS");
        refund.setReason("同意");
        refund.setRefundedAt(OffsetDateTime.parse("2026-07-11T18:36:18+08:00"));
        return refund;
    }
}
