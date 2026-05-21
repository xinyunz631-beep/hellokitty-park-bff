package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.AdminConfigSnapshot;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 提供后台控制台使用的配置数据。
 *
 * <p>该模块是独立启动服务，拥有自己的数据库和 Redis 连接配置。
 * BFF 需要通过 HTTP/Feign 调用它。</p>
 */
@Service
public class AdminConfigService {

    /**
     * 返回给 BFF 聚合展示的轻量模块状态。
     */
    @RateLimited(resource = "admin-config-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-admin-config-service", "UP");
    }

    /**
     * 返回后台默认配置。
     *
     * <p>后续引入配置表后，可以将这里替换为 repository 查询。</p>
     */
    @RateLimited(resource = "admin-config-service-default-settings")
    public AdminConfigSnapshot defaultSettings() {
        return new AdminConfigSnapshot(
                "hellokitty-park-admin-config-service",
                Map.of(
                        "operationMode", "single-jar",
                        "theme", "hellokitty-park",
                        "configSource", "database-ready"
                )
        );
    }
}
