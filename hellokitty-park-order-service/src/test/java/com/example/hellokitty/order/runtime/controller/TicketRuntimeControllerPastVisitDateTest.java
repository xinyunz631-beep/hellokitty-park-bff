package com.example.hellokitty.order.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryDayView;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.runtime.ticket.TicketRuntimeService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketRuntimeControllerPastVisitDateTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-07-30T01:53:00Z"),
            ZoneId.of("Asia/Shanghai")
    );

    @Test
    void productsShouldReturnEmptyWhenVisitDateBeforeServerToday() {
        TicketRuntimeService ticketRuntimeService = mock(TicketRuntimeService.class);
        TicketRuntimeController controller = new TicketRuntimeController(ticketRuntimeService, CLOCK);

        ApiResponse<PageResult<TicketProductView>> response = controller.products(
                null, null, null, "2026-07-29", 1, 20
        );

        assertThat(response.data().total()).isZero();
        assertThat(response.data().list()).isEmpty();
        verify(ticketRuntimeService, never()).products(
                any(), anyList(), any(), any(), any(), any(), anyInt(), anyInt()
        );
    }

    @Test
    void calendarBatchShouldMarkPastDaysNotSaleable() {
        TicketRuntimeService ticketRuntimeService = mock(TicketRuntimeService.class);
        TicketRuntimeController controller = new TicketRuntimeController(ticketRuntimeService, CLOCK);
        TicketProductView product = mock(TicketProductView.class);
        when(product.productCode()).thenReturn("HKP-PKG-SUMMER-FAM-2D");
        when(product.publishStatus()).thenReturn("published");
        when(product.channels()).thenReturn(List.of("miniProgram"));
        when(product.dailySaleStartTime()).thenReturn("00:00");
        when(product.dailySaleEndTime()).thenReturn("23:59");
        when(ticketRuntimeService.product("HKP-PKG-SUMMER-FAM-2D")).thenReturn(product);
        when(ticketRuntimeService.inventoryCalendarBatch(any())).thenReturn(new TicketCalendarBatchResponse(
                "trace-1",
                List.of(new TicketCalendarBatchResponse.ProductCalendarView(
                        "HKP-PKG-SUMMER-FAM-2D",
                        "SUCCESS",
                        "",
                        List.of(new TicketCalendarBatchResponse.CalendarDayView(
                                "2026-07-29",
                                39900L,
                                10,
                                "ON_SALE",
                                "",
                                List.of(new TicketCalendarBatchResponse.SkuInventoryView(
                                        "HKP-PKG-SUMMER-FAM-2D_standard",
                                        "standard",
                                        39900L,
                                        10,
                                        0,
                                        0,
                                        10,
                                        "published",
                                        "onSale",
                                        null,
                                        null
                                ))
                        ))
                ))
        ));

        ApiResponse<TicketCalendarBatchResponse> response = controller.calendarBatch(new TicketCalendarBatchRequest(
                "MINI_PROGRAM",
                List.of("HKP-PKG-SUMMER-FAM-2D"),
                "2026-07-29",
                "2026-07-29",
                "2026-07-29",
                true
        ));

        TicketCalendarBatchResponse.CalendarDayView day = response.data().calendars().get(0).days().get(0);
        assertThat(day.saleStatus()).isEqualTo("NOT_SALEABLE");
        assertThat(day.restrictionReason()).isEqualTo("游玩日期不能早于今天");
        assertThat(day.availableStock()).isZero();
        assertThat(day.skuInventories().get(0).saleStatus()).isEqualTo("closed");
        assertThat(response.data().calendars().get(0).status()).isEqualTo("NOT_SALEABLE");
    }

    @Test
    void calendarShouldDropPastOnSaleDays() {
        TicketRuntimeService ticketRuntimeService = mock(TicketRuntimeService.class);
        TicketRuntimeController controller = new TicketRuntimeController(ticketRuntimeService, CLOCK);
        TicketProductView product = mock(TicketProductView.class);
        when(product.productCode()).thenReturn("11060");
        when(product.publishStatus()).thenReturn("published");
        when(product.channels()).thenReturn(List.of("miniProgram"));
        when(product.dailySaleStartTime()).thenReturn("00:00");
        when(product.dailySaleEndTime()).thenReturn("23:59");
        when(ticketRuntimeService.product("11060")).thenReturn(product);
        when(ticketRuntimeService.inventoryDays(
                eq("11060"), isNull(), eq("2026-07-29"), eq("2026-07-29"),
                eq("published"), eq("onSale"), eq(1), eq(30)
        )).thenReturn(new PageResult<>(1, List.of(new TicketInventoryDayView(
                "INV-1",
                "11060",
                "11060_standard",
                "2026-07-29",
                100L,
                10,
                0,
                0,
                10,
                0,
                "published",
                null,
                "onSale",
                null,
                "ops",
                "2026-07-29 10:00"
        )), 1, 1, 30));

        ApiResponse<PageResult<TicketInventoryDayView>> response = controller.calendar(
                "11060", null, "2026-07-29", "2026-07-29", 1, 30
        );

        assertThat(response.data().list()).isEmpty();
        assertThat(response.data().total()).isZero();
    }

    @Test
    void productsShouldShowFutureDateInsideSaleRangeBeforeSaleStarts() {
        Clock clock = Clock.fixed(Instant.parse("2026-09-24T08:13:00Z"), ZoneId.of("Asia/Shanghai"));
        TicketRuntimeService ticketRuntimeService = mock(TicketRuntimeService.class);
        TicketRuntimeController controller = new TicketRuntimeController(ticketRuntimeService, clock);
        TicketProductView product = fastPassOnSale("2026-09-25 00:00", "2026-09-27 23:59");
        when(ticketRuntimeService.products(
                isNull(), anyList(), isNull(), isNull(), eq("miniProgram"), eq(LocalDate.parse("2026-09-25")), eq(1), eq(20)
        )).thenReturn(new PageResult<>(1, List.of(product), 1, 1, 20));

        ApiResponse<PageResult<TicketProductView>> response = controller.products(
                null, null, null, "2026-09-25", 1, 20
        );

        assertThat(response.data().list()).containsExactly(product);
    }

    @Test
    void productsShouldHideTodayAfterDailySaleEndAndKeepTomorrow() {
        Clock clock = Clock.fixed(Instant.parse("2026-09-24T08:13:00Z"), ZoneId.of("Asia/Shanghai"));
        TicketRuntimeService ticketRuntimeService = mock(TicketRuntimeService.class);
        TicketRuntimeController controller = new TicketRuntimeController(ticketRuntimeService, clock);
        TicketProductView product = fastPassOnSale("2026-09-24 00:00", "2026-09-27 23:59");
        when(ticketRuntimeService.products(
                isNull(), anyList(), isNull(), isNull(), eq("miniProgram"), eq(LocalDate.parse("2026-09-24")), eq(1), eq(20)
        )).thenReturn(new PageResult<>(1, List.of(product), 1, 1, 20));
        when(ticketRuntimeService.products(
                isNull(), anyList(), isNull(), isNull(), eq("miniProgram"), eq(LocalDate.parse("2026-09-25")), eq(1), eq(20)
        )).thenReturn(new PageResult<>(1, List.of(product), 1, 1, 20));

        assertThat(controller.products(null, null, null, "2026-09-24", 1, 20).data().list()).isEmpty();
        assertThat(controller.products(null, null, null, "2026-09-25", 1, 20).data().list()).containsExactly(product);
    }

    @Test
    void productsShouldHideDateOutsideSaleRange() {
        Clock clock = Clock.fixed(Instant.parse("2026-09-24T08:13:00Z"), ZoneId.of("Asia/Shanghai"));
        TicketRuntimeService ticketRuntimeService = mock(TicketRuntimeService.class);
        TicketRuntimeController controller = new TicketRuntimeController(ticketRuntimeService, clock);
        TicketProductView product = fastPassOnSale("2026-09-25 00:00", "2026-09-27 23:59");
        when(ticketRuntimeService.products(
                isNull(), anyList(), isNull(), isNull(), eq("miniProgram"), eq(LocalDate.parse("2026-09-24")), eq(1), eq(20)
        )).thenReturn(new PageResult<>(1, List.of(product), 1, 1, 20));

        ApiResponse<PageResult<TicketProductView>> response = controller.products(
                null, null, null, "2026-09-24", 1, 20
        );

        assertThat(response.data().list()).isEmpty();
    }

    private static TicketProductView fastPassOnSale(String saleStartAt, String saleEndAt) {
        TicketProductView product = mock(TicketProductView.class);
        when(product.saleStartAt()).thenReturn(saleStartAt);
        when(product.saleEndAt()).thenReturn(saleEndAt);
        when(product.productType()).thenReturn("fastPass");
        when(product.dailySaleStartTime()).thenReturn("00:00");
        when(product.dailySaleEndTime()).thenReturn("16:00");
        return product;
    }
}
