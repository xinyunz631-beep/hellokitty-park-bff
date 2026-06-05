package com.example.hellokitty.order.client;

import com.example.hellokitty.thirdparty.api.ThirdPartyOrderApi;
import org.springframework.cloud.openfeign.FeignClient;

/**
 * 订单服务调用三方服务的 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-thirdparty-service", path = "/api/thirdparty/order")
public interface ThirdPartyOrderClient extends ThirdPartyOrderApi {
}
