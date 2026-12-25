package com.example.hellokitty.bff.controller.ticket;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderSceneType;
import com.example.hellokitty.common.order.OrderSelectionItem;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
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

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    private static final int MAX_CHECKOUT_DATES_ITEMS = 20;

    private static final int MAX_CHECKOUT_DATES_RANGE_DAYS = 180;

    private final OrderClient orderClient;

    @Autowired
    public BffTicketController(OrderClient orderClient) {
        this.orderClient = orderClient;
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
        return orderClient.miniProgramTicketProducts(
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
        return orderClient.miniProgramTicketProduct(productCode);
    }

    @GetMapping("/packages/{productCode}")
    @Operation(summary = "查询套餐商品详情", description = "跨业态套餐专用详情，返回 packageInfo 全量 7 项、出行人规则和指定日可售信息。登录 GET，不签名。")
    @RateLimited(resource = "bff-ticket-package-detail")
    public ApiResponse<BffTicketRecords.ProductView> packageProduct(
            @PathVariable String productCode,
            @RequestParam(required = false) String visitDate
    ) {
        log.info("bff.tickets.package productCode={} visitDate={}", productCode, visitDate);
        return orderClient.miniProgramTicketPackage(productCode, visitDate);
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
                orderClient.miniProgramTicketProduct(productCode),
                "BFF_TICKET_PRODUCT_UNAVAILABLE"
        );
        if (!PUBLISHED.equals(product.publishStatus())) {
            return ApiResponse.ok(new PageResult<>(0, List.of()));
        }
        return orderClient.miniProgramTicketCalendar(productCode, skuId, startDate, endDate, resolvedPage, resolvedSize);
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
                orderClient.miniProgramTicketCalendarBatch(normalized),
                "BFF_TICKET_CALENDAR_BATCH_UNAVAILABLE"
        ));
    }

    @GetMapping("/booking-window")
    @Operation(summary = "查询门票动态售卖日期窗口", description = "门票预订页使用，按已发布小程序门票的有效期与实时可售库存最远日动态下发可选日历区间（保底 60 天、上限 180 天）。登录 GET，不签名。")
    @RateLimited(resource = "bff-ticket-booking-window")
    public ApiResponse<BffTicketRecords.BookingWindowView> bookingWindow(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        log.info("bff.tickets.bookingWindow user={}", user == null ? null : user.externalUserId());
        try {
            return ApiResponse.ok(requireOk(
                    orderClient.miniProgramTicketBookingWindow(),
                    "BFF_TICKET_BOOKING_WINDOW_UNAVAILABLE"
            ));
        } catch (BizException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("bff.tickets.bookingWindow failed", exception);
            throw new BizException("BFF_TICKET_BOOKING_WINDOW_UNAVAILABLE", "门票售卖窗口查询失败，请稍后重试");
        }
    }

    @PostMapping("/checkout/available-dates")
    @Operation(summary = "结算页按已加购票品反查可售日期与金额", description = "门票结算页使用，按已选 items[{productCode, skuId, quantity}] 批量反查区间内每日可售状态、券前汇总价及逐项单价/余票。该接口为登录态只读 POST，免请求签名。")
    @RateLimited(resource = "bff-ticket-checkout-available-dates")
    public ApiResponse<BffTicketRecords.CheckoutAvailableDatesResponse> checkoutAvailableDates(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody BffTicketRecords.CheckoutAvailableDatesRequest request
    ) {
        BffTicketRecords.CheckoutAvailableDatesRequest normalized = normalizeCheckoutAvailableDatesRequest(request);
        log.info("bff.tickets.checkoutAvailableDates user={} itemCount={} startDate={} endDate={}",
                user == null ? null : user.externalUserId(),
                normalized.safeItems().size(),
                normalized.startDate(),
                normalized.endDate());
        try {
            ApiResponse<BffTicketRecords.CheckoutAvailableDatesResponse> response =
                    orderClient.miniProgramTicketCheckoutAvailableDates(normalized);
            if (response != null && !response.success()) {
                String code = response.code();
                if ("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED".equals(code)
                        || "BFF_TICKET_DATE_RANGE_INVALID".equals(code)) {
                    throw new BizException(code, response.message());
                }
                throw new BizException("BFF_TICKET_CHECKOUT_DATES_UNAVAILABLE", response.message());
            }
            return ApiResponse.ok(requireOk(response, "BFF_TICKET_CHECKOUT_DATES_UNAVAILABLE"));
        } catch (BizException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("bff.tickets.checkoutAvailableDates failed", exception);
            throw new BizException("BFF_TICKET_CHECKOUT_DATES_UNAVAILABLE", "结算页可售日期查询失败，请稍后重试");
        }
    }

    @PostMapping("/quote")
    @Operation(summary = "票务下单前报价", description = "委托 order-service 统一确认接口试算票务价格、库存和优惠。")
    @RateLimited(resource = "bff-ticket-quote")
    public ApiResponse<BffTicketRecords.QuoteResponse> quote(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody BffTicketRecords.QuoteRequest request
    ) {
        if (request == null || request.safeItems().isEmpty()) {
            throw new BizException("BFF_TICKET_QUOTE_ITEM_REQUIRED", "票务报价至少需要一个商品");
        }
        log.info("bff.tickets.quote user={} itemCount={}", user == null ? null : user.externalUserId(), request.safeItems().size());
        String userId = user == null ? "" : user.externalUserId();
        OrderConfirmResponse confirmation = requireOk(
                orderClient.confirm(userId, toUnifiedQuoteRequest(request)),
                "BFF_TICKET_QUOTE_FAILED"
        );
        return ApiResponse.ok(toQuoteResponse(confirmation, request));
    }

    private OrderUnifiedRequest toUnifiedQuoteRequest(BffTicketRecords.QuoteRequest request) {
        List<OrderSelectionItem> items = new ArrayList<>();
        int index = 0;
        for (BffTicketRecords.QuoteItem item : request.safeItems()) {
            index++;
            Map<String, String> attributes = new LinkedHashMap<>();
            if (item.attributes() != null) {
                item.attributes().forEach((key, value) -> attributes.put(key, value == null ? "" : String.valueOf(value)));
            }
            String visitDate = firstText(item.visitDate(), request.visitDate());
            if (StringUtils.hasText(visitDate)) {
                attributes.put("visitDate", visitDate);
            }
            String skuId = firstText(item.skuId(), item.variantCode());
            if (StringUtils.hasText(skuId)) {
                attributes.put("skuId", skuId);
            }
            items.add(new OrderSelectionItem(
                    "LINE-" + index,
                    requireText(item.productCode(), "productCode"),
                    skuId,
                    "TICKET",
                    Math.max(item.quantity() == null ? 1 : item.quantity(), 1),
                    attributes
            ));
        }
        Map<String, String> context = new LinkedHashMap<>();
        if (request.context() != null) {
            request.context().forEach((key, value) -> context.put(key, value == null ? "" : String.valueOf(value)));
        }
        return new OrderUnifiedRequest(
                OrderSceneType.TICKET,
                null,
                defaultText(request.channel(), DEFAULT_CHANNEL),
                "WECHAT",
                items,
                0L,
                List.of(),
                context,
                null,
                null,
                null
        );
    }

    private BffTicketRecords.QuoteResponse toQuoteResponse(
            OrderConfirmResponse confirmation,
            BffTicketRecords.QuoteRequest request
    ) {
        List<BffTicketRecords.QuoteLine> lines = new ArrayList<>();
        if (confirmation.items() != null) {
            for (OrderSubmitItem item : confirmation.items()) {
                Map<String, String> attributes = item.attributes() == null ? Map.of() : item.attributes();
                lines.add(new BffTicketRecords.QuoteLine(
                        item.itemId(),
                        item.itemName(),
                        attributes.get("skuId"),
                        attributes.get("variantCode"),
                        item.itemName(),
                        firstText(attributes.get("visitDate"), request.visitDate()),
                        item.quantity(),
                        item.unitPriceCent(),
                        item.amountCent(),
                        0
                ));
            }
        }
        Map<String, Object> context = new LinkedHashMap<>();
        if (confirmation.context() != null) {
            confirmation.context().forEach(context::put);
        }
        if (request.context() != null) {
            context.putAll(request.context());
        }
        return new BffTicketRecords.QuoteResponse(
                firstText(confirmation.quoteSnapshotNo(), "TICKET_QUOTE"),
                confirmation.sceneType(),
                defaultText(confirmation.channel(), defaultText(request.channel(), DEFAULT_CHANNEL)),
                confirmation.originalAmountCent(),
                confirmation.discountAmountCent(),
                confirmation.payableAmountCent(),
                lines,
                confirmation.warnings() == null ? List.of() : confirmation.warnings(),
                context
        );
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "order runtime 服务无响应" : response.message());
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

    private BffTicketRecords.CheckoutAvailableDatesRequest normalizeCheckoutAvailableDatesRequest(
            BffTicketRecords.CheckoutAvailableDatesRequest request
    ) {
        if (request == null || request.safeItems().isEmpty()) {
            throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "结算日期反查至少需要一个票品");
        }
        List<BffTicketRecords.CheckoutAvailableDateItemRequest> rawItems = request.safeItems();
        if (rawItems.size() > MAX_CHECKOUT_DATES_ITEMS) {
            throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED",
                    "单次最多查询 " + MAX_CHECKOUT_DATES_ITEMS + " 个票品");
        }
        List<BffTicketRecords.CheckoutAvailableDateItemRequest> normalizedItems = new ArrayList<>(rawItems.size());
        for (BffTicketRecords.CheckoutAvailableDateItemRequest item : rawItems) {
            if (item == null) {
                throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "票品项不能为空");
            }
            String productCode = trim(item.productCode());
            if (productCode == null) {
                throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "productCode 不能为空");
            }
            if (item.quantity() == null || item.quantity() < 1) {
                throw new BizException("BFF_TICKET_CHECKOUT_DATES_ITEMS_REQUIRED", "quantity 必须为大于 0 的整数");
            }
            normalizedItems.add(new BffTicketRecords.CheckoutAvailableDateItemRequest(
                    productCode,
                    trim(item.skuId()),
                    trim(item.variantCode()),
                    item.quantity()
            ));
        }
        LocalDate startDate = StringUtils.hasText(request.startDate()) ? parseDate(request.startDate(), "startDate") : null;
        LocalDate endDate = StringUtils.hasText(request.endDate()) ? parseDate(request.endDate(), "endDate") : null;
        if (startDate != null && endDate != null) {
            if (endDate.isBefore(startDate)) {
                throw new BizException("BFF_TICKET_DATE_RANGE_INVALID", "endDate 不能早于 startDate");
            }
            if (endDate.isAfter(startDate.plusDays(MAX_CHECKOUT_DATES_RANGE_DAYS - 1L))) {
                throw new BizException("BFF_TICKET_DATE_RANGE_INVALID",
                        "日期跨度不能超过 " + MAX_CHECKOUT_DATES_RANGE_DAYS + " 天");
            }
        }
        return new BffTicketRecords.CheckoutAvailableDatesRequest(
                normalizedItems,
                startDate == null ? null : startDate.toString(),
                endDate == null ? null : endDate.toString()
        );
    }

    private String trim(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
