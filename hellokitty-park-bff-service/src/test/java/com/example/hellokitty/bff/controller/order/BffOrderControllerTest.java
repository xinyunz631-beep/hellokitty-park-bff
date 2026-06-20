package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.order.OrderPaymentRequest;
import com.example.hellokitty.common.order.OrderPaymentStartedRequest;
import com.example.hellokitty.common.order.OrderView;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffOrderControllerTest {

    @Test
    void payShouldKeepRuntimeAppIdCase() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-06-20T15:00:00Z")
        );
        OrderView pendingOrder = new OrderView(
                "TKT20260620150000ABCDEF01",
                "external-user-1",
                "TICKET",
                "PENDING_PAYMENT",
                "WECHAT",
                "WECHAT",
                6800L,
                0L,
                0L,
                0L,
                6800L,
                "quote-1",
                "promotion-1",
                "张三",
                "13800000000",
                null,
                Map.of(),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00")
        );
        OrderView payingOrder = new OrderView(
                "TKT20260620150000ABCDEF01",
                "external-user-1",
                "TICKET",
                "PAYING",
                "WECHAT",
                "WECHAT",
                6800L,
                0L,
                0L,
                0L,
                6800L,
                "quote-1",
                "promotion-1",
                "张三",
                "13800000000",
                null,
                Map.of(),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:00:01+08:00")
        );

        when(orderClient.detail("TKT20260620150000ABCDEF01", "external-user-1"))
                .thenReturn(ApiResponse.ok(pendingOrder));
        when(payClient.prepay(any()))
                .thenReturn(ApiResponse.ok(Map.of("payNo", "PAY20260620150000ABCDEF01")));
        when(orderClient.paymentStarted(
                eq("TKT20260620150000ABCDEF01"),
                eq("external-user-1"),
                any(OrderPaymentStartedRequest.class)
        )).thenReturn(ApiResponse.ok(payingOrder));

        ApiResponse<BffOrderController.BffOrderPaymentResponse> response = controller.pay(
                user,
                "TKT20260620150000ABCDEF01",
                new OrderPaymentRequest("wechat", "wx72b9e08ce45d3e79")
        );

        assertThat(response.success()).isTrue();
        verify(payClient).prepay(argThat(payload ->
                "wx72b9e08ce45d3e79".equals(payload.get("appId"))
                        && "WECHAT".equals(payload.get("channel"))
        ));
    }
}
