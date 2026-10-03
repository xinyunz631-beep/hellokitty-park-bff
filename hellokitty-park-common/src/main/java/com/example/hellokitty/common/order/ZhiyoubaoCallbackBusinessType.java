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
        // 退票审核驳回也会带 returnNum（申请张数）。驳回不能当成退票成功。
        if (auditRejected(statuses)) {
            return STATUS_SYNC;
        }
        if (returnNum != null && returnNum > 0) {
            return TICKET_RETURN;
        }
        String status = combinedStatuses(statuses);
        if (containsAny(status, "REFUND", "RETURN", "RETREAT", "退票", "退单")) {
            return TICKET_RETURN;
        }
        // 仅在真实核销进度或明确核销态时判定为核销；避免 un_check/WAIT_USE/SUCCESS 等状态被 CHECK/USE 子串误伤。
        if (usedNum != null && usedNum > 0) {
            return TICKET_VERIFY;
        }
        // 不用 CHECKING：智游宝 checking 常为出票/待用中间态，会被误标成核销。
        if (containsAny(status, "CHECKED", "VERIFY", "VERIFIED", "核销")
                || statusEqualsAny(status, "USED", "PART_USED", "SUCCESS")) {
            return TICKET_VERIFY;
        }
        return STATUS_SYNC;
    }

    public static boolean auditRejected(String... statuses) {
        String combined = combinedStatuses(statuses);
        if (combined.isBlank()) {
            return false;
        }
        if (combined.contains("驳回") || combined.contains("失败")) {
            return true;
        }
        for (String token : combined.trim().split("\\s+")) {
            if (token.equals("AUDIT_FAILURE")
                    || token.equals("FAILURE")
                    || token.equals("FAILED")
                    || token.equals("REJECT")
                    || token.equals("REJECTED")) {
                return true;
            }
        }
        return false;
    }

    private static boolean statusEqualsAny(String combinedStatus, String... candidates) {
        if (combinedStatus == null || combinedStatus.isBlank()) {
            return false;
        }
        for (String token : combinedStatus.trim().split("\\s+")) {
            for (String candidate : candidates) {
                if (token.equals(candidate)) {
                    return true;
                }
            }
        }
        return false;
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
