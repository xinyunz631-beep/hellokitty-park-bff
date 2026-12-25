package com.example.hellokitty.order.runtime.ticket;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketInventoryRow;
import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketProductRow;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketRuntimeBookingWindowAndCheckoutDatesTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private static final Clock MORNING_CLOCK = Clock.fixed(Instant.parse("2026-12-25T02:00:00Z"), SHANGHAI);

    private static final Clock EVENING_CLOCK = Clock.fixed(Instant.parse("2026-12-25T10:30:00Z"), SHANGHAI);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void bookingWindowShouldReturn180DaysWhenInventoryExtendsToDay180() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository repository = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);
        LocalDate today = LocalDate.parse("2026-12-25");
        LocalDate day180 = today.plusDays(179);
        when(mapper.findMaxSaleableVisitDate("miniProgram", today, today.plusDays(179))).thenReturn(day180);

        TicketBookingWindowView view = repository.findBookingWindow();

        assertThat(view.today()).isEqualTo("2026-12-25");
        assertThat(view.startDate()).isEqualTo("2026-12-25");
        assertThat(view.endDate()).isEqualTo(day180.toString());
        assertThat(view.availableDays()).isEqualTo(180);
        assertThat(view.maxSaleableDate()).isEqualTo(day180.toString());
    }

    @Test
    void bookingWindowShouldFallbackTo60DaysWhenNoFarInventoryExists() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository repository = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);
        LocalDate today = LocalDate.parse("2026-12-25");
        when(mapper.findMaxSaleableVisitDate("miniProgram", today, today.plusDays(179))).thenReturn(null);

        TicketBookingWindowView nullResult = repository.findBookingWindow();

        assertThat(nullResult.availableDays()).isEqualTo(60);
        assertThat(nullResult.endDate()).isEqualTo(today.plusDays(59).toString());
        assertThat(nullResult.maxSaleableDate()).isNull();

        LocalDate nearDate = today.plusDays(20);
        when(mapper.findMaxSaleableVisitDate("miniProgram", today, today.plusDays(179))).thenReturn(nearDate);

        TicketBookingWindowView nearResult = repository.findBookingWindow();

        assertThat(nearResult.availableDays()).isEqualTo(60);
        assertThat(nearResult.endDate()).isEqualTo(today.plusDays(59).toString());
        assertThat(nearResult.maxSaleableDate()).isEqualTo(nearDate.toString());
    }

    @Test
    void bookingWindowShouldClampTo180DaysUpperBound() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository repository = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);
        LocalDate today = LocalDate.parse("2026-12-25");
        LocalDate twoYearsLater = today.plusDays(730);
        when(mapper.findMaxSaleableVisitDate("miniProgram", today, today.plusDays(179))).thenReturn(twoYearsLater);

        TicketBookingWindowView view = repository.findBookingWindow();

        assertThat(view.availableDays()).isEqualTo(180);
        assertThat(view.endDate()).isEqualTo(today.plusDays(179).toString());
    }

    @Test
    void checkoutAvailableDatesShouldEvaluateSingleAndMultiItemIntersectionWithoutNPlusOne() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository repository = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);

        TicketProductRow adultTicket = productRow(
                "HKP-TICKET-ADULT",
                "singleDay",
                null,
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[\"2026-12-28\"]",
                "[{\"id\":\"sku_adult\",\"variantCode\":\"VAR_ADULT\",\"name\":\"成人票\",\"basePrice\":23000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );
        TicketProductRow fastPass = productRow(
                "HKP-FASTPASS-01",
                "fastPass",
                null,
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"sku_fp_01\",\"variantCode\":\"VAR_FP\",\"name\":\"快速通\",\"basePrice\":6000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );
        when(mapper.findProductsForInventoryBatch(List.of("HKP-TICKET-ADULT", "HKP-FASTPASS-01")))
                .thenReturn(List.of(adultTicket, fastPass));

        List<TicketInventoryRow> inventoryRows = List.of(
                // 12-25: 均充足 (23000*2 + 6000*1 = 52000, minStock = 86)
                inventoryRow("HKP-TICKET-ADULT", "sku_adult", LocalDate.parse("2026-12-25"), 23000L, 120, 0, 0, "published", "onSale"),
                inventoryRow("HKP-FASTPASS-01", "sku_fp_01", LocalDate.parse("2026-12-25"), 6000L, 86, 0, 0, "published", "onSale"),
                // 12-26: 主门票售罄，周末价 29000
                inventoryRow("HKP-TICKET-ADULT", "sku_adult", LocalDate.parse("2026-12-26"), 29000L, 10, 10, 0, "published", "onSale"),
                inventoryRow("HKP-FASTPASS-01", "sku_fp_01", LocalDate.parse("2026-12-26"), 6000L, 50, 0, 0, "published", "onSale"),
                // 12-27: 主门票余票 1 < 需求 2 -> 库存不足，且保留真实余票 1 供前端调数量
                inventoryRow("HKP-TICKET-ADULT", "sku_adult", LocalDate.parse("2026-12-27"), 29000L, 10, 8, 1, "published", "onSale"),
                inventoryRow("HKP-FASTPASS-01", "sku_fp_01", LocalDate.parse("2026-12-27"), 6000L, 50, 0, 0, "published", "onSale"),
                // 12-28: 主门票黑名单日
                inventoryRow("HKP-TICKET-ADULT", "sku_adult", LocalDate.parse("2026-12-28"), 23000L, 100, 0, 0, "published", "onSale"),
                inventoryRow("HKP-FASTPASS-01", "sku_fp_01", LocalDate.parse("2026-12-28"), 6000L, 50, 0, 0, "published", "onSale")
                // 12-29: 未落库 -> 暂未开放，totalPriceCent = null
        );
        when(mapper.findInventoryRowsByProductCodes(
                eq(List.of("HKP-TICKET-ADULT", "HKP-FASTPASS-01")),
                isNull(),
                eq(LocalDate.parse("2026-12-25")),
                eq(LocalDate.parse("2026-12-29")),
                isNull(),
                isNull()
        )).thenReturn(inventoryRows);

        // 传入同一票品的 skuId 与 variantCode 各 1 份，验证自动归一并合并数量为 2
        TicketCheckoutAvailableDatesRequest request = new TicketCheckoutAvailableDatesRequest(
                List.of(
                        new TicketCheckoutAvailableDatesRequest.Item("HKP-TICKET-ADULT", "sku_adult", null, 1),
                        new TicketCheckoutAvailableDatesRequest.Item("HKP-TICKET-ADULT", null, "VAR_ADULT", 1),
                        new TicketCheckoutAvailableDatesRequest.Item("HKP-FASTPASS-01", null, null, 1)
                ),
                "2026-12-25",
                "2026-12-29"
        );

        TicketCheckoutAvailableDatesResponse response = repository.findCheckoutAvailableDates(request);

        assertThat(response.today()).isEqualTo("2026-12-25");
        assertThat(response.startDate()).isEqualTo("2026-12-25");
        assertThat(response.endDate()).isEqualTo("2026-12-29");
        assertThat(response.days()).hasSize(5);

        // 12-25 可售
        TicketCheckoutAvailableDatesResponse.DayView d1 = response.days().get(0);
        assertThat(d1.saleable()).isTrue();
        assertThat(d1.totalPriceCent()).isEqualTo(52000L);
        assertThat(d1.minAvailableStock()).isEqualTo(86);
        assertThat(d1.reason()).isEmpty();
        assertThat(d1.items()).hasSize(2);
        assertThat(d1.items().get(0).quantity()).isEqualTo(2);
        assertThat(d1.items().get(1).skuId()).isEqualTo("sku_fp_01");

        // 12-26 已售罄
        TicketCheckoutAvailableDatesResponse.DayView d2 = response.days().get(1);
        assertThat(d2.saleable()).isFalse();
        assertThat(d2.reason()).isEqualTo("已售罄");
        assertThat(d2.minAvailableStock()).isZero();
        assertThat(d2.items().get(0).priceCent()).isEqualTo(29000L);

        // 12-27 库存不足
        TicketCheckoutAvailableDatesResponse.DayView d3 = response.days().get(2);
        assertThat(d3.saleable()).isFalse();
        assertThat(d3.reason()).isEqualTo("库存不足");
        assertThat(d3.minAvailableStock()).isEqualTo(1);
        assertThat(d3.items().get(0).availableStock()).isEqualTo(1);

        // 12-28 黑名单日
        TicketCheckoutAvailableDatesResponse.DayView d4 = response.days().get(3);
        assertThat(d4.saleable()).isFalse();
        assertThat(d4.reason()).isEqualTo("黑名单日期不可售");
        assertThat(d4.minAvailableStock()).isZero();

        // 12-29 未落库 -> 暂未开放且价格为空
        TicketCheckoutAvailableDatesResponse.DayView d5 = response.days().get(4);
        assertThat(d5.saleable()).isFalse();
        assertThat(d5.totalPriceCent()).isNull();
        assertThat(d5.reason()).isEqualTo("暂未开放");
        assertThat(d5.minAvailableStock()).isZero();

        verify(mapper, times(1)).findProductsForInventoryBatch(any());
        verify(mapper, times(1)).findInventoryRowsByProductCodes(any(), isNull(), any(), any(), isNull(), isNull());
    }

    @Test
    void checkoutAvailableDatesShouldEnforceSpecialTicketRulesAndDailySaleCutoff() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository morningRepo = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);
        TicketRuntimeRepository eveningRepo = new TicketRuntimeRepository(mapper, objectMapper, EVENING_CLOCK);

        TicketProductRow sameDayTicket = productRow(
                "HKP-SAMEDAY",
                "sameDay",
                "当日票",
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"sku_same\",\"name\":\"当日票\",\"basePrice\":20000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );
        TicketProductRow doubleDayTicket = productRow(
                "HKP-DOUBLEDAY",
                "doubleDay",
                null,
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"sku_double\",\"name\":\"两日票\",\"basePrice\":36000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );
        TicketProductRow defaultPackage = productRow(
                "HKP-PKG-ADV",
                "package",
                null,
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"sku_pkg\",\"name\":\"家庭套餐\",\"basePrice\":58000,\"minQuantity\":1,\"maxQuantity\":1,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );

        when(mapper.findProductsForInventoryBatch(List.of("HKP-SAMEDAY"))).thenReturn(List.of(sameDayTicket));
        when(mapper.findProductsForInventoryBatch(List.of("HKP-DOUBLEDAY"))).thenReturn(List.of(doubleDayTicket));
        when(mapper.findProductsForInventoryBatch(List.of("HKP-PKG-ADV"))).thenReturn(List.of(defaultPackage));

        when(mapper.findInventoryRowsByProductCodes(eq(List.of("HKP-SAMEDAY")), isNull(), any(), any(), isNull(), isNull()))
                .thenReturn(List.of(
                        inventoryRow("HKP-SAMEDAY", "sku_same", LocalDate.parse("2026-12-25"), 20000L, 50, 0, 0, "published", "onSale"),
                        inventoryRow("HKP-SAMEDAY", "sku_same", LocalDate.parse("2026-12-26"), 20000L, 50, 0, 0, "published", "onSale")
                ));
        when(mapper.findInventoryRowsByProductCodes(eq(List.of("HKP-DOUBLEDAY")), isNull(), any(), any(), isNull(), isNull()))
                .thenReturn(List.of(
                        inventoryRow("HKP-DOUBLEDAY", "sku_double", LocalDate.parse("2026-12-25"), 36000L, 50, 0, 0, "published", "onSale"),
                        inventoryRow("HKP-DOUBLEDAY", "sku_double", LocalDate.parse("2026-12-26"), 36000L, 50, 0, 0, "published", "onSale")
                ));
        when(mapper.findInventoryRowsByProductCodes(eq(List.of("HKP-PKG-ADV")), isNull(), any(), any(), isNull(), isNull()))
                .thenReturn(List.of(
                        inventoryRow("HKP-PKG-ADV", "sku_pkg", LocalDate.parse("2026-12-25"), 58000L, 50, 0, 0, "published", "onSale"),
                        inventoryRow("HKP-PKG-ADV", "sku_pkg", LocalDate.parse("2026-12-26"), 58000L, 50, 0, 0, "published", "onSale")
                ));

        // 1) 上午查当日票：今天可售，明天仅限当天购买
        TicketCheckoutAvailableDatesResponse sameDayMorning = morningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("HKP-SAMEDAY", "sku_same", 1)),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(sameDayMorning.days().get(0).saleable()).isTrue();
        assertThat(sameDayMorning.days().get(1).saleable()).isFalse();
        assertThat(sameDayMorning.days().get(1).reason()).isEqualTo("仅限当天购买");

        // 2) 18:30 过停售时间查当日票：今天已过当日售卖时间
        TicketCheckoutAvailableDatesResponse sameDayEvening = eveningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("HKP-SAMEDAY", "sku_same", 1)),
                        "2026-12-25",
                        "2026-12-25"
                )
        );
        assertThat(sameDayEvening.days().get(0).saleable()).isFalse();
        assertThat(sameDayEvening.days().get(0).reason()).isEqualTo("已过当日售卖时间");

        // 3) 两日票与默认套餐（无论上午还是晚上）：今天需提前一天购买，明天可售
        TicketCheckoutAvailableDatesResponse doubleDayEvening = eveningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("HKP-DOUBLEDAY", "sku_double", 1)),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(doubleDayEvening.days().get(0).saleable()).isFalse();
        assertThat(doubleDayEvening.days().get(0).reason()).isEqualTo("需提前一天购买");
        assertThat(doubleDayEvening.days().get(1).saleable()).isTrue();

        TicketCheckoutAvailableDatesResponse packageMorning = morningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("HKP-PKG-ADV", "sku_pkg", 1)),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(packageMorning.days().get(0).saleable()).isFalse();
        assertThat(packageMorning.days().get(0).reason()).isEqualTo("需提前一天购买");
        assertThat(packageMorning.days().get(1).saleable()).isTrue();
    }

    @Test
    void checkoutAvailableDatesShouldValidateItemsAndDateRangeBounds() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository repository = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);

        assertThatThrownBy(() -> repository.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(List.of(), "2026-12-25", "2026-12-26")
        )).isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).code())
                .isEqualTo("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED");

        List<TicketCheckoutAvailableDatesRequest.Item> tooMany = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            tooMany.add(new TicketCheckoutAvailableDatesRequest.Item("HKP-" + i, null, 1));
        }
        assertThatThrownBy(() -> repository.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(tooMany, "2026-12-25", "2026-12-26")
        )).isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).code())
                .isEqualTo("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED");

        assertThatThrownBy(() -> repository.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("HKP-1", null, 1)),
                        "2026-12-25",
                        "2027-06-23"
                )
        )).isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).code())
                .isEqualTo("BFF_TICKET_DATE_RANGE_INVALID");
    }

    @Test
    void checkoutAvailableDatesShouldSupportSameDayDoubleDayTicketAndCrossDayPairing() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository morningRepo = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);
        TicketRuntimeRepository eveningRepo = new TicketRuntimeRepository(mapper, objectMapper, EVENING_CLOCK);

        // 现网 10943 同时为 productType=doubleDay 且 badgeText=当日票
        TicketProductRow sameDayAdult2d = productRow(
                "10943",
                "doubleDay",
                "当日票",
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"10943_standard\",\"name\":\"当日成人票（2日票）\",\"basePrice\":23000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );
        TicketProductRow advanceAdult2d = productRow(
                "10940",
                "doubleDay",
                null,
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"10940_standard\",\"name\":\"成人票（2日票）\",\"basePrice\":27000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );
        TicketProductRow fastPass = productRow(
                "HKP-FASTPASS-01",
                "fastPass",
                null,
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"sku_fp_01\",\"name\":\"快速通\",\"basePrice\":6000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );

        when(mapper.findProductsForInventoryBatch(List.of("10943", "10940")))
                .thenReturn(List.of(sameDayAdult2d, advanceAdult2d));
        when(mapper.findProductsForInventoryBatch(List.of("10940", "10943")))
                .thenReturn(List.of(advanceAdult2d, sameDayAdult2d));
        when(mapper.findProductsForInventoryBatch(List.of("10943", "HKP-FASTPASS-01", "10940")))
                .thenReturn(List.of(sameDayAdult2d, fastPass, advanceAdult2d));

        List<TicketInventoryRow> pairInventory = List.of(
                inventoryRow("10943", "10943_standard", LocalDate.parse("2026-12-25"), 23000L, 40, 0, 0, "published", "onSale"),
                inventoryRow("10940", "10940_standard", LocalDate.parse("2026-12-26"), 27000L, 60, 0, 0, "published", "onSale"),
                inventoryRow("HKP-FASTPASS-01", "sku_fp_01", LocalDate.parse("2026-12-25"), 6000L, 20, 0, 0, "published", "onSale"),
                inventoryRow("HKP-FASTPASS-01", "sku_fp_01", LocalDate.parse("2026-12-26"), 6000L, 15, 0, 0, "published", "onSale")
        );
        when(mapper.findInventoryRowsByProductCodes(any(), isNull(), any(), any(), isNull(), isNull()))
                .thenReturn(pairInventory);

        // TC-09: 请求 10943（当日成人2日票）：今天 10943 可售（不误判需提前一天购买），明天自动切 10940
        TicketCheckoutAvailableDatesResponse tc09 = morningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("10943", "10943_standard", 1)),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(tc09.days().get(0).saleable()).isTrue();
        assertThat(tc09.days().get(0).totalPriceCent()).isEqualTo(23000L);
        assertThat(tc09.days().get(0).items().get(0).productCode()).isEqualTo("10943");
        assertThat(tc09.days().get(0).items().get(0).skuId()).isEqualTo("10943_standard");
        assertThat(tc09.days().get(1).saleable()).isTrue();
        assertThat(tc09.days().get(1).totalPriceCent()).isEqualTo(27000L);
        assertThat(tc09.days().get(1).items().get(0).productCode()).isEqualTo("10940");
        assertThat(tc09.days().get(1).items().get(0).skuId()).isEqualTo("10940_standard");

        // TC-10: 请求 10940（提前成人2日票）：今天上午切 10943 可售，晚间超 16:00 返回已过当日售卖时间，明天起仍为 10940
        TicketCheckoutAvailableDatesResponse tc10Morning = morningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("10940", "10940_standard", 1)),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(tc10Morning.days().get(0).saleable()).isTrue();
        assertThat(tc10Morning.days().get(0).items().get(0).productCode()).isEqualTo("10943");
        assertThat(tc10Morning.days().get(0).items().get(0).priceCent()).isEqualTo(23000L);
        assertThat(tc10Morning.days().get(1).saleable()).isTrue();
        assertThat(tc10Morning.days().get(1).items().get(0).productCode()).isEqualTo("10940");
        assertThat(tc10Morning.days().get(1).items().get(0).priceCent()).isEqualTo(27000L);

        TicketCheckoutAvailableDatesResponse tc10Evening = eveningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("10940", "10940_standard", 1)),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(tc10Evening.days().get(0).saleable()).isFalse();
        assertThat(tc10Evening.days().get(0).reason()).isEqualTo("已过当日售卖时间");
        assertThat(tc10Evening.days().get(0).items().get(0).productCode()).isEqualTo("10943");
        assertThat(tc10Evening.days().get(1).saleable()).isTrue();

        // TC-11: 多票品 [10943, 快速通] 下标顺序严格不变，且与快速通共同计算交集与总价
        TicketCheckoutAvailableDatesResponse tc11 = morningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(
                                new TicketCheckoutAvailableDatesRequest.Item("10943", "10943_standard", 1),
                                new TicketCheckoutAvailableDatesRequest.Item("HKP-FASTPASS-01", "sku_fp_01", 1)
                        ),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(tc11.days().get(0).saleable()).isTrue();
        assertThat(tc11.days().get(0).totalPriceCent()).isEqualTo(29000L);
        assertThat(tc11.days().get(0).minAvailableStock()).isEqualTo(20);
        assertThat(tc11.days().get(0).items().get(0).productCode()).isEqualTo("10943");
        assertThat(tc11.days().get(0).items().get(1).productCode()).isEqualTo("HKP-FASTPASS-01");
        assertThat(tc11.days().get(1).saleable()).isTrue();
        assertThat(tc11.days().get(1).totalPriceCent()).isEqualTo(33000L);
        assertThat(tc11.days().get(1).minAvailableStock()).isEqualTo(15);
        assertThat(tc11.days().get(1).items().get(0).productCode()).isEqualTo("10940");
        assertThat(tc11.days().get(1).items().get(1).productCode()).isEqualTo("HKP-FASTPASS-01");
    }

    @Test
    void checkoutAvailableDatesShouldFallbackToOriginalItemWhenPairedProductMissing() {
        TicketRuntimeMapper mapper = mock(TicketRuntimeMapper.class);
        TicketRuntimeRepository morningRepo = new TicketRuntimeRepository(mapper, objectMapper, MORNING_CLOCK);

        TicketProductRow sameDayChild2d = productRow(
                "10944",
                "doubleDay",
                "当日票",
                "00:00",
                "16:00",
                LocalDate.parse("2026-12-25"),
                LocalDate.parse("2027-06-30"),
                "[]",
                "[{\"id\":\"10944_standard\",\"name\":\"当日儿童票（2日票）\",\"basePrice\":16000,\"minQuantity\":1,\"maxQuantity\":10,\"mobileRequired\":false,\"certificateRequired\":false,\"offlineIdentityRequired\":false}]",
                "[]"
        );
        // 仅返回 10944，配对商品 10941 不存在 -> 明天回退按 10944 评估，返回 仅限当天购买，不报 500
        when(mapper.findProductsForInventoryBatch(List.of("10944", "10941")))
                .thenReturn(List.of(sameDayChild2d));
        when(mapper.findInventoryRowsByProductCodes(eq(List.of("10944", "10941")), isNull(), any(), any(), isNull(), isNull()))
                .thenReturn(List.of(
                        inventoryRow("10944", "10944_standard", LocalDate.parse("2026-12-25"), 16000L, 30, 0, 0, "published", "onSale"),
                        inventoryRow("10944", "10944_standard", LocalDate.parse("2026-12-26"), 16000L, 30, 0, 0, "published", "onSale")
                ));

        TicketCheckoutAvailableDatesResponse response = morningRepo.findCheckoutAvailableDates(
                new TicketCheckoutAvailableDatesRequest(
                        List.of(new TicketCheckoutAvailableDatesRequest.Item("10944", "10944_standard", 1)),
                        "2026-12-25",
                        "2026-12-26"
                )
        );
        assertThat(response.days().get(0).saleable()).isTrue();
        assertThat(response.days().get(0).items().get(0).productCode()).isEqualTo("10944");
        assertThat(response.days().get(1).saleable()).isFalse();
        assertThat(response.days().get(1).reason()).isEqualTo("仅限当天购买");
        assertThat(response.days().get(1).items().get(0).productCode()).isEqualTo("10944");
    }

    private TicketProductRow productRow(
            String productCode,
            String productType,
            String badgeText,
            String dailyStart,
            String dailyEnd,
            LocalDate visitStart,
            LocalDate visitEnd,
            String blackoutDates,
            String skuRules,
            String packageItems
    ) {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-01T00:00:00+08:00");
        return new TicketProductRow(
                "id-" + productCode,
                productCode,
                "测试门票-" + productCode,
                "副标题",
                productType,
                "standardTicket",
                "单日门票",
                "singleEntry",
                "dailyQuota",
                "TICKET_VOUCHER",
                true,
                "[]",
                "singleTraveler",
                "[\"QR_CODE\"]",
                "[\"QR_CODE\"]",
                "",
                "{}",
                "[]",
                "[]",
                badgeText,
                20000L,
                30000L,
                "daily",
                OffsetDateTime.parse("2026-12-01T00:00:00+08:00"),
                OffsetDateTime.parse("2027-07-01T23:59:59+08:00"),
                dailyStart,
                dailyEnd,
                visitStart,
                visitEnd,
                blackoutDates,
                "10:00-17:00",
                "园区主入口",
                "400-000-0000",
                "",
                "",
                false,
                "none",
                "[]",
                "[]",
                "[]",
                false,
                false,
                false,
                "[]",
                "[]",
                skuRules,
                "published",
                "[\"miniProgram\"]",
                now,
                null,
                "system",
                now,
                packageItems
        );
    }

    private TicketInventoryRow inventoryRow(
            String productCode,
            String skuId,
            LocalDate date,
            long price,
            int totalStock,
            int soldStock,
            int lockedStock,
            String publishStatus,
            String saleStatus
    ) {
        return new TicketInventoryRow(
                "inv-" + productCode + "-" + skuId + "-" + date,
                productCode + "~" + skuId + "~" + date + "~default",
                productCode,
                skuId,
                date,
                "default",
                price,
                totalStock,
                soldStock,
                lockedStock,
                0,
                publishStatus,
                saleStatus,
                "",
                "system",
                OffsetDateTime.parse("2026-12-25T08:00:00+08:00")
        );
    }
}
