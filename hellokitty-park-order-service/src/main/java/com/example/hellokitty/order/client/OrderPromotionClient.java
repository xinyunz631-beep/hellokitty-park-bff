package com.example.hellokitty.order.client;

import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 订单服务调用促销服务的内部客户端。
 */
@FeignClient(name = "hellokitty-park-promotion-service", path = "/api/promotion")
public interface OrderPromotionClient {

    @PostMapping("/quote")
    ApiResponse<Map<String, Object>> quote(@RequestBody Map<String, Object> request);

    @PostMapping("/lock")
    ApiResponse<Map<String, Object>> lock(@RequestBody Map<String, Object> request);

    @PostMapping("/confirm")
    ApiResponse<Map<String, Object>> confirm(@RequestBody Map<String, Object> request);

    @PostMapping("/release")
    ApiResponse<Map<String, Object>> release(@RequestBody Map<String, Object> request);

    @PostMapping("/coupons/refund-return")
    ApiResponse<Map<String, Object>> refundReturnCoupons(@RequestBody Map<String, Object> request);

    @PostMapping("/internal/coupons/issue")
    ApiResponse<Map<String, Object>> issuePackageCoupons(@RequestBody Map<String, Object> request);

    @PostMapping("/internal/coupons/void-package-grant")
    ApiResponse<Map<String, Object>> voidPackageGrantCoupons(@RequestBody Map<String, Object> request);

    @PostMapping("/internal/coupons/restore-package-grant")
    ApiResponse<Map<String, Object>> restorePackageGrantCoupons(@RequestBody Map<String, Object> request);
}
