package com.example.hellokitty.order.runtime.controller;

import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryDayView;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.runtime.ticket.TicketRuntimeService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TicketRuntimeControllerPurchaseDateTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-05T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private static final LocalDate TODAY = LocalDate.parse("2026-10-05");

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("purchaseDateCases")
    void singleProductCalendarShouldOnlyReturnAllowedPurchaseDates(ProductCase productCase, String date, boolean allowed) {
        TicketRuntimeService service = mock(TicketRuntimeService.class);
        TicketProductView product = product(productCase);
        when(service.product(productCase.code())).thenReturn(product);
        when(service.inventoryDays(eq(productCase.code()), isNull(), eq(date), eq(date),
                eq("published"), eq("onSale"), anyInt(), anyInt()))
                .thenReturn(new PageResult<>(1, List.of(new TicketInventoryDayView(
                        "HKP-INV-DATE", productCase.code(), productCase.code() + "_standard", date,
                        17500L, 10, 0, 0, 10, 0, "published", null, "onSale", "", "HKP-ops", "2026-10-05 10:00"
                ))));

        PageResult<TicketInventoryDayView> response = new TicketRuntimeController(service, CLOCK)
                .calendar(productCase.code(), null, date, date, 1, 30).data();

        assertThat(response.list()).hasSize(allowed ? 1 : 0);
        assertThat(response.total()).isEqualTo(allowed ? 1 : 0);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("purchaseDateCases")
    void batchCalendarShouldCloseDayAndSkuTogetherForDisallowedPurchaseDates(ProductCase productCase, String date, boolean allowed) {
        TicketRuntimeService service = mock(TicketRuntimeService.class);
        TicketProductView product = product(productCase);
        when(service.product(productCase.code())).thenReturn(product);
        when(service.inventoryCalendarBatch(any())).thenReturn(new TicketCalendarBatchResponse(
                "HKP-TRACE-DATE", List.of(new TicketCalendarBatchResponse.ProductCalendarView(
                        productCase.code(), "SUCCESS", "", List.of(new TicketCalendarBatchResponse.CalendarDayView(
                                date, 17500L, 10, "ON_SALE", "", List.of(new TicketCalendarBatchResponse.SkuInventoryView(
                                        productCase.code() + "_standard", "standard", 17500L, 10, 0, 0, 10,
                                        "published", "onSale", "", null
                                ))
                        ))
                ))
        ));

        TicketCalendarBatchResponse response = new TicketRuntimeController(service, CLOCK).calendarBatch(
                new TicketCalendarBatchRequest("miniProgram", List.of(productCase.code()), date, date, date, true)
        ).data();

        TicketCalendarBatchResponse.CalendarDayView day = response.calendars().get(0).days().get(0);
        assertThat(day.saleStatus()).isEqualTo(allowed ? "ON_SALE" : "NOT_SALEABLE");
        assertThat(day.availableStock()).isEqualTo(allowed ? 10 : 0);
        assertThat(day.skuInventories().get(0).saleStatus()).isEqualTo(allowed ? "onSale" : "closed");
        assertThat(day.skuInventories().get(0).availableStock()).isEqualTo(allowed ? 10 : 0);
        if (!allowed) {
            String reason = LocalDate.parse(date).isBefore(TODAY) ? "游玩日期不能早于今天"
                    : date.equals(TODAY.toString()) ? "需提前一天购买" : "仅限当天购买";
            assertThat(day.restrictionReason()).isEqualTo(reason);
            assertThat(day.skuInventories().get(0).restrictionReason()).isEqualTo(reason);
        }
    }

    @Test
    void futureAdvanceNightShouldRemainAvailableAfterTodaysDailySaleWindow() {
        Clock evening = Clock.fixed(Instant.parse("2026-10-05T14:00:00Z"), ZoneId.of("Asia/Shanghai"));
        ProductCase productCase = new ProductCase("HKP-NIGHT-ADVANCE-EVENING", "night", null, List.of(), false, true);
        TicketProductView product = product(productCase);
        when(product.dailySaleEndTime()).thenReturn("21:00");
        TicketRuntimeService service = mock(TicketRuntimeService.class);
        when(service.product(productCase.code())).thenReturn(product);
        String future = TODAY.plusDays(1).toString();
        when(service.inventoryCalendarBatch(any())).thenReturn(batchResponse(productCase.code(), future, 10, "ON_SALE", "onSale"));

        TicketCalendarBatchResponse.CalendarDayView day = new TicketRuntimeController(service, evening).calendarBatch(
                new TicketCalendarBatchRequest("miniProgram", List.of(productCase.code()), future, future, future, true)
        ).data().calendars().get(0).days().get(0);

        assertThat(day.saleStatus()).isEqualTo("ON_SALE");
        assertThat(day.availableStock()).isEqualTo(10);
        assertThat(day.skuInventories().get(0).saleStatus()).isEqualTo("onSale");
    }

    @Test
    void allowedPurchaseDateShouldNotReopenOfflineOrZeroStockCalendar() {
        ProductCase productCase = new ProductCase("HKP-NIGHT-CURRENT-OFFLINE", "night", "当日票", List.of(), true, false);
        TicketProductView product = product(productCase);
        for (String status : List.of("NOT_SALEABLE", "SOLD_OUT")) {
            TicketRuntimeService service = mock(TicketRuntimeService.class);
            when(service.product(productCase.code())).thenReturn(product);
            when(service.inventoryCalendarBatch(any())).thenReturn(batchResponse(
                    productCase.code(), TODAY.toString(), 0, status, "closed"
            ));

            TicketCalendarBatchResponse.CalendarDayView day = new TicketRuntimeController(service, CLOCK).calendarBatch(
                    new TicketCalendarBatchRequest("miniProgram", List.of(productCase.code()), TODAY.toString(), TODAY.toString(), TODAY.toString(), true)
            ).data().calendars().get(0).days().get(0);

            assertThat(day.saleStatus()).isEqualTo(status);
            assertThat(day.availableStock()).isZero();
            assertThat(day.skuInventories().get(0).saleStatus()).isEqualTo("closed");
            assertThat(day.skuInventories().get(0).availableStock()).isZero();
        }
    }

    private static TicketCalendarBatchResponse batchResponse(String code, String date, int available, String dayStatus, String skuStatus) {
        return new TicketCalendarBatchResponse("HKP-TRACE-DATE", List.of(new TicketCalendarBatchResponse.ProductCalendarView(
                code, "SUCCESS", "", List.of(new TicketCalendarBatchResponse.CalendarDayView(
                        date, 17500L, available, dayStatus, "", List.of(new TicketCalendarBatchResponse.SkuInventoryView(
                                code + "_standard", "standard", 17500L, 10, 0, 0, available, "published", skuStatus, "", null
                        ))
                ))
        )));
    }

    private static Stream<Arguments> purchaseDateCases() {
        return Stream.of(
                new ProductCase("HKP-NIGHT-ADVANCE", "night", null, List.of(), false, true),
                new ProductCase("HKP-NIGHT-CURRENT", "night", "当日票", List.of(), true, false),
                new ProductCase("HKP-HOLIDAY-NIGHT-ADVANCE", "night", "限时", List.of(), false, true),
                new ProductCase("HKP-NIGHT-SKU-SAME", "night", null, List.of("sameDay"), false, true),
                new ProductCase("HKP-SAME-DAY", "sameDay", null, List.of(), true, false),
                new ProductCase("HKP-DOUBLE-DAY", "doubleDay", null, List.of(), false, true),
                new ProductCase("HKP-DOUBLE-CURRENT-BADGE", "doubleDay", "当日票", List.of(), true, false),
                new ProductCase("HKP-SINGLE-DAY", "singleDay", null, List.of(), true, true),
                new ProductCase("HKP-COMBO-SAME", "combo", null, List.of("sameDay"), true, false),
                new ProductCase("HKP-COMBO-DOUBLE", "combo", null, List.of("doubleDay"), false, true),
                new ProductCase("HKP-COMBO-BOTH", "combo", null, List.of("sameDay", "doubleDay"), true, false),
                new ProductCase("HKP-COMBO-NO-DAY", "combo", null, List.of(), true, true)
        ).flatMap(product -> Stream.of(
                Arguments.of(product, TODAY.toString(), product.todayAllowed()),
                Arguments.of(product, TODAY.plusDays(1).toString(), product.futureAllowed()),
                Arguments.of(product, TODAY.minusDays(1).toString(), false)
        ));
    }

    private static TicketProductView product(ProductCase productCase) {
        TicketProductView product = mock(TicketProductView.class);
        when(product.productCode()).thenReturn(productCase.code());
        when(product.productType()).thenReturn(productCase.type());
        when(product.badgeText()).thenReturn(productCase.badge());
        when(product.publishStatus()).thenReturn("published");
        when(product.channels()).thenReturn(List.of("miniProgram"));
        when(product.dailySaleStartTime()).thenReturn("00:00");
        when(product.dailySaleEndTime()).thenReturn("23:59");
        List<TicketProductView.SkuRule> rules = productCase.dayModes().stream().map(mode -> {
            TicketProductView.SkuRule rule = mock(TicketProductView.SkuRule.class);
            when(rule.dayMode()).thenReturn(mode);
            return rule;
        }).toList();
        when(product.skuRules()).thenReturn(rules);
        return product;
    }

    private record ProductCase(String code, String type, String badge, List<String> dayModes, boolean todayAllowed, boolean futureAllowed) {
        @Override
        public String toString() {
            return code;
        }
    }
}
