package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.order.BffOrderReviewRecords.CreateOrderReviewRequest;
import com.example.hellokitty.bff.order.BffOrderReviewRecords.CreateOrderReviewResponse;
import com.example.hellokitty.bff.order.BffOrderReviewRecords.ReviewDraftData;
import com.example.hellokitty.bff.order.BffOrderReviewService;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序订单评价接口。
 */
@Tag(name = "BFF 订单评价接口", description = "小程序商城订单评价草稿与提交入口")
@RestController
@RequestMapping("/api/bff/orders/reviews")
public class BffOrderReviewController {

    private static final Logger log = LoggerFactory.getLogger(BffOrderReviewController.class);

    private final BffOrderReviewService bffOrderReviewService;

    public BffOrderReviewController(BffOrderReviewService bffOrderReviewService) {
        this.bffOrderReviewService = bffOrderReviewService;
    }

    @GetMapping("/draft")
    @Operation(summary = "查询订单评价草稿", description = "订单评价页使用，返回当前订单可评价的真实商品草稿。")
    @RateLimited(resource = "bff-order-review-draft")
    public ApiResponse<ReviewDraftData> draft(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam String orderNo,
            @RequestParam(required = false) String itemId
    ) {
        log.info("bff.order.review.draft orderNo={} itemId={}", orderNo, itemId);
        return ApiResponse.ok(bffOrderReviewService.draft(user, orderNo, itemId));
    }

    @PostMapping
    @Operation(summary = "提交订单评价", description = "提交商城订单评价并进入后台审核。")
    @RateLimited(resource = "bff-order-review-create")
    public ApiResponse<CreateOrderReviewResponse> create(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody CreateOrderReviewRequest request
    ) {
        log.info("bff.order.review.create orderNo={} itemId={}",
                request == null ? null : request.orderNo(),
                request == null ? null : request.itemId());
        return ApiResponse.ok(bffOrderReviewService.create(user, request));
    }
}
