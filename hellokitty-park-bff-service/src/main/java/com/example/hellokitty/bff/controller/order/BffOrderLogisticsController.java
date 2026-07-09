package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.order.BffOrderLogisticsRecords.LogisticsData;
import com.example.hellokitty.bff.order.BffOrderLogisticsService;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序订单物流接口。
 */
@Tag(name = "BFF 订单物流接口", description = "商城订单物流查询")
@RestController
@RequestMapping("/api/bff/orders")
public class BffOrderLogisticsController {

    private static final Logger log = LoggerFactory.getLogger(BffOrderLogisticsController.class);

    private final BffOrderLogisticsService logisticsService;

    public BffOrderLogisticsController(BffOrderLogisticsService logisticsService) {
        this.logisticsService = logisticsService;
    }

    @GetMapping("/{orderNo}/logistics")
    @Operation(summary = "查询商城订单物流", description = "返回小程序物流详情页需要的结构化数据。")
    @RateLimited(resource = "bff-order-logistics-detail")
    public ApiResponse<LogisticsData> logistics(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo
    ) {
        log.info("bff.order.logistics orderNo={}", orderNo);
        return ApiResponse.ok(logisticsService.logistics(user, orderNo));
    }
}
