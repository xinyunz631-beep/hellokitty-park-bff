package com.example.hellokitty.adminconfig.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;

/**
 * 一次性订阅消息联调的窄范围匿名访问条件。
 */
public final class AdminCouponGrantAnonymousTestAccess {

    public static final String PATH =
            "/api/admin-config/marketing/member-coupon-assets/LEGACY_LP00388278/grant-and-notify";
    public static final String MEMBER_NO = "LEGACY_LP00388278";
    public static final String COUPON_TEMPLATE_ID = "5260818757605224";
    public static final String IDEMPOTENCY_KEY = "HKP-MKT-20261024-TEST-01";
    public static final String COUPON_NAME = "单人门票5折券";
    public static final String DISCOUNT_TEXT = "5折";
    public static final String USAGE_TEXT = "仅限单张工作日成人票可用";

    private AdminCouponGrantAnonymousTestAccess() {
    }

    public static boolean shouldSkipJwt(HttpServletRequest request) {
        return request != null
                && "POST".equalsIgnoreCase(request.getMethod())
                && PATH.equals(request.getRequestURI())
                && !StringUtils.hasText(request.getHeader(HttpHeaders.AUTHORIZATION));
    }
}
