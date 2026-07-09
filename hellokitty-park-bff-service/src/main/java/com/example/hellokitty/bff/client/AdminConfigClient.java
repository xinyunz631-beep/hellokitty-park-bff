package com.example.hellokitty.bff.client;

import com.example.hellokitty.bff.verifier.BffVerifierLoginRequest;
import com.example.hellokitty.bff.verifier.BffVerifierTokenResponse;
import com.example.hellokitty.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 管理配置服务 Feign 客户端，供 BFF 代理商米核销登录。
 */
@FeignClient(name = "hellokitty-park-admin-config-service", path = "/api/admin-config")
public interface AdminConfigClient {

    @PostMapping("/verifier/auth/login")
    ApiResponse<BffVerifierTokenResponse> verifierLogin(@RequestBody BffVerifierLoginRequest request);
}
