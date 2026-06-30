package com.example.hellokitty.thirdparty.client.promotion;

import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * POS 兼容接口调用促销服务的内部客户端。
 */
@FeignClient(name = "hellokitty-park-promotion-service", path = "/api/promotion")
public interface PosPromotionClient {

    /**
     * 促销试算。
     */
    @PostMapping("/quote")
    ApiResponse<Map<String, Object>> quote(@RequestBody Map<String, Object> request);

    /**
     * 下单前锁定优惠。
     */
    @PostMapping("/lock")
    ApiResponse<Map<String, Object>> lock(@RequestBody Map<String, Object> request);

    /**
     * 支付成功后核销优惠。
     */
    @PostMapping("/confirm")
    ApiResponse<Map<String, Object>> confirm(@RequestBody Map<String, Object> request);

    /**
     * 退款成功后退回优惠券。
     */
    @PostMapping("/coupons/refund-return")
    ApiResponse<Map<String, Object>> refundReturnCoupons(@RequestBody Map<String, Object> request);
}
