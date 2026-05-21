package com.example.hellokitty.bff.client;

import org.springframework.cloud.openfeign.FeignClient;

/**
 * 订单服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-order-service", path = "/api/order")
public interface OrderClient extends ModuleStatusClient {
}
