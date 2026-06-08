package com.example.hellokitty.adminconfig.service;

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
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理后台账号权限业务入口。
 */
@Service
public class AdminAccessService {

    private final AdminAccessRepository adminAccessRepository;

    public AdminAccessService(AdminAccessRepository adminAccessRepository) {
        this.adminAccessRepository = adminAccessRepository;
    }

    @RateLimited(resource = "admin-config-access-account-list")
    public AdminAccessPageResponse<AdminAccessAccountView> accounts(
            AdminConsoleUser user,
            String keyword,
            String status,
            String roleCode,
            int page,
            int size
    ) {
        return adminAccessRepository.findAccounts(
                keyword,
                status,
                roleCode,
                adminAccessRepository.visibleAccountNoForDataScope(user),
                page,
                size
        );
    }

    @RateLimited(resource = "admin-config-access-account-detail")
    public AdminAccessAccountView account(AdminConsoleUser user, String accountNo) {
        assertAccountVisible(user, accountNo);
        return adminAccessRepository.findAccount(accountNo)
                .orElseThrow(() -> new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-access-account-upsert")
    public AdminAccessAccountView upsertAccount(AdminAccessAccountUpsertRequest request) {
        return adminAccessRepository.upsertAccount(
                request.accountNo(),
                request.username(),
                request.displayName(),
                request.phone(),
                request.email(),
                request.status(),
                request.superAdmin(),
                request.roleCodes(),
                request.remark(),
                request.initialPassword(),
                request.updatedBy()
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-access-account-reset-password")
    public void resetPassword(String accountNo, AdminAccessPasswordResetRequest request) {
        adminAccessRepository.resetPassword(accountNo, request.newPassword(), request.updatedBy());
    }

    @Transactional
    @RateLimited(resource = "admin-config-access-account-delete")
    public void deleteAccount(String accountNo) {
        adminAccessRepository.deleteAccount(accountNo);
    }

    @RateLimited(resource = "admin-config-access-account-permissions")
    public AdminAccessAccountPermissionView accountPermissions(AdminConsoleUser user, String accountNo) {
        assertAccountVisible(user, accountNo);
        return adminAccessRepository.findAccountPermissions(accountNo);
    }

    @RateLimited(resource = "admin-config-access-role-list")
    public List<AdminAccessRoleView> roles(String status) {
        return adminAccessRepository.findRoles(status);
    }

    @RateLimited(resource = "admin-config-access-role-detail")
    public AdminAccessRoleView role(String roleCode) {
        return adminAccessRepository.findRole(roleCode)
                .orElseThrow(() -> new BizException("ADMIN_ACCESS_ROLE_NOT_FOUND", "后台角色不存在"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-access-role-upsert")
    public AdminAccessRoleView upsertRole(AdminAccessRoleUpsertRequest request) {
        return adminAccessRepository.upsertRole(
                request.roleCode(),
                request.roleName(),
                request.roleType(),
                request.dataScope(),
                request.sortOrder(),
                request.status(),
                request.description(),
                request.permissionCodes(),
                request.updatedBy()
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-access-role-delete")
    public void deleteRole(String roleCode) {
        adminAccessRepository.deleteRole(roleCode);
    }

    @RateLimited(resource = "admin-config-access-permission-list")
    public List<AdminAccessPermissionView> permissions(String status, String permissionType) {
        return adminAccessRepository.findPermissions(status, permissionType);
    }

    @RateLimited(resource = "admin-config-access-permission-tree")
    public List<AdminAccessPermissionNode> permissionTree(String status) {
        return adminAccessRepository.findPermissionTree(status);
    }

    @RateLimited(resource = "admin-config-access-permission-detail")
    public AdminAccessPermissionView permission(String permissionCode) {
        return adminAccessRepository.findPermission(permissionCode)
                .orElseThrow(() -> new BizException("ADMIN_ACCESS_PERMISSION_NOT_FOUND", "后台权限资源不存在"));
    }

    @Transactional
    @RateLimited(resource = "admin-config-access-permission-upsert")
    public AdminAccessPermissionView upsertPermission(AdminAccessPermissionUpsertRequest request) {
        return adminAccessRepository.upsertPermission(
                request.permissionCode(),
                request.parentCode(),
                request.permissionType(),
                request.permissionName(),
                request.routePath(),
                request.component(),
                request.apiMethod(),
                request.apiPath(),
                request.icon(),
                request.sortOrder(),
                request.visible(),
                request.status(),
                request.description(),
                request.updatedBy()
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-access-permission-delete")
    public void deletePermission(String permissionCode) {
        adminAccessRepository.deletePermission(permissionCode);
    }

    private void assertAccountVisible(AdminConsoleUser user, String accountNo) {
        String visibleAccountNo = adminAccessRepository.visibleAccountNoForDataScope(user);
        if (visibleAccountNo != null && !visibleAccountNo.equalsIgnoreCase(accountNo)) {
            throw new BizException("ADMIN_ACCESS_DATA_SCOPE_DENIED", "数据权限不允许访问该后台账号");
        }
    }
}
