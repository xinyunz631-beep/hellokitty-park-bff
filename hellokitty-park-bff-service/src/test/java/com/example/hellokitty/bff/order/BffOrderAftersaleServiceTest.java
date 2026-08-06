package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleListData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleProgressData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleSubmitRequest;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderView;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffOrderAftersaleServiceTest {

    @Test
    void listShouldUseOrderCenterAftersaleStatusScopeAcrossScenes() {
        OrderClient orderClient = mock(OrderClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderAftersaleService service = service(orderClient, memberClient);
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

        when(memberClient.findProfile(new CrmMemberIdentity("WECHAT", "wx72b9e08ce45d3e79", "external-user-1")))
                .thenReturn(ApiResponse.ok(profile("1260701000000261", "13451896732")));
        when(orderClient.listForScope(
                "external-user-1",
                "1260701000000261",
                "13451896732",
                "",
                true,
                "ALL",
                "aftersale",
                null,
                null,
                1,
                100
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(
                5,
                List.of(refundedTicket, canceledHotel, closedMall, refundingMall, pendingReceiveMall),
                1,
                100
        )));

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
        verify(memberClient).findProfile(new CrmMemberIdentity("WECHAT", "wx72b9e08ce45d3e79", "external-user-1"));
        verify(orderClient).listForScope(
                "external-user-1",
                "1260701000000261",
                "13451896732",
                "",
                true,
                "ALL",
                "aftersale",
                null,
                null,
                1,
                100
        );
    }

    @Test
    void progressShouldDisplayTerminalNonMallAftersaleOrder() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient);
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
    void progressShouldUseMemberScopeForLegacyOpenIdOrder() {
        OrderClient orderClient = mock(OrderClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderAftersaleService service = service(orderClient, memberClient);
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "current-openid",
                "wx3db156506a4975a5",
                "token-1",
                Instant.parse("2026-07-08T05:00:00Z")
        );
        OrderView refundedTicket = buildOrder(
                "TKT2026070122560114585222F",
                "TICKET",
                "REFUNDED",
                OffsetDateTime.parse("2026-07-01T22:56:01+08:00")
        );

        when(memberClient.findProfile(new CrmMemberIdentity("WECHAT", "wx3db156506a4975a5", "current-openid")))
                .thenReturn(ApiResponse.ok(profile("1260701000000261", "13451896732")));
        when(orderClient.detailForScope(
                "TKT2026070122560114585222F",
                "current-openid",
                "1260701000000261",
                "13451896732",
                "",
                true
        )).thenReturn(ApiResponse.ok(refundedTicket));

        AftersaleProgressData data = service.progress(user, "TKT2026070122560114585222F", null, null);

        assertThat(data.statusText()).isEqualTo("已退款");
        verify(memberClient).findProfile(new CrmMemberIdentity("WECHAT", "wx3db156506a4975a5", "current-openid"));
        verify(orderClient).detailForScope(
                "TKT2026070122560114585222F",
                "current-openid",
                "1260701000000261",
                "13451896732",
                "",
                true
        );
    }

    @Test
    void listShouldPreferRefundedTerminalStatusOverApprovedAftersaleContext() {
        OrderClient orderClient = mock(OrderClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderAftersaleService service = service(orderClient, memberClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView refundedTicket = buildOrder(
                "TKT202607151220093639J222Q",
                "TICKET",
                "REFUNDED",
                OffsetDateTime.parse("2026-07-15T12:21:02+08:00"),
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "aftersaleStatus", "approved",
                        "payRefundStatus", "SUCCESS"
                )
        );

        when(memberClient.findProfile(new CrmMemberIdentity("WECHAT", "wx72b9e08ce45d3e79", "external-user-1")))
                .thenReturn(ApiResponse.ok(profile("1260701000000261", "13451896732")));
        when(orderClient.listForScope(
                "external-user-1",
                "1260701000000261",
                "13451896732",
                "",
                true,
                "ALL",
                "aftersale",
                null,
                null,
                1,
                100
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(
                1,
                List.of(refundedTicket),
                1,
                100
        )));

        AftersaleListData data = service.list(user);

        assertThat(data.records()).singleElement()
                .satisfies(record -> {
                    assertThat(record.statusText()).isEqualTo("已退款");
                    assertThat(record.tabKey()).isEqualTo("refund");
                });
        assertThat(data.tabs()).extracting(BffOrderAftersaleRecords.FilterTab::key)
                .containsExactly("all", "processing", "refund");
        assertThat(data.tabs()).extracting(BffOrderAftersaleRecords.FilterTab::count)
                .containsExactly(1, 0, 1);
    }

    @Test
    void progressShouldPreferThirdPartyFailureReasonOverSubmitReason() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient);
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
        BffOrderAftersaleService service = service(orderClient);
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

    @Test
    void progressShouldIgnoreZhiyoubaoSuccessDescriptionAsFailureReason() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView refundedTicket = new OrderView(
                "TKT202607262026456399J2224",
                "external-user-1",
                "TICKET",
                "REFUNDED",
                "WECHAT",
                "MINI_PROGRAM",
                58000L,
                0L,
                0L,
                0L,
                58000L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "refunded",
                List.of(),
                "卢明卫",
                "18930831342",
                null,
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "refundNo", "AFTERSALE_20260726202709_85b15e60"
                ),
                List.of(new OrderItemView(
                        "1",
                        "10940",
                        "TICKET",
                        "成人票（1日升级2日）",
                        "category-1",
                        "brand-1",
                        29000L,
                        2,
                        58000L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/ng/demo.jpg")
                )),
                List.of(Map.of(
                        "source", "ZHIYOUBAO",
                        "ticketStatus", "RETREAT_SUCCESS",
                        "description", "成功",
                        "rawFields", Map.of(
                                "description", "成功",
                                "ticketStatus", "RETREAT_SUCCESS",
                                "orderStatus", "RETREAT_SUCCESS",
                                "transactionName", "QUERY_ORDER_RES"
                        )
                )),
                List.of(),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00"),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00"),
                OffsetDateTime.parse("2026-07-26T20:26:45+08:00"),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00")
        );
        when(orderClient.detail("TKT202607262026456399J2224", "external-user-1"))
                .thenReturn(ApiResponse.ok(refundedTicket));

        AftersaleProgressData data = service.progress(
                user,
                "TKT202607262026456399J2224",
                null,
                "用户在小程序提交退款申请"
        );

        assertThat(data.reasonText()).isEqualTo("用户在小程序提交退款申请");
        assertThat(data.progress().getFirst().detailText())
                .isEqualTo("申请原因：用户在小程序提交退款申请");
        verify(orderClient).detail("TKT202607262026456399J2224", "external-user-1");
    }

    @Test
    void progressShouldPreferRefundNoOverAftersaleInternalId() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView refundedTicket = new OrderView(
                "TKT202607262026456399J2224",
                "external-user-1",
                "TICKET",
                "REFUNDED",
                "WECHAT",
                "MINI_PROGRAM",
                58000L,
                0L,
                0L,
                0L,
                58000L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "refunded",
                List.of(),
                "卢明卫",
                "18930831342",
                null,
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "aftersaleNo", "AFTERSALE_20260726202709_85b15e60",
                        "refundNo", "RF2026072620270985b15e60"
                ),
                List.of(new OrderItemView(
                        "1",
                        "10940",
                        "TICKET",
                        "成人票（1日升级2日）",
                        "category-1",
                        "brand-1",
                        29000L,
                        2,
                        58000L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/ng/demo.jpg")
                )),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00"),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00"),
                OffsetDateTime.parse("2026-07-26T20:26:45+08:00"),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00")
        );
        when(orderClient.detail("TKT202607262026456399J2224", "external-user-1"))
                .thenReturn(ApiResponse.ok(refundedTicket));

        AftersaleProgressData data = service.progress(user, "TKT202607262026456399J2224", null, null);

        assertThat(data.serviceNo()).isEqualTo("RF2026072620270985b15e60");
        assertThat(data.reasonText()).isNotEqualTo("微信支付已成功，补齐订单退款终态");
    }

    @Test
    void progressShouldIgnoreOpsRefundSyncRemarkAsFailureReason() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView refundedTicket = new OrderView(
                "TKT202607262026456399J2224",
                "external-user-1",
                "TICKET",
                "REFUNDED",
                "WECHAT",
                "MINI_PROGRAM",
                58000L,
                0L,
                0L,
                0L,
                58000L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "refunded",
                List.of(),
                "卢明卫",
                "18930831342",
                null,
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "refundNo", "RF2026072620270985b15e60",
                        "aftersaleFailureReason", "智游宝退票回调自动退款"
                ),
                List.of(new OrderItemView(
                        "1",
                        "10940",
                        "TICKET",
                        "成人票（1日升级2日）",
                        "category-1",
                        "brand-1",
                        29000L,
                        2,
                        58000L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/ng/demo.jpg")
                )),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00"),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00"),
                OffsetDateTime.parse("2026-07-26T20:26:45+08:00"),
                OffsetDateTime.parse("2026-08-03T16:38:00+08:00")
        );
        when(orderClient.detail("TKT202607262026456399J2224", "external-user-1"))
                .thenReturn(ApiResponse.ok(refundedTicket));

        AftersaleProgressData data = service.progress(user, "TKT202607262026456399J2224", null, null);

        assertThat(data.reasonText()).isEqualTo("用户在小程序提交退款申请");
        assertThat(data.progress().getFirst().detailText()).startsWith("申请原因：");
        assertThat(data.serviceNo()).isEqualTo("RF2026072620270985b15e60");
    }

    @Test
    void progressShouldIgnoreMixedOrderOpsCompensationAsFailureReason() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient);
        AuthenticatedUser user = authenticatedUser();
        OrderView refundedTicket = new OrderView(
                "TKT202607301017408729J222Q",
                "external-user-1",
                "TICKET",
                "REFUNDED",
                "WECHAT",
                "MINI_PROGRAM",
                37000L,
                0L,
                0L,
                0L,
                37000L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "refunded",
                List.of(),
                "崔晓璐",
                "15618000000",
                null,
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "refundNo", "RFOPS20260803Q37000A1",
                        "aftersaleReason", "用户小程序申请退款",
                        "aftersaleFailureReason", "混合单智游宝已退票本地快速通漏退补偿"
                ),
                List.of(new OrderItemView(
                        "1",
                        "10940",
                        "TICKET",
                        "当日成人票（1日升级2日）",
                        "category-1",
                        "brand-1",
                        37000L,
                        1,
                        37000L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/ng/demo.jpg")
                )),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-08-03T17:02:00+08:00"),
                OffsetDateTime.parse("2026-08-03T17:02:00+08:00"),
                OffsetDateTime.parse("2026-07-30T10:17:40+08:00"),
                OffsetDateTime.parse("2026-08-03T17:02:00+08:00")
        );
        when(orderClient.detail("TKT202607301017408729J222Q", "external-user-1"))
                .thenReturn(ApiResponse.ok(refundedTicket));

        AftersaleProgressData data = service.progress(user, "TKT202607301017408729J222Q", null, null);

        assertThat(data.serviceNo()).isEqualTo("RFOPS20260803Q37000A1");
        assertThat(data.reasonText()).isEqualTo("用户小程序申请退款");
        assertThat(data.progress().getFirst().detailText()).isEqualTo("申请原因：用户小程序申请退款");
    }

    @Test
    void submitShouldCreatePendingReviewAftersaleInsteadOfRefundingDirectly() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient, mock(MemberClient.class));
        AuthenticatedUser user = authenticatedUser();
        OrderView mallOrder = buildOrder(
                "MAL2026062601003176B4B176",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-06-26T01:10:00+08:00")
        );
        when(orderClient.detail("MAL2026062601003176B4B176", "external-user-1"))
                .thenReturn(ApiResponse.ok(mallOrder));
        when(orderClient.createRefundApplication(
                eq("MAL2026062601003176B4B176"),
                eq("external-user-1"),
                eq("mini-program-aftersale"),
                argThat(request -> Long.valueOf(100L).equals(request.refundAmountCent())
                        && request.reason().contains("售后类型：仅退款")
                        && request.reason().contains("申请原因：不想要了"))
        )).thenReturn(ApiResponse.ok(new OrderOperationResponse(
                "MAL2026062601003176B4B176",
                "REFUND_APPLY",
                "PENDING_REVIEW",
                "退款申请已提交，等待后台审核",
                Map.of("aftersale", Map.of("aftersaleStatus", "pendingReview")),
                OffsetDateTime.parse("2026-07-15T11:15:00+08:00")
        )));

        var response = service.submit(
                user,
                "MAL2026062601003176B4B176",
                new AftersaleSubmitRequest("仅退款", "不想要了", "测试", List.of())
        );

        assertThat(response.operation()).isEqualTo("REFUND_APPLY");
        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(orderClient, never()).refund(any(), any(), any());
    }

    @Test
    void submitShouldRejectMallOrderWhenLogisticsAlreadyInTransit() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient, mock(MemberClient.class));
        AuthenticatedUser user = authenticatedUser();
        OrderView mallOrder = buildOrder(
                "MAL202607151759128619J222C",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-07-15T17:59:12+08:00"),
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "logisticsStatus", "inTransit",
                        "logisticsStatusText", "发货中"
                )
        );
        when(orderClient.detail("MAL202607151759128619J222C", "external-user-1"))
                .thenReturn(ApiResponse.ok(mallOrder));

        assertThatThrownBy(() -> service.submit(
                user,
                "MAL202607151759128619J222C",
                new AftersaleSubmitRequest("申请退款", "不想要了", "测试", List.of())
        ))
                .isInstanceOf(BizException.class)
                .satisfies(exception -> {
                    BizException bizException = (BizException) exception;
                    assertThat(bizException.code()).isEqualTo("BFF_ORDER_AFTERSALE_SHIPPING_CONTACT_CS");
                    assertThat(bizException.getMessage()).isEqualTo("请联系客服申请退款");
                });
        verify(orderClient, never()).createRefundApplication(any(), any(), any(), any());
    }

    @Test
    void typeShouldTipContactCustomerServiceWhenLogisticsAlreadyInTransit() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient, mock(MemberClient.class));
        AuthenticatedUser user = authenticatedUser();
        OrderView mallOrder = buildOrder(
                "MAL202607151759128619J222C",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-07-15T17:59:12+08:00"),
                Map.of(
                        "merchantName", "Hello Kitty Park",
                        "logisticsStatus", "inTransit",
                        "logisticsStatusText", "发货中"
                )
        );
        when(orderClient.detail("MAL202607151759128619J222C", "external-user-1"))
                .thenReturn(ApiResponse.ok(mallOrder));

        var data = service.type(user, "MAL202607151759128619J222C");

        assertThat(data.tipText()).isEqualTo("请联系客服申请退款");
        assertThat(data.types()).singleElement().satisfies(option -> {
            assertThat(option.desc()).isEqualTo("请联系客服申请退款");
            assertThat(option.tagText()).isEqualTo("以审核结果为准");
        });
    }

    @Test
    void submitShouldWrapAftersaleApplicationFeignFailureAsBusinessError() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderAftersaleService service = service(orderClient, mock(MemberClient.class));
        AuthenticatedUser user = authenticatedUser();
        OrderView mallOrder = buildOrder(
                "MAL2026062601003176B4B176",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-06-26T01:10:00+08:00")
        );
        when(orderClient.detail("MAL2026062601003176B4B176", "external-user-1"))
                .thenReturn(ApiResponse.ok(mallOrder));
        when(orderClient.createRefundApplication(eq("MAL2026062601003176B4B176"), eq("external-user-1"), eq("mini-program-aftersale"), any()))
                .thenThrow(feignError(500, "{\"code\":\"ORDER_REFUND_FAILED\",\"message\":\"订单退款失败\"}"));

        assertThatThrownBy(() -> service.submit(
                user,
                "MAL2026062601003176B4B176",
                new AftersaleSubmitRequest("仅退款", "不想要了", "测试", List.of())
        ))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_ORDER_AFTERSALE_SUBMIT_FAILED");
    }

    private BffOrderAftersaleService service(OrderClient orderClient) {
        return service(orderClient, mock(MemberClient.class));
    }

    private BffOrderAftersaleService service(OrderClient orderClient, MemberClient memberClient) {
        return new BffOrderAftersaleService(
                orderClient,
                memberClient,
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
    }

    private CrmMemberProfileView profile(String memberNo, String phone) {
        return new CrmMemberProfileView(
                memberNo,
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "external-user-1",
                "张三",
                "",
                phone,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "default",
                "默认方案",
                "LV1",
                "普通会员",
                1,
                "#ffffff",
                "",
                0,
                null,
                null,
                null,
                0,
                0,
                0,
                0,
                "ENABLED",
                OffsetDateTime.parse("2026-06-22T08:00:00+08:00"),
                OffsetDateTime.parse("2026-06-22T08:00:00+08:00")
        );
    }

    private FeignException feignError(int status, String body) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "/api/order/orders/MAL2026062601003176B4B176/refunds",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response response = Response.builder()
                .status(status)
                .reason("error")
                .request(request)
                .body(body, StandardCharsets.UTF_8)
                .build();
        return FeignException.errorStatus("OrderClient#refund", response);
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
        return buildOrder(orderNo, sceneType, orderStatus, time, Map.of("merchantName", "Hello Kitty Park"));
    }

    private OrderView buildOrder(
            String orderNo,
            String sceneType,
            String orderStatus,
            OffsetDateTime time,
            Map<String, String> context
    ) {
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
                context,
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
