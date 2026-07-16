package com.example.hellokitty.common.order;

import java.util.Locale;

/**
 * 订单退单来源及统一展示文案。
 */
public enum OrderRefundSource {

    MINI_PROGRAM("MINI_PROGRAM", "小程序退单申请"),
    ADMIN("ADMIN", "后台退单"),
    SYSTEM("SYSTEM", "系统退单"),
    USER("USER", "用户退单"),
    ZHIYOUBAO("ZHIYOUBAO", "智游宝退单");

    private final String code;
    private final String displayName;

    OrderRefundSource(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String code() {
        return code;
    }

    public String displayName() {
        return displayName;
    }

    public static OrderRefundSource fromOperatorType(String operatorType) {
        if (operatorType == null || operatorType.isBlank()) {
            return USER;
        }
        return switch (operatorType.trim().toUpperCase(Locale.ROOT)) {
            case "ADMIN", "OPERATOR" -> ADMIN;
            case "SYSTEM" -> SYSTEM;
            case "MINI_PROGRAM", "MINIPROGRAM" -> MINI_PROGRAM;
            case "ZHIYOUBAO" -> ZHIYOUBAO;
            default -> USER;
        };
    }
}
