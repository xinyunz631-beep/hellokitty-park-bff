package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.AdminConfigSnapshot;
import com.example.hellokitty.adminconfig.service.AdminConfigService;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台配置服务对外暴露的 HTTP 接口。
 */
@RestController
@RequestMapping("/api/admin-config")
public class AdminConfigController {

    private static final Logger log = LoggerFactory.getLogger(AdminConfigController.class);

    private final AdminConfigService adminConfigService;

    public AdminConfigController(AdminConfigService adminConfigService) {
        this.adminConfigService = adminConfigService;
    }

    /**
     * 返回后台配置服务自身状态。
     */
    @GetMapping("/status")
    @RateLimited(resource = "admin-config-http-status")
    public ApiResponse<ModuleStatus> status() {
        log.info("查询后台配置服务状态");
        return ApiResponse.ok(adminConfigService.status());
    }

    /**
     * 返回后台默认配置。
     */
    @GetMapping("/defaults")
    @RateLimited(resource = "admin-config-http-defaults")
    public ApiResponse<AdminConfigSnapshot> defaults() {
        log.info("查询后台默认配置");
        return ApiResponse.ok(adminConfigService.defaultSettings());
    }
}
