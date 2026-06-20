package com.example.hellokitty.bff.controller.mall;

import com.example.hellokitty.bff.mall.BffMallReviewRecords.MallReviewsData;
import com.example.hellokitty.bff.mall.BffMallReviewRecords.MemberReviewLookupData;
import com.example.hellokitty.bff.mall.BffMallReviewService;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序商城评价展示接口。
 */
@Tag(name = "BFF 商城评价接口", description = "小程序商品评价展示与当前用户评价查重入口")
@RestController
@RequestMapping("/api/bff/mall/reviews")
public class BffMallReviewController {

    private static final Logger log = LoggerFactory.getLogger(BffMallReviewController.class);

    private final BffMallReviewService bffMallReviewService;

    public BffMallReviewController(BffMallReviewService bffMallReviewService) {
        this.bffMallReviewService = bffMallReviewService;
    }

    @GetMapping
    @Operation(summary = "查询商品评价列表", description = "商品详情与评价列表页使用，只返回审核通过的真实评价。")
    @RateLimited(resource = "bff-mall-review-list")
    public ApiResponse<MallReviewsData> reviews(
            @RequestParam String productId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("bff.mall.reviews.list productId={} page={} size={}", productId, page, size);
        return ApiResponse.ok(bffMallReviewService.reviews(productId, page, size));
    }

    @GetMapping("/mine")
    @Operation(summary = "查询当前用户已提交评价", description = "我的订单页使用，用于判断商城完成单是否还处于待评价。")
    @RateLimited(resource = "bff-mall-review-mine")
    public ApiResponse<MemberReviewLookupData> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.mall.reviews.mine");
        return ApiResponse.ok(bffMallReviewService.mine(user));
    }
}
