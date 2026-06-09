package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.AftersaleRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.LogisticsRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.ReviewRow;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderAdminRepositoryTest {

    private final OrderAdminMapper mapper = mock(OrderAdminMapper.class);

    private final OrderAdminRepository repository = new OrderAdminRepository(
            mapper,
            new ObjectMapper()
    );

    @Test
    void orderMapsRefundSnapshotAndAmount() {
        when(mapper.findOrderByIdentity("ORD-REF")).thenReturn(orderRow(
                "REFUNDING",
                "refunding",
                "refunding",
                "PROCESSING",
                8800L,
                "RF-1",
                "PAY-RF-1"
        ));
        when(mapper.findOrderItems("ORD-1")).thenReturn(List.of());

        Map<String, Object> response = repository.order("ORD-REF");

        @SuppressWarnings("unchecked")
        Map<String, Object> amount = (Map<String, Object>) response.get("amount");
        @SuppressWarnings("unchecked")
        Map<String, Object> paymentSnapshot = (Map<String, Object>) response.get("paymentSnapshot");
        @SuppressWarnings("unchecked")
        List<String> riskFlags = (List<String>) response.get("riskFlags");
        assertThat(response.get("orderStatus")).isEqualTo("refunding");
        assertThat(response.get("paymentStatus")).isEqualTo("refunding");
        assertThat(amount.get("paidAmount")).isEqualTo(10000L);
        assertThat(amount.get("refundAmount")).isEqualTo(8800L);
        assertThat(paymentSnapshot.get("paymentNo")).isEqualTo("PAY-1");
        assertThat(paymentSnapshot.get("refundNo")).isEqualTo("PAY-RF-1");
        assertThat(paymentSnapshot.get("refundChannel")).isEqualTo("微信支付");
        assertThat(paymentSnapshot.get("refundStatus")).isEqualTo("processing");
        assertThat(riskFlags).contains("退款中");
    }

    @Test
    void auditAftersaleRejectsAmountOverflow() {
        when(mapper.findAftersaleByIdentity("AS-1")).thenReturn(aftersaleRow(
                "{\"requestedAmount\":100,\"requestedQuantity\":1}"
        ));

        assertThatThrownBy(() -> repository.auditAftersale("AS-1", Map.of(
                "aftersaleStatus", "approved",
                "approvedAmount", 200,
                "approvedQuantity", 1,
                "remark", "同意退款"
        )))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_AMOUNT_INVALID");

        verify(mapper, never()).updateAftersale(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void updateLogisticsRequiresExceptionReason() {
        when(mapper.findLogisticsByIdentity("LOG-1")).thenReturn(logisticsRow("pendingShipment", "待发货", "{}"));

        assertThatThrownBy(() -> repository.updateLogistics("LOG-1", Map.of(
                "companyName", "顺丰速运",
                "trackingNumber", "SF202606090001",
                "logisticsStatus", "exception",
                "remark", "物流异常"
        )))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_LOGISTICS_EXCEPTION_REASON_REQUIRED");

        verify(mapper, never()).updateLogistics(anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void updateLogisticsPersistsTrackingNumberAndGeneratedStatusText() {
        when(mapper.findLogisticsByIdentity("LOG-1"))
                .thenReturn(logisticsRow("pendingShipment", "待发货", "{}"))
                .thenReturn(logisticsRow("inTransit", "运输中", "{\"trackingNumber\":\"SF202606090001\"}"));
        when(mapper.updateLogistics(eq("LOG-1"), eq("inTransit"), eq("运输中"), eq("SF202606090001"),
                anyString(), eq("当前用户"), any())).thenReturn(1);

        Map<String, Object> response = repository.updateLogistics("LOG-1", Map.of(
                "companyName", "顺丰速运",
                "trackingNumber", "SF202606090001",
                "logisticsStatus", "inTransit",
                "statusText", "错误前端文案",
                "remark", "更新物流"
        ));

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateLogistics(eq("LOG-1"), eq("inTransit"), eq("运输中"), eq("SF202606090001"),
                payloadCaptor.capture(), eq("当前用户"), any());
        assertThat(payloadCaptor.getValue()).contains("\"trackingNumber\":\"SF202606090001\"");
        assertThat(payloadCaptor.getValue()).contains("\"statusText\":\"运输中\"");
        assertThat(response.get("statusText")).isEqualTo("运输中");
    }

    @Test
    void updateReviewRequiresBlockedReason() {
        when(mapper.findReviewByIdentity("RV-1")).thenReturn(reviewRow("pendingReview", "{}"));

        assertThatThrownBy(() -> repository.updateReview("RV-1", Map.of("reviewStatus", "blocked")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_ORDER_REVIEW_BLOCK_REASON_REQUIRED");

        verify(mapper, never()).updateReview(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void updateReviewVisibleClearsBlockedReason() {
        when(mapper.findReviewByIdentity("RV-1"))
                .thenReturn(reviewRow("blocked", "{\"blockedReason\":\"历史屏蔽\"}"))
                .thenReturn(reviewRow("visible", "{}"));
        when(mapper.updateReview(eq("RV-1"), eq("visible"), anyString(), eq("当前用户"), any())).thenReturn(1);

        repository.updateReview("RV-1", Map.of("reviewStatus", "visible"));

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateReview(eq("RV-1"), eq("visible"), payloadCaptor.capture(), eq("当前用户"), any());
        assertThat(payloadCaptor.getValue()).doesNotContain("blockedReason");
    }

    private OrderRow orderRow(
            String orderStatus,
            String frontendOrderStatus,
            String paymentStatus,
            String refundStatus,
            long refundAmountCent,
            String refundNo,
            String payRefundNo
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        return new OrderRow(
                "1",
                "ORD-1",
                "member-openid-001",
                "MALL",
                "mall",
                orderStatus,
                frontendOrderStatus,
                paymentStatus,
                "shipping",
                "WECHAT",
                "PAY-1",
                refundStatus,
                refundAmountCent,
                refundNo,
                payRefundNo,
                "WECHAT",
                "miniProgram",
                12000L,
                0L,
                2000L,
                0L,
                10000L,
                null,
                null,
                "[]",
                "{}",
                "张三",
                "13800138000",
                "退款中",
                now.minusDays(1),
                now,
                now.minusHours(23),
                null
        );
    }

    private AftersaleRow aftersaleRow(String payload) {
        return new AftersaleRow(
                "AS-1",
                "ORD-1",
                "hotel",
                "refund",
                "pendingReview",
                payload,
                "客服运营",
                OffsetDateTime.now()
        );
    }

    private LogisticsRow logisticsRow(String status, String statusText, String payload) {
        return new LogisticsRow(
                "LOG-1",
                "ORD-1",
                "mall",
                status,
                statusText,
                payload,
                "仓配运营",
                OffsetDateTime.now()
        );
    }

    private ReviewRow reviewRow(String status, String payload) {
        return new ReviewRow(
                "RV-1",
                "ORD-1",
                "ITEM-1",
                "ticket",
                status,
                payload,
                "客服运营",
                OffsetDateTime.now()
        );
    }
}
