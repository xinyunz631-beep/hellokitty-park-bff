package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleListData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleProgressData;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderView;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffOrderAftersaleServiceTest {

    @Test
    void listShouldUseOrderCenterAftersaleStatusScopeAcrossScenes() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = new BffOrderAftersaleService(orderClient);
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-06-22T08:00:00Z")
        );
        OrderView refundedTicket = buildOrder(
                "TKT20260622160000ABCDEF01",
                "TICKET",
                "REFUNDED",
                OffsetDateTime.parse("2026-06-22T16:00:00+08:00")
        );
        OrderView canceledHotel = buildOrder(
                "HTL20260622155900ABCDEF01",
                "HOTEL",
                "CANCELED",
                OffsetDateTime.parse("2026-06-22T15:59:00+08:00")
        );
        OrderView closedMall = buildOrder(
                "MAL20260622155800ABCDEF01",
                "MALL",
                "CLOSED",
                OffsetDateTime.parse("2026-06-22T15:58:00+08:00")
        );
        OrderView refundingMall = buildOrder(
                "MAL20260622155700ABCDEF01",
                "MALL",
                "REFUNDING",
                OffsetDateTime.parse("2026-06-22T15:57:00+08:00")
        );
        OrderView pendingReceiveMall = buildOrder(
                "MAL20260622155600ABCDEF01",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-06-22T15:56:00+08:00")
        );

        when(orderClient.list("external-user-1", "TICKET", 1, 100))
                .thenReturn(ApiResponse.ok(new OrderPageResult<>(1, List.of(refundedTicket), 1, 100)));
        when(orderClient.list("external-user-1", "MALL", 1, 100))
                .thenReturn(ApiResponse.ok(new OrderPageResult<>(3, List.of(closedMall, refundingMall, pendingReceiveMall), 1, 100)));
        when(orderClient.list("external-user-1", "HOTEL", 1, 100))
                .thenReturn(ApiResponse.ok(new OrderPageResult<>(1, List.of(canceledHotel), 1, 100)));

        AftersaleListData data = service.list(user);

        assertThat(data.records()).extracting(BffOrderAftersaleRecords.AftersaleRecordData::id)
                .containsExactly(
                        "TKT20260622160000ABCDEF01",
                        "HTL20260622155900ABCDEF01",
                        "MAL20260622155800ABCDEF01",
                        "MAL20260622155700ABCDEF01"
                );
        assertThat(data.records()).extracting(BffOrderAftersaleRecords.AftersaleRecordData::tabKey)
                .containsExactly("refund", "refund", "refund", "processing");
        assertThat(data.tabs()).extracting(BffOrderAftersaleRecords.FilterTab::key)
                .containsExactly("all", "processing", "refund");
        assertThat(data.tabs()).extracting(BffOrderAftersaleRecords.FilterTab::count)
                .containsExactly(4, 1, 3);
        verify(orderClient).list("external-user-1", "TICKET", 1, 100);
        verify(orderClient).list("external-user-1", "MALL", 1, 100);
        verify(orderClient).list("external-user-1", "HOTEL", 1, 100);
    }

    @Test
    void progressShouldDisplayTerminalNonMallAftersaleOrder() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = new BffOrderAftersaleService(orderClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView canceledHotel = buildOrder(
                "HTL20260622155900ABCDEF01",
                "HOTEL",
                "CANCELED",
                OffsetDateTime.parse("2026-06-22T15:59:00+08:00")
        );
        when(orderClient.detail("HTL20260622155900ABCDEF01", "external-user-1"))
                .thenReturn(ApiResponse.ok(canceledHotel));

        AftersaleProgressData data = service.progress(user, "HTL20260622155900ABCDEF01", null, null);

        assertThat(data.statusText()).isEqualTo("已取消");
        assertThat(data.progress()).extracting(BffOrderAftersaleRecords.AftersaleProgressStepData::title)
                .contains("订单已终止");
        verify(orderClient).detail("HTL20260622155900ABCDEF01", "external-user-1");
    }

    @Test
    void progressShouldPreferThirdPartyFailureReasonOverSubmitReason() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = new BffOrderAftersaleService(orderClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView failedTicketRefund = new OrderView(
                "TKT20260624162713B9581520",
                "external-user-1",
                "TICKET",
                "REFUNDED",
                "WECHAT",
                "MINI_PROGRAM",
                1L,
                0L,
                0L,
                0L,
                1L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "refunded",
                List.of(),
                "张三",
                "13800000000",
                null,
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "refundNo", "RF20260624162726750C5AFF",
                        "aftersaleFailureReason", "下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票"
                ),
                List.of(new OrderItemView(
                        "1",
                        "11150",
                        "TICKET",
                        "六月当日成人票（2026）",
                        "category-1",
                        "brand-1",
                        1L,
                        1,
                        1L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/ng/demo.jpg")
                )),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-06-24T16:27:13+08:00"),
                OffsetDateTime.parse("2026-06-24T16:57:13+08:00"),
                OffsetDateTime.parse("2026-06-24T16:27:13+08:00"),
                OffsetDateTime.parse("2026-06-24T16:27:27+08:00")
        );
        when(orderClient.detail("TKT20260624162713B9581520", "external-user-1"))
                .thenReturn(ApiResponse.ok(failedTicketRefund));

        AftersaleProgressData data = service.progress(
                user,
                "TKT20260624162713B9581520",
                null,
                "用户在小程序提交退款申请"
        );

        assertThat(data.reasonText()).isEqualTo("下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票");
        assertThat(data.progress().getFirst().detailText())
                .isEqualTo("失败原因：下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票");
        verify(orderClient).detail("TKT20260624162713B9581520", "external-user-1");
    }

    @Test
    void progressShouldFallbackToTicketVoucherRawFailureReasonWhenContextMissing() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = new BffOrderAftersaleService(orderClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView failedTicketRefund = new OrderView(
                "TKT2026062419294733697586",
                "external-user-1",
                "TICKET",
                "REFUNDED",
                "WECHAT",
                "MINI_PROGRAM",
                1L,
                0L,
                0L,
                0L,
                1L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "refunded",
                List.of(),
                "张三",
                "13800000000",
                null,
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "refundNo", "RF20260624192959B8ABFC75"
                ),
                List.of(new OrderItemView(
                        "1",
                        "11150",
                        "TICKET",
                        "六月当日成人票（2026）",
                        "category-1",
                        "brand-1",
                        1L,
                        1,
                        1L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/ng/demo.jpg")
                )),
                List.of(Map.of(
                        "source", "ZHIYOUBAO",
                        "ticketStatus", "FAILED",
                        "rawFields", Map.of(
                                "description", "下单失败：下单失败：非法的身份证号:430281200103037882",
                                "transactionName", "SEND_CODE_RES"
                        )
                )),
                List.of(),
                OffsetDateTime.parse("2026-06-24T19:29:58+08:00"),
                OffsetDateTime.parse("2026-06-24T19:59:47+08:00"),
                OffsetDateTime.parse("2026-06-24T19:29:47+08:00"),
                OffsetDateTime.parse("2026-06-24T19:29:59+08:00")
        );
        when(orderClient.detail("TKT2026062419294733697586", "external-user-1"))
                .thenReturn(ApiResponse.ok(failedTicketRefund));

        AftersaleProgressData data = service.progress(
                user,
                "TKT2026062419294733697586",
                null,
                "用户在小程序提交退款申请"
        );

        assertThat(data.reasonText()).isEqualTo("下单失败：非法的身份证号:430281200103037882");
        assertThat(data.progress().getFirst().detailText())
                .isEqualTo("失败原因：下单失败：非法的身份证号:430281200103037882");
        verify(orderClient).detail("TKT2026062419294733697586", "external-user-1");
    }

    private AuthenticatedUser authenticatedUser() {
        return new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-06-22T08:00:00Z")
        );
    }

    private OrderView buildOrder(String orderNo, String sceneType, String orderStatus, OffsetDateTime time) {
        return new OrderView(
                orderNo,
                "external-user-1",
                sceneType,
                orderStatus,
                "WECHAT",
                "WECHAT",
                100L,
                0L,
                0L,
                0L,
                100L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "paid",
                List.of(),
                "张三",
                "13800000000",
                null,
                Map.of("merchantName", "Hello Kitty Park"),
                List.of(new OrderItemView(
                        "1",
                        orderNo + "-ITEM",
                        sceneType,
                        sceneType + " 商品",
                        "category-1",
                        "brand-1",
                        100L,
                        1,
                        100L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/ng/demo.jpg")
                )),
                List.of(),
                List.of(),
                time.minusMinutes(5),
                time.plusMinutes(25),
                time.minusMinutes(10),
                time
        );
    }
}
