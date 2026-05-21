package com.example.hellokitty.bff.client;

import org.springframework.cloud.openfeign.FeignClient;

/**
 * 菜单服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-menu-service", path = "/api/menu")
public interface MenuClient extends ModuleStatusClient {
}
