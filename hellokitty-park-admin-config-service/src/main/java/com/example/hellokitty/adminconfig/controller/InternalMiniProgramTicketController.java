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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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

    private final TicketAdminService ticketAdminService;

    public InternalMiniProgramTicketController(TicketAdminService ticketAdminService) {
        this.ticketAdminService = ticketAdminService;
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
        return ApiResponse.ok(ticketAdminService.products(
                keyword,
                MINI_PROGRAM_DISPLAY_STATUSES,
                productType,
                categorySection,
                MINI_PROGRAM_CHANNEL,
                page,
                size
        ));
    }

    @GetMapping("/products/{productCode}")
    @Operation(summary = "查询小程序可见票务商品详情", description = "BFF 使用，草稿、待审核和已发布商品可展示；不可见商品返回业务错误。")
    @RateLimited(resource = "admin-config-http-mini-program-ticket-product-detail")
    public ApiResponse<TicketProductView> product(@PathVariable String productCode) {
        log.info("内部查询小程序票务商品详情 productCode={}", productCode);
        return ApiResponse.ok(requireDisplayableProduct(productCode));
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
        return ApiResponse.ok(ticketAdminService.inventoryDays(
                product.productCode(),
                skuId,
                startDate,
                endDate,
                PUBLISHED,
                ON_SALE,
                page,
                size
        ));
    }

    @PostMapping("/products/calendar-batch")
    @Operation(summary = "批量查询小程序票务库存日历", description = "BFF 使用，一次返回多个票务商品的日期库存摘要，避免门票预定页按商品逐个查询 calendar。")
    @RateLimited(resource = "admin-config-http-mini-program-ticket-calendar-batch")
    public ApiResponse<TicketCalendarBatchResponse> calendarBatch(
            @Valid @RequestBody TicketCalendarBatchRequest request
    ) {
        log.info("内部批量查询小程序票务日历 productCount={} startDate={} endDate={} visitDate={}",
                request == null ? 0 : request.safeProductCodes().size(),
                request == null ? null : request.startDate(),
                request == null ? null : request.endDate(),
                request == null ? null : request.visitDate());
        return ApiResponse.ok(ticketAdminService.inventoryCalendarBatch(request));
    }

    private TicketProductView requireDisplayableProduct(String productCode) {
        TicketProductView product = ticketAdminService.product(productCode);
        if (!MINI_PROGRAM_DISPLAY_STATUSES.contains(product.publishStatus()) || !visibleInMiniProgram(product)) {
            throw new BizException("BFF_TICKET_PRODUCT_NOT_AVAILABLE", "票务商品未发布或不可见");
        }
        return product;
    }

    private TicketProductView requirePublishedProduct(String productCode) {
        TicketProductView product = ticketAdminService.product(productCode);
        if (!PUBLISHED.equals(product.publishStatus()) || !visibleInMiniProgram(product)) {
            throw new BizException("BFF_TICKET_PRODUCT_NOT_AVAILABLE", "票务商品未发布或不可见");
        }
        return product;
    }

    private boolean visibleInMiniProgram(TicketProductView product) {
        return product.channels() != null && product.channels().contains(MINI_PROGRAM_CHANNEL);
    }
}
