package com.example.hellokitty.adminconfig.mapper;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionView;
import com.example.hellokitty.adminconfig.security.AdminConsoleApiPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台账号权限 MyBatis Mapper。
 */
@Mapper
public interface AdminAccessMapper {

    long countAccounts(
            @Param("keywordLike") String keywordLike,
            @Param("status") String status,
            @Param("roleCode") String roleCode,
            @Param("visibleAccountNo") String visibleAccountNo
    );

    List<AccountRow> findAccountRows(
            @Param("keywordLike") String keywordLike,
            @Param("status") String status,
            @Param("roleCode") String roleCode,
            @Param("visibleAccountNo") String visibleAccountNo,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    AccountRow findAccountRow(@Param("accountNo") String accountNo);

    AdminConsoleLoginAccount findLoginAccountByUsername(@Param("username") String username);

    AdminConsoleLoginAccount findLoginAccountByAccountNo(@Param("accountNo") String accountNo);

    int touchLastLogin(@Param("accountNo") String accountNo);

    List<AdminConsoleApiPermission> findEnabledApiPermissions(@Param("method") String method);

    List<String> findPermissionCodesByAccount(@Param("accountNo") String accountNo);

    int upsertAccount(
            @Param("accountNo") String accountNo,
            @Param("username") String username,
            @Param("displayName") String displayName,
            @Param("phone") String phone,
            @Param("email") String email,
            @Param("passwordHash") String passwordHash,
            @Param("status") String status,
            @Param("superAdmin") boolean superAdmin,
            @Param("remark") String remark,
            @Param("createdBy") String createdBy,
            @Param("updatedBy") String updatedBy,
            @Param("now") OffsetDateTime now
    );

    int resetPassword(
            @Param("accountNo") String accountNo,
            @Param("passwordHash") String passwordHash,
            @Param("updatedBy") String updatedBy
    );

    int updateProfile(
            @Param("accountNo") String accountNo,
            @Param("displayName") String displayName,
            @Param("phone") String phone,
            @Param("email") String email,
            @Param("updatedBy") String updatedBy
    );

    int deleteAccountByAccountNo(@Param("accountNo") String accountNo);

    List<RoleRow> findRoleRows(@Param("status") String status);

    RoleRow findRoleRow(@Param("roleCode") String roleCode);

    int upsertRole(
            @Param("roleCode") String roleCode,
            @Param("roleName") String roleName,
            @Param("roleType") String roleType,
            @Param("dataScope") String dataScope,
            @Param("sortOrder") int sortOrder,
            @Param("status") String status,
            @Param("description") String description,
            @Param("createdBy") String createdBy,
            @Param("updatedBy") String updatedBy,
            @Param("now") OffsetDateTime now
    );

    int deleteRoleByRoleCode(@Param("roleCode") String roleCode);

    List<AdminAccessPermissionView> findPermissions(
            @Param("status") String status,
            @Param("permissionType") String permissionType
    );

    AdminAccessPermissionView findPermission(@Param("permissionCode") String permissionCode);

    int upsertPermission(
            @Param("permissionCode") String permissionCode,
            @Param("parentCode") String parentCode,
            @Param("permissionType") String permissionType,
            @Param("permissionName") String permissionName,
            @Param("routePath") String routePath,
            @Param("component") String component,
            @Param("apiMethod") String apiMethod,
            @Param("apiPath") String apiPath,
            @Param("icon") String icon,
            @Param("sortOrder") int sortOrder,
            @Param("visible") boolean visible,
            @Param("status") String status,
            @Param("description") String description,
            @Param("createdBy") String createdBy,
            @Param("updatedBy") String updatedBy,
            @Param("now") OffsetDateTime now
    );

    long countPermissionChildren(@Param("permissionCode") String permissionCode);

    int deletePermissionByPermissionCode(@Param("permissionCode") String permissionCode);

    List<RoleAssignmentRow> findRoleAssignmentsByAccountNos(@Param("accountNos") List<String> accountNos);

    List<RoleRow> findRoleRowsByAccount(@Param("accountNo") String accountNo);

    List<RoleRow> findEnabledRoleRowsByAccount(@Param("accountNo") String accountNo);

    List<AdminAccessPermissionView> findPermissionsByAccount(@Param("accountNo") String accountNo);

    List<RolePermissionRow> findRolePermissionsByRoleCodes(@Param("roleCodes") List<String> roleCodes);

    int deleteAccountRolesByAccountNo(@Param("accountNo") String accountNo);

    int deleteAccountRolesByRoleCode(@Param("roleCode") String roleCode);

    int insertAccountRole(@Param("accountNo") String accountNo, @Param("roleCode") String roleCode);

    int deleteRolePermissionsByRoleCode(@Param("roleCode") String roleCode);

    int deleteRolePermissionsByPermissionCode(@Param("permissionCode") String permissionCode);

    int insertRolePermission(@Param("roleCode") String roleCode, @Param("permissionCode") String permissionCode);

    long countAccountByAccountNo(@Param("accountNo") String accountNo);

    long countRoleByRoleCode(@Param("roleCode") String roleCode);

    long countPermissionByPermissionCode(@Param("permissionCode") String permissionCode);

    long countAllDataScopeRolesByAccountNo(@Param("accountNo") String accountNo);

    record AccountRow(
            String accountNo,
            String username,
            String displayName,
            String phone,
            String email,
            String status,
            boolean superAdmin,
            String remark,
            OffsetDateTime lastLoginAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record RoleRow(
            String roleCode,
            String roleName,
            String roleType,
            String dataScope,
            int sortOrder,
            String status,
            String description,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record RoleRef(String roleCode, String roleName) {
    }

    record RoleAssignmentRow(String accountNo, String roleCode, String roleName) {
    }

    record RolePermissionRow(String roleCode, String permissionCode) {
    }
}
