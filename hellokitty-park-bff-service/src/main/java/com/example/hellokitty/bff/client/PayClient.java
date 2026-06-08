package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 支付服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-pay-service", path = "/api/pay")
public interface PayClient extends ModuleStatusClient {

    /**
     * 转发创建预支付单请求。
     */
    @PostMapping("/prepay")
    ApiResponse<Map<String, Object>> prepay(@RequestBody Map<String, Object> request);

    /**
     * 转发主动查询支付状态请求。
     */
    @GetMapping("/payments/{payNo}")
    ApiResponse<Map<String, Object>> queryStatus(
            @PathVariable("payNo") String payNo,
            @RequestParam("userUuid") String userUuid
    );
}
