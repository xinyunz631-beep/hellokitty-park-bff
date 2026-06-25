package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.service.TicketAdminService;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * BFF 调用的 admin-config 票务只读接口。
 */
@Tag(name = "后台票务内部只读接口")
@RestController
@RequestMapping("/api/admin-config/mini-program/tickets")
public class InternalMiniProgramTicketController {

    private static final Logger log = LoggerFactory.getLogger(InternalMiniProgramTicketController.class);

    private static final String PUBLISHED = "published";

    private static final String ON_SALE = "onSale";

    private static final String MINI_PROGRAM_CHANNEL = "miniProgram";

    private static final List<String> MINI_PROGRAM_DISPLAY_STATUSES = List.of("draft", "pendingReview", PUBLISHED);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter DAILY_SALE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final String DEFAULT_DAILY_SALE_START_TIME = "00:00";

    private static final String DEFAULT_DAILY_SALE_END_TIME = "16:00";

    private final TicketAdminService ticketAdminService;

    private final Clock clock;

    @Autowired
    public InternalMiniProgramTicketController(TicketAdminService ticketAdminService) {
        this(ticketAdminService, Clock.system(DEFAULT_ZONE));
    }

    InternalMiniProgramTicketController(TicketAdminService ticketAdminService, Clock clock) {
        this.ticketAdminService = ticketAdminService;
        this.clock = clock;
    }

    @GetMapping("/products")
    @Operation(summary = "查询小程序可见票务商品", description = "BFF 使用，返回草稿、待审核和已发布且包含 miniProgram 渠道的票务商品。")
    @RateLimited(resource = "admin-config-http-mini-program-ticket-product-list")
    public ApiResponse<PageResult<TicketProductView>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String categorySection,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("内部查询小程序票务商品 keyword={} productType={} categorySection={} page={} size={}",
                keyword, productType, categorySection, page, size);
        PageResult<TicketProductView> result = ticketAdminService.products(
                keyword,
                MINI_PROGRAM_DISPLAY_STATUSES,
                productType,
                categorySection,
                MINI_PROGRAM_CHANNEL,
                page,
                size
        );
        return ApiResponse.ok(new PageResult<>(
                result.total(),
                result.list(),
                result.page(),
                result.current(),
                result.pageSize()
        ));
    }

    @GetMapping("/products/{productCode}")
    @Operation(summary = "查询小程序可见票务商品详情", description = "BFF 使用，草稿、待审核和已发布商品可展示；不可见商品返回业务错误。")
    @RateLimited(resource = "admin-config-http-mini-program-ticket-product-detail")
    public ApiResponse<TicketProductView> product(@PathVariable String productCode) {
        log.info("内部查询小程序票务商品详情 productCode={}", productCode);
        TicketProductView product = requireDisplayableProduct(productCode);
        return ApiResponse.ok(product);
    }

    @GetMapping("/products/{productCode}/calendar")
    @Operation(summary = "查询小程序票务库存日历", description = "BFF 使用，只返回已发布商品的 onSale 日历行，草稿和待审核商品不可售。")
    @RateLimited(resource = "admin-config-http-mini-program-ticket-calendar")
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
        PageResult<TicketInventoryDayView> pageResult = ticketAdminService.inventoryDays(
                product.productCode(),
                skuId,
                startDate,
                endDate,
                PUBLISHED,
                ON_SALE,
                page,
                size
        );
        return ApiResponse.ok(applyDailySaleWindow(product, pageResult));
    }

    @PostMapping("/products/calendar-batch")
    @Operation(summary = "批量查询小程序票务库存日历", description = "BFF 使用，一次返回多个票务商品的日期库存摘要，避免门票预定页按商品逐个查询 calendar。")
    @RateLimited(resource = "admin-config-http-mini-program-ticket-calendar-batch")
    public ApiResponse<TicketCalendarBatchResponse> calendarBatch(
            @Valid @RequestBody TicketCalendarBatchRequest request
    ) {
        log.info("内部批量查询小程序票务日历 productCount={} startDate={} endDate={} visitDate={} includeSkuInventory={}",
                request == null ? 0 : request.safeProductCodes().size(),
                request == null ? null : request.startDate(),
                request == null ? null : request.endDate(),
                request == null ? null : request.visitDate(),
                request == null ? null : request.includeSkuInventory());
        return ApiResponse.ok(applyDailySaleWindow(ticketAdminService.inventoryCalendarBatch(request)));
    }

    private TicketProductView requireDisplayableProduct(String productCode) {
        TicketProductView product = ticketAdminService.product(productCode);
        if (!MINI_PROGRAM_DISPLAY_STATUSES.contains(product.publishStatus()) || !visibleInMiniProgram(product)) {
            throw new BizException("BFF_TICKET_PRODUCT_NOT_AVAILABLE", "票务商品未发布或不可见");
        }
        return product;
    }

    private boolean visibleInMiniProgram(TicketProductView product) {
        return product.channels() != null && product.channels().contains(MINI_PROGRAM_CHANNEL);
    }

    private TicketCalendarBatchResponse applyDailySaleWindow(TicketCalendarBatchResponse response) {
        if (response == null || response.calendars() == null || response.calendars().isEmpty()) {
            return response;
        }
        List<TicketCalendarBatchResponse.ProductCalendarView> calendars = response.calendars().stream()
                .map(calendar -> {
                    TicketProductView product = ticketAdminService.product(calendar.productCode());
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
