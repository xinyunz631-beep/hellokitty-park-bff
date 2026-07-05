package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionNode;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessRoleView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionRoleView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionView;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper.AccountRow;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper.RoleAssignmentRow;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper.RolePermissionRow;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper.RoleRef;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper.RoleRow;
import com.example.hellokitty.adminconfig.security.AdminConsoleApiPermission;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.error.BizException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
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

    private final AdminAccessMapper adminAccessMapper;

    public AdminAccessRepository(AdminAccessMapper adminAccessMapper) {
        this.adminAccessMapper = adminAccessMapper;
    }

    public AdminAccessPageResponse<AdminAccessAccountView> findAccounts(
            String keyword,
            String status,
            String roleCode,
            String visibleAccountNo,
            int page,
            int size
    ) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        String keywordLike = StringUtils.hasText(keyword) ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : null;
        String normalizedStatus = StringUtils.hasText(status)
                ? normalizeValue(status, "ENABLED", ACCOUNT_STATUS, "status")
                : null;
        String normalizedRoleCode = StringUtils.hasText(roleCode) ? normalizeCode(roleCode, "roleCode") : null;
        String normalizedVisibleAccountNo = StringUtils.hasText(visibleAccountNo)
                ? normalizeCode(visibleAccountNo, "visibleAccountNo")
                : null;
        long total = adminAccessMapper.countAccounts(
                keywordLike,
                normalizedStatus,
                normalizedRoleCode,
                normalizedVisibleAccountNo
        );
        List<AccountRow> rows = adminAccessMapper.findAccountRows(
                keywordLike,
                normalizedStatus,
                normalizedRoleCode,
                normalizedVisibleAccountNo,
                normalizedSize,
                (normalizedPage - 1) * normalizedSize
        );
        return new AdminAccessPageResponse<>(toAccountViews(rows), total, normalizedPage, normalizedSize);
    }

    public Optional<AdminAccessAccountView> findAccount(String accountNo) {
        String normalizedAccountNo = normalizeCode(accountNo, "accountNo");
        return Optional.ofNullable(adminAccessMapper.findAccountRow(normalizedAccountNo))
                .map(row -> toAccountViews(List.of(row)).getFirst());
    }

    public AdminAccessAccountPermissionView findAccountPermissions(String accountNo) {
        AdminAccessAccountView account = findAccount(accountNo)
                .orElseThrow(() -> new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在"));
        List<AdminAccessRoleView> roles = findRolesByAccount(account.accountNo());
        List<AdminAccessPermissionView> permissions = findPermissionsByAccount(account.accountNo());
        return new AdminAccessAccountPermissionView(account, roles, permissions);
    }

    public AdminAccessSessionView findAccountSession(String accountNo) {
        AdminAccessAccountView account = findAccount(accountNo)
                .orElseThrow(() -> new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在"));
        List<AdminAccessSessionRoleView> roles = adminAccessMapper.findEnabledRoleRowsByAccount(account.accountNo())
                .stream()
                .map(role -> new AdminAccessSessionRoleView(
                        role.roleCode(),
                        role.roleName(),
                        role.roleType(),
                        role.status()
                ))
                .toList();
        List<AdminAccessSessionPermissionView> permissions = adminAccessMapper.findPermissionCodesByAccount(account.accountNo())
                .stream()
                .map(AdminAccessSessionPermissionView::new)
                .toList();
        return new AdminAccessSessionView(account, roles, permissions);
    }

    public Optional<AdminConsoleLoginAccount> findLoginAccountByUsername(String username) {
        return Optional.ofNullable(adminAccessMapper.findLoginAccountByUsername(normalizeUsername(username)));
    }

    public Optional<AdminConsoleLoginAccount> findLoginAccountByAccountNo(String accountNo) {
        return Optional.ofNullable(adminAccessMapper.findLoginAccountByAccountNo(normalizeCode(accountNo, "accountNo")));
    }

    public void touchLastLogin(String accountNo) {
        adminAccessMapper.touchLastLogin(normalizeCode(accountNo, "accountNo"));
    }

    public List<AdminConsoleApiPermission> findEnabledApiPermissions(String method) {
        String normalizedMethod = StringUtils.hasText(method) ? method.trim().toUpperCase(Locale.ROOT) : "";
        return adminAccessMapper.findEnabledApiPermissions(normalizedMethod);
    }

    public Set<String> findPermissionCodesByAccount(String accountNo) {
        return Set.copyOf(adminAccessMapper.findPermissionCodesByAccount(normalizeCode(accountNo, "accountNo")));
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
        String normalizedUsername = normalizeUsername(username);
        String normalizedAccountNo = resolveUpsertAccountNo(accountNo, normalizedUsername);
        AdminConsoleLoginAccount existingAccount = adminAccessMapper.findLoginAccountByAccountNo(normalizedAccountNo);
        boolean exists = existingAccount != null;
        String finalStatus = normalizeValue(status, "ENABLED", ACCOUNT_STATUS, "status");
        String passwordHash = null;
        if (StringUtils.hasText(initialPassword)) {
            passwordHash = hashPassword(initialPassword.trim());
        } else if (!exists) {
            throw new BizException("ADMIN_ACCESS_PASSWORD_REQUIRED", "新增后台账号必须设置初始密码");
        } else {
            passwordHash = existingAccount.passwordHash();
        }
        OffsetDateTime now = OffsetDateTime.now();
        try {
            adminAccessMapper.upsertAccount(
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
                    now
            );
        } catch (DuplicateKeyException exception) {
            throw new BizException("ADMIN_ACCESS_ACCOUNT_DUPLICATED", "后台账号用户名或编号已存在");
        }
        assignAccountRoles(normalizedAccountNo, roleCodes);
        return findAccount(normalizedAccountNo)
                .orElseThrow(() -> new IllegalStateException("保存后台账号后无法读取"));
    }

    private String resolveUpsertAccountNo(String accountNo, String normalizedUsername) {
        if (StringUtils.hasText(accountNo)) {
            return normalizeCode(accountNo, "accountNo");
        }
        AdminConsoleLoginAccount existing = adminAccessMapper.findLoginAccountByUsername(normalizedUsername);
        if (existing != null && StringUtils.hasText(existing.accountNo())) {
            return existing.accountNo();
        }
        return generateAccountNo();
    }

    public void resetPassword(String accountNo, String newPassword, String updatedBy) {
        String normalizedAccountNo = normalizeCode(accountNo, "accountNo");
        if (!accountExists(normalizedAccountNo)) {
            throw new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在");
        }
        adminAccessMapper.resetPassword(normalizedAccountNo, hashPassword(newPassword.trim()), updatedBy);
    }

    public AdminAccessAccountView updateProfile(
            String accountNo,
            String displayName,
            String phone,
            String email,
            String updatedBy
    ) {
        String normalizedAccountNo = normalizeCode(accountNo, "accountNo");
        int affected = adminAccessMapper.updateProfile(
                normalizedAccountNo,
                displayName,
                trimToNull(phone),
                trimToNull(email),
                updatedBy
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在");
        }
        return findAccount(normalizedAccountNo)
                .orElseThrow(() -> new IllegalStateException("更新后台账号资料后无法读取"));
    }

    public void deleteAccount(String accountNo) {
        String normalizedAccountNo = normalizeCode(accountNo, "accountNo");
        int affected = adminAccessMapper.deleteAccountByAccountNo(normalizedAccountNo);
        if (affected <= 0) {
            throw new BizException("ADMIN_ACCESS_ACCOUNT_NOT_FOUND", "后台账号不存在");
        }
        adminAccessMapper.deleteAccountRolesByAccountNo(normalizedAccountNo);
    }

    public List<AdminAccessRoleView> findRoles(String status) {
        String normalizedStatus = StringUtils.hasText(status)
                ? normalizeValue(status, "ENABLED", ENABLED_STATUS, "status")
                : null;
        return toRoleViews(adminAccessMapper.findRoleRows(normalizedStatus));
    }

    public Optional<AdminAccessRoleView> findRole(String roleCode) {
        String normalizedRoleCode = normalizeCode(roleCode, "roleCode");
        return Optional.ofNullable(adminAccessMapper.findRoleRow(normalizedRoleCode))
                .map(row -> toRoleViews(List.of(row)).getFirst());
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
        adminAccessMapper.upsertRole(
                normalizedRoleCode,
                roleName,
                normalizeValue(roleType, "CUSTOM", ROLE_TYPES, "roleType"),
                normalizeValue(dataScope, "ALL", DATA_SCOPES, "dataScope"),
                sortOrder == null ? 0 : sortOrder,
                normalizeValue(status, "ENABLED", ENABLED_STATUS, "status"),
                description,
                updatedBy,
                updatedBy,
                now
        );
        assignRolePermissions(normalizedRoleCode, permissionCodes);
        return findRole(normalizedRoleCode)
                .orElseThrow(() -> new IllegalStateException("保存后台角色后无法读取"));
    }

    public void deleteRole(String roleCode) {
        String normalizedRoleCode = normalizeCode(roleCode, "roleCode");
        int affected = adminAccessMapper.deleteRoleByRoleCode(normalizedRoleCode);
        if (affected <= 0) {
            throw new BizException("ADMIN_ACCESS_ROLE_NOT_FOUND", "后台角色不存在");
        }
        adminAccessMapper.deleteAccountRolesByRoleCode(normalizedRoleCode);
        adminAccessMapper.deleteRolePermissionsByRoleCode(normalizedRoleCode);
    }

    public List<AdminAccessPermissionView> findPermissions(String status, String permissionType) {
        String normalizedStatus = StringUtils.hasText(status)
                ? normalizeValue(status, "ENABLED", ENABLED_STATUS, "status")
                : null;
        String normalizedPermissionType = StringUtils.hasText(permissionType)
                ? normalizeValue(permissionType, "MENU", PERMISSION_TYPES, "permissionType")
                : null;
        return adminAccessMapper.findPermissions(normalizedStatus, normalizedPermissionType);
    }

    public List<AdminAccessPermissionNode> findPermissionTree(String status) {
        return buildTree(findPermissions(status, null));
    }

    public Optional<AdminAccessPermissionView> findPermission(String permissionCode) {
        String normalizedPermissionCode = normalizeCode(permissionCode, "permissionCode");
        return Optional.ofNullable(adminAccessMapper.findPermission(normalizedPermissionCode));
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
        assertPermissionParentAcyclic(normalizedPermissionCode, normalizedParentCode);
        OffsetDateTime now = OffsetDateTime.now();
        adminAccessMapper.upsertPermission(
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
                now
        );
        return findPermission(normalizedPermissionCode)
                .orElseThrow(() -> new IllegalStateException("保存后台权限资源后无法读取"));
    }

    public void deletePermission(String permissionCode) {
        String normalizedPermissionCode = normalizeCode(permissionCode, "permissionCode");
        long childCount = adminAccessMapper.countPermissionChildren(normalizedPermissionCode);
        if (childCount > 0) {
            throw new BizException("ADMIN_ACCESS_PERMISSION_HAS_CHILDREN", "权限资源存在子节点，不能直接删除");
        }
        int affected = adminAccessMapper.deletePermissionByPermissionCode(normalizedPermissionCode);
        if (affected <= 0) {
            throw new BizException("ADMIN_ACCESS_PERMISSION_NOT_FOUND", "后台权限资源不存在");
        }
        adminAccessMapper.deleteRolePermissionsByPermissionCode(normalizedPermissionCode);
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
        List<RoleAssignmentRow> rows = adminAccessMapper.findRoleAssignmentsByAccountNos(accountNos);
        Map<String, List<RoleRef>> result = new LinkedHashMap<>();
        for (RoleAssignmentRow row : rows) {
            result.computeIfAbsent(row.accountNo(), ignored -> new ArrayList<>())
                    .add(new RoleRef(row.roleCode(), row.roleName()));
        }
        return result;
    }

    private List<AdminAccessRoleView> findRolesByAccount(String accountNo) {
        return toRoleViews(adminAccessMapper.findRoleRowsByAccount(accountNo));
    }

    private List<AdminAccessPermissionView> findPermissionsByAccount(String accountNo) {
        return adminAccessMapper.findPermissionsByAccount(accountNo);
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
        List<RolePermissionRow> rows = adminAccessMapper.findRolePermissionsByRoleCodes(roleCodes);
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (RolePermissionRow row : rows) {
            result.computeIfAbsent(row.roleCode(), ignored -> new ArrayList<>()).add(row.permissionCode());
        }
        return result;
    }

    private void assignAccountRoles(String accountNo, List<String> roleCodes) {
        List<String> normalizedRoleCodes = normalizeCodes(roleCodes, "roleCode");
        validateRoles(normalizedRoleCodes);
        adminAccessMapper.deleteAccountRolesByAccountNo(accountNo);
        for (String roleCode : normalizedRoleCodes) {
            adminAccessMapper.insertAccountRole(accountNo, roleCode);
        }
    }

    private void assignRolePermissions(String roleCode, List<String> permissionCodes) {
        List<String> normalizedPermissionCodes = normalizeCodes(permissionCodes, "permissionCode");
        validatePermissions(normalizedPermissionCodes);
        adminAccessMapper.deleteRolePermissionsByRoleCode(roleCode);
        for (String permissionCode : normalizedPermissionCodes) {
            adminAccessMapper.insertRolePermission(roleCode, permissionCode);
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
        return adminAccessMapper.countAccountByAccountNo(accountNo) > 0;
    }

    private boolean roleExists(String roleCode) {
        return adminAccessMapper.countRoleByRoleCode(roleCode) > 0;
    }

    private boolean permissionExists(String permissionCode) {
        return adminAccessMapper.countPermissionByPermissionCode(permissionCode) > 0;
    }

    public boolean canViewAllData(AdminConsoleUser user) {
        if (user == null) {
            return false;
        }
        return user.superAdmin() || adminAccessMapper.countAllDataScopeRolesByAccountNo(user.accountNo()) > 0;
    }

    public String visibleAccountNoForDataScope(AdminConsoleUser user) {
        if (user == null) {
            return "__NO_AUTH_ACCOUNT__";
        }
        if (canViewAllData(user)) {
            return null;
        }
        return user.accountNo();
    }

    private void assertPermissionParentAcyclic(String permissionCode, String parentCode) {
        if (!StringUtils.hasText(parentCode)) {
            return;
        }
        Map<String, String> parentByCode = new LinkedHashMap<>();
        for (AdminAccessPermissionView permission : findPermissions(null, null)) {
            parentByCode.put(permission.permissionCode(), permission.parentCode());
        }
        String current = parentCode;
        Set<String> visited = new LinkedHashSet<>();
        while (StringUtils.hasText(current)) {
            if (permissionCode.equals(current)) {
                throw new BizException("ADMIN_ACCESS_PERMISSION_PARENT_CYCLE", "父级权限不能形成循环引用");
            }
            if (!visited.add(current)) {
                throw new BizException("ADMIN_ACCESS_PERMISSION_PARENT_CYCLE", "权限资源父子关系已存在循环");
            }
            current = parentByCode.get(current);
        }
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
}
