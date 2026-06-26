package com.example.hellokitty.adminconfig.security;

import org.springframework.util.StringUtils;

/**
 * 管理端业务操作人展示口径。
 */
public final class AdminConsoleOperators {

    private static final String SYSTEM_OPERATOR = "system";

    private AdminConsoleOperators() {
    }

    public static String operatorName(AdminConsoleUser user) {
        if (user == null) {
            return SYSTEM_OPERATOR;
        }
        return operatorName(user.accountNo(), user.username());
    }

    public static String operatorName(String accountNo, String username) {
        String normalizedAccountNo = trimToNull(accountNo);
        String normalizedUsername = trimToNull(username);
        if (normalizedAccountNo != null && normalizedUsername != null) {
            return normalizedAccountNo + "/" + normalizedUsername;
        }
        if (normalizedAccountNo != null) {
            return normalizedAccountNo;
        }
        if (normalizedUsername != null) {
            return normalizedUsername;
        }
        return SYSTEM_OPERATOR;
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
