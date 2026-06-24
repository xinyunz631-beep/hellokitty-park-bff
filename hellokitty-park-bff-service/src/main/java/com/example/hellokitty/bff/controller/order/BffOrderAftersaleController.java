package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleDraftData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleListData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleProgressData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleSubmitRequest;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleTypeData;
import com.example.hellokitty.bff.order.BffOrderAftersaleService;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序订单售后接口。
 */
@Tag(name = "BFF 订单售后接口", description = "商城订单售后类型、申请草稿、列表和进度")
@RestController
@RequestMapping("/api/bff/orders")
public class BffOrderAftersaleController {

    private static final Logger log = LoggerFactory.getLogger(BffOrderAftersaleController.class);

    private final BffOrderAftersaleService aftersaleService;

    public BffOrderAftersaleController(BffOrderAftersaleService aftersaleService) {
        this.aftersaleService = aftersaleService;
    }

    @GetMapping("/{orderNo}/aftersales/types")
    @Operation(summary = "查询售后类型", description = "返回商城订单售后类型页所需的结构化数据。")
    @RateLimited(resource = "bff-order-aftersale-type")
    public ApiResponse<AftersaleTypeData> type(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo
    ) {
        log.info("bff.order.aftersale.type orderNo={}", orderNo);
        return ApiResponse.ok(aftersaleService.type(user, orderNo));
    }

    @GetMapping("/{orderNo}/aftersales/draft")
    @Operation(summary = "查询售后申请草稿", description = "返回商城订单售后申请页所需的草稿数据。")
    @RateLimited(resource = "bff-order-aftersale-draft")
    public ApiResponse<AftersaleDraftData> draft(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestParam(required = false) String typeText
    ) {
        log.info("bff.order.aftersale.draft orderNo={} typeText={}", orderNo, typeText);
        return ApiResponse.ok(aftersaleService.draft(user, orderNo, typeText));
    }

    @PostMapping("/{orderNo}/aftersales")
    @Operation(summary = "提交售后申请", description = "商城订单售后提交统一走该接口，由 BFF 收口申请原因、备注与退款调用。")
    @RateLimited(resource = "bff-order-aftersale-submit")
    public ApiResponse<OrderOperationResponse> submit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestBody(required = false) AftersaleSubmitRequest request
    ) {
        log.info("bff.order.aftersale.submit orderNo={}", orderNo);
        return ApiResponse.ok(aftersaleService.submit(user, orderNo, request));
    }

    @GetMapping("/aftersales")
    @Operation(summary = "查询售后列表", description = "返回当前会员的商城售后记录列表。")
    @RateLimited(resource = "bff-order-aftersale-list")
    public ApiResponse<AftersaleListData> list(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.order.aftersale.list");
        return ApiResponse.ok(aftersaleService.list(user));
    }

    @GetMapping("/{orderNo}/aftersales/progress")
    @Operation(summary = "查询售后进度", description = "返回商城订单售后进度页所需的结构化数据。")
    @RateLimited(resource = "bff-order-aftersale-progress")
    public ApiResponse<AftersaleProgressData> progress(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestParam(required = false) String typeText,
            @RequestParam(required = false) String reasonText
    ) {
        log.info("bff.order.aftersale.progress orderNo={}", orderNo);
        return ApiResponse.ok(aftersaleService.progress(user, orderNo, typeText, reasonText));
    }
}
