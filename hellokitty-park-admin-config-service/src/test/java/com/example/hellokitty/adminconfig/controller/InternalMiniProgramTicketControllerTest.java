package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.service.TicketAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InternalMiniProgramTicketControllerTest {

    private static final Clock AFTER_DAILY_SALE_CLOCK = Clock.fixed(
            Instant.parse("2026-06-25T08:01:00Z"),
            ZoneId.of("Asia/Shanghai")
    );

    @Test
    void productsShouldFilterOutCurrentDailySaleClosedItems() {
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
    void productShouldRejectCurrentDailySaleClosedItem() {
        TicketAdminService service = mock(TicketAdminService.class);
        InternalMiniProgramTicketController controller = new InternalMiniProgramTicketController(
                service,
                AFTER_DAILY_SALE_CLOCK
        );
        when(service.product("11060")).thenReturn(product("11060", "十周年单人年卡", "00:00", "16:00"));

        assertThatThrownBy(() -> controller.product("11060"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_PRODUCT_DAILY_SALE_CLOSED");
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

    private TicketProductView product(String productCode, String title, String dailySaleStartTime, String dailySaleEndTime) {
        return new TicketProductView(
                productCode,
                productCode,
                title,
                "副标题",
                "annualPass",
                "annualCard",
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
                        "按票务规则处理"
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
