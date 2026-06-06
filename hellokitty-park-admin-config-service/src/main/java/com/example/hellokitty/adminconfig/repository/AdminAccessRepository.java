package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionNode;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessRoleView;
import com.example.hellokitty.adminconfig.security.AdminConsoleApiPermission;
import com.example.hellokitty.common.error.BizException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台账号权限仓库。
 */
@Repository
public class AdminAccessRepository {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final int PASSWORD_ITERATIONS = 120_000;

    private static final Set<String> ACCOUNT_STATUS = Set.of("ENABLED", "DISABLED", "LOCKED");

    private static final Set<String> ENABLED_STATUS = Set.of("ENABLED", "DISABLED");

    private static final Set<String> ROLE_TYPES = Set.of("SYSTEM", "CUSTOM");

    private static final Set<String> DATA_SCOPES = Set.of("ALL", "SELF", "DEPT", "CUSTOM");

    private static final Set<String> PERMISSION_TYPES = Set.of("MENU", "BUTTON", "API");

    private final JdbcTemplate jdbcTemplate;

    public AdminAccessRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public AdminAccessPageResponse<AdminAccessAccountView> findAccounts(
            String keyword,
            String status,
            String roleCode,
            int page,
            int size
    ) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        QueryParts queryParts = accountQueryParts(keyword, status, roleCode);
        long total = Optional.ofNullable(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM admin_access_account a" + queryParts.whereSql(),
                Long.class,
                queryParts.params().toArray()
        )).orElse(0L);
        List<Object> queryParams = new ArrayList<>(queryParts.params());
        queryParams.add(normalizedSize);
        queryParams.add((normalizedPage - 1) * normalizedSize);
        List<AccountRow> rows = jdbcTemplate.query(
                """
                        SELECT a.account_no, a.username, a.display_name, a.phone, a.email, a.status,
                               a.super_admin, a.remark, a.last_login_at, a.created_at, a.updated_at
                          FROM admin_access_account a
                        """ + queryParts.whereSql() + """
                         ORDER BY a.updated_at DESC, a.id DESC
                         LIMIT ? OFFSET ?
                        """,
                this::mapAccountRow,
                queryParams.toArray()
        );
        return new AdminAccessPageResponse<>(toAccountViews(rows), total, normalizedPage, normalizedSize);
    }

    public Optional<AdminAccessAccountView> findAccount(String accountNo) {
        String normalizedAccountNo = normalizeCode(accountNo, "accountNo");
        return loadAccountRow(normalizedAccountNo).map(row -> toAccountViews(List.of(row)).getFirst());
    }

    public AdminAccessAccountPermissionView findAccountPermissions(String accountNo) {
        AdminAccessAccountView account = findAccount(accountNo)
                .orElseThrow(() -> new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在"));
        List<AdminAccessRoleView> roles = findRolesByAccount(account.accountNo());
        List<AdminAccessPermissionView> permissions = findPermissionsByAccount(account.accountNo());
        return new AdminAccessAccountPermissionView(account, roles, permissions);
    }

    public Optional<AdminConsoleLoginAccount> findLoginAccountByUsername(String username) {
        return findLoginAccount("username = ?", normalizeUsername(username));
    }

    public Optional<AdminConsoleLoginAccount> findLoginAccountByAccountNo(String accountNo) {
        return findLoginAccount("account_no = ?", normalizeCode(accountNo, "accountNo"));
    }

    public void touchLastLogin(String accountNo) {
        jdbcTemplate.update(
                """
                        UPDATE admin_access_account
                           SET last_login_at = CURRENT_TIMESTAMP,
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE account_no = ?
                           AND deleted = FALSE
                        """,
                normalizeCode(accountNo, "accountNo")
        );
    }

    public List<AdminConsoleApiPermission> findEnabledApiPermissions(String method) {
        String normalizedMethod = StringUtils.hasText(method) ? method.trim().toUpperCase(Locale.ROOT) : "";
        return jdbcTemplate.query(
                """
                        SELECT permission_code, api_path
                          FROM admin_access_permission
                         WHERE permission_type = 'API'
                           AND api_method = ?
                           AND status = 'ENABLED'
                           AND deleted = FALSE
                           AND api_path IS NOT NULL
                         ORDER BY sort_order DESC, id ASC
                        """,
                (rs, rowNum) -> new AdminConsoleApiPermission(rs.getString("permission_code"), rs.getString("api_path")),
                normalizedMethod
        );
    }

    public Set<String> findPermissionCodesByAccount(String accountNo) {
        List<String> codes = jdbcTemplate.queryForList(
                """
                        SELECT DISTINCT p.permission_code
                          FROM admin_access_account_role ar
                          JOIN admin_access_role r ON r.role_code = ar.role_code
                          JOIN admin_access_role_permission rp ON rp.role_code = ar.role_code
                          JOIN admin_access_permission p ON p.permission_code = rp.permission_code
                         WHERE ar.account_no = ?
                           AND r.deleted = FALSE
                           AND r.status = 'ENABLED'
                           AND p.deleted = FALSE
                           AND p.status = 'ENABLED'
                        """,
                String.class,
                normalizeCode(accountNo, "accountNo")
        );
        return Set.copyOf(codes);
    }

    public AdminAccessAccountView upsertAccount(
            String accountNo,
            String username,
            String displayName,
            String phone,
            String email,
            String status,
            Boolean superAdmin,
            List<String> roleCodes,
            String remark,
            String initialPassword,
            String updatedBy
    ) {
        String normalizedAccountNo = StringUtils.hasText(accountNo) ? normalizeCode(accountNo, "accountNo") : generateAccountNo();
        boolean exists = accountExists(normalizedAccountNo);
        String normalizedUsername = normalizeUsername(username);
        String finalStatus = normalizeValue(status, "ENABLED", ACCOUNT_STATUS, "status");
        String passwordHash = null;
        if (StringUtils.hasText(initialPassword)) {
            passwordHash = hashPassword(initialPassword.trim());
        } else if (!exists) {
            throw new BizException("ADMIN_ACCESS_PASSWORD_REQUIRED", "新增后台账号必须设置初始密码");
        }
        OffsetDateTime now = OffsetDateTime.now();
        try {
            jdbcTemplate.update(
                    """
                            INSERT INTO admin_access_account (
                                account_no, username, display_name, phone, email, password_hash,
                                status, super_admin, remark, created_by, updated_by, created_at, updated_at, deleted, version
                            )
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0)
                            ON CONFLICT (account_no) DO UPDATE SET
                                username = EXCLUDED.username,
                                display_name = EXCLUDED.display_name,
                                phone = EXCLUDED.phone,
                                email = EXCLUDED.email,
                                password_hash = COALESCE(EXCLUDED.password_hash, admin_access_account.password_hash),
                                status = EXCLUDED.status,
                                super_admin = EXCLUDED.super_admin,
                                remark = EXCLUDED.remark,
                                updated_by = EXCLUDED.updated_by,
                                updated_at = EXCLUDED.updated_at,
                                deleted = FALSE,
                                version = admin_access_account.version + 1
                            """,
                    normalizedAccountNo,
                    normalizedUsername,
                    displayName,
                    trimToNull(phone),
                    trimToNull(email),
                    passwordHash,
                    finalStatus,
                    Boolean.TRUE.equals(superAdmin),
                    remark,
                    updatedBy,
                    updatedBy,
                    now,
                    now
            );
        } catch (DuplicateKeyException exception) {
            throw new BizException("ADMIN_ACCESS_ACCOUNT_DUPLICATED", "后台账号用户名或编号已存在");
        }
        assignAccountRoles(normalizedAccountNo, roleCodes);
        return findAccount(normalizedAccountNo)
                .orElseThrow(() -> new IllegalStateException("保存后台账号后无法读取"));
    }

    public void resetPassword(String accountNo, String newPassword, String updatedBy) {
        String normalizedAccountNo = normalizeCode(accountNo, "accountNo");
        if (!accountExists(normalizedAccountNo)) {
            throw new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在");
        }
        jdbcTemplate.update(
                """
                        UPDATE admin_access_account
                           SET password_hash = ?,
                               updated_by = ?,
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE account_no = ?
                           AND deleted = FALSE
                        """,
                hashPassword(newPassword.trim()),
                updatedBy,
                normalizedAccountNo
        );
    }

    public void deleteAccount(String accountNo) {
        String normalizedAccountNo = normalizeCode(accountNo, "accountNo");
        int affected = jdbcTemplate.update(
                """
                        UPDATE admin_access_account
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE account_no = ?
                           AND deleted = FALSE
                        """,
                normalizedAccountNo
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在");
        }
        jdbcTemplate.update("DELETE FROM admin_access_account_role WHERE account_no = ?", normalizedAccountNo);
    }

    public List<AdminAccessRoleView> findRoles(String status) {
        List<Object> params = new ArrayList<>();
        String sql = """
                SELECT role_code, role_name, role_type, data_scope, sort_order, status, description, created_at, updated_at
                  FROM admin_access_role
                 WHERE deleted = FALSE
                """;
        if (StringUtils.hasText(status)) {
            sql += " AND status = ?";
            params.add(normalizeValue(status, "ENABLED", ENABLED_STATUS, "status"));
        }
        sql += " ORDER BY sort_order DESC, id DESC";
        return toRoleViews(jdbcTemplate.query(sql, this::mapRoleRow, params.toArray()));
    }

    public Optional<AdminAccessRoleView> findRole(String roleCode) {
        String normalizedRoleCode = normalizeCode(roleCode, "roleCode");
        try {
            RoleRow row = jdbcTemplate.queryForObject(
                    """
                            SELECT role_code, role_name, role_type, data_scope, sort_order, status, description, created_at, updated_at
                              FROM admin_access_role
                             WHERE role_code = ?
                               AND deleted = FALSE
                            """,
                    this::mapRoleRow,
                    normalizedRoleCode
            );
            return row == null ? Optional.empty() : Optional.of(toRoleViews(List.of(row)).getFirst());
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    public AdminAccessRoleView upsertRole(
            String roleCode,
            String roleName,
            String roleType,
            String dataScope,
            Integer sortOrder,
            String status,
            String description,
            List<String> permissionCodes,
            String updatedBy
    ) {
        String normalizedRoleCode = normalizeCode(roleCode, "roleCode");
        OffsetDateTime now = OffsetDateTime.now();
        jdbcTemplate.update(
                """
                        INSERT INTO admin_access_role (
                            role_code, role_name, role_type, data_scope, sort_order, status, description,
                            created_by, updated_by, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0)
                        ON CONFLICT (role_code) DO UPDATE SET
                            role_name = EXCLUDED.role_name,
                            role_type = EXCLUDED.role_type,
                            data_scope = EXCLUDED.data_scope,
                            sort_order = EXCLUDED.sort_order,
                            status = EXCLUDED.status,
                            description = EXCLUDED.description,
                            updated_by = EXCLUDED.updated_by,
                            updated_at = EXCLUDED.updated_at,
                            deleted = FALSE,
                            version = admin_access_role.version + 1
                        """,
                normalizedRoleCode,
                roleName,
                normalizeValue(roleType, "CUSTOM", ROLE_TYPES, "roleType"),
                normalizeValue(dataScope, "ALL", DATA_SCOPES, "dataScope"),
                sortOrder == null ? 0 : sortOrder,
                normalizeValue(status, "ENABLED", ENABLED_STATUS, "status"),
                description,
                updatedBy,
                updatedBy,
                now,
                now
        );
        assignRolePermissions(normalizedRoleCode, permissionCodes);
        return findRole(normalizedRoleCode)
                .orElseThrow(() -> new IllegalStateException("保存后台角色后无法读取"));
    }

    public void deleteRole(String roleCode) {
        String normalizedRoleCode = normalizeCode(roleCode, "roleCode");
        int affected = jdbcTemplate.update(
                """
                        UPDATE admin_access_role
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE role_code = ?
                           AND deleted = FALSE
                        """,
                normalizedRoleCode
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_ACCESS_ROLE_NOT_FOUND", "后台角色不存在");
        }
        jdbcTemplate.update("DELETE FROM admin_access_account_role WHERE role_code = ?", normalizedRoleCode);
        jdbcTemplate.update("DELETE FROM admin_access_role_permission WHERE role_code = ?", normalizedRoleCode);
    }

    public List<AdminAccessPermissionView> findPermissions(String status, String permissionType) {
        List<Object> params = new ArrayList<>();
        String sql = """
                SELECT permission_code, parent_code, permission_type, permission_name, route_path, component,
                       api_method, api_path, icon, sort_order, visible, status, description, created_at, updated_at
                  FROM admin_access_permission
                 WHERE deleted = FALSE
                """;
        if (StringUtils.hasText(status)) {
            sql += " AND status = ?";
            params.add(normalizeValue(status, "ENABLED", ENABLED_STATUS, "status"));
        }
        if (StringUtils.hasText(permissionType)) {
            sql += " AND permission_type = ?";
            params.add(normalizeValue(permissionType, "MENU", PERMISSION_TYPES, "permissionType"));
        }
        sql += " ORDER BY COALESCE(parent_code, ''), sort_order DESC, id ASC";
        return jdbcTemplate.query(sql, this::mapPermission, params.toArray());
    }

    public List<AdminAccessPermissionNode> findPermissionTree(String status) {
        return buildTree(findPermissions(status, null));
    }

    public Optional<AdminAccessPermissionView> findPermission(String permissionCode) {
        String normalizedPermissionCode = normalizeCode(permissionCode, "permissionCode");
        try {
            AdminAccessPermissionView permission = jdbcTemplate.queryForObject(
                    """
                            SELECT permission_code, parent_code, permission_type, permission_name, route_path, component,
                                   api_method, api_path, icon, sort_order, visible, status, description, created_at, updated_at
                              FROM admin_access_permission
                             WHERE permission_code = ?
                               AND deleted = FALSE
                            """,
                    this::mapPermission,
                    normalizedPermissionCode
            );
            return Optional.ofNullable(permission);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    public AdminAccessPermissionView upsertPermission(
            String permissionCode,
            String parentCode,
            String permissionType,
            String permissionName,
            String routePath,
            String component,
            String apiMethod,
            String apiPath,
            String icon,
            Integer sortOrder,
            Boolean visible,
            String status,
            String description,
            String updatedBy
    ) {
        String normalizedPermissionCode = normalizeCode(permissionCode, "permissionCode");
        String normalizedParentCode = StringUtils.hasText(parentCode) ? normalizeCode(parentCode, "parentCode") : null;
        if (normalizedPermissionCode.equals(normalizedParentCode)) {
            throw new BizException("ADMIN_ACCESS_PERMISSION_PARENT_INVALID", "父级权限不能是自身");
        }
        if (normalizedParentCode != null && !permissionExists(normalizedParentCode)) {
            throw new BizException("ADMIN_ACCESS_PERMISSION_PARENT_NOT_FOUND", "父级权限不存在");
        }
        OffsetDateTime now = OffsetDateTime.now();
        jdbcTemplate.update(
                """
                        INSERT INTO admin_access_permission (
                            permission_code, parent_code, permission_type, permission_name, route_path, component,
                            api_method, api_path, icon, sort_order, visible, status, description,
                            created_by, updated_by, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0)
                        ON CONFLICT (permission_code) DO UPDATE SET
                            parent_code = EXCLUDED.parent_code,
                            permission_type = EXCLUDED.permission_type,
                            permission_name = EXCLUDED.permission_name,
                            route_path = EXCLUDED.route_path,
                            component = EXCLUDED.component,
                            api_method = EXCLUDED.api_method,
                            api_path = EXCLUDED.api_path,
                            icon = EXCLUDED.icon,
                            sort_order = EXCLUDED.sort_order,
                            visible = EXCLUDED.visible,
                            status = EXCLUDED.status,
                            description = EXCLUDED.description,
                            updated_by = EXCLUDED.updated_by,
                            updated_at = EXCLUDED.updated_at,
                            deleted = FALSE,
                            version = admin_access_permission.version + 1
                        """,
                normalizedPermissionCode,
                normalizedParentCode,
                normalizeValue(permissionType, "MENU", PERMISSION_TYPES, "permissionType"),
                permissionName,
                trimToNull(routePath),
                trimToNull(component),
                StringUtils.hasText(apiMethod) ? apiMethod.trim().toUpperCase(Locale.ROOT) : null,
                trimToNull(apiPath),
                trimToNull(icon),
                sortOrder == null ? 0 : sortOrder,
                visible == null || visible,
                normalizeValue(status, "ENABLED", ENABLED_STATUS, "status"),
                description,
                updatedBy,
                updatedBy,
                now,
                now
        );
        return findPermission(normalizedPermissionCode)
                .orElseThrow(() -> new IllegalStateException("保存后台权限资源后无法读取"));
    }

    public void deletePermission(String permissionCode) {
        String normalizedPermissionCode = normalizeCode(permissionCode, "permissionCode");
        long childCount = Optional.ofNullable(jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                          FROM admin_access_permission
                         WHERE parent_code = ?
                           AND deleted = FALSE
                        """,
                Long.class,
                normalizedPermissionCode
        )).orElse(0L);
        if (childCount > 0) {
            throw new BizException("ADMIN_ACCESS_PERMISSION_HAS_CHILDREN", "权限资源存在子节点，不能直接删除");
        }
        int affected = jdbcTemplate.update(
                """
                        UPDATE admin_access_permission
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE permission_code = ?
                           AND deleted = FALSE
                        """,
                normalizedPermissionCode
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_ACCESS_PERMISSION_NOT_FOUND", "后台权限资源不存在");
        }
        jdbcTemplate.update("DELETE FROM admin_access_role_permission WHERE permission_code = ?", normalizedPermissionCode);
    }

    private QueryParts accountQueryParts(String keyword, String status, String roleCode) {
        StringBuilder where = new StringBuilder(" WHERE a.deleted = FALSE");
        List<Object> params = new ArrayList<>();
        if (StringUtils.hasText(keyword)) {
            String like = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            where.append("""
                    AND (
                        LOWER(a.username) LIKE ?
                        OR LOWER(a.display_name) LIKE ?
                        OR a.phone LIKE ?
                        OR LOWER(a.email) LIKE ?
                    )
                    """);
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (StringUtils.hasText(status)) {
            where.append(" AND a.status = ?");
            params.add(normalizeValue(status, "ENABLED", ACCOUNT_STATUS, "status"));
        }
        if (StringUtils.hasText(roleCode)) {
            where.append("""
                    AND EXISTS (
                        SELECT 1
                          FROM admin_access_account_role ar
                         WHERE ar.account_no = a.account_no
                           AND ar.role_code = ?
                    )
                    """);
            params.add(normalizeCode(roleCode, "roleCode"));
        }
        return new QueryParts(where.toString(), params);
    }

    private Optional<AccountRow> loadAccountRow(String accountNo) {
        try {
            AccountRow row = jdbcTemplate.queryForObject(
                    """
                            SELECT account_no, username, display_name, phone, email, status,
                                   super_admin, remark, last_login_at, created_at, updated_at
                              FROM admin_access_account
                             WHERE account_no = ?
                               AND deleted = FALSE
                            """,
                    this::mapAccountRow,
                    accountNo
            );
            return Optional.ofNullable(row);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private Optional<AdminConsoleLoginAccount> findLoginAccount(String conditionSql, String value) {
        try {
            AdminConsoleLoginAccount account = jdbcTemplate.queryForObject(
                    """
                            SELECT account_no, username, display_name, password_hash, status, super_admin
                              FROM admin_access_account
                             WHERE
                            """ + conditionSql + """
                               AND deleted = FALSE
                            """,
                    (rs, rowNum) -> new AdminConsoleLoginAccount(
                            rs.getString("account_no"),
                            rs.getString("username"),
                            rs.getString("display_name"),
                            rs.getString("password_hash"),
                            rs.getString("status"),
                            rs.getBoolean("super_admin")
                    ),
                    value
            );
            return Optional.ofNullable(account);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private List<AdminAccessAccountView> toAccountViews(List<AccountRow> rows) {
        Map<String, List<RoleRef>> rolesByAccount = rolesByAccount(rows.stream().map(AccountRow::accountNo).toList());
        return rows.stream()
                .map(row -> {
                    List<RoleRef> roles = rolesByAccount.getOrDefault(row.accountNo(), List.of());
                    return new AdminAccessAccountView(
                            row.accountNo(),
                            row.username(),
                            row.displayName(),
                            row.phone(),
                            row.email(),
                            row.status(),
                            row.superAdmin(),
                            row.remark(),
                            roles.stream().map(RoleRef::roleCode).toList(),
                            roles.stream().map(RoleRef::roleName).toList(),
                            row.lastLoginAt(),
                            row.createdAt(),
                            row.updatedAt()
                    );
                })
                .toList();
    }

    private Map<String, List<RoleRef>> rolesByAccount(List<String> accountNos) {
        if (accountNos.isEmpty()) {
            return Map.of();
        }
        String placeholders = placeholders(accountNos.size());
        List<RoleAssignmentRow> rows = jdbcTemplate.query(
                """
                        SELECT ar.account_no, r.role_code, r.role_name
                          FROM admin_access_account_role ar
                          JOIN admin_access_role r ON r.role_code = ar.role_code
                         WHERE ar.account_no IN (
                        """ + placeholders + """
                        )
                           AND r.deleted = FALSE
                         ORDER BY r.sort_order DESC, r.id DESC
                        """,
                this::mapRoleAssignmentRow,
                accountNos.toArray()
        );
        Map<String, List<RoleRef>> result = new LinkedHashMap<>();
        for (RoleAssignmentRow row : rows) {
            result.computeIfAbsent(row.accountNo(), ignored -> new ArrayList<>())
                    .add(new RoleRef(row.roleCode(), row.roleName()));
        }
        return result;
    }

    private List<AdminAccessRoleView> findRolesByAccount(String accountNo) {
        List<RoleRow> rows = jdbcTemplate.query(
                """
                        SELECT r.role_code, r.role_name, r.role_type, r.data_scope, r.sort_order, r.status,
                               r.description, r.created_at, r.updated_at
                          FROM admin_access_account_role ar
                          JOIN admin_access_role r ON r.role_code = ar.role_code
                         WHERE ar.account_no = ?
                           AND r.deleted = FALSE
                         ORDER BY r.sort_order DESC, r.id DESC
                        """,
                this::mapRoleRow,
                accountNo
        );
        return toRoleViews(rows);
    }

    private List<AdminAccessPermissionView> findPermissionsByAccount(String accountNo) {
        return jdbcTemplate.query(
                """
                        SELECT DISTINCT p.permission_code, p.parent_code, p.permission_type, p.permission_name,
                               p.route_path, p.component, p.api_method, p.api_path, p.icon, p.sort_order,
                               p.visible, p.status, p.description, p.created_at, p.updated_at
                          FROM admin_access_account_role ar
                          JOIN admin_access_role_permission rp ON rp.role_code = ar.role_code
                          JOIN admin_access_permission p ON p.permission_code = rp.permission_code
                         WHERE ar.account_no = ?
                           AND p.deleted = FALSE
                         ORDER BY p.parent_code NULLS FIRST, p.sort_order DESC, p.permission_code ASC
                        """,
                this::mapPermission,
                accountNo
        );
    }

    private List<AdminAccessRoleView> toRoleViews(List<RoleRow> rows) {
        Map<String, List<String>> permissionsByRole = permissionsByRole(rows.stream().map(RoleRow::roleCode).toList());
        return rows.stream()
                .map(row -> new AdminAccessRoleView(
                        row.roleCode(),
                        row.roleName(),
                        row.roleType(),
                        row.dataScope(),
                        row.sortOrder(),
                        row.status(),
                        row.description(),
                        permissionsByRole.getOrDefault(row.roleCode(), List.of()),
                        row.createdAt(),
                        row.updatedAt()
                ))
                .toList();
    }

    private Map<String, List<String>> permissionsByRole(List<String> roleCodes) {
        if (roleCodes.isEmpty()) {
            return Map.of();
        }
        List<RolePermissionRow> rows = jdbcTemplate.query(
                """
                        SELECT rp.role_code, rp.permission_code
                          FROM admin_access_role_permission rp
                          JOIN admin_access_permission p ON p.permission_code = rp.permission_code
                         WHERE rp.role_code IN (
                        """ + placeholders(roleCodes.size()) + """
                        )
                           AND p.deleted = FALSE
                         ORDER BY p.sort_order DESC, p.id ASC
                        """,
                this::mapRolePermissionRow,
                roleCodes.toArray()
        );
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (RolePermissionRow row : rows) {
            result.computeIfAbsent(row.roleCode(), ignored -> new ArrayList<>()).add(row.permissionCode());
        }
        return result;
    }

    private void assignAccountRoles(String accountNo, List<String> roleCodes) {
        List<String> normalizedRoleCodes = normalizeCodes(roleCodes, "roleCode");
        validateRoles(normalizedRoleCodes);
        jdbcTemplate.update("DELETE FROM admin_access_account_role WHERE account_no = ?", accountNo);
        for (String roleCode : normalizedRoleCodes) {
            jdbcTemplate.update(
                    """
                            INSERT INTO admin_access_account_role (account_no, role_code, created_at)
                            VALUES (?, ?, CURRENT_TIMESTAMP)
                            ON CONFLICT (account_no, role_code) DO NOTHING
                            """,
                    accountNo,
                    roleCode
            );
        }
    }

    private void assignRolePermissions(String roleCode, List<String> permissionCodes) {
        List<String> normalizedPermissionCodes = normalizeCodes(permissionCodes, "permissionCode");
        validatePermissions(normalizedPermissionCodes);
        jdbcTemplate.update("DELETE FROM admin_access_role_permission WHERE role_code = ?", roleCode);
        for (String permissionCode : normalizedPermissionCodes) {
            jdbcTemplate.update(
                    """
                            INSERT INTO admin_access_role_permission (role_code, permission_code, created_at)
                            VALUES (?, ?, CURRENT_TIMESTAMP)
                            ON CONFLICT (role_code, permission_code) DO NOTHING
                            """,
                    roleCode,
                    permissionCode
            );
        }
    }

    private void validateRoles(List<String> roleCodes) {
        for (String roleCode : roleCodes) {
            if (!roleExists(roleCode)) {
                throw new BizException("ADMIN_ACCESS_ROLE_NOT_FOUND", "后台角色不存在：" + roleCode);
            }
        }
    }

    private void validatePermissions(List<String> permissionCodes) {
        for (String permissionCode : permissionCodes) {
            if (!permissionExists(permissionCode)) {
                throw new BizException("ADMIN_ACCESS_PERMISSION_NOT_FOUND", "后台权限资源不存在：" + permissionCode);
            }
        }
    }

    private boolean accountExists(String accountNo) {
        return exists("admin_access_account", "account_no", accountNo);
    }

    private boolean roleExists(String roleCode) {
        return exists("admin_access_role", "role_code", roleCode);
    }

    private boolean permissionExists(String permissionCode) {
        return exists("admin_access_permission", "permission_code", permissionCode);
    }

    private boolean exists(String table, String column, String value) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ? AND deleted = FALSE",
                Long.class,
                value
        );
        return count != null && count > 0;
    }

    private List<AdminAccessPermissionNode> buildTree(List<AdminAccessPermissionView> permissions) {
        Map<String, AdminAccessPermissionNode> nodes = new LinkedHashMap<>();
        for (AdminAccessPermissionView permission : permissions) {
            nodes.put(permission.permissionCode(), new AdminAccessPermissionNode(
                    permission.permissionCode(),
                    permission.parentCode(),
                    permission.permissionType(),
                    permission.permissionName(),
                    permission.routePath(),
                    permission.component(),
                    permission.apiMethod(),
                    permission.apiPath(),
                    permission.icon(),
                    permission.sortOrder(),
                    permission.visible(),
                    permission.status(),
                    permission.description(),
                    permission.createdAt(),
                    permission.updatedAt(),
                    new ArrayList<>()
            ));
        }
        List<AdminAccessPermissionNode> roots = new ArrayList<>();
        for (AdminAccessPermissionNode node : nodes.values()) {
            AdminAccessPermissionNode parent = nodes.get(node.parentCode());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.children().add(node);
            }
        }
        sortNodes(roots);
        return roots;
    }

    private void sortNodes(List<AdminAccessPermissionNode> nodes) {
        nodes.sort((first, second) -> Integer.compare(second.sortOrder(), first.sortOrder()));
        for (AdminAccessPermissionNode node : nodes) {
            sortNodes(node.children());
        }
    }

    private AccountRow mapAccountRow(ResultSet rs, int rowNum) throws SQLException {
        return new AccountRow(
                rs.getString("account_no"),
                rs.getString("username"),
                rs.getString("display_name"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("status"),
                rs.getBoolean("super_admin"),
                rs.getString("remark"),
                rs.getObject("last_login_at", OffsetDateTime.class),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private RoleRow mapRoleRow(ResultSet rs, int rowNum) throws SQLException {
        return new RoleRow(
                rs.getString("role_code"),
                rs.getString("role_name"),
                rs.getString("role_type"),
                rs.getString("data_scope"),
                rs.getInt("sort_order"),
                rs.getString("status"),
                rs.getString("description"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private AdminAccessPermissionView mapPermission(ResultSet rs, int rowNum) throws SQLException {
        return new AdminAccessPermissionView(
                rs.getString("permission_code"),
                rs.getString("parent_code"),
                rs.getString("permission_type"),
                rs.getString("permission_name"),
                rs.getString("route_path"),
                rs.getString("component"),
                rs.getString("api_method"),
                rs.getString("api_path"),
                rs.getString("icon"),
                rs.getInt("sort_order"),
                rs.getBoolean("visible"),
                rs.getString("status"),
                rs.getString("description"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private RoleAssignmentRow mapRoleAssignmentRow(ResultSet rs, int rowNum) throws SQLException {
        return new RoleAssignmentRow(rs.getString("account_no"), rs.getString("role_code"), rs.getString("role_name"));
    }

    private RolePermissionRow mapRolePermissionRow(ResultSet rs, int rowNum) throws SQLException {
        return new RolePermissionRow(rs.getString("role_code"), rs.getString("permission_code"));
    }

    private String normalizeUsername(String username) {
        if (!StringUtils.hasText(username)) {
            throw new BizException("ADMIN_ACCESS_USERNAME_EMPTY", "用户名不能为空");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeCode(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_ACCESS_CODE_EMPTY", fieldName + " 不能为空");
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private List<String> normalizeCodes(List<String> values, String fieldName) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                result.add(normalizeCode(value, fieldName));
            }
        }
        return List.copyOf(result);
    }

    private String normalizeValue(String value, String defaultValue, Set<String> allowed, String fieldName) {
        String normalized = StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : defaultValue;
        if (!allowed.contains(normalized)) {
            throw new BizException("ADMIN_ACCESS_ENUM_INVALID", fieldName + " 不合法：" + normalized);
        }
        return normalized;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String generateAccountNo() {
        String date = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        return "ACC_" + date + "_" + random;
    }

    private String placeholders(int size) {
        return String.join(", ", java.util.Collections.nCopies(size, "?"));
    }

    private String hashPassword(String rawPassword) {
        byte[] salt = new byte[16];
        SECURE_RANDOM.nextBytes(salt);
        try {
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, PASSWORD_ITERATIONS, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
            return "PBKDF2WithHmacSHA256$"
                    + PASSWORD_ITERATIONS
                    + "$" + encoder.encodeToString(salt)
                    + "$" + encoder.encodeToString(hash);
        } catch (GeneralSecurityException exception) {
            throw new BizException("ADMIN_ACCESS_PASSWORD_HASH_FAILED", "生成账号密码摘要失败");
        }
    }

    private record QueryParts(String whereSql, List<Object> params) {
    }

    private record AccountRow(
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

    private record RoleRow(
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

    private record RoleRef(String roleCode, String roleName) {
    }

    private record RoleAssignmentRow(String accountNo, String roleCode, String roleName) {
    }

    private record RolePermissionRow(String roleCode, String permissionCode) {
    }
}
