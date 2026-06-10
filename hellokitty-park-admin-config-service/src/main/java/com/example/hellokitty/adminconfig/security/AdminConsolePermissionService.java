package com.example.hellokitty.adminconfig.security;

import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Set;

/**
 * 管理后台 API 权限校验。
 */
@Service
public class AdminConsolePermissionService {

    private static final String CRM_ENTRY_ITEMS_PATH = "/api/admin-config/crm/entries/items";

    private static final String CRM_P1_ITEMS_PATH = "/api/admin-config/crm/p1/items";

    private final AdminAccessRepository adminAccessRepository;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public AdminConsolePermissionService(AdminAccessRepository adminAccessRepository) {
        this.adminAccessRepository = adminAccessRepository;
    }

    public void verify(AdminConsoleUser user, String method, String path) {
        String permissionPath = normalizePermissionPath(path);
        List<AdminConsoleApiPermission> matchedPermissions = adminAccessRepository.findEnabledApiPermissions(method)
                .stream()
                .filter(permission -> matches(permission.apiPath(), permissionPath))
                .toList();
        if (matchedPermissions.isEmpty() || user.superAdmin()) {
            return;
        }

        Set<String> ownedPermissionCodes = adminAccessRepository.findPermissionCodesByAccount(user.accountNo());
        boolean allowed = matchedPermissions.stream()
                .map(AdminConsoleApiPermission::permissionCode)
                .anyMatch(ownedPermissionCodes::contains);
        if (!allowed) {
            throw new BizException("ADMIN_AUTH_ACCESS_DENIED", "没有控制台接口访问权限");
        }
    }

    static String normalizePermissionPath(String path) {
        if (path == null) {
            return "";
        }
        if (path.equals(CRM_P1_ITEMS_PATH) || path.startsWith(CRM_P1_ITEMS_PATH + "/")) {
            return CRM_ENTRY_ITEMS_PATH + path.substring(CRM_P1_ITEMS_PATH.length());
        }
        return path;
    }

    private boolean matches(String pattern, String path) {
        if (pathMatcher.match(pattern, path)) {
            return true;
        }
        if (pattern.endsWith("/**")) {
            return path.equals(pattern.substring(0, pattern.length() - 3));
        }
        return false;
    }
}
