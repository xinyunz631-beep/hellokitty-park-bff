package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 后台配置服务的 Feign 客户端。
 *
 * <p>BFF 不再依赖 admin-config-service 的 jar，
 * 仅通过该客户端访问它暴露的 HTTP 接口。</p>
 */
@FeignClient(
        name = "hellokitty-park-admin-config-service",
        path = "/api/admin-config"
)
public interface AdminConfigClient extends ModuleStatusClient {

    /**
     * 查询后台默认配置。
     */
    @GetMapping("/defaults")
    ApiResponse<AdminConfigSnapshot> defaults();
}
