package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.order.BffOrderRejectedCouponView;
import com.example.hellokitty.bff.order.BffOrderView;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderCreateResult;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderAggregateCountsView;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderTabCountView;
import com.example.hellokitty.common.order.OrderPaymentRequest;
import com.example.hellokitty.common.order.OrderPaymentStartedRequest;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderSceneType;
import com.example.hellokitty.common.order.OrderSelectionItem;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderSubmitRequest;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.promotion.OrderCouponFactView;
import com.example.hellokitty.common.promotion.OrderRejectedCouponView;
import com.example.hellokitty.common.promotion.PromotionOrderCouponFactsView;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffOrderControllerTest {

    @Test
    void submitTicketShouldUseUnifiedCreateForDailySaleValidation() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-06-25T08:01:00Z")
        );
        OrderSubmitItem submitItem = new OrderSubmitItem(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年单人年卡",
                "annualCard",
                "brand",
                100L,
                1,
                Map.of(
                        "skuId", "11060_standard",
                        "visitDate", "2026-06-27"
                )
        );
        OrderView order = buildOrder(
                "TKT20260625170100ABCDEF01",
                "TICKET",
                OffsetDateTime.parse("2026-06-25T17:01:00+08:00"),
                OffsetDateTime.parse("2026-06-25T17:01:00+08:00"),
                List.of(new OrderItemView(
                        "LINE-1",
                        "11060",
                        "TICKET",
                        "十周年单人年卡",
                        "annualCard",
                        "brand",
                        100L,
                        1,
                        100L,
                        Map.of()
                ), new OrderItemView(
                        "LINE-2",
                        "11061",
                        "TICKET",
                        "二日票-安吉Hello Kitty乐园",
                        "ticket",
                        "brand",
                        100L,
                        2,
                        200L,
                        Map.of()
                ), new OrderItemView(
                        "LINE-3",
                        "11062",
                        "TICKET",
                        "儿童票".repeat(50),
                        "ticket",
                        "brand",
                        100L,
                        1,
                        100L,
                        Map.of()
                ))
        );
        OrderConfirmResponse confirmation = new OrderConfirmResponse(
                "TICKET",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(submitItem),
                100L,
                0L,
                0L,
                0L,
                100L,
                "QUOTE-1",
                Map.of("quoteSnapshotNo", "QUOTE-1"),
                Map.of("visitDate", "2026-06-27"),
                List.of(),
                OffsetDateTime.parse("2026-06-25T17:01:00+08:00")
        );
        when(orderClient.createUnified(
                eq("external-user-1"),
                eq("WECHAT"),
                eq("wx72b9e08ce45d3e79"),
                eq("external-user-1"),
                argThat(request -> request.sceneType() == OrderSceneType.TICKET
                        && "MINI_PROGRAM".equals(request.channel())
                        && "WECHAT".equals(request.paymentChannel())
                        && "11060".equals(request.items().get(0).itemId())
                        && "11060_standard".equals(request.items().get(0).skuId())
                        && "2026-06-27".equals(request.items().get(0).attributes().get("visitDate")))
        )).thenReturn(ApiResponse.ok(new OrderCreateResult(
                order,
                confirmation,
                Map.of("promotionSnapshotNo", "PROMO-LOCK-1")
        )));
        when(payClient.prepay(any())).thenReturn(ApiResponse.ok(Map.of("payNo", "PAY-1")));
        when(orderClient.paymentStarted(
                eq("TKT20260625170100ABCDEF01"),
                eq("external-user-1"),
                any(OrderPaymentStartedRequest.class)
        )).thenReturn(ApiResponse.ok(order));

        ApiResponse<BffOrderController.BffOrderSubmitResponse> response = controller.submit(
                user,
                new OrderSubmitRequest(
                        "TICKET",
                        "L1",
                        "MINI_PROGRAM",
                        "WECHAT",
                        List.of(submitItem),
                        0L,
                        List.of(),
                        Map.of("visitDate", "2026-06-27"),
                        "张三",
                        "13800000000",
                        "",
                        true
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().order().orderNo()).isEqualTo("TKT20260625170100ABCDEF01");
        verify(promotionClient, never()).quote(any());
        verify(promotionClient, never()).lock(any());
        verify(orderClient, never()).create(any());
        verify(payClient).prepay(argThat(payload ->
                "TKT20260625170100ABCDEF01".equals(payload.get("orderNo"))
                        && "WECHAT".equals(payload.get("channel"))
                        && String.valueOf(payload.get("subject")).startsWith("十周年单人年卡-安吉Hello Kitty乐园、")
                        && String.valueOf(payload.get("subject")).contains("二日票×2-安吉Hello Kitty乐园、")
                        && String.valueOf(payload.get("subject")).endsWith("…")
                        && String.valueOf(payload.get("subject")).codePointCount(
                                0,
                                String.valueOf(payload.get("subject")).length()
                        ) <= 127
                        && String.valueOf(payload.get("attach")).startsWith(
                                "orderNo=TKT20260625170100ABCDEF01;goods=十周年单人年卡、"
                        )
                        && String.valueOf(payload.get("attach")).endsWith("…")
                        && String.valueOf(payload.get("attach")).getBytes(StandardCharsets.UTF_8).length <= 128
                        && payload.get("goodsDetails") instanceof List<?> goodsDetails
                        && goodsDetails.size() == 3
                        && goodsDetails.get(0) instanceof Map<?, ?> firstGoodsDetail
                        && "11060".equals(firstGoodsDetail.get("merchantGoodsId"))
                        && "十周年单人年卡".equals(firstGoodsDetail.get("goodsName"))
                        && Integer.valueOf(1).equals(firstGoodsDetail.get("quantity"))
                        && Long.valueOf(100L).equals(firstGoodsDetail.get("unitPriceCent"))
        ));
        verify(orderClient).paymentStarted(
                eq("TKT20260625170100ABCDEF01"),
                eq("external-user-1"),
                argThat(request -> "PAY-1".equals(request.payNo()) && "WECHAT".equals(request.paymentChannel()))
        );
    }

    @Test
    void refundShouldCreatePendingReviewAftersaleInsteadOfRefundingDirectly() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                mock(PromotionClient.class),
                mock(PayClient.class),
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-07-15T03:10:00Z")
        );
        when(orderClient.createRefundApplication(
                eq("TKT20260715111002860852227"),
                eq("external-user-1"),
                eq("mini-program-order-refund"),
                argThat(request -> request.refundAmountCent() == null
                        && "用户申请退款".equals(request.reason()))
        )).thenReturn(ApiResponse.ok(new OrderOperationResponse(
                "TKT20260715111002860852227",
                "REFUND_APPLY",
                "PENDING_REVIEW",
                "退款申请已提交，等待后台审核",
                Map.of("aftersale", Map.of("aftersaleStatus", "pendingReview")),
                OffsetDateTime.parse("2026-07-15T11:12:00+08:00")
        )));

        ApiResponse<OrderOperationResponse> response = controller.refund(
                user,
                "TKT20260715111002860852227",
                new OrderRefundRequest(null, null, "用户申请退款")
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().operation()).isEqualTo("REFUND_APPLY");
        assertThat(response.data().status()).isEqualTo("PENDING_REVIEW");
        verify(orderClient, never()).refund(any(), any(), any());
    }

    @Test
    void submitTicketShouldDropMemberBenefitsAndMarkNonMemberCheckoutAfterMemberLogout() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        MiniProgramAuthService authService = mock(MiniProgramAuthService.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                memberClient,
                authService,
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-member-logout",
                MiniProgramPlatform.WECHAT,
                "external-user-logout",
                "wx72b9e08ce45d3e79",
                "token-member-logout",
                Instant.parse("2026-07-03T08:10:00Z")
        );
        when(authService.isMemberLoggedOut(user)).thenReturn(true);
        OrderSubmitItem submitItem = new OrderSubmitItem(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年单人年卡",
                "annualCard",
                "brand",
                100L,
                1,
                Map.of("skuId", "11060_standard", "visitDate", "2026-07-04")
        );
        OrderView order = buildOrder(
                "TKT20260703161000ABCDEF01",
                "TICKET",
                OffsetDateTime.parse("2026-07-03T16:10:00+08:00"),
                OffsetDateTime.parse("2026-07-03T16:10:00+08:00")
        );
        OrderConfirmResponse confirmation = new OrderConfirmResponse(
                "TICKET",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(submitItem),
                100L,
                0L,
                0L,
                0L,
                100L,
                "QUOTE-NON-MEMBER",
                Map.of("quoteSnapshotNo", "QUOTE-NON-MEMBER"),
                Map.of("memberCheckout", "false", "memberIdentitySource", "MEMBER_LOGGED_OUT"),
                List.of(),
                OffsetDateTime.parse("2026-07-03T16:10:00+08:00")
        );
        when(orderClient.createUnified(
                eq("external-user-logout"),
                eq("WECHAT"),
                eq("wx72b9e08ce45d3e79"),
                eq("external-user-logout"),
                argThat(request -> request.sceneType() == OrderSceneType.TICKET
                        && !org.springframework.util.StringUtils.hasText(request.memberLevel())
                        && request.selectedCouponNos() != null
                        && request.selectedCouponNos().isEmpty()
                        && "false".equals(request.context().get("memberCheckout"))
                        && "MEMBER_LOGGED_OUT".equals(request.context().get("memberIdentitySource")))
        )).thenReturn(ApiResponse.ok(new OrderCreateResult(
                order,
                confirmation,
                Map.of("promotionSnapshotNo", "PROMO-NON-MEMBER")
        )));

        ApiResponse<BffOrderController.BffOrderSubmitResponse> response = controller.submit(
                user,
                new OrderSubmitRequest(
                        "TICKET",
                        "L3",
                        "MINI_PROGRAM",
                        "WECHAT",
                        List.of(submitItem),
                        0L,
                        List.of("CP_STALE_MEMBER_COUPON"),
                        Map.of("visitDate", "2026-07-04"),
                        "张三",
                        "13800000000",
                        "",
                        false
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().order().orderNo()).isEqualTo("TKT20260703161000ABCDEF01");
        verify(memberClient, never()).findProfile(any());
        verify(payClient, never()).prepay(any());
    }

    @Test
    void payShouldKeepRuntimeAppIdCase() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderView pendingOrder = buildOrder(
                "MAL20260620150000ABCDEF01",
                "MALL",
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00")
        );
        OrderView payingOrder = buildOrder(
                "MAL20260620150000ABCDEF01",
                "MALL",
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:00:01+08:00")
        );

        when(orderClient.detail("MAL20260620150000ABCDEF01", "external-user-1"))
                .thenReturn(ApiResponse.ok(pendingOrder));
        when(payClient.prepay(any()))
                .thenReturn(ApiResponse.ok(Map.of("payNo", "PAY20260620150000ABCDEF01")));
        when(orderClient.paymentStarted(
                eq("MAL20260620150000ABCDEF01"),
                eq("external-user-1"),
                any(OrderPaymentStartedRequest.class)
        )).thenReturn(ApiResponse.ok(payingOrder));

        ApiResponse<BffOrderController.BffOrderPaymentResponse> response = controller.pay(
                user,
                "MAL20260620150000ABCDEF01",
                new OrderPaymentRequest("wechat", "wx72b9e08ce45d3e79")
        );

        assertThat(response.success()).isTrue();
        verify(payClient).prepay(argThat(payload ->
                "wx72b9e08ce45d3e79".equals(payload.get("appId"))
                        && "WECHAT".equals(payload.get("channel"))
                        && "MALL订单 MAL20260620150000ABCDEF01".equals(payload.get("subject"))
                        && "orderNo=MAL20260620150000ABCDEF01".equals(payload.get("attach"))
                        && !payload.containsKey("goodsDetails")
        ));
    }

    @Test
    void payShouldCollapseRepeatedHotelTitleAndTruncateAttachByUtf8Bytes() {
        OrderClient orderClient = mock(OrderClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                mock(PromotionClient.class),
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx3db156506a4975a5",
                "token-1",
                Instant.parse("2026-10-13T05:36:00Z")
        );
        String duplicatedName = "安吉银润锦江城堡酒店 景观亲子房1晚+2大1小门票 景观亲子房1晚+2大1小门票";
        OrderView pendingOrder = buildOrder(
                "HTL2026101313360670085222Y",
                "HOTEL",
                OffsetDateTime.parse("2026-10-13T13:36:06+08:00"),
                OffsetDateTime.parse("2026-10-13T13:36:06+08:00"),
                List.of(new OrderItemView(
                        "LINE-1",
                        "CastleHotel",
                        "HOTEL_ROOM",
                        duplicatedName,
                        "room_11032",
                        "CastleHotel",
                        88800L,
                        1,
                        88800L,
                        Map.of()
                ))
        );
        when(orderClient.detail("HTL2026101313360670085222Y", "external-user-1"))
                .thenReturn(ApiResponse.ok(pendingOrder));
        when(payClient.prepay(any())).thenReturn(ApiResponse.ok(Map.of("payNo", "PAY202610131336060ecc9a85218c")));
        when(orderClient.paymentStarted(eq("HTL2026101313360670085222Y"), eq("external-user-1"), any(OrderPaymentStartedRequest.class)))
                .thenReturn(ApiResponse.ok(pendingOrder));

        ApiResponse<BffOrderController.BffOrderPaymentResponse> response = controller.pay(
                user,
                "HTL2026101313360670085222Y",
                new OrderPaymentRequest("wechat", "wx3db156506a4975a5")
        );

        assertThat(response.success()).isTrue();
        verify(payClient).prepay(argThat(payload -> {
            String attach = String.valueOf(payload.get("attach"));
            String expected = "orderNo=HTL2026101313360670085222Y;goods=安吉银润锦江城堡酒店 景观亲子房1晚+2大1小门票";
            return expected.equals(attach)
                    && attach.getBytes(StandardCharsets.UTF_8).length <= 128
                    && attach.indexOf("景观亲子房1晚+2大1小门票") == attach.lastIndexOf("景观亲子房1晚+2大1小门票");
        }));
    }

    @Test
    void payShouldTruncateChineseAttachThatFitsCharacterLimitButExceedsUtf8Bytes() {
        OrderClient orderClient = mock(OrderClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                mock(PromotionClient.class),
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx3db156506a4975a5",
                "token-1",
                Instant.parse("2026-10-13T05:36:00Z")
        );
        String longChineseName = "景观亲子房".repeat(6);
        OrderView pendingOrder = buildOrder(
                "HTL2026101313360670085222Z",
                "HOTEL",
                OffsetDateTime.parse("2026-10-13T13:36:06+08:00"),
                OffsetDateTime.parse("2026-10-13T13:36:06+08:00"),
                List.of(new OrderItemView(
                        "LINE-1",
                        "CastleHotel",
                        "HOTEL_ROOM",
                        longChineseName,
                        "room_11032",
                        "CastleHotel",
                        88800L,
                        1,
                        88800L,
                        Map.of()
                ))
        );
        when(orderClient.detail("HTL2026101313360670085222Z", "external-user-1"))
                .thenReturn(ApiResponse.ok(pendingOrder));
        when(payClient.prepay(any())).thenReturn(ApiResponse.ok(Map.of("payNo", "PAY202610131336060ecc9a85218d")));
        when(orderClient.paymentStarted(eq("HTL2026101313360670085222Z"), eq("external-user-1"), any(OrderPaymentStartedRequest.class)))
                .thenReturn(ApiResponse.ok(pendingOrder));
        String rawAttach = "orderNo=HTL2026101313360670085222Z;goods=" + longChineseName;
        assertThat(rawAttach.length()).isLessThanOrEqualTo(128);
        assertThat(rawAttach.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(128);

        controller.pay(
                user,
                "HTL2026101313360670085222Z",
                new OrderPaymentRequest("wechat", "wx3db156506a4975a5")
        );

        verify(payClient).prepay(argThat(payload -> {
            String attach = String.valueOf(payload.get("attach"));
            return attach.getBytes(StandardCharsets.UTF_8).length <= 128
                    && attach.endsWith("…")
                    && attach.length() < rawAttach.length();
        }));
    }

    @Test
    void payShouldRejectExistingPayingOrderWithoutCreatingNewPrepay() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-06-30T15:00:00Z")
        );
        OrderView payingOrder = buildOrder(
                "TKT20260630230000ABCDEF01",
                "TICKET",
                "PAYING",
                OffsetDateTime.parse("2026-06-30T23:00:00+08:00"),
                OffsetDateTime.parse("2026-06-30T23:00:01+08:00")
        );

        when(orderClient.detail("TKT20260630230000ABCDEF01", "external-user-1"))
                .thenReturn(ApiResponse.ok(payingOrder));

        ApiResponse<BffOrderController.BffOrderPaymentResponse> response = controller.pay(
                user,
                "TKT20260630230000ABCDEF01",
                new OrderPaymentRequest("wechat", "wx72b9e08ce45d3e79")
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("ORDER_PAYMENT_CANCEL_REQUIRED");
        verify(payClient, never()).prepay(any());
        verify(orderClient, never()).paymentStarted(any(), any(), any());
    }

    @Test
    void listShouldAggregateOrdersWhenSceneTypeAll() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderView ticketOrder = buildOrder(
                "TKT20260620150000ABCDEF01",
                "TICKET",
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:05:00+08:00")
        );
        OrderView hotelOrder = buildOrder(
                "HTL20260620150000ABCDEF01",
                "HOTEL",
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:07:00+08:00")
        );
        OrderView mallOrder = buildOrder(
                "MAL20260620150000ABCDEF01",
                "MALL",
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:06:00+08:00")
        );

        stubNonMemberOrderList(orderClient, "TICKET", 1, List.of(ticketOrder));
        stubNonMemberOrderList(orderClient, "MALL", 1, List.of(mallOrder));
        stubNonMemberOrderList(orderClient, "HOTEL", 1, List.of(hotelOrder));

        ApiResponse<List<BffOrderView>> response = controller.list(user, "ALL", null, null);

        assertThat(response.success()).isTrue();
        assertThat(response.data()).extracting(BffOrderView::orderNo)
                .containsExactly(
                        "TKT20260620150000ABCDEF01",
                        "MAL20260620150000ABCDEF01",
                        "HTL20260620150000ABCDEF01"
                );
        verifyNonMemberOrderList(orderClient, "TICKET");
        verifyNonMemberOrderList(orderClient, "MALL");
        verifyNonMemberOrderList(orderClient, "HOTEL");
    }

    @Test
    void listShouldPassOneYearWindowToOrderService() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-06-26T10:00:00Z")
        );
        when(orderClient.listForScope(
                "external-user-1",
                "",
                "",
                "",
                true,
                "TICKET",
                "2025-06-26 00:00",
                "2026-06-26 00:00",
                1,
                100
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(0, List.of(), 1, 100)));

        ApiResponse<List<BffOrderView>> response = controller.list(
                user,
                "TICKET",
                "2025-06-26 00:00",
                "2026-06-26 00:00"
        );

        assertThat(response.success()).isTrue();
        verify(orderClient).listForScope(
                "external-user-1",
                "",
                "",
                "",
                true,
                "TICKET",
                "2025-06-26 00:00",
                "2026-06-26 00:00",
                1,
                100
        );
    }

    @Test
    void statusCountsShouldAggregateAcrossScenes() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderView pendingPayOrder = buildOrder(
                "TKT20260620150000ABCDEF01",
                "TICKET",
                "PENDING_PAYMENT",
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:05:00+08:00")
        );
        OrderView pendingReceiveOrder = buildOrder(
                "MAL20260620150000ABCDEF01",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-06-20T15:01:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:06:00+08:00")
        );
        OrderView pendingReviewOrder = buildOrder(
                "MAL20260620150000ABCDEF02",
                "MALL",
                "COMPLETED",
                OffsetDateTime.parse("2026-06-20T15:02:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:07:00+08:00")
        );
        OrderView aftersaleOrder = buildOrder(
                "HTL20260620150000ABCDEF01",
                "HOTEL",
                "REFUNDING",
                OffsetDateTime.parse("2026-06-20T15:03:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:08:00+08:00")
        );
        OrderView canceledOrder = buildOrder(
                "HTL20260620150000ABCDEF02",
                "HOTEL",
                "CANCELED",
                OffsetDateTime.parse("2026-06-20T15:04:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:09:00+08:00")
        );

        stubNonMemberAggregate(orderClient, "ALL", aggregateCounts(
                5,
                Map.of("PENDING_PAYMENT", 1L, "FULFILLING", 1L, "COMPLETED", 1L, "REFUNDING", 1L, "CANCELED", 1L),
                Map.of("all", 5L, "pendingPay", 1L, "pendingReceive", 1L, "pendingReview", 1L, "aftersale", 1L),
                Map.of("ALL", 5L, "TICKET", 1L, "MALL", 2L, "HOTEL", 2L)
        ));
        when(orderClient.listForScope(
                eq("external-user-1"),
                eq(""),
                eq(""),
                eq(""),
                eq(true),
                eq("ALL"),
                eq("pendingReview"),
                any(),
                any(),
                eq(1),
                eq(200)
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(1, List.of(pendingReviewOrder), 1, 200)));

        ApiResponse<BffOrderController.BffOrderStatusCountsResponse> response = controller.statusCounts(user, "ALL", null, null);

        assertThat(response.success()).isTrue();
        assertThat(response.data().total()).isEqualTo(5);
        assertThat(response.data().sceneCounts()).containsEntry("ALL", 5L).containsEntry("TICKET", 1L).containsEntry("MALL", 2L).containsEntry("HOTEL", 2L);
        assertThat(response.data().statusCounts()).containsEntry("PENDING_PAYMENT", 1L).containsEntry("FULFILLING", 1L).containsEntry("COMPLETED", 1L).containsEntry("REFUNDING", 1L).containsEntry("CANCELED", 1L);
        assertThat(response.data().tabCounts()).containsEntry("pendingPay", 1L).containsEntry("pendingReceive", 1L).containsEntry("pendingReview", 1L).containsEntry("aftersale", 1L);
        assertThat(response.data().tabs()).extracting(BffOrderController.BffOrderTabCount::key)
                .containsExactly("all", "pendingPay", "pendingReceive", "pendingReview", "aftersale");
    }

    @Test
    void statusCountsShouldUseOrderAggregateEndpointWithoutLoadingOrderDetails() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-aggregate-counts",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-aggregate-counts",
                Instant.parse("2026-07-07T09:30:00Z")
        );
        OrderAggregateCountsView aggregate = new OrderAggregateCountsView(
                5,
                Map.of("PENDING_PAYMENT", 1L, "FULFILLING", 1L, "COMPLETED", 1L, "REFUNDING", 1L, "CANCELED", 1L),
                Map.of("all", 5L, "pendingPay", 1L, "pendingReceive", 1L, "pendingReview", 1L, "aftersale", 1L),
                Map.of("ALL", 5L, "TICKET", 1L, "MALL", 2L, "HOTEL", 2L),
                List.of(
                        new OrderTabCountView("all", "全部", 5),
                        new OrderTabCountView("pendingPay", "待付款", 1),
                        new OrderTabCountView("pendingReceive", "待使用", 1),
                        new OrderTabCountView("pendingReview", "待评价", 1),
                        new OrderTabCountView("aftersale", "退款/售后", 1)
                )
        );
        when(orderClient.aggregateCountsForScope(
                "external-user-1",
                "",
                "",
                "",
                true,
                "ALL",
                "2026-01-01 00:00",
                "2026-07-01 00:00"
        )).thenReturn(ApiResponse.ok(aggregate));

        ApiResponse<BffOrderController.BffOrderStatusCountsResponse> response = controller.statusCounts(
                user,
                "ALL",
                "2026-01-01 00:00",
                "2026-07-01 00:00"
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().total()).isEqualTo(5);
        assertThat(response.data().tabCounts()).containsEntry("aftersale", 1L);
        assertThat(response.data().sceneCounts()).containsEntry("MALL", 2L);
        verify(orderClient, never()).listForScope(any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void pageShouldUseCurrentPageAndAggregateCountsFromOrderService() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-page-aggregate-counts",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-page-aggregate-counts",
                Instant.parse("2026-07-07T09:35:00Z")
        );
        OrderView refundedOrder = buildOrder(
                "TKT20260707173500HKP001",
                "TICKET",
                "REFUNDED",
                OffsetDateTime.parse("2026-07-07T17:35:00+08:00"),
                OffsetDateTime.parse("2026-07-07T17:36:00+08:00")
        );
        OrderAggregateCountsView aggregate = new OrderAggregateCountsView(
                3,
                Map.of("REFUNDED", 1L, "CANCELED", 1L, "FULFILLING", 1L),
                Map.of("all", 3L, "pendingPay", 0L, "pendingReceive", 1L, "pendingReview", 0L, "aftersale", 1L),
                Map.of("ALL", 3L, "TICKET", 1L, "MALL", 1L, "HOTEL", 1L),
                List.of(
                        new OrderTabCountView("all", "全部", 3),
                        new OrderTabCountView("pendingPay", "待付款", 0),
                        new OrderTabCountView("pendingReceive", "待使用", 1),
                        new OrderTabCountView("pendingReview", "待评价", 0),
                        new OrderTabCountView("aftersale", "退款/售后", 1)
                )
        );
        when(orderClient.listForScope(
                "external-user-1",
                "",
                "",
                "",
                true,
                "ALL",
                "aftersale",
                "2026-07-01 00:00",
                "2026-07-07 18:00",
                1,
                10
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(1, List.of(refundedOrder), 1, 10)));
        when(orderClient.aggregateCountsForScope(
                "external-user-1",
                "",
                "",
                "",
                true,
                "ALL",
                "2026-07-01 00:00",
                "2026-07-07 18:00"
        )).thenReturn(ApiResponse.ok(aggregate));

        ApiResponse<BffOrderController.BffOrderPageResponse> response = controller.page(
                user,
                "ALL",
                "aftersale",
                "2026-07-01 00:00",
                "2026-07-07 18:00",
                1,
                null,
                null,
                10
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().total()).isEqualTo(1);
        assertThat(response.data().list()).extracting(BffOrderView::orderNo)
                .containsExactly("TKT20260707173500HKP001");
        assertThat(response.data().tabCounts()).containsEntry("aftersale", 1L);
        verify(orderClient).aggregateCountsForScope(
                "external-user-1",
                "",
                "",
                "",
                true,
                "ALL",
                "2026-07-01 00:00",
                "2026-07-07 18:00"
        );
    }

    @Test
    void pendingReviewShouldExcludeMallOrderWhenAnyItemAlreadyReviewed() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                memberClient,
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-07-01T14:59:38Z")
        );
        OrderView reviewedOrder = buildMallCompletedOrderWithItems(
                "MAL2026070122593867685222H",
                List.of("H5MALL_PRODUCT_9080050355", "H5MALL_PRODUCT_9080050350")
        );

        when(memberClient.findProfile(any())).thenReturn(ApiResponse.ok(memberProfile("L1")));
        stubMemberOrderPage(orderClient, "ALL", "pendingReview", 0, List.of());
        stubMemberAggregate(orderClient, "ALL", aggregateCounts(
                1,
                Map.of("COMPLETED", 1L),
                Map.of("all", 1L, "pendingPay", 0L, "pendingReceive", 0L, "pendingReview", 0L, "aftersale", 0L),
                Map.of("ALL", 1L, "TICKET", 0L, "MALL", 1L, "HOTEL", 0L)
        ));
        when(orderClient.miniProgramOrderReviews(
                eq("MBR-TEST-001"),
                eq(null),
                eq(null),
                eq("mall"),
                eq(null),
                eq(1),
                eq(500)
        )).thenReturn(ApiResponse.ok(new PageResult<>(
                1,
                List.of(
                        reviewLookup("MAL2026070122593867685222H", "H5MALL_PRODUCT_9080050355")
                ),
                1,
                500
        )));

        ApiResponse<BffOrderController.BffOrderPageResponse> pageResponse = controller.page(
                user,
                "ALL",
                "pendingReview",
                null,
                null,
                1,
                null,
                null,
                10
        );
        ApiResponse<BffOrderController.BffOrderStatusCountsResponse> countResponse = controller.statusCounts(
                user,
                "ALL",
                null,
                null
        );

        assertThat(pageResponse.success()).isTrue();
        assertThat(pageResponse.data().list()).isEmpty();
        assertThat(pageResponse.data().total()).isZero();
        assertThat(pageResponse.data().tabCounts()).containsEntry("all", 1L).containsEntry("pendingReview", 0L);
        assertThat(countResponse.success()).isTrue();
        assertThat(countResponse.data().tabCounts()).containsEntry("all", 1L).containsEntry("pendingReview", 0L);
        assertThat(countResponse.data().tabs())
                .filteredOn(tab -> "pendingReview".equals(tab.key()))
                .extracting(BffOrderController.BffOrderTabCount::count)
                .containsExactly(0L);
    }

    @Test
    void pageShouldNotReturnCanceledOrderForPendingReceiveTab() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderView pendingReceiveOrder = buildOrder(
                "MAL20260620150000ABCDEF01",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-06-20T15:01:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:06:00+08:00")
        );
        OrderView canceledOrder = buildOrder(
                "HTL20260620150000ABCDEF01",
                "HOTEL",
                "CANCELED",
                OffsetDateTime.parse("2026-06-20T15:02:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:07:00+08:00")
        );

        stubNonMemberOrderPage(orderClient, "ALL", "pendingReceive", 1, List.of(pendingReceiveOrder));
        stubNonMemberAggregate(orderClient, "ALL", aggregateCounts(
                2,
                Map.of("FULFILLING", 1L, "CANCELED", 1L),
                Map.of("all", 2L, "pendingPay", 0L, "pendingReceive", 1L, "pendingReview", 0L, "aftersale", 0L),
                Map.of("ALL", 2L, "TICKET", 0L, "MALL", 1L, "HOTEL", 1L)
        ));

        ApiResponse<BffOrderController.BffOrderPageResponse> response = controller.page(
                user,
                "ALL",
                "pendingReceive",
                null,
                null,
                1,
                null,
                null,
                10
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().list()).extracting(BffOrderView::orderNo)
                .containsExactly("MAL20260620150000ABCDEF01");
        assertThat(response.data().tabCounts()).containsEntry("pendingReceive", 1L);
        assertThat(response.data().tabCounts()).containsEntry("aftersale", 0L);
    }

    @Test
    void pageShouldReturnOnlyRefundedOrdersForAftersaleTab() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderView refundedOrder = buildOrder(
                "TKT20260620150000ABCDEF01",
                "TICKET",
                "REFUNDED",
                OffsetDateTime.parse("2026-06-20T15:03:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:08:00+08:00")
        );
        OrderView canceledOrder = buildOrder(
                "HTL20260620150000ABCDEF01",
                "HOTEL",
                "CANCELED",
                OffsetDateTime.parse("2026-06-20T15:02:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:07:00+08:00")
        );
        OrderView closedOrder = buildOrder(
                "MAL20260620150000ABCDEF01",
                "MALL",
                "CLOSED",
                OffsetDateTime.parse("2026-06-20T15:01:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:06:00+08:00")
        );
        OrderView pendingReceiveOrder = buildOrder(
                "MAL20260620150000ABCDEF02",
                "MALL",
                "FULFILLING",
                OffsetDateTime.parse("2026-06-20T15:04:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:09:00+08:00")
        );

        stubNonMemberOrderPage(orderClient, "ALL", "aftersale", 1, List.of(refundedOrder));
        stubNonMemberAggregate(orderClient, "ALL", aggregateCounts(
                4,
                Map.of("REFUNDED", 1L, "CANCELED", 1L, "CLOSED", 1L, "FULFILLING", 1L),
                Map.of("all", 4L, "pendingPay", 0L, "pendingReceive", 1L, "pendingReview", 0L, "aftersale", 1L),
                Map.of("ALL", 4L, "TICKET", 1L, "MALL", 2L, "HOTEL", 1L)
        ));

        ApiResponse<BffOrderController.BffOrderPageResponse> response = controller.page(
                user,
                "ALL",
                "aftersale",
                null,
                null,
                1,
                null,
                null,
                10
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().total()).isEqualTo(1);
        assertThat(response.data().list()).extracting(BffOrderView::orderNo)
                .containsExactly("TKT20260620150000ABCDEF01");
        assertThat(response.data().tabCounts()).containsEntry("aftersale", 1L).containsEntry("pendingReceive", 1L);
    }

    @Test
    void confirmReceiveShouldProxyOrderConfirmReceive() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderConfirmReceiveResponse payload = new OrderConfirmReceiveResponse(
                "MAL20260620150000ABCDEF01",
                "COMPLETED",
                "FULFILLED",
                "PENDING_REVIEW",
                OffsetDateTime.parse("2026-06-20T16:00:00+08:00")
        );
        OrderConfirmReceiveRequest request = new OrderConfirmReceiveRequest(
                OffsetDateTime.parse("2026-06-20T16:00:00+08:00"),
                "会员确认收货"
        );
        when(orderClient.confirmReceive("MAL20260620150000ABCDEF01", "external-user-1", request))
                .thenReturn(ApiResponse.ok(payload));

        ApiResponse<OrderConfirmReceiveResponse> response = controller.confirmReceive(
                user,
                "MAL20260620150000ABCDEF01",
                request
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isEqualTo(payload);
        verify(orderClient).confirmReceive("MAL20260620150000ABCDEF01", "external-user-1", request);
    }

    @Test
    void statusSnapshotShouldProxyOrderSnapshot() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderStatusSnapshotView payload = new OrderStatusSnapshotView(
                "MAL20260620150000ABCDEF01",
                "MALL",
                "FULFILLING",
                "paid",
                "PROCESSING",
                "NONE",
                "NONE",
                "DELIVERING",
                "NONE",
                "PAY20260620150000ABCDEF01",
                1718870400000L,
                OffsetDateTime.parse("2026-06-20T16:00:00+08:00"),
                0L,
                List.of()
        );
        when(orderClient.statusSnapshot("MAL20260620150000ABCDEF01", "external-user-1"))
                .thenReturn(ApiResponse.ok(payload));

        ApiResponse<OrderStatusSnapshotView> response = controller.statusSnapshot(
                user,
                "MAL20260620150000ABCDEF01"
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isEqualTo(payload);
        verify(orderClient).statusSnapshot("MAL20260620150000ABCDEF01", "external-user-1");
    }

    @Test
    void ticketStatusSnapshotShouldSyncZhiyoubaoAndReturnLatestStatus() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                mock(PromotionClient.class),
                mock(PayClient.class),
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-07-11T10:30:00Z")
        );
        OrderStatusSnapshotView waiting = ticketSnapshot("WAIT_USE", "WAIT_USE", 0);
        OrderStatusSnapshotView used = ticketSnapshot("USED", "FULFILLED", 1);
        when(orderClient.statusSnapshot("TKT2026071116131648385222B", "external-user-1"))
                .thenReturn(ApiResponse.ok(waiting), ApiResponse.ok(used));
        when(orderClient.syncZhiyoubaoStatus("TKT2026071116131648385222B"))
                .thenReturn(ApiResponse.ok(Map.of("code", "0", "alreadyCheckNum", "1")));

        ApiResponse<OrderStatusSnapshotView> response = controller.statusSnapshot(
                user,
                "TKT2026071116131648385222B"
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().orderStatus()).isEqualTo("USED");
        assertThat(response.data().fulfillmentStatus()).isEqualTo("FULFILLED");
        assertThat(response.data().ticketVouchersSummary()).singleElement()
                .satisfies(ticket -> assertThat(ticket.usedNum()).isEqualTo(1));
        verify(orderClient).syncZhiyoubaoStatus("TKT2026071116131648385222B");
        verify(orderClient, times(2)).statusSnapshot("TKT2026071116131648385222B", "external-user-1");
    }

    @Test
    void ticketDetailShouldReturnCachedStatusWithoutBlockingZhiyoubaoSync() {
        OrderClient orderClient = mock(OrderClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                mock(PromotionClient.class),
                mock(PayClient.class),
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-07-11T10:30:00Z")
        );
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-07-11T16:13:16+08:00");
        OrderView waiting = buildOrder(
                "TKT2026071116131648385222B",
                "TICKET",
                "WAIT_USE",
                createdAt,
                createdAt.plusMinutes(1)
        );
        when(orderClient.detailForScope(
                "TKT2026071116131648385222B",
                "external-user-1",
                "",
                "",
                "",
                true
        )).thenReturn(ApiResponse.ok(waiting));
        when(orderClient.syncZhiyoubaoStatus("TKT2026071116131648385222B"))
                .thenReturn(ApiResponse.ok(Map.of("code", "0", "alreadyCheckNum", "1")));

        ApiResponse<BffOrderView> response = controller.detail(user, "TKT2026071116131648385222B");

        assertThat(response.success()).isTrue();
        assertThat(response.data().orderStatus()).isEqualTo("WAIT_USE");
        verify(orderClient, timeout(2000)).syncZhiyoubaoStatus("TKT2026071116131648385222B");
        verify(orderClient, times(1)).detailForScope(
                "TKT2026071116131648385222B",
                "external-user-1",
                "",
                "",
                "",
                true
        );
    }

    @Test
    void detailShouldIncludeCouponFactsFromPromotionService() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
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
        OrderView order = new OrderView(
                "TKT20260620150000ABCDEF01",
                "external-user-1",
                "TICKET",
                "REFUNDING",
                "WECHAT",
                "WECHAT",
                6800L,
                0L,
                1200L,
                0L,
                5600L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "paid",
                List.of("CP-SEL-001", "CP-RET-001"),
                "张三",
                "13800000000",
                null,
                Map.of(),
                List.of(),
                List.of(),
                List.of(Map.<String, Object>of(
                        "cardId", "AC202606250001",
                        "status", "PENDING_ACTIVATION"
                )),
                OffsetDateTime.parse("2026-06-20T15:05:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:30:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:00:00+08:00"),
                OffsetDateTime.parse("2026-06-20T15:10:00+08:00")
        );
        PromotionOrderCouponFactsView facts = new PromotionOrderCouponFactsView(
                List.of("CP-SEL-001"),
                List.of(),
                List.of(),
                List.of("CP-RET-001"),
                List.of(),
                List.of(new OrderCouponFactView("CP-SEL-001", "门票订单券", "门票订单券")),
                List.of(),
                List.of(),
                List.of(new OrderCouponFactView("CP-RET-001", "退款返还券", "退款返还券")),
                List.of(new OrderRejectedCouponView("CP-PEND-001", "退款返还待人工审核", "退款返还待人工审核", "pendingReview"))
        );
        when(orderClient.detailForScope("TKT20260620150000ABCDEF01", "external-user-1", "", "", "", true))
                .thenReturn(ApiResponse.ok(order));
        when(promotionClient.orderCouponFacts("external-user-1", "TKT20260620150000ABCDEF01", "promotion-1"))
                .thenReturn(ApiResponse.ok(facts));

        ApiResponse<BffOrderView> response = controller.detail(user, "TKT20260620150000ABCDEF01");

        assertThat(response.success()).isTrue();
        assertThat(response.data().appliedCouponNos()).containsExactly("CP-SEL-001");
        assertThat(response.data().appliedCoupons())
                .extracting(coupon -> coupon.couponNo(), coupon -> coupon.displayName())
                .containsExactly(tuple("CP-SEL-001", "门票订单券"));
        assertThat(response.data().refundReturnedCouponNos()).containsExactly("CP-RET-001");
        assertThat(response.data().refundReturnedCoupons())
                .extracting(coupon -> coupon.couponNo(), coupon -> coupon.displayName())
                .containsExactly(tuple("CP-RET-001", "退款返还券"));
        assertThat(response.data().rejectedCoupons())
                .extracting(BffOrderRejectedCouponView::couponNo, BffOrderRejectedCouponView::status)
                .containsExactly(tuple("CP-PEND-001", "pendingReview"));
        assertThat(response.data().annualCards())
                .extracting(card -> card.get("cardId"))
                .containsExactly("AC202606250001");
        verify(promotionClient).orderCouponFacts("external-user-1", "TKT20260620150000ABCDEF01", "promotion-1");
    }

    @Test
    void detailShouldDegradeWhenCouponFactsCircuitBreakerHasNoFallback() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                mock(PayClient.class),
                mock(MemberClient.class),
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-07-15T01:29:00Z")
        );
        OrderView order = buildOrder(
                "TKT202607101737421099J222A",
                "TICKET",
                OffsetDateTime.parse("2026-07-10T17:37:42+08:00"),
                OffsetDateTime.parse("2026-07-10T17:38:00+08:00")
        );
        when(orderClient.detailForScope("TKT202607101737421099J222A", "external-user-1", "", "", "", true))
                .thenReturn(ApiResponse.ok(order));
        when(promotionClient.orderCouponFacts("external-user-1", "TKT202607101737421099J222A", "promotion-1"))
                .thenThrow(new NoFallbackAvailableException(
                        "PROMOTION_SNAPSHOT_USER_NOT_MATCH",
                        new IllegalStateException("promotion snapshot does not belong to current user")
                ));

        ApiResponse<BffOrderView> response = controller.detail(user, "TKT202607101737421099J222A");

        assertThat(response.success()).isTrue();
        assertThat(response.data().orderNo()).isEqualTo("TKT202607101737421099J222A");
        assertThat(response.data().appliedCouponNos()).isNull();
        verify(promotionClient).orderCouponFacts("external-user-1", "TKT202607101737421099J222A", "promotion-1");
    }

    @Test
    void confirmShouldResolveMissingMemberLevelFromCurrentProfile() {
        OrderClient orderClient = mock(OrderClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        PayClient payClient = mock(PayClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                promotionClient,
                payClient,
                memberClient,
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-06-30T13:30:00Z")
        );
        OrderSelectionItem item = new OrderSelectionItem(
                "LINE-1",
                "H5MALL_PRODUCT_10707067101",
                "SKU-1",
                "SKU",
                1,
                Map.of()
        );
        OrderConfirmResponse confirmation = new OrderConfirmResponse(
                "MALL",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(),
                7900L,
                1000L,
                158L,
                0L,
                8742L,
                "QUOTE-MALL-L2",
                Map.of("quoteSnapshotNo", "QUOTE-MALL-L2"),
                Map.of(),
                List.of(),
                OffsetDateTime.parse("2026-06-30T21:30:00+08:00")
        );
        when(memberClient.findProfile(any())).thenReturn(ApiResponse.ok(memberProfile("L2")));
        when(orderClient.confirm(
                eq("external-user-1"),
                argThat(request -> request.sceneType() == OrderSceneType.MALL
                        && "L2".equals(request.memberLevel())
                        && "true".equals(request.context().get("memberCheckout"))
                        && "MEMBER_AUTHORIZED".equals(request.context().get("memberIdentitySource"))
                        && "MBR-TEST-001".equals(request.context().get("memberNo"))
                        && "13800000000".equals(request.context().get("memberPhone"))
                        && request.freightAmountCent() == 1000L)
        )).thenReturn(ApiResponse.ok(confirmation));

        ApiResponse<OrderConfirmResponse> response = controller.confirm(
                user,
                new OrderUnifiedRequest(
                        OrderSceneType.MALL,
                        null,
                        "MINI_PROGRAM",
                        "WECHAT",
                        List.of(item),
                        1000L,
                        List.of(),
                        Map.of(),
                        "张三",
                        "13800000000",
                        ""
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().quoteSnapshotNo()).isEqualTo("QUOTE-MALL-L2");
        verify(memberClient).findProfile(any());
        verify(orderClient).confirm(
                eq("external-user-1"),
                argThat(request -> "L2".equals(request.memberLevel()))
        );
    }

    @Test
    void confirmShouldSurfaceUpstreamBizMessageWhenCircuitBreakerWrapsFeignFailure() {
        OrderClient orderClient = mock(OrderClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderController controller = new BffOrderController(
                orderClient,
                mock(PromotionClient.class),
                mock(PayClient.class),
                memberClient,
                mock(MiniProgramAuthService.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx72b9e08ce45d3e79",
                "token-1",
                Instant.parse("2026-07-26T10:00:00Z")
        );
        when(memberClient.findProfile(any())).thenReturn(ApiResponse.ok(memberProfile("L1")));
        Request request = Request.create(
                Request.HttpMethod.POST,
                "/api/order/orders/confirm",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response responseBody = Response.builder()
                .status(400)
                .reason("Bad Request")
                .request(request)
                .body(
                        "{\"success\":false,\"code\":\"ORDER_TICKET_MIXED_PURCHASE_TYPES\","
                                + "\"message\":\"套餐、常规两日票、夜游票不可同时下单，请分开提交（当前包含：夜游票、套餐）\",\"data\":null}",
                        StandardCharsets.UTF_8
                )
                .build();
        FeignException feignException = FeignException.errorStatus("OrderClient#confirm", responseBody);
        when(orderClient.confirm(eq("external-user-1"), any(OrderUnifiedRequest.class)))
                .thenThrow(new NoFallbackAvailableException("confirm failed", feignException));

        ApiResponse<OrderConfirmResponse> response = controller.confirm(
                user,
                new OrderUnifiedRequest(
                        OrderSceneType.TICKET,
                        null,
                        "MINI_PROGRAM",
                        "WECHAT",
                        List.of(new OrderSelectionItem(
                                "1",
                                "10822",
                                "10822_standard",
                                "TICKET",
                                1,
                                Map.of("visitDate", "2026-07-27")
                        )),
                        0L,
                        List.of(),
                        Map.of("visitDate", "2026-07-27"),
                        "张三",
                        "13800000000",
                        ""
                )
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("ORDER_TICKET_MIXED_PURCHASE_TYPES");
        assertThat(response.message()).contains("不可同时下单");
    }

    private OrderView buildOrder(String orderNo, String sceneType, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        return buildOrder(orderNo, sceneType, "PENDING_PAYMENT", createdAt, updatedAt);
    }

    private OrderView buildOrder(
            String orderNo,
            String sceneType,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            List<OrderItemView> items
    ) {
        return buildOrder(orderNo, sceneType, "PENDING_PAYMENT", createdAt, updatedAt, items);
    }

    private OrderStatusSnapshotView ticketSnapshot(
            String orderStatus,
            String fulfillmentStatus,
            int usedNum
    ) {
        return new OrderStatusSnapshotView(
                "TKT2026071116131648385222B",
                "TICKET",
                orderStatus,
                "paid",
                fulfillmentStatus,
                "NONE",
                "NONE",
                "NONE",
                "NONE",
                "PAY2026071116131648385222B",
                1L + usedNum,
                OffsetDateTime.parse("2026-07-11T18:30:00+08:00").plusMinutes(usedNum),
                1L + usedNum,
                List.of(new OrderStatusSnapshotView.TicketVoucherSummary(
                        "TKT2026071116131648385222B-1",
                        "TKT2026071116131648385222B-1",
                        fulfillmentStatus,
                        usedNum,
                        1
                ))
        );
    }

    private OrderView buildMallCompletedOrderWithItems(String orderNo, List<String> itemIds) {
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-07-01T22:59:38+08:00");
        return new OrderView(
                orderNo,
                "external-user-1",
                "MALL",
                "COMPLETED",
                "WECHAT",
                "WECHAT",
                10800L,
                0L,
                0L,
                0L,
                10800L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "paid",
                List.of(),
                "张三",
                "13800000000",
                null,
                Map.of(),
                itemIds.stream()
                        .map(itemId -> new OrderItemView(
                                itemId,
                                itemId,
                                "MALL_PRODUCT",
                                "商城商品",
                                "category",
                                "brand",
                                10800L,
                                1,
                                10800L,
                                Map.of()
                        ))
                        .toList(),
                List.of(),
                List.of(),
                createdAt,
                createdAt.plusMinutes(30),
                createdAt,
                createdAt.plusMinutes(5)
        );
    }

    private Map<String, Object> reviewLookup(String orderNo, String itemId) {
        return Map.of(
                "orderNo", orderNo,
                "itemId", itemId,
                "reviewId", "RV-" + itemId,
                "reviewStatus", "pendingReview"
        );
    }

    private void stubNonMemberOrderList(OrderClient orderClient, String sceneType, long total, List<OrderView> orders) {
        when(orderClient.listForScope(
                eq("external-user-1"),
                eq(""),
                eq(""),
                eq(""),
                eq(true),
                eq(sceneType),
                any(),
                any(),
                eq(1),
                eq(100)
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(total, orders, 1, 100)));
    }

    private void verifyNonMemberOrderList(OrderClient orderClient, String sceneType) {
        verify(orderClient).listForScope(
                eq("external-user-1"),
                eq(""),
                eq(""),
                eq(""),
                eq(true),
                eq(sceneType),
                any(),
                any(),
                eq(1),
                eq(100)
        );
    }

    private void stubNonMemberOrderPage(OrderClient orderClient, String sceneType, String status, long total, List<OrderView> orders) {
        when(orderClient.listForScope(
                eq("external-user-1"),
                eq(""),
                eq(""),
                eq(""),
                eq(true),
                eq(sceneType),
                eq(status),
                any(),
                any(),
                eq(1),
                eq(10)
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(total, orders, 1, 10)));
    }

    private void stubMemberOrderPage(OrderClient orderClient, String sceneType, String status, long total, List<OrderView> orders) {
        when(orderClient.listForScope(
                eq("external-user-1"),
                eq("MBR-TEST-001"),
                eq("13800000000"),
                eq(""),
                eq(true),
                eq(sceneType),
                eq(status),
                any(),
                any(),
                eq(1),
                eq(10)
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(total, orders, 1, 10)));
    }

    private void stubNonMemberAggregate(OrderClient orderClient, String sceneType, OrderAggregateCountsView aggregate) {
        when(orderClient.aggregateCountsForScope(
                eq("external-user-1"),
                eq(""),
                eq(""),
                eq(""),
                eq(true),
                eq(sceneType),
                any(),
                any()
        )).thenReturn(ApiResponse.ok(aggregate));
    }

    private void stubMemberAggregate(OrderClient orderClient, String sceneType, OrderAggregateCountsView aggregate) {
        when(orderClient.aggregateCountsForScope(
                eq("external-user-1"),
                eq("MBR-TEST-001"),
                eq("13800000000"),
                eq(""),
                eq(true),
                eq(sceneType),
                any(),
                any()
        )).thenReturn(ApiResponse.ok(aggregate));
    }

    private OrderAggregateCountsView aggregateCounts(
            long total,
            Map<String, Long> statusCounts,
            Map<String, Long> tabCounts,
            Map<String, Long> sceneCounts
    ) {
        return new OrderAggregateCountsView(
                total,
                statusCounts,
                tabCounts,
                sceneCounts,
                List.of(
                        new OrderTabCountView("all", "全部", tabCounts.getOrDefault("all", 0L)),
                        new OrderTabCountView("pendingPay", "待付款", tabCounts.getOrDefault("pendingPay", 0L)),
                        new OrderTabCountView("pendingReceive", "待使用", tabCounts.getOrDefault("pendingReceive", 0L)),
                        new OrderTabCountView("pendingReview", "待评价", tabCounts.getOrDefault("pendingReview", 0L)),
                        new OrderTabCountView("aftersale", "退款/售后", tabCounts.getOrDefault("aftersale", 0L))
                )
        );
    }

    private void stubMemberOrderList(OrderClient orderClient, String sceneType, long total, List<OrderView> orders) {
        when(orderClient.listForScope(
                eq("external-user-1"),
                eq("MBR-TEST-001"),
                eq("13800000000"),
                eq(""),
                eq(true),
                eq(sceneType),
                any(),
                any(),
                eq(1),
                eq(100)
        )).thenReturn(ApiResponse.ok(new OrderPageResult<>(total, orders, 1, 100)));
    }

    private CrmMemberProfileView memberProfile(String levelCode) {
        return new CrmMemberProfileView(
                "MBR-TEST-001",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "external-user-1",
                "微信用户",
                null,
                "13800000000",
                null,
                null,
                "UNKNOWN",
                null,
                null,
                null,
                null,
                null,
                null,
                levelCode,
                "测试会员",
                2,
                "#F06292",
                null,
                6000L,
                null,
                null,
                null,
                0L,
                0,
                0,
                0L,
                "ENABLED",
                OffsetDateTime.parse("2026-06-30T21:30:00+08:00"),
                OffsetDateTime.parse("2026-06-30T21:30:00+08:00")
        );
    }

    private OrderView buildOrder(
            String orderNo,
            String sceneType,
            String orderStatus,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        return buildOrder(orderNo, sceneType, orderStatus, createdAt, updatedAt, List.of());
    }

    private OrderView buildOrder(
            String orderNo,
            String sceneType,
            String orderStatus,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            List<OrderItemView> items
    ) {
        return new OrderView(
                orderNo,
                "external-user-1",
                sceneType,
                orderStatus,
                "WECHAT",
                "WECHAT",
                6800L,
                0L,
                0L,
                0L,
                6800L,
                "quote-1",
                "promotion-1",
                "pay-1",
                "unpaid",
                List.of(),
                "张三",
                "13800000000",
                null,
                Map.of(),
                items,
                List.of(),
                List.of(),
                null,
                createdAt.plusMinutes(30),
                createdAt,
                updatedAt
        );
    }
}
