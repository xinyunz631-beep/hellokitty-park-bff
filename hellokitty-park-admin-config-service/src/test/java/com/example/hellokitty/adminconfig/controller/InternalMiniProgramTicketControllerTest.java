package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.service.TicketAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InternalMiniProgramTicketControllerTest {

    private static final Clock AFTER_DAILY_SALE_CLOCK = Clock.fixed(
            Instant.parse("2026-06-25T08:01:00Z"),
            ZoneId.of("Asia/Shanghai")
    );

    @Test
    void productsShouldFilterCurrentDailySaleClosedItemsWithoutVisitDate() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        when(service.products(
                eq(null),
                eq(List.of("draft", "pendingReview", "published")),
                eq(null),
                eq(null),
                eq("miniProgram"),
                eq(1),
                eq(100)
        )).thenReturn(new PageResult<>(
                2,
                List.of(
                        product("11060", "十周年单人年卡", "00:00", "16:00"),
                        product("OPEN", "夜场票", "00:00", "23:59")
                ),
                1,
                100
        ));

        ApiResponse<PageResult<TicketProductView>> response = controller.products(
                null,
                null,
                null,
                null,
                1,
                100
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().list())
                .extracting(TicketProductView::productCode)
                .containsExactly("OPEN");
        assertThat(response.data().total()).isEqualTo(1L);
    }

    @Test
    void productsShouldKeepFutureDailySaleClosedItemsWhenVisitDateIsFuture() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        when(service.products(
                eq(null),
                eq(List.of("draft", "pendingReview", "published")),
                eq(null),
                eq(null),
                eq("miniProgram"),
                eq(1),
                eq(100)
        )).thenReturn(new PageResult<>(
                2,
                List.of(
                        product("11060", "十周年单人年卡", "00:00", "16:00"),
                        product("OPEN", "夜场票", "00:00", "23:59")
                ),
                1,
                100
        ));

        ApiResponse<PageResult<TicketProductView>> response = controller.products(
                null,
                null,
                null,
                "2026-06-27",
                1,
                100
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().list())
                .extracting(TicketProductView::productCode)
                .containsExactly("11060", "OPEN");
        assertThat(response.data().total()).isEqualTo(2L);
    }

    @Test
    void productShouldReturnDailySaleClosedItemWithoutVisitDate() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        when(service.product("11060")).thenReturn(product("11060", "十周年单人年卡", "00:00", "16:00"));

        ApiResponse<TicketProductView> response = controller.product("11060");

        assertThat(response.success()).isTrue();
        assertThat(response.data().productCode()).isEqualTo("11060");
    }

    @Test
    void calendarBatchShouldMarkCurrentDailySaleClosedItemNotSaleable() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        TicketCalendarBatchRequest request = new TicketCalendarBatchRequest(
                "MINI_PROGRAM",
                List.of("11060"),
                "2026-06-25",
                "2026-06-25",
                "2026-06-25"
        );
        when(service.inventoryCalendarBatch(request)).thenReturn(new TicketCalendarBatchResponse(
                "ticket-calendar-batch-test",
                List.of(new TicketCalendarBatchResponse.ProductCalendarView(
                        "11060",
                        "SUCCESS",
                        "",
                        List.of(new TicketCalendarBatchResponse.CalendarDayView(
                                "2026-06-25",
                                100L,
                                1000,
                                "ON_SALE",
                                ""
                        ))
                ))
        ));
        when(service.product("11060")).thenReturn(product("11060", "十周年单人年卡", "00:00", "16:00"));

        ApiResponse<TicketCalendarBatchResponse> response = controller.calendarBatch(request);

        assertThat(response.success()).isTrue();
        TicketCalendarBatchResponse.ProductCalendarView calendar = response.data().calendars().get(0);
        assertThat(calendar.status()).isEqualTo("NOT_SALEABLE");
        assertThat(calendar.message()).isEqualTo("当前不在每日售卖时间段内：00:00-16:00");
        assertThat(calendar.days()).isEmpty();
    }

    @Test
    void calendarBatchShouldKeepFutureDailySaleClosedItemSaleable() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        TicketCalendarBatchRequest request = new TicketCalendarBatchRequest(
                "MINI_PROGRAM",
                List.of("11060"),
                "2026-06-27",
                "2026-06-27",
                "2026-06-27"
        );
        when(service.inventoryCalendarBatch(request)).thenReturn(new TicketCalendarBatchResponse(
                "ticket-calendar-batch-test",
                List.of(new TicketCalendarBatchResponse.ProductCalendarView(
                        "11060",
                        "SUCCESS",
                        "",
                        List.of(new TicketCalendarBatchResponse.CalendarDayView(
                                "2026-06-27",
                                100L,
                                1000,
                                "ON_SALE",
                                ""
                        ))
                ))
        ));
        when(service.product("11060")).thenReturn(product("11060", "十周年单人年卡", "00:00", "16:00"));

        ApiResponse<TicketCalendarBatchResponse> response = controller.calendarBatch(request);

        assertThat(response.success()).isTrue();
        TicketCalendarBatchResponse.ProductCalendarView calendar = response.data().calendars().get(0);
        assertThat(calendar.status()).isEqualTo("SUCCESS");
        assertThat(calendar.days()).hasSize(1);
        assertThat(calendar.days().get(0).date()).isEqualTo("2026-06-27");
    }

    @Test
    void calendarShouldKeepFutureDailySaleClosedItemSaleable() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        when(service.product("11060")).thenReturn(product("11060", "十周年单人年卡", "00:00", "16:00"));
        when(service.inventoryDays("11060", "11060_standard", "2026-06-27", "2026-06-27", "published", "onSale", 1, 30))
                .thenReturn(new PageResult<>(
                        1,
                        List.of(inventoryDay("2026-06-27")),
                        1,
                        30
                ));

        ApiResponse<PageResult<TicketInventoryDayView>> response = controller.calendar(
                "11060",
                "11060_standard",
                "2026-06-27",
                "2026-06-27",
                1,
                30
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().list()).hasSize(1);
        assertThat(response.data().list().get(0).date()).isEqualTo("2026-06-27");
    }

    @Test
    void calendarShouldFilterCurrentDailySaleClosedDay() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        when(service.product("11060")).thenReturn(product("11060", "十周年单人年卡", "00:00", "16:00"));
        when(service.inventoryDays("11060", "11060_standard", "2026-06-25", "2026-06-25", "published", "onSale", 1, 30))
                .thenReturn(new PageResult<>(
                        1,
                        List.of(inventoryDay("2026-06-25")),
                        1,
                        30
                ));

        ApiResponse<PageResult<TicketInventoryDayView>> response = controller.calendar(
                "11060",
                "11060_standard",
                "2026-06-25",
                "2026-06-25",
                1,
                30
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().list()).isEmpty();
    }

    private TicketInventoryDayView inventoryDay(String date) {
        return new TicketInventoryDayView(
                "INV-" + date,
                "11060",
                "11060_standard",
                date,
                100L,
                1000,
                0,
                0,
                1000,
                0,
                "published",
                "",
                "onSale",
                "",
                "tester",
                "2026-06-25 15:59"
        );
    }

    private TicketProductView product(String productCode, String title, String dailySaleStartTime, String dailySaleEndTime) {
        return new TicketProductView(
                productCode,
                productCode,
                1,
                title,
                "副标题",
                "annualPass",
                "annualCard",
                "年卡",
                "single",
                "daily",
                "ANNUAL_CARD_ASSET",
                true,
                List.of("travelerName", "travelerPhone", "travelerIdCard"),
                "singleTraveler",
                List.of("ID_CARD"),
                List.of("ID_CARD", "QR_CODE"),
                "按年卡规则入园",
                Map.of(),
                List.of(),
                List.of(),
                "hot",
                39900L,
                49900L,
                "daily",
                "2026-06-01 00:00",
                "2026-07-31 23:59",
                dailySaleStartTime,
                dailySaleEndTime,
                "2026-06-01",
                "2026-07-31",
                List.of(),
                "全天",
                "Hello Kitty 乐园",
                "400-000-0000",
                "预定须知",
                "按票务规则处理",
                false,
                null,
                List.of(),
                List.of(),
                List.of("ID_CARD"),
                true,
                true,
                false,
                List.of(),
                List.of(),
                List.of(new TicketProductView.SkuRule(
                        productCode + "_standard",
                        productCode,
                        productCode + "_standard",
                        "标准票",
                        title,
                        39900L,
                        49900L,
                        1,
                        4,
                        "singleTraveler",
                        List.of("adult"),
                        List.of("travelerName", "travelerPhone", "travelerIdCard"),
                        true,
                        true,
                        "",
                        "idCard",
                        "PST20141126001196",
                        true,
                        "按票务规则处理",
                        null,
                        null,
                        null
                )),
                "published",
                List.of("miniProgram"),
                "2026-06-01 00:00",
                "2026-07-31 23:59",
                "tester",
                "2026-06-25 15:59"
        );
    }
}
