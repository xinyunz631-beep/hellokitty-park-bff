package com.example.hellokitty.order.runtime.controller;

import com.example.hellokitty.order.runtime.ticket.TicketBookingWindowView;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.order.runtime.ticket.TicketCheckoutAvailableDatesRequest;
import com.example.hellokitty.order.runtime.ticket.TicketCheckoutAvailableDatesResponse;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryDayView;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.runtime.ticket.TicketRuntimeService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * BFF 调用的 order runtime 票务只读接口。
 */
@Tag(name = "后台票务内部只读接口")
@RestController
@RequestMapping("/api/order/runtime/tickets")
public class TicketRuntimeController {

    private static final Logger log = LoggerFactory.getLogger(TicketRuntimeController.class);

    private static final String PUBLISHED = "published";

    private static final String ON_SALE = "onSale";

    private static final String MINI_PROGRAM_CHANNEL = "miniProgram";

    private static final List<String> MINI_PROGRAM_DISPLAY_STATUSES = List.of("draft", "pendingReview", PUBLISHED);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter DAILY_SALE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final String DEFAULT_DAILY_SALE_START_TIME = "00:00";

    private static final String DEFAULT_DAILY_SALE_END_TIME = "16:00";

    private final TicketRuntimeService ticketRuntimeService;

    private final Clock clock;

    @Autowired
    public TicketRuntimeController(TicketRuntimeService ticketRuntimeService) {
        this(ticketRuntimeService, Clock.system(DEFAULT_ZONE));
    }

    TicketRuntimeController(TicketRuntimeService ticketRuntimeService, Clock clock) {
        this.ticketRuntimeService = ticketRuntimeService;
        this.clock = clock;
    }

    @GetMapping("/products")
    @Operation(summary = "查询小程序可见票务商品", description = "BFF 使用，返回草稿、待审核和已发布且包含 miniProgram 渠道的票务商品。")
    @RateLimited(resource = "order-runtime-http-mini-program-ticket-product-list")
    public ApiResponse<PageResult<TicketProductView>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String categorySection,
            @RequestParam(required = false) String visitDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("内部查询小程序票务商品 keyword={} productType={} categorySection={} visitDate={} page={} size={}",
                keyword, productType, categorySection, visitDate, page, size);
        LocalDate targetDate = parseVisitDateOrToday(visitDate);
        // 游玩日早于服务器今天时直接返回空列表，避免手机日期偏慢仍展示可购票种。
        if (targetDate.isBefore(LocalDate.now(clock))) {
            return ApiResponse.ok(new PageResult<>(0, List.of(), page, page, size));
        }
        PageResult<TicketProductView> result = ticketRuntimeService.products(
                keyword,
                MINI_PROGRAM_DISPLAY_STATUSES,
                productType,
                categorySection,
                MINI_PROGRAM_CHANNEL,
                targetDate,
                page,
                size
        );
        PageResult<TicketProductView> filteredResult = filterProductsBySaleWindow(result, targetDate);
        return ApiResponse.ok(new PageResult<>(
                filteredResult.total(),
                filteredResult.list(),
                filteredResult.page(),
                filteredResult.current(),
                filteredResult.pageSize()
        ));
    }

    @GetMapping("/products/{productCode}")
    @Operation(summary = "查询小程序可见票务商品详情", description = "BFF 使用，草稿、待审核和已发布商品可展示；不可见商品返回业务错误。")
    @RateLimited(resource = "order-runtime-http-mini-program-ticket-product-detail")
    public ApiResponse<TicketProductView> product(@PathVariable String productCode) {
        log.info("内部查询小程序票务商品详情 productCode={}", productCode);
        TicketProductView product = requireDisplayableProduct(productCode);
        return ApiResponse.ok(product);
    }

    @GetMapping("/packages/{productCode}")
    @Operation(summary = "查询小程序套餐商品详情", description = "跨业态套餐专用详情，返回 7 项明细、出行人规则和指定日库存。")
    @RateLimited(resource = "order-runtime-http-mini-program-ticket-package-detail")
    public ApiResponse<TicketProductView> packageProduct(
            @PathVariable String productCode,
            @RequestParam(required = false) String visitDate
    ) {
        log.info("内部查询小程序套餐商品详情 productCode={} visitDate={}", productCode, visitDate);
        TicketProductView product = requireDisplayableProduct(productCode);
        if (!"package".equalsIgnoreCase(product.productType())) {
            throw new BizException("BFF_TICKET_PACKAGE_NOT_FOUND", "不是跨业态套餐商品");
        }
        return ApiResponse.ok(product);
    }

    @GetMapping("/products/{productCode}/calendar")
    @Operation(summary = "查询小程序票务库存日历", description = "BFF 使用，只返回已发布商品的 onSale 日历行，草稿和待审核商品不可售。")
    @RateLimited(resource = "order-runtime-http-mini-program-ticket-calendar")
    public ApiResponse<PageResult<TicketInventoryDayView>> calendar(
            @PathVariable String productCode,
            @RequestParam(required = false) String skuId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        log.info("内部查询小程序票务日历 productCode={} skuId={} startDate={} endDate={} page={} size={}",
                productCode, skuId, startDate, endDate, page, size);
        TicketProductView product = requireDisplayableProduct(productCode);
        if (!PUBLISHED.equals(product.publishStatus())) {
            return ApiResponse.ok(new PageResult<>(0, List.of()));
        }
        PageResult<TicketInventoryDayView> pageResult = ticketRuntimeService.inventoryDays(
                product.productCode(),
                skuId,
                startDate,
                endDate,
                PUBLISHED,
                ON_SALE,
                page,
                size
        );
        return ApiResponse.ok(applyDailySaleWindow(product, applyVisitDateRestrictions(product, pageResult)));
    }

    @PostMapping("/products/calendar-batch")
    @Operation(summary = "批量查询小程序票务库存日历", description = "BFF 使用，一次返回多个票务商品的日期库存摘要，避免门票预定页按商品逐个查询 calendar。")
    @RateLimited(resource = "order-runtime-http-mini-program-ticket-calendar-batch")
    public ApiResponse<TicketCalendarBatchResponse> calendarBatch(
            @Valid @RequestBody TicketCalendarBatchRequest request
    ) {
        log.info("内部批量查询小程序票务日历 productCount={} startDate={} endDate={} visitDate={} includeSkuInventory={}",
                request == null ? 0 : request.safeProductCodes().size(),
                request == null ? null : request.startDate(),
                request == null ? null : request.endDate(),
                request == null ? null : request.visitDate(),
                request == null ? null : request.includeSkuInventory());
        return ApiResponse.ok(applyDailySaleWindow(applyPastVisitDateRestriction(ticketRuntimeService.inventoryCalendarBatch(request))));
    }

    @GetMapping("/booking-window")
    @Operation(summary = "查询小程序门票动态售卖窗口", description = "BFF 使用，按已发布小程序门票的有效期与实时可售库存最远日动态下发预订页日历范围（保底 60 天、上限 180 天）。")
    @RateLimited(resource = "order-runtime-http-mini-program-ticket-booking-window")
    public ApiResponse<TicketBookingWindowView> bookingWindow() {
        log.info("内部查询小程序门票动态售卖窗口");
        return ApiResponse.ok(ticketRuntimeService.bookingWindow());
    }

    @PostMapping("/checkout/available-dates")
    @Operation(summary = "结算页按已加购票品反查可售日期与金额", description = "BFF 使用，按已选 items[{productCode, skuId, quantity}] 批量反查区间内每日可售状态、券前汇总价及逐项单价/余票。")
    @RateLimited(resource = "order-runtime-http-mini-program-ticket-checkout-available-dates")
    public ApiResponse<TicketCheckoutAvailableDatesResponse> checkoutAvailableDates(
            @RequestBody TicketCheckoutAvailableDatesRequest request
    ) {
        log.info("内部查询小程序结算页可售日期 itemCount={} startDate={} endDate={}",
                request == null ? 0 : request.safeItems().size(),
                request == null ? null : request.startDate(),
                request == null ? null : request.endDate());
        return ApiResponse.ok(ticketRuntimeService.checkoutAvailableDates(request));
    }

    private TicketProductView requireDisplayableProduct(String productCode) {
        TicketProductView product = ticketRuntimeService.product(productCode);
        if (!MINI_PROGRAM_DISPLAY_STATUSES.contains(product.publishStatus()) || !visibleInMiniProgram(product)) {
            throw new BizException("BFF_TICKET_PRODUCT_NOT_AVAILABLE", "票务商品未发布或不可见");
        }
        return product;
    }

    private boolean visibleInMiniProgram(TicketProductView product) {
        return product.channels() != null && product.channels().contains(MINI_PROGRAM_CHANNEL);
    }

    private PageResult<TicketProductView> filterProductsBySaleWindow(
            PageResult<TicketProductView> result,
            LocalDate targetDate
    ) {
        if (result == null || result.list() == null || result.list().isEmpty()) {
            return result;
        }
        boolean currentDay = targetDate.isEqual(LocalDate.now(clock));
        List<TicketProductView> visibleProducts = result.list().stream()
                .filter(product -> salePeriodCovers(product, targetDate))
                .filter(product -> !currentDay || currentlyInDailySaleWindow(product))
                .filter(product -> !"package".equalsIgnoreCase(product.productType())
                        || isPackageSameDaySaleable(product)
                        || targetDate.isAfter(LocalDate.now(clock)))
                .toList();
        return new PageResult<>(
                visibleProducts.size(),
                visibleProducts,
                result.page(),
                result.current(),
                result.pageSize()
        );
    }

    private LocalDate parseVisitDateOrToday(String value) {
        if (value == null || value.isBlank()) {
            return LocalDate.now(clock);
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            return LocalDate.now(clock);
        }
    }

    private boolean salePeriodCovers(TicketProductView product, LocalDate targetDate) {
        LocalDateTime start = parseApiTime(product.saleStartAt());
        LocalDateTime end = parseApiTime(product.saleEndAt());
        LocalDate startDate = start == null ? null : start.toLocalDate();
        LocalDate endDate = end == null ? null : end.toLocalDate();
        boolean dateCovered = (startDate == null || !targetDate.isBefore(startDate))
                && (endDate == null || !targetDate.isAfter(endDate));
        if (!dateCovered || !targetDate.isEqual(LocalDate.now(clock))) {
            return dateCovered;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return (start == null || !now.isBefore(start))
                && (end == null || !now.isAfter(end));
    }

    private LocalDateTime parseApiTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDateTime.parse(text, API_TIME_FORMATTER);
        } catch (DateTimeParseException ignored) {
            try {
                return OffsetDateTime.parse(text).atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime();
            } catch (DateTimeParseException ignoredAgain) {
                return null;
            }
        }
    }

    private static final String PAST_VISIT_DATE_REASON = "游玩日期不能早于今天";

    private TicketCalendarBatchResponse applyPastVisitDateRestriction(TicketCalendarBatchResponse response) {
        if (response == null || response.calendars() == null || response.calendars().isEmpty()) {
            return response;
        }
        LocalDate today = LocalDate.now(clock);
        List<TicketCalendarBatchResponse.ProductCalendarView> calendars = response.calendars().stream()
                .map(calendar -> {
                    if (calendar.days() == null || calendar.days().isEmpty()) {
                        return calendar;
                    }
                    TicketProductView product = ticketRuntimeService.product(calendar.productCode());
                    List<TicketCalendarBatchResponse.CalendarDayView> days = calendar.days().stream()
                            .map(day -> markPastCalendarDay(day, today))
                            .map(day -> markTicketPurchaseDateCalendarDay(product, day, today))
                            .map(day -> markPackageAdvanceCalendarDay(calendar.productCode(), day, today))
                            .toList();
                    boolean allPastUnsaleable = days.stream().allMatch(day -> "NOT_SALEABLE".equals(day.saleStatus())
                            && PAST_VISIT_DATE_REASON.equals(day.restrictionReason()));
                    if (allPastUnsaleable && days.stream().allMatch(day -> isBeforeToday(day.date(), today))) {
                        return new TicketCalendarBatchResponse.ProductCalendarView(
                                calendar.productCode(),
                                "NOT_SALEABLE",
                                PAST_VISIT_DATE_REASON,
                                days
                        );
                    }
                    return new TicketCalendarBatchResponse.ProductCalendarView(
                            calendar.productCode(),
                            calendar.status(),
                            calendar.message(),
                            days
                    );
                })
                .toList();
        return new TicketCalendarBatchResponse(response.traceId(), calendars);
    }

    private PageResult<TicketInventoryDayView> applyVisitDateRestrictions(
            TicketProductView product,
            PageResult<TicketInventoryDayView> pageResult
    ) {
        if (pageResult == null || pageResult.list() == null || pageResult.list().isEmpty()) {
            return pageResult;
        }
        LocalDate today = LocalDate.now(clock);
        List<TicketInventoryDayView> days = pageResult.list().stream()
                .map(day -> markPastInventoryDay(day, today))
                .filter(day -> ON_SALE.equals(day.saleStatus()))
                .filter(day -> ticketPurchaseDateRestrictionReason(product, day.date(), today).isEmpty())
                .toList();
        return new PageResult<>(
                days.size(),
                days,
                pageResult.page(),
                pageResult.current(),
                pageResult.pageSize()
        );
    }

    private TicketCalendarBatchResponse.CalendarDayView markPastCalendarDay(
            TicketCalendarBatchResponse.CalendarDayView day,
            LocalDate today
    ) {
        if (day == null || !isBeforeToday(day.date(), today)) {
            return day;
        }
        return markUnavailableCalendarDay(day, PAST_VISIT_DATE_REASON, 0L);
    }

    private TicketCalendarBatchResponse.CalendarDayView markUnavailableCalendarDay(
            TicketCalendarBatchResponse.CalendarDayView day,
            String reason,
            long minPriceCent
    ) {
        List<TicketCalendarBatchResponse.SkuInventoryView> skuInventories = null;
        if (day.skuInventories() != null) {
            skuInventories = day.skuInventories().stream()
                    .map(sku -> new TicketCalendarBatchResponse.SkuInventoryView(
                            sku.skuId(),
                            sku.variantCode(),
                            sku.priceCent(),
                            sku.totalStock(),
                            sku.soldStock(),
                            sku.lockedStock(),
                            0,
                            sku.publishStatus(),
                            "closed",
                            reason,
                            sku.timeSlot()
                    ))
                    .toList();
        }
        return new TicketCalendarBatchResponse.CalendarDayView(
                day.date(),
                minPriceCent,
                0,
                "NOT_SALEABLE",
                reason,
                skuInventories
        );
    }

    private TicketCalendarBatchResponse.CalendarDayView markTicketPurchaseDateCalendarDay(
            TicketProductView product,
            TicketCalendarBatchResponse.CalendarDayView day,
            LocalDate today
    ) {
        if (day == null || isBeforeToday(day.date(), today)) {
            return day;
        }
        String reason = ticketPurchaseDateRestrictionReason(product, day.date(), today);
        return reason.isEmpty() ? day : markUnavailableCalendarDay(day, reason, day.minPriceCent());
    }

    // 与 TicketRuntimeMapper/OrderCatalogMapper 的日期分流一致，当日票标记优先于票种。
    private String ticketPurchaseDateRestrictionReason(TicketProductView product, String date, LocalDate today) {
        if (product == null || date == null || date.isBlank()) {
            return "";
        }
        LocalDate visitDate;
        try {
            visitDate = LocalDate.parse(date.trim());
        } catch (DateTimeParseException exception) {
            return "";
        }
        boolean sameDayOnly = "sameDay".equals(product.productType())
                || "当日票".equals(product.badgeText())
                || ("combo".equals(product.productType()) && hasComboDayMode(product, "sameDay"));
        if (sameDayOnly) {
            return visitDate.isEqual(today) ? "" : "仅限当天购买";
        }
        boolean advanceOnly = "doubleDay".equals(product.productType())
                || "night".equals(product.productType())
                || ("combo".equals(product.productType()) && hasComboDayMode(product, "doubleDay"));
        return advanceOnly && visitDate.isEqual(today) ? "需提前一天购买" : "";
    }

    private boolean hasComboDayMode(TicketProductView product, String dayMode) {
        return product.skuRules() != null && product.skuRules().stream()
                .filter(rule -> rule != null)
                .anyMatch(rule -> dayMode.equals(rule.dayMode()));
    }

    private TicketCalendarBatchResponse.CalendarDayView markPackageAdvanceCalendarDay(
            String productCode,
            TicketCalendarBatchResponse.CalendarDayView day,
            LocalDate today
    ) {
        if (day == null || productCode == null) {
            return day;
        }
        TicketProductView product;
        try {
            product = ticketRuntimeService.product(productCode);
        } catch (RuntimeException exception) {
            return day;
        }
        if (product == null
                || !"package".equalsIgnoreCase(product.productType())
                || isPackageSameDaySaleable(product)
                || isAfterToday(day.date(), today)) {
            return day;
        }
        return new TicketCalendarBatchResponse.CalendarDayView(
                day.date(),
                day.minPriceCent(),
                0,
                "NOT_SALEABLE",
                "需提前一天购买",
                day.skuInventories()
        );
    }

    private boolean isAfterToday(String date, LocalDate today) {
        if (date == null || date.isBlank()) {
            return false;
        }
        try {
            return LocalDate.parse(date.trim()).isAfter(today);
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    // 套餐默认需提前一天购买；sku.dayMode=sameDay 表示该套餐放开当日购买（运营按商品配置）。
    private boolean isPackageSameDaySaleable(TicketProductView product) {
        return product.skuRules() != null && product.skuRules().stream()
                .filter(rule -> rule != null)
                .anyMatch(rule -> "sameDay".equalsIgnoreCase(rule.dayMode()));
    }

    private TicketInventoryDayView markPastInventoryDay(TicketInventoryDayView day, LocalDate today) {
        if (day == null || !isBeforeToday(day.date(), today)) {
            return day;
        }
        return new TicketInventoryDayView(
                day.id(),
                day.productId(),
                day.skuId(),
                day.date(),
                day.price(),
                day.totalStock(),
                day.soldStock(),
                day.lockedStock(),
                0,
                day.safetyStock(),
                day.publishStatus(),
                day.timeSlot(),
                "closed",
                PAST_VISIT_DATE_REASON,
                day.operator(),
                day.updatedAt()
        );
    }

    private boolean isBeforeToday(String date, LocalDate today) {
        if (date == null || date.isBlank()) {
            return false;
        }
        try {
            return LocalDate.parse(date.trim()).isBefore(today);
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private TicketCalendarBatchResponse applyDailySaleWindow(TicketCalendarBatchResponse response) {
        if (response == null || response.calendars() == null || response.calendars().isEmpty()) {
            return response;
        }
        List<TicketCalendarBatchResponse.ProductCalendarView> calendars = response.calendars().stream()
                .map(calendar -> {
                    TicketProductView product = ticketRuntimeService.product(calendar.productCode());
                    if (currentlyInDailySaleWindow(product) || !containsToday(calendar.days())) {
                        return calendar;
                    }
                    List<TicketCalendarBatchResponse.CalendarDayView> visibleDays =
                            (calendar.days() == null ? List.<TicketCalendarBatchResponse.CalendarDayView>of() : calendar.days())
                                    .stream()
                                    .filter(day -> !isToday(day.date()))
                                    .toList();
                    if (!visibleDays.isEmpty()) {
                        return new TicketCalendarBatchResponse.ProductCalendarView(
                                calendar.productCode(),
                                calendar.status(),
                                calendar.message(),
                                visibleDays
                        );
                    }
                    return new TicketCalendarBatchResponse.ProductCalendarView(
                            calendar.productCode(),
                            "NOT_SALEABLE",
                            dailySaleClosedMessage(product),
                            List.of()
                    );
                })
                .toList();
        return new TicketCalendarBatchResponse(response.traceId(), calendars);
    }

    private PageResult<TicketInventoryDayView> applyDailySaleWindow(
            TicketProductView product,
            PageResult<TicketInventoryDayView> pageResult
    ) {
        if (pageResult == null || currentlyInDailySaleWindow(product)) {
            return pageResult;
        }
        List<TicketInventoryDayView> days = pageResult.list() == null ? List.of() : pageResult.list();
        if (days.stream().noneMatch(day -> isToday(day.date()))) {
            return pageResult;
        }
        List<TicketInventoryDayView> visibleDays = days.stream()
                .filter(day -> !isToday(day.date()))
                .toList();
        return new PageResult<>(
                visibleDays.size(),
                visibleDays,
                pageResult.page(),
                pageResult.current(),
                pageResult.pageSize()
        );
    }

    private boolean containsToday(List<TicketCalendarBatchResponse.CalendarDayView> days) {
        return days != null && days.stream().anyMatch(day -> isToday(day.date()));
    }

    private boolean isToday(String date) {
        if (date == null || date.isBlank()) {
            return false;
        }
        try {
            return LocalDate.parse(date).isEqual(LocalDate.now(clock));
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private boolean currentlyInDailySaleWindow(TicketProductView product) {
        LocalTime now = LocalTime.now(clock);
        LocalTime start = parseDailySaleTime(product.dailySaleStartTime(), DEFAULT_DAILY_SALE_START_TIME);
        LocalTime end = parseDailySaleTime(product.dailySaleEndTime(), DEFAULT_DAILY_SALE_END_TIME);
        if (start.equals(end)) {
            return true;
        }
        if (start.isBefore(end)) {
            return !now.isBefore(start) && now.isBefore(end);
        }
        return !now.isBefore(start) || now.isBefore(end);
    }

    private String dailySaleClosedMessage(TicketProductView product) {
        return "当前不在每日售卖时间段内："
                + formatDailySaleTime(product.dailySaleStartTime(), DEFAULT_DAILY_SALE_START_TIME)
                + "-"
                + formatDailySaleTime(product.dailySaleEndTime(), DEFAULT_DAILY_SALE_END_TIME);
    }

    private LocalTime parseDailySaleTime(String value, String defaultValue) {
        try {
            return LocalTime.parse(formatDailySaleTime(value, defaultValue), DAILY_SALE_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            return LocalTime.parse(defaultValue, DAILY_SALE_TIME_FORMATTER);
        }
    }

    private String formatDailySaleTime(String value, String defaultValue) {
        String text = value == null || value.isBlank() ? defaultValue : value.trim();
        return text.length() >= 5 ? text.substring(0, 5) : defaultValue;
    }
}
