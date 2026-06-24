package com.example.hellokitty.menu.controller;

import com.example.hellokitty.menu.service.MenuService;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 菜单服务对 BFF 暴露的内部接口。
 */
@Tag(name = "Menu 菜单接口", description = "菜单服务状态和前台购票列表能力")
@RestController
@RequestMapping("/api/menu")
public class MenuController {

    private static final Logger log = LoggerFactory.getLogger(MenuController.class);

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping("/status")
    @Operation(summary = "查询菜单服务状态", description = "BFF 聚合模块状态时调用。")
    public ApiResponse<ModuleStatus> status() {
        log.info("menu.http.status");
        return ApiResponse.ok(menuService.status());
    }
}
