package com.example.hellokitty.common.order;

import java.util.Locale;

/**
 * 智游宝订单状态回调的业务类型及统一展示文案。
 */
public enum ZhiyoubaoCallbackBusinessType {

    TICKET_RETURN("TICKET_RETURN", "智游宝退票回调"),
    TICKET_VERIFY("TICKET_VERIFY", "智游宝核销回调"),
    STATUS_SYNC("STATUS_SYNC", "智游宝状态同步");

    private final String code;
    private final String displayName;

    ZhiyoubaoCallbackBusinessType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String code() {
        return code;
    }

    public String displayName() {
        return displayName;
    }

    public static ZhiyoubaoCallbackBusinessType resolve(
            Integer returnNum,
            Integer usedNum,
            String... statuses
    ) {
        if (returnNum != null && returnNum > 0) {
            return TICKET_RETURN;
        }
        String status = combinedStatuses(statuses);
        if (containsAny(status, "REFUND", "RETURN", "RETREAT", "退票", "退单")) {
            return TICKET_RETURN;
        }
        if ((usedNum != null && usedNum > 0)
                || containsAny(status, "CHECK", "VERIFY", "USE", "SUCCESS", "核销")) {
            return TICKET_VERIFY;
        }
        return STATUS_SYNC;
    }

    private static String combinedStatuses(String... statuses) {
        if (statuses == null) {
            return "";
        }
        StringBuilder combined = new StringBuilder();
        for (String status : statuses) {
            if (status != null && !status.isBlank()) {
                combined.append(' ').append(status.trim().toUpperCase(Locale.ROOT));
            }
        }
        return combined.toString();
    }

    private static boolean containsAny(String value, String... candidates) {
        for (String candidate : candidates) {
            if (value.contains(candidate)) {
                return true;
            }
        }
        return false;
    }
}
