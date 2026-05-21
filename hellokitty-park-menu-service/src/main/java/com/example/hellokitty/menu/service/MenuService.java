package com.example.hellokitty.menu.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

/**
 * 菜单业务入口，由 BFF 通过 Bean 直接注入调用。
 */
@Service
public class MenuService {

    /**
     * 返回用于聚合检查的轻量模块状态。
     */
    @RateLimited(resource = "menu-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-menu-service", "UP");
    }
}
