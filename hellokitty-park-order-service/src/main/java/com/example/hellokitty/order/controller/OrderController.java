package com.example.hellokitty.order.controller;

import com.example.hellokitty.order.service.OrderService;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderView;
import jakarta.validation.Valid;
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
@RestController
@RequestMapping("/api/order")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/status")
    public ApiResponse<ModuleStatus> status() {
        return ApiResponse.ok(orderService.status());
    }

    @PostMapping("/orders")
    public ApiResponse<OrderView> create(@Valid @RequestBody OrderCreateRequest request) {
        return ApiResponse.ok(orderService.create(request));
    }

    @GetMapping("/orders/{orderNo}")
    public ApiResponse<OrderView> detail(
            @PathVariable String orderNo,
            @RequestParam String userId
    ) {
        return ApiResponse.ok(orderService.detail(userId, orderNo));
    }

    @GetMapping("/orders")
    public ApiResponse<List<OrderView>> list(
            @RequestParam String userId,
            @RequestParam(defaultValue = "TICKET") String sceneType
    ) {
        return ApiResponse.ok(orderService.list(userId, sceneType));
    }
}
