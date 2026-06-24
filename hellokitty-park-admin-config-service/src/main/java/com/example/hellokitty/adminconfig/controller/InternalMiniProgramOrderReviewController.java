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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * BFF 调用的 admin-config 商城评价内部接口。
 */
@Tag(name = "后台订单评价内部接口")
@RestController
@RequestMapping("/api/admin-config/mini-program/orders/reviews")
public class InternalMiniProgramOrderReviewController {

    private static final Logger log = LoggerFactory.getLogger(InternalMiniProgramOrderReviewController.class);

    private final OrderAdminService orderAdminService;

    public InternalMiniProgramOrderReviewController(OrderAdminService orderAdminService) {
        this.orderAdminService = orderAdminService;
    }

    @GetMapping
    @Operation(summary = "查询小程序商城评价", description = "BFF 使用，可按会员、订单、商品和状态过滤评价记录。")
    @RateLimited(resource = "admin-config-http-mini-program-order-review-list")
    public ApiResponse<PageResult<Map<String, Object>>> reviews(
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false) String itemId,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("内部查询小程序商城评价 memberNo={} orderNo={} itemId={} businessType={} reviewStatus={} page={} size={}",
                memberNo, orderNo, itemId, businessType, reviewStatus, page, size);
        return ApiResponse.ok(orderAdminService.miniProgramReviews(memberNo, orderNo, itemId, businessType, reviewStatus, page, size));
    }

    @PostMapping
    @Operation(summary = "提交小程序商城评价", description = "BFF 使用，写入订单评价审核表，默认进入待审核状态。")
    @RateLimited(resource = "admin-config-http-mini-program-order-review-create")
    public ApiResponse<Map<String, Object>> create(@RequestBody(required = false) Map<String, Object> request) {
        log.info("内部提交小程序商城评价 orderNo={} itemId={}",
                request == null ? null : request.get("orderNo"),
                request == null ? null : request.get("itemId"));
        return ApiResponse.ok(orderAdminService.createMiniProgramReview(request));
    }
}
