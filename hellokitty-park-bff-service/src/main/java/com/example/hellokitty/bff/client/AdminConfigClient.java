package com.example.hellokitty.bff.client;

import com.example.hellokitty.bff.verifier.BffVerifierLoginRequest;
import com.example.hellokitty.bff.verifier.BffVerifierTokenResponse;
import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

/**
 * 管理配置服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-admin-config-service", path = "/api/admin-config")
public interface AdminConfigClient {

    @PostMapping("/verifier/auth/login")
    ApiResponse<BffVerifierTokenResponse> verifierLogin(@RequestBody BffVerifierLoginRequest request);

    @PostMapping("/internal/orders/{id}/refund-applications")
    ApiResponse<Map<String, Object>> createRefundApplication(
            @PathVariable("id") String id,
            @RequestHeader("X-HKP-Internal-Token") String internalToken,
            @RequestBody Map<String, Object> request
    );
}
