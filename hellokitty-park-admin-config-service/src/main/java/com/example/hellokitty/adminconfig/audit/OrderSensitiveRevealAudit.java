package com.example.hellokitty.adminconfig.audit;

/**
 * 订单敏感信息查看审计目标解析。
 */
public final class OrderSensitiveRevealAudit {

    public static final String ACTION = "ORDER_SENSITIVE_INFO_REVEAL";

    private OrderSensitiveRevealAudit() {
    }

    public static Target resolve(String method, String path) {
        if (!"POST".equalsIgnoreCase(method) || path == null || !path.startsWith("/")) {
            return null;
        }
        String[] segments = path.substring(1).split("/");
        if (segments.length != 7
                || !"api".equals(segments[0])
                || !"admin-config".equals(segments[1])
                || !"orders".equals(segments[2])
                || !"sensitive-info".equals(segments[4])
                || !"reveal".equals(segments[6])
                || segments[3].isBlank()
                || segments[5].isBlank()) {
            return null;
        }
        return new Target(segments[3], segments[5]);
    }

    public record Target(String orderId, String field) {
    }
}
