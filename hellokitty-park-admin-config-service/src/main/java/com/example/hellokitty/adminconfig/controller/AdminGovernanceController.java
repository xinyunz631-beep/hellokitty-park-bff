package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceAuditLogView;
import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceLoginLogView;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminGovernanceService;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;

/**
 * 后台治理查询接口。
 */
@Tag(name = "后台治理查询")
@RestController
@RequestMapping("/api/admin-config/access/governance")
public class AdminGovernanceController {

    private static final Logger log = LoggerFactory.getLogger(AdminGovernanceController.class);

    private final AdminGovernanceService adminGovernanceService;

    public AdminGovernanceController(AdminGovernanceService adminGovernanceService) {
        this.adminGovernanceService = adminGovernanceService;
    }

    @GetMapping("/operation-audits")
    @Operation(summary = "分页查询操作审计", description = "可按操作人、操作对象、动作、成功状态和时间范围过滤。")
    public ApiResponse<AdminAccessPageResponse<AdminGovernanceAuditLogView>> operationAudits(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String operatorAccountNo,
            @RequestParam(required = false) String objectType,
            @RequestParam(required = false) String objectId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Boolean success,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("查询操作审计 keyword={} operator={} objectType={} objectId={} action={} page={} size={}",
                keyword, operatorAccountNo, objectType, objectId, action, page, size);
        return ApiResponse.ok(adminGovernanceService.auditLogs(
                user, keyword, operatorAccountNo, objectType, objectId, action, success, startAt, endAt, page, size
        ));
    }

    @GetMapping("/operation-audits/by-object")
    @Operation(summary = "按对象查询操作审计", description = "按 objectType 和 objectId 查询对象相关操作历史。")
    public ApiResponse<AdminAccessPageResponse<AdminGovernanceAuditLogView>> operationAuditsByObject(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestParam String objectType,
            @RequestParam String objectId,
            @RequestParam(required = false) Boolean success,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(adminGovernanceService.auditLogs(
                user, null, null, objectType, objectId, null, success, startAt, endAt, page, size
        ));
    }

    @GetMapping("/operation-audits/by-operator")
    @Operation(summary = "按操作人查询操作审计", description = "按 operatorAccountNo 查询指定操作人的操作历史。")
    public ApiResponse<AdminAccessPageResponse<AdminGovernanceAuditLogView>> operationAuditsByOperator(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestParam String operatorAccountNo,
            @RequestParam(required = false) Boolean success,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(adminGovernanceService.auditLogs(
                user, null, operatorAccountNo, null, null, null, success, startAt, endAt, page, size
        ));
    }

    @GetMapping("/operation-audits/{auditId}")
    @Operation(summary = "查询操作审计详情", description = "查询单条操作审计日志。")
    public ApiResponse<AdminGovernanceAuditLogView> operationAudit(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String auditId
    ) {
        log.info("查询操作审计详情 auditId={}", auditId);
        return ApiResponse.ok(adminGovernanceService.auditLog(user, auditId));
    }

    @GetMapping("/login-logs")
    @Operation(summary = "分页查询登录日志", description = "查询后台登录成功和失败记录，可按账号、状态、关键字和时间范围过滤。")
    public ApiResponse<AdminAccessPageResponse<AdminGovernanceLoginLogView>> loginLogs(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean success,
            @RequestParam(required = false) String accountNo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime startAt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("查询登录日志 keyword={} success={} accountNo={} page={} size={}",
                keyword, success, accountNo, page, size);
        return ApiResponse.ok(adminGovernanceService.loginLogs(
                user, keyword, success, accountNo, startAt, endAt, page, size
        ));
    }

    @GetMapping("/login-logs/{loginId}")
    @Operation(summary = "查询登录日志详情", description = "查询单条登录日志。")
    public ApiResponse<AdminGovernanceLoginLogView> loginLog(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String loginId
    ) {
        log.info("查询登录日志详情 loginId={}", loginId);
        return ApiResponse.ok(adminGovernanceService.loginLog(user, loginId));
    }
}
