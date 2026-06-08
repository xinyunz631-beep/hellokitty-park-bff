package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountUpsertRequest;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPasswordResetRequest;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionNode;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionUpsertRequest;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessRoleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessRoleView;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminAccessService;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理后台账号权限接口。
 */
@Tag(name = "后台账号权限管理")
@RestController
@RequestMapping("/api/admin-config/access")
public class AdminAccessController {

    private static final Logger log = LoggerFactory.getLogger(AdminAccessController.class);

    private final AdminAccessService adminAccessService;

    public AdminAccessController(AdminAccessService adminAccessService) {
        this.adminAccessService = adminAccessService;
    }

    @GetMapping("/accounts")
    @Operation(summary = "分页查询后台账号", description = "管理后台账号列表，可按关键字、状态、角色过滤。")
    public ApiResponse<AdminAccessPageResponse<AdminAccessAccountView>> accounts(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String roleCode,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("查询后台账号列表 keyword={} status={} roleCode={} page={} size={}",
                keyword, status, roleCode, page, size);
        return ApiResponse.ok(adminAccessService.accounts(user, keyword, status, roleCode, page, size));
    }

    @GetMapping("/accounts/{accountNo}")
    @Operation(summary = "查询后台账号详情", description = "查询后台账号基础信息和已分配角色。")
    public ApiResponse<AdminAccessAccountView> account(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String accountNo
    ) {
        log.info("查询后台账号详情 accountNo={}", accountNo);
        return ApiResponse.ok(adminAccessService.account(user, accountNo));
    }

    @PostMapping("/accounts")
    @Operation(summary = "保存后台账号", description = "新增或更新后台账号，并同步账号角色关系。")
    public ApiResponse<AdminAccessAccountView> upsertAccount(
            @Valid @RequestBody AdminAccessAccountUpsertRequest request
    ) {
        log.info("保存后台账号 accountNo={} username={} roleCount={}",
                request.accountNo(), request.username(), request.roleCodes() == null ? 0 : request.roleCodes().size());
        return ApiResponse.ok(adminAccessService.upsertAccount(request));
    }

    @PostMapping("/accounts/{accountNo}/password/reset")
    @Operation(summary = "重置后台账号密码", description = "管理员重置指定后台账号密码。")
    public ApiResponse<Void> resetPassword(
            @PathVariable String accountNo,
            @Valid @RequestBody AdminAccessPasswordResetRequest request
    ) {
        log.info("重置后台账号密码 accountNo={}", accountNo);
        adminAccessService.resetPassword(accountNo, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/accounts/{accountNo}")
    @Operation(summary = "删除后台账号", description = "软删除后台账号并清理账号角色关系。")
    public ApiResponse<Void> deleteAccount(@PathVariable String accountNo) {
        log.info("删除后台账号 accountNo={}", accountNo);
        adminAccessService.deleteAccount(accountNo);
        return ApiResponse.ok(null);
    }

    @GetMapping("/accounts/{accountNo}/permissions")
    @Operation(summary = "查询后台账号权限", description = "聚合返回账号、角色和权限资源，用于管理后台权限预览。")
    public ApiResponse<AdminAccessAccountPermissionView> accountPermissions(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String accountNo
    ) {
        log.info("查询后台账号权限 accountNo={}", accountNo);
        return ApiResponse.ok(adminAccessService.accountPermissions(user, accountNo));
    }

    @GetMapping("/roles")
    @Operation(summary = "查询后台角色列表", description = "查询管理后台角色，可按状态过滤。")
    public ApiResponse<List<AdminAccessRoleView>> roles(@RequestParam(required = false) String status) {
        log.info("查询后台角色列表 status={}", status);
        return ApiResponse.ok(adminAccessService.roles(status));
    }

    @GetMapping("/roles/{roleCode}")
    @Operation(summary = "查询后台角色详情", description = "查询角色基础信息和已分配权限编码。")
    public ApiResponse<AdminAccessRoleView> role(@PathVariable String roleCode) {
        log.info("查询后台角色详情 roleCode={}", roleCode);
        return ApiResponse.ok(adminAccessService.role(roleCode));
    }

    @PostMapping("/roles")
    @Operation(summary = "保存后台角色", description = "新增或更新角色，并同步角色权限关系。")
    public ApiResponse<AdminAccessRoleView> upsertRole(@Valid @RequestBody AdminAccessRoleUpsertRequest request) {
        log.info("保存后台角色 roleCode={} permissionCount={}",
                request.roleCode(), request.permissionCodes() == null ? 0 : request.permissionCodes().size());
        return ApiResponse.ok(adminAccessService.upsertRole(request));
    }

    @DeleteMapping("/roles/{roleCode}")
    @Operation(summary = "删除后台角色", description = "软删除角色并清理账号角色、角色权限关系。")
    public ApiResponse<Void> deleteRole(@PathVariable String roleCode) {
        log.info("删除后台角色 roleCode={}", roleCode);
        adminAccessService.deleteRole(roleCode);
        return ApiResponse.ok(null);
    }

    @GetMapping("/permissions")
    @Operation(summary = "查询后台权限资源列表", description = "查询菜单、按钮、API 权限资源。")
    public ApiResponse<List<AdminAccessPermissionView>> permissions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String permissionType
    ) {
        log.info("查询后台权限资源列表 status={} permissionType={}", status, permissionType);
        return ApiResponse.ok(adminAccessService.permissions(status, permissionType));
    }

    @GetMapping("/permissions/tree")
    @Operation(summary = "查询后台权限资源树", description = "按 parentCode 组织菜单、按钮、API 权限资源树。")
    public ApiResponse<List<AdminAccessPermissionNode>> permissionTree(
            @RequestParam(required = false) String status
    ) {
        log.info("查询后台权限资源树 status={}", status);
        return ApiResponse.ok(adminAccessService.permissionTree(status));
    }

    @GetMapping("/permissions/{permissionCode}")
    @Operation(summary = "查询后台权限资源详情", description = "查询单个菜单、按钮或 API 权限资源。")
    public ApiResponse<AdminAccessPermissionView> permission(@PathVariable String permissionCode) {
        log.info("查询后台权限资源详情 permissionCode={}", permissionCode);
        return ApiResponse.ok(adminAccessService.permission(permissionCode));
    }

    @PostMapping("/permissions")
    @Operation(summary = "保存后台权限资源", description = "新增或更新菜单、按钮、API 权限资源。")
    public ApiResponse<AdminAccessPermissionView> upsertPermission(
            @Valid @RequestBody AdminAccessPermissionUpsertRequest request
    ) {
        log.info("保存后台权限资源 permissionCode={} parentCode={} type={}",
                request.permissionCode(), request.parentCode(), request.permissionType());
        return ApiResponse.ok(adminAccessService.upsertPermission(request));
    }

    @DeleteMapping("/permissions/{permissionCode}")
    @Operation(summary = "删除后台权限资源", description = "软删除权限资源。存在子节点时不允许删除。")
    public ApiResponse<Void> deletePermission(@PathVariable String permissionCode) {
        log.info("删除后台权限资源 permissionCode={}", permissionCode);
        adminAccessService.deletePermission(permissionCode);
        return ApiResponse.ok(null);
    }
}
