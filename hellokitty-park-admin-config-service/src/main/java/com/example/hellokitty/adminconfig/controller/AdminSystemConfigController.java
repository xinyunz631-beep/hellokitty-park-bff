package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.repository.AdminSystemConfigRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理后台系统配置接口。
 */
@Tag(name = "管理后台系统配置")
@RestController
@RequestMapping({"/api/admin-config/system/configs", "/api/system/configs"})
public class AdminSystemConfigController {

    private static final Logger log = LoggerFactory.getLogger(AdminSystemConfigController.class);

    private final AdminSystemConfigRepository adminSystemConfigRepository;

    public AdminSystemConfigController(AdminSystemConfigRepository adminSystemConfigRepository) {
        this.adminSystemConfigRepository = adminSystemConfigRepository;
    }

    @GetMapping
    @Operation(summary = "分页查询系统配置", description = "查询设备、字典、素材、通知、导出、集成、消息、事件和任务配置。")
    public ApiResponse<AdminAccessPageResponse<Map<String, Object>>> configs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("查询系统配置 keyword={} kind={} status={} page={} size={}", keyword, kind, status, page, size);
        return ApiResponse.ok(adminSystemConfigRepository.list(keyword, kind, status, page, size));
    }

    @PostMapping
    @Operation(summary = "新增系统配置", description = "新增系统配置，完整前端字段写入 JSONB 快照。")
    public ApiResponse<Map<String, Object>> create(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody Map<String, Object> request
    ) {
        log.info("新增系统配置 kind={} title={}", request == null ? null : request.get("kind"), request == null ? null : request.get("title"));
        return ApiResponse.ok(adminSystemConfigRepository.create(request, operator(user)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "编辑系统配置", description = "编辑系统配置，按 configId 更新完整前端字段快照。")
    public ApiResponse<Map<String, Object>> update(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String id,
            @RequestBody Map<String, Object> request
    ) {
        log.info("编辑系统配置 id={} kind={} title={}", id, request == null ? null : request.get("kind"), request == null ? null : request.get("title"));
        return ApiResponse.ok(adminSystemConfigRepository.update(id, request, operator(user)));
    }

    private String operator(AdminConsoleUser user) {
        return AdminConsoleOperators.operatorName(user);
    }
}
