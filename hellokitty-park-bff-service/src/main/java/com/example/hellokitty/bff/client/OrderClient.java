package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 订单服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-order-service", path = "/api/order")
public interface OrderClient extends ModuleStatusClient {

    @PostMapping("/orders")
    ApiResponse<OrderView> create(@RequestBody OrderCreateRequest request);

    @GetMapping("/orders/{orderNo}")
    ApiResponse<OrderView> detail(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId
    );

    @GetMapping("/orders")
    ApiResponse<List<OrderView>> list(
            @RequestParam("userId") String userId,
            @RequestParam("sceneType") String sceneType
    );
}
