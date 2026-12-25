package com.example.hellokitty.bff.controller.ticket;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderSceneType;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffTicketControllerTest {

    @Test
    void calendarBatchShouldNormalizeReadonlyBatchRequest() {
        OrderClient adminConfigClient = mock(OrderClient.class);
        BffTicketController controller = new BffTicketController(adminConfigClient);
        BffTicketRecords.CalendarBatchResponse payload = new BffTicketRecords.CalendarBatchResponse(
                "ticket-calendar-batch-001",
                List.of(new BffTicketRecords.ProductCalendar(
                        "TICKET_001",
                        "SUCCESS",
                        "",
                        List.of(new BffTicketRecords.CalendarDay(
                                "2026-06-21",
                                6800L,
                                12,
                                "ON_SALE",
                                ""
                        ))
                ))
        );
        when(adminConfigClient.miniProgramTicketCalendarBatch(any())).thenReturn(ApiResponse.ok(payload));

        ApiResponse<BffTicketRecords.CalendarBatchResponse> response = controller.calendarBatch(
                null,
                new BffTicketRecords.CalendarBatchRequest(
                        null,
                        List.of(" TICKET_001 ", "TICKET_001", "TICKET_002"),
                        "2026-06-21",
                        "2026-06-22",
                        "2026-06-21",
                        true
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().traceId()).isEqualTo("ticket-calendar-batch-001");
        verify(adminConfigClient).miniProgramTicketCalendarBatch(argThat(request ->
                "MINI_PROGRAM".equals(request.channel())
                        && request.safeProductCodes().equals(List.of("TICKET_001", "TICKET_002"))
                        && "2026-06-21".equals(request.startDate())
                        && "2026-06-22".equals(request.endDate())
                        && Boolean.TRUE.equals(request.includeSkuInventory())
        ));
    }

    @Test
    void calendarBatchShouldRejectTooLargeDateRange() {
        OrderClient adminConfigClient = mock(OrderClient.class);
        BffTicketController controller = new BffTicketController(adminConfigClient);

        assertThatThrownBy(() -> controller.calendarBatch(
                null,
                new BffTicketRecords.CalendarBatchRequest(
                        "MINI_PROGRAM",
                        List.of("TICKET_001"),
                        "2026-06-01",
                        "2026-08-10",
                        "2026-06-01"
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_DATE_RANGE_INVALID");
    }

    @Test
    void quoteShouldDelegateToOrderConfirm() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketController controller = new BffTicketController(orderClient);
        OrderSubmitItem submitItem = new OrderSubmitItem(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年单人年卡",
                "annualCard",
                "brand",
                100L,
                1,
                Map.of("skuId", "11060_standard", "visitDate", "2026-06-27")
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
                "QUOTE-11060-20260627",
                Map.of("quoteSnapshotNo", "QUOTE-11060-20260627"),
                Map.of("visitDate", "2026-06-27"),
                List.of(),
                OffsetDateTime.parse("2026-06-25T17:01:00+08:00")
        );
        when(orderClient.confirm(eq(""), argThat((OrderUnifiedRequest request) ->
                request.sceneType() == OrderSceneType.TICKET
                        && "11060".equals(request.items().get(0).itemId())
                        && "11060_standard".equals(request.items().get(0).skuId())
                        && "2026-06-27".equals(request.items().get(0).attributes().get("visitDate"))
        ))).thenReturn(ApiResponse.ok(confirmation));

        ApiResponse<BffTicketRecords.QuoteResponse> response = controller.quote(
                null,
                new BffTicketRecords.QuoteRequest(
                        List.of(new BffTicketRecords.QuoteItem(
                                "11060",
                                "11060_standard",
                                null,
                                "2026-06-27",
                                1,
                                Map.of()
                        )),
                        "MINI_PROGRAM",
                        null,
                        Map.of()
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().quoteNo()).isEqualTo("QUOTE-11060-20260627");
        assertThat(response.data().payableAmountCent()).isEqualTo(100L);
        assertThat(response.data().items()).hasSize(1);
        assertThat(response.data().items().get(0).visitDate()).isEqualTo("2026-06-27");
        verify(orderClient).confirm(eq(""), any(OrderUnifiedRequest.class));
    }

    @Test
    void quoteShouldSurfaceOrderConfirmFailure() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketController controller = new BffTicketController(orderClient);
        when(orderClient.confirm(eq(""), any())).thenReturn(ApiResponse.failure(
                "BFF_TICKET_DAILY_SALE_TIME_CLOSED",
                "当前不在每日售卖时间段内：00:00-16:00"
        ));

        assertThatThrownBy(() -> controller.quote(
                null,
                new BffTicketRecords.QuoteRequest(
                        List.of(new BffTicketRecords.QuoteItem(
                                "11060",
                                "11060_standard",
                                null,
                                "2026-06-25",
                                1,
                                Map.of()
                        )),
                        "MINI_PROGRAM",
                        null,
                        Map.of()
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_QUOTE_FAILED");
    }

    @Test
    void bookingWindowShouldDelegateToOrderRuntime() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketController controller = new BffTicketController(orderClient);
        BffTicketRecords.BookingWindowView payload = new BffTicketRecords.BookingWindowView(
                "2026-12-25",
                "2026-12-25",
                "2027-06-22",
                180,
                "2027-06-22"
        );
        when(orderClient.miniProgramTicketBookingWindow()).thenReturn(ApiResponse.ok(payload));

        ApiResponse<BffTicketRecords.BookingWindowView> response = controller.bookingWindow(null);

        assertThat(response.success()).isTrue();
        assertThat(response.data().availableDays()).isEqualTo(180);
        assertThat(response.data().endDate()).isEqualTo("2027-06-22");
    }

    @Test
    void checkoutAvailableDatesShouldValidateAndDelegateToOrderRuntime() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketController controller = new BffTicketController(orderClient);
        BffTicketRecords.CheckoutAvailableDatesResponse payload = new BffTicketRecords.CheckoutAvailableDatesResponse(
                "2026-12-25",
                "2026-12-25",
                "2027-06-22",
                List.of(new BffTicketRecords.CheckoutAvailableDateDay(
                        "2026-12-25",
                        true,
                        52000L,
                        86,
                        "",
                        List.of(new BffTicketRecords.CheckoutAvailableDateItem(
                                "HKP-TICKET-ADULT",
                                "sku_adult",
                                2,
                                23000L,
                                120,
                                true,
                                ""
                        ))
                ))
        );
        when(orderClient.miniProgramTicketCheckoutAvailableDates(any())).thenReturn(ApiResponse.ok(payload));

        ApiResponse<BffTicketRecords.CheckoutAvailableDatesResponse> response = controller.checkoutAvailableDates(
                null,
                new BffTicketRecords.CheckoutAvailableDatesRequest(
                        List.of(new BffTicketRecords.CheckoutAvailableDateItemRequest(" HKP-TICKET-ADULT ", " sku_adult ", 2)),
                        "2026-12-25",
                        "2027-06-22"
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().days()).hasSize(1);
        verify(orderClient).miniProgramTicketCheckoutAvailableDates(argThat(req ->
                req.safeItems().size() == 1
                        && "HKP-TICKET-ADULT".equals(req.safeItems().get(0).productCode())
                        && "sku_adult".equals(req.safeItems().get(0).skuId())
                        && Integer.valueOf(2).equals(req.safeItems().get(0).quantity())
                        && "2026-12-25".equals(req.startDate())
                        && "2027-06-22".equals(req.endDate())
        ));
    }

    @Test
    void checkoutAvailableDatesShouldRejectInvalidItemsAndRange() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketController controller = new BffTicketController(orderClient);

        assertThatThrownBy(() -> controller.checkoutAvailableDates(
                null,
                new BffTicketRecords.CheckoutAvailableDatesRequest(List.of(), null, null)
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED");

        assertThatThrownBy(() -> controller.checkoutAvailableDates(
                null,
                new BffTicketRecords.CheckoutAvailableDatesRequest(
                        List.of(new BffTicketRecords.CheckoutAvailableDateItemRequest("HKP-1", null, 0)),
                        null,
                        null
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED");

        assertThatThrownBy(() -> controller.checkoutAvailableDates(
                null,
                new BffTicketRecords.CheckoutAvailableDatesRequest(
                        List.of(new BffTicketRecords.CheckoutAvailableDateItemRequest("HKP-1", null, 1)),
                        "2026-12-25",
                        "2027-06-23"
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_DATE_RANGE_INVALID");
    }
}
