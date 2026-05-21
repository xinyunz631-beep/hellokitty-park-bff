package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 营销促销服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-promotion-service", path = "/api/promotion")
public interface PromotionClient extends ModuleStatusClient {

    /**
     * 转发促销试算请求。
     */
    @PostMapping("/quote")
    ApiResponse<Map<String, Object>> quote(@RequestBody Map<String, Object> request);

    /**
     * 转发优惠锁定请求。
     */
    @PostMapping("/lock")
    ApiResponse<Map<String, Object>> lock(@RequestBody Map<String, Object> request);

    /**
     * 转发优惠核销请求。
     */
    @PostMapping("/confirm")
    ApiResponse<Map<String, Object>> confirm(@RequestBody Map<String, Object> request);

    /**
     * 转发优惠释放请求。
     */
    @PostMapping("/release")
    ApiResponse<Map<String, Object>> release(@RequestBody Map<String, Object> request);

    /**
     * 转发可用券查询请求。
     */
    @GetMapping("/coupons/available")
    ApiResponse<Map<String, Object>> availableCoupons(
            @RequestParam("sceneType") String sceneType,
            @RequestParam("userId") String userId,
            @RequestParam("orderAmountCent") long orderAmountCent
    );
}
