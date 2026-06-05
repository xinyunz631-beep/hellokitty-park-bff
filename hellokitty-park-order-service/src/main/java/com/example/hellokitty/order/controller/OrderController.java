package com.example.hellokitty.order.controller;

import com.example.hellokitty.order.service.OrderService;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderView;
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
 * 订单服务对 BFF 暴露的内部接口。
 */
@Tag(name = "Order 订单接口", description = "订单创建、订单详情和订单列表")
@RestController
@RequestMapping("/api/order")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/status")
    @Operation(summary = "查询订单服务状态", description = "BFF 聚合模块状态时调用。")
    public ApiResponse<ModuleStatus> status() {
        log.info("order.http.status");
        return ApiResponse.ok(orderService.status());
    }

    /**
     * 创建待支付订单。
     */
    @PostMapping("/orders")
    @Operation(summary = "创建订单", description = "创建 park_order 和 park_order_item，并清理订单缓存。")
    public ApiResponse<OrderView> create(@Valid @RequestBody OrderCreateRequest request) {
        log.info("order.create orderNo={} sceneType={} paymentChannel={}",
                request.orderNo(), request.sceneType(), request.paymentChannel());
        return ApiResponse.ok(orderService.create(request));
    }

    /**
     * 查询单个订单详情。
     */
    @GetMapping("/orders/{orderNo}")
    @Operation(summary = "查询订单详情", description = "先查 Redis 缓存，未命中再查 PostgreSQL 并回填缓存。")
    public ApiResponse<OrderView> detail(
            @PathVariable String orderNo,
            @RequestParam String userId
    ) {
        log.info("order.detail orderNo={} sceneTypeSource=detail", orderNo);
        return ApiResponse.ok(orderService.detail(userId, orderNo));
    }

    /**
     * 查询当前用户订单列表。
     */
    @GetMapping("/orders")
    @Operation(summary = "查询订单列表", description = "按用户和场景查询订单列表，先查 Redis，未命中再查 PostgreSQL。")
    public ApiResponse<List<OrderView>> list(
            @RequestParam String userId,
            @RequestParam(defaultValue = "TICKET") String sceneType
    ) {
        log.info("order.list sceneType={}", sceneType);
        return ApiResponse.ok(orderService.list(userId, sceneType));
    }
}
