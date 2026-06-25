package com.example.hellokitty.bff.controller.ticket;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 小程序票务商品、日历和报价接口。
 */
@Tag(name = "BFF 票务接口", description = "小程序票务商品、库存日历和下单前报价")
@RestController
@RequestMapping("/api/bff/tickets")
public class BffTicketController {

    private static final Logger log = LoggerFactory.getLogger(BffTicketController.class);

    private static final String DEFAULT_CHANNEL = "miniProgram";

    private static final String PUBLISHED = "published";

    private static final int MAX_CALENDAR_BATCH_PRODUCTS = 20;

    private static final int MAX_CALENDAR_BATCH_RANGE_DAYS = 62;

    private static final DateTimeFormatter DAILY_SALE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final ZoneOffset DEFAULT_ZONE_OFFSET = ZoneOffset.ofHours(8);

    private static final String DEFAULT_DAILY_SALE_START_TIME = "00:00";

    private static final String DEFAULT_DAILY_SALE_END_TIME = "16:00";

    private final AdminConfigClient adminConfigClient;

    private final Clock clock;

    @Autowired
    public BffTicketController(AdminConfigClient adminConfigClient) {
        this(adminConfigClient, Clock.system(DEFAULT_ZONE_OFFSET));
    }

    BffTicketController(AdminConfigClient adminConfigClient, Clock clock) {
        this.adminConfigClient = adminConfigClient;
        this.clock = clock;
    }

    @GetMapping("/products")
    @Operation(summary = "查询票务商品列表", description = "小程序票务列表使用，返回草稿、待审核和已发布的小程序可见商品；购买仍只允许已发布商品。")
    @RateLimited(resource = "bff-ticket-product-list")
    public ApiResponse<PageResult<BffTicketRecords.ProductView>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String categorySection,
            @RequestParam(required = false) String visitDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("bff.tickets.products keyword={} productType={} categorySection={} visitDate={} page={} size={}",
                keyword, productType, categorySection, visitDate, resolvedPage, resolvedSize);
        return adminConfigClient.miniProgramTicketProducts(
                keyword,
                productType,
                categorySection,
                visitDate,
                resolvedPage,
                resolvedSize
        );
    }

    @GetMapping("/products/{productCode}")
    @Operation(summary = "查询票务商品详情", description = "小程序票务详情页使用，返回草稿、待审核和已发布商品的票种、实名、核验和退改规则；购买仍只允许已发布商品。")
    @RateLimited(resource = "bff-ticket-product-detail")
    public ApiResponse<BffTicketRecords.ProductView> product(@PathVariable String productCode) {
        log.info("bff.tickets.product productCode={}", productCode);
        return adminConfigClient.miniProgramTicketProduct(productCode);
    }

    @GetMapping("/products/{productCode}/calendar")
    @Operation(summary = "查询票务库存日历", description = "按商品、票种和日期查询可售库存；草稿和待审核商品返回空日历，最终价格和库存以下单确认接口二次校验为准。")
    @RateLimited(resource = "bff-ticket-calendar")
    public ApiResponse<PageResult<BffTicketRecords.InventoryDayView>> calendar(
            @PathVariable String productCode,
            @RequestParam(required = false) String skuId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("bff.tickets.calendar productCode={} skuId={} startDate={} endDate={} page={} size={}",
                productCode, skuId, startDate, endDate, resolvedPage, resolvedSize);
        BffTicketRecords.ProductView product = requireOk(
                adminConfigClient.miniProgramTicketProduct(productCode),
                "BFF_TICKET_PRODUCT_UNAVAILABLE"
        );
        if (!PUBLISHED.equals(product.publishStatus())) {
            return ApiResponse.ok(new PageResult<>(0, List.of()));
        }
        return adminConfigClient.miniProgramTicketCalendar(productCode, skuId, startDate, endDate, resolvedPage, resolvedSize);
    }

    @PostMapping("/products/calendar-batch")
    @Operation(summary = "批量查询票务库存日历", description = "门票预定页使用，一次返回多个商品的日期库存摘要。该接口为登录态只读接口，不要求请求签名。")
    @RateLimited(resource = "bff-ticket-calendar-batch")
    public ApiResponse<BffTicketRecords.CalendarBatchResponse> calendarBatch(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody BffTicketRecords.CalendarBatchRequest request
    ) {
        BffTicketRecords.CalendarBatchRequest normalized = normalizeCalendarBatchRequest(request);
        log.info("bff.tickets.calendarBatch user={} productCount={} startDate={} endDate={} visitDate={}",
                user == null ? null : user.externalUserId(),
                normalized.safeProductCodes().size(),
                normalized.startDate(),
                normalized.endDate(),
                normalized.visitDate());
        return ApiResponse.ok(requireOk(
                adminConfigClient.miniProgramTicketCalendarBatch(normalized),
                "BFF_TICKET_CALENDAR_BATCH_UNAVAILABLE"
        ));
    }

    @PostMapping("/quote")
    @Operation(summary = "票务下单前报价", description = "基于后台票务商品和指定日期库存计算票务小计，不 mock 优惠。")
    @RateLimited(resource = "bff-ticket-quote")
    public ApiResponse<BffTicketRecords.QuoteResponse> quote(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody BffTicketRecords.QuoteRequest request
    ) {
        if (request == null || request.safeItems().isEmpty()) {
            throw new BizException("BFF_TICKET_QUOTE_ITEM_REQUIRED", "票务报价至少需要一个商品");
        }
        log.info("bff.tickets.quote user={} itemCount={}", user == null ? null : user.externalUserId(), request.safeItems().size());
        List<BffTicketRecords.QuoteLine> lines = new ArrayList<>();
        long totalAmount = 0L;
        for (BffTicketRecords.QuoteItem item : request.safeItems()) {
            BffTicketRecords.QuoteLine line = quoteLine(request, item);
            lines.add(line);
            totalAmount += line.subtotalAmountCent();
        }
        return ApiResponse.ok(new BffTicketRecords.QuoteResponse(
                "TICKET_QUOTE_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                "TICKET",
                defaultText(request.channel(), DEFAULT_CHANNEL),
                totalAmount,
                0L,
                totalAmount,
                lines,
                List.of(),
                request.context() == null ? Map.of() : request.context()
        ));
    }

    private BffTicketRecords.QuoteLine quoteLine(
            BffTicketRecords.QuoteRequest request,
            BffTicketRecords.QuoteItem item
    ) {
        String productCode = requireText(item.productCode(), "productCode");
        BffTicketRecords.ProductView product = requireOk(
                adminConfigClient.miniProgramTicketProduct(productCode),
                "BFF_TICKET_PRODUCT_UNAVAILABLE"
        );
        if (!PUBLISHED.equals(product.publishStatus())) {
            throw new BizException("BFF_TICKET_PRODUCT_NOT_ON_SALE", "票务商品未发布，暂不可购买");
        }
        BffTicketRecords.SkuRule skuRule = resolveSku(product, item);
        String visitDate = requireText(firstText(item.visitDate(), request.visitDate()), "visitDate");
        ensureDailySaleWindow(product, parseDate(visitDate, "visitDate"));
        int quantity = Math.max(item.quantity() == null ? 1 : item.quantity(), 1);
        BffTicketRecords.InventoryDayView inventoryDay = resolveInventory(product.productCode(), skuRule.id(), visitDate, quantity);
        long unitPrice = firstPositive(inventoryDay.price(), skuRule.basePrice(), product.minPrice());
        long subtotal = unitPrice * quantity;
        return new BffTicketRecords.QuoteLine(
                product.productCode(),
                product.title(),
                skuRule.id(),
                skuRule.variantCode(),
                skuRule.name(),
                visitDate,
                quantity,
                unitPrice,
                subtotal,
                inventoryDay.availableStock()
        );
    }

    private BffTicketRecords.SkuRule resolveSku(
            BffTicketRecords.ProductView product,
            BffTicketRecords.QuoteItem item
    ) {
        List<BffTicketRecords.SkuRule> skuRules = product.skuRules() == null ? List.of() : product.skuRules();
        if (skuRules.isEmpty()) {
            throw new BizException("BFF_TICKET_SKU_UNAVAILABLE", "票务商品暂无可售票种");
        }
        String skuId = firstText(item.skuId(), item.variantCode());
        if (!StringUtils.hasText(skuId)) {
            if (skuRules.size() == 1) {
                return skuRules.get(0);
            }
            throw new BizException("BFF_TICKET_SKU_REQUIRED", "请选择票种");
        }
        return skuRules.stream()
                .filter(sku -> skuId.equals(sku.id()) || skuId.equals(sku.variantCode()))
                .findFirst()
                .orElseThrow(() -> new BizException("BFF_TICKET_SKU_UNAVAILABLE", "票种不存在或不可售"));
    }

    private BffTicketRecords.InventoryDayView resolveInventory(
            String productCode,
            String skuId,
            String visitDate,
            int quantity
    ) {
        PageResult<BffTicketRecords.InventoryDayView> page = requireOk(
                adminConfigClient.miniProgramTicketCalendar(productCode, skuId, visitDate, visitDate, 1, 50),
                "BFF_TICKET_CALENDAR_UNAVAILABLE"
        );
        return (page.list() == null ? List.<BffTicketRecords.InventoryDayView>of() : page.list())
                .stream()
                .filter(day -> skuId.equals(day.skuId()) && visitDate.equals(day.date()))
                .filter(day -> "onSale".equals(day.saleStatus()) && day.availableStock() >= quantity)
                .findFirst()
                .orElseThrow(() -> new BizException("BFF_TICKET_STOCK_UNAVAILABLE", "所选日期库存不足或不可售"));
    }

    private void ensureDailySaleWindow(BffTicketRecords.ProductView product, LocalDate visitDate) {
        if (!visitDate.isEqual(LocalDate.now(clock))) {
            return;
        }
        String startText = defaultText(product.dailySaleStartTime(), DEFAULT_DAILY_SALE_START_TIME);
        String endText = defaultText(product.dailySaleEndTime(), DEFAULT_DAILY_SALE_END_TIME);
        LocalTime startTime = parseDailySaleTime(startText, DEFAULT_DAILY_SALE_START_TIME);
        LocalTime endTime = parseDailySaleTime(endText, DEFAULT_DAILY_SALE_END_TIME);
        if (!startTime.isBefore(endTime)) {
            throw new BizException("BFF_TICKET_DAILY_SALE_TIME_INVALID", "票务每日售卖时间配置无效");
        }
        LocalTime now = OffsetDateTime.now(clock).toLocalTime().truncatedTo(ChronoUnit.MINUTES);
        if (now.isBefore(startTime) || !now.isBefore(endTime)) {
            throw new BizException(
                    "BFF_TICKET_DAILY_SALE_TIME_CLOSED",
                    "当前不在每日售卖时间段内：" + startText + "-" + endText
            );
        }
    }

    private LocalTime parseDailySaleTime(String value, String defaultValue) {
        try {
            return LocalTime.parse(defaultText(value, defaultValue), DAILY_SALE_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            throw new BizException("BFF_TICKET_DAILY_SALE_TIME_INVALID", "票务每日售卖时间配置无效");
        }
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "admin-config 服务无响应" : response.message());
        }
        return response.data();
    }

    private String requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("BFF_TICKET_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private BffTicketRecords.CalendarBatchRequest normalizeCalendarBatchRequest(BffTicketRecords.CalendarBatchRequest request) {
        if (request == null || request.safeProductCodes().isEmpty()) {
            throw new BizException("BFF_TICKET_CALENDAR_BATCH_PRODUCT_REQUIRED", "批量日历至少需要一个商品");
        }
        List<String> normalizedProductCodes = normalizeProductCodes(request.safeProductCodes());
        LocalDate startDate = parseDate(firstText(request.startDate(), request.visitDate()), "startDate");
        LocalDate endDate = parseDate(firstText(request.endDate(), request.visitDate(), request.startDate()), "endDate");
        if (endDate.isBefore(startDate)) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", "endDate 不能早于 startDate");
        }
        if (endDate.isAfter(startDate.plusDays(MAX_CALENDAR_BATCH_RANGE_DAYS - 1L))) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", "日期范围不能超过 " + MAX_CALENDAR_BATCH_RANGE_DAYS + " 天");
        }
        return new BffTicketRecords.CalendarBatchRequest(
                defaultText(request.channel(), "MINI_PROGRAM"),
                normalizedProductCodes,
                startDate.toString(),
                endDate.toString(),
                firstText(request.visitDate(), startDate.toString()),
                Boolean.TRUE.equals(request.includeSkuInventory()) ? Boolean.TRUE : null
        );
    }

    private List<String> normalizeProductCodes(List<String> productCodes) {
        Set<String> unique = new LinkedHashSet<>();
        for (String productCode : productCodes) {
            String normalized = trim(productCode);
            if (normalized != null) {
                unique.add(normalized);
            }
        }
        if (unique.isEmpty()) {
            throw new BizException("BFF_TICKET_CALENDAR_BATCH_PRODUCT_REQUIRED", "批量日历至少需要一个商品");
        }
        if (unique.size() > MAX_CALENDAR_BATCH_PRODUCTS) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", "单次最多查询 " + MAX_CALENDAR_BATCH_PRODUCTS + " 个商品");
        }
        return List.copyOf(unique);
    }

    private LocalDate parseDate(String value, String field) {
        String normalized = trim(value);
        if (normalized == null) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", field + " 不能为空");
        }
        try {
            return LocalDate.parse(normalized);
        } catch (DateTimeParseException exception) {
            throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", field + " 格式不正确");
        }
    }

    private String trim(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private long firstPositive(long... values) {
        for (long value : values) {
            if (value > 0) {
                return value;
            }
        }
        return 0L;
    }
}
