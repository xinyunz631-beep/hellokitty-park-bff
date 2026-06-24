package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessAuditLogView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminGovernanceService;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 前端权限审计工作台兼容接口。
 */
@Tag(name = "后台权限审计兼容接口")
@RestController
@RequestMapping("/api/admin-config/access/audits")
public class AdminAccessAuditController {

    private static final Logger log = LoggerFactory.getLogger(AdminAccessAuditController.class);

    private final AdminGovernanceService adminGovernanceService;

    public AdminAccessAuditController(AdminGovernanceService adminGovernanceService) {
        this.adminGovernanceService = adminGovernanceService;
    }

    @GetMapping
    @Operation(summary = "分页查询前端权限审计", description = "兼容 hkp-admin /access/audits 领域 service。")
    public ApiResponse<AdminAccessPageResponse<AdminAccessAuditLogView>> audits(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("查询前端权限审计兼容列表 keyword={} page={} size={}", keyword, page, size);
        return ApiResponse.ok(adminGovernanceService.accessAuditLogs(user, keyword, page, size));
    }

    @GetMapping("/{auditId}")
    @Operation(summary = "查询前端权限审计详情", description = "返回前端 AccessAuditLog 字段形状。")
    public ApiResponse<AdminAccessAuditLogView> audit(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String auditId
    ) {
        log.info("查询前端权限审计兼容详情 auditId={}", auditId);
        return ApiResponse.ok(adminGovernanceService.accessAuditLog(user, auditId));
    }
}
