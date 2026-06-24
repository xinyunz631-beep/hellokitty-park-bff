package com.example.hellokitty.order.client;

import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 订单服务调用支付服务的内部客户端。
 */
@FeignClient(name = "hellokitty-park-pay-service", path = "/api/pay")
public interface OrderPayClient {

    @PostMapping("/refunds")
    ApiResponse<Map<String, Object>> refund(@RequestBody Map<String, Object> request);
}
