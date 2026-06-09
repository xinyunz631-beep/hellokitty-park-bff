package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.service.OrderAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理平台订单中心和数据分析接口。
 */
@Tag(name = "后台订单中心和数据分析")
@RestController
@RequestMapping("/api/admin-config")
public class OrderAdminController {

    private static final Logger log = LoggerFactory.getLogger(OrderAdminController.class);

    private final OrderAdminService orderAdminService;

    public OrderAdminController(OrderAdminService orderAdminService) {
        this.orderAdminService = orderAdminService;
    }

    @GetMapping("/orders")
    @Operation(summary = "分页查询跨业态订单", description = "返回前端 OrderRecord 字段形状，订单主数据来自 park_order。")
    @RateLimited(resource = "admin-config-http-order-list")
    public ApiResponse<PageResult<Map<String, Object>>> orders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String orderStatus,
            @RequestParam(required = false) String channel,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台订单 keyword={} businessType={} orderStatus={} channel={} page={} size={}",
                keyword, businessType, orderStatus, channel, resolvedPage, resolvedSize);
        return ApiResponse.ok(orderAdminService.orders(keyword, businessType, orderStatus, channel, resolvedPage, resolvedSize));
    }

    @GetMapping("/orders/aftersales")
    @Operation(summary = "分页查询售后记录", description = "返回前端 AftersaleRecord 字段形状。")
    @RateLimited(resource = "admin-config-http-order-aftersale-list")
    public ApiResponse<PageResult<Map<String, Object>>> aftersales(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String aftersaleType,
            @RequestParam(required = false) String aftersaleStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台售后 keyword={} businessType={} type={} status={}", keyword, businessType, aftersaleType, aftersaleStatus);
        return ApiResponse.ok(orderAdminService.aftersales(
                keyword,
                businessType,
                aftersaleType,
                aftersaleStatus,
                resolvedPage,
                resolvedSize
        ));
    }

    @PatchMapping("/orders/aftersales/{id}/audit")
    @Operation(summary = "审核售后记录", description = "更新售后状态、核准金额、退款方式和处理进度。")
    @RateLimited(resource = "admin-config-http-order-aftersale-audit")
    public ApiResponse<Map<String, Object>> auditAftersale(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("审核后台售后 id={}", id);
        return ApiResponse.ok(orderAdminService.auditAftersale(id, request));
    }

    @GetMapping("/orders/logistics")
    @Operation(summary = "分页查询物流处理记录", description = "返回前端 OrderLogisticsRecord 字段形状。")
    @RateLimited(resource = "admin-config-http-order-logistics-list")
    public ApiResponse<PageResult<Map<String, Object>>> logistics(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String statusText,
            @RequestParam(required = false) String logisticsStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台物流 keyword={} businessType={} statusText={} logisticsStatus={}",
                keyword, businessType, statusText, logisticsStatus);
        return ApiResponse.ok(orderAdminService.logistics(keyword, businessType, statusText, logisticsStatus, resolvedPage, resolvedSize));
    }

    @PatchMapping("/orders/logistics/{id}")
    @Operation(summary = "处理物流记录", description = "更新承运商、运单、物流状态、签收时间和异常备注。")
    @RateLimited(resource = "admin-config-http-order-logistics-update")
    public ApiResponse<Map<String, Object>> updateLogistics(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("处理后台物流 id={}", id);
        return ApiResponse.ok(orderAdminService.updateLogistics(id, request));
    }

    @GetMapping("/orders/reviews")
    @Operation(summary = "分页查询评价审核记录", description = "返回前端 OrderReviewRecord 字段形状。")
    @RateLimited(resource = "admin-config-http-order-review-list")
    public ApiResponse<PageResult<Map<String, Object>>> reviews(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台评价 keyword={} businessType={} reviewStatus={}", keyword, businessType, reviewStatus);
        return ApiResponse.ok(orderAdminService.reviews(keyword, businessType, reviewStatus, resolvedPage, resolvedSize));
    }

    @PatchMapping("/orders/reviews/{id}/status")
    @Operation(summary = "更新评价展示状态", description = "支持展示、屏蔽和待审核状态。")
    @RateLimited(resource = "admin-config-http-order-review-status")
    public ApiResponse<Map<String, Object>> updateReview(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("更新后台评价状态 id={}", id);
        return ApiResponse.ok(orderAdminService.updateReview(id, request));
    }

    @GetMapping("/orders/{id}")
    @Operation(summary = "查询订单详情", description = "id 支持 orderNo 或数据库 id。")
    @RateLimited(resource = "admin-config-http-order-detail")
    public ApiResponse<Map<String, Object>> order(@PathVariable String id) {
        log.info("查询后台订单详情 id={}", id);
        return ApiResponse.ok(orderAdminService.order(id));
    }

    @GetMapping("/analytics/insights")
    @Operation(summary = "查询数据分析洞察", description = "返回实时分析、转化漏斗和会员洞察字段形状。")
    @RateLimited(resource = "admin-config-http-analytics-insight-list")
    public ApiResponse<PageResult<Map<String, Object>>> analyticsInsights(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status
    ) {
        log.info("查询数据分析洞察 keyword={} category={} status={}", keyword, category, status);
        return ApiResponse.ok(orderAdminService.analyticsInsights(keyword, category, status));
    }
}
