package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.marketing.GrantAndNotifyMemberCouponRequest;
import com.example.hellokitty.adminconfig.dto.marketing.GrantAndNotifyMemberCouponResponse;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponNotificationOperationRow;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.security.AdminCouponGrantAnonymousTestAccess;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.TreeMap;

/**
 * 给指定会员发券并将到账通知异步写入消息队列。
 */
@Service
public class MemberCouponGrantAndNotifyService {

    private final CouponNotificationOperationService operationService;

    public MemberCouponGrantAndNotifyService(CouponNotificationOperationService operationService) {
        this.operationService = operationService;
    }

    @RateLimited(resource = "admin-config-marketing-coupon-grant-and-notify")
    public GrantAndNotifyMemberCouponResponse grantAndNotify(
            String memberNo,
            GrantAndNotifyMemberCouponRequest request
    ) {
        String normalizedMemberNo = trimToNull(memberNo);
        validateRequest(normalizedMemberNo, request);
        validateAnonymousTestRequest(normalizedMemberNo, request);
        String fingerprint = requestFingerprint(normalizedMemberNo, request);
        CouponNotificationOperationRow existing = operationService.findExisting(request.idempotencyKey(), fingerprint);
        if (existing != null && !"PENDING".equals(existing.couponStatus())) {
            return toResponse(existing);
        }

        CouponNotificationOperationService.PreparedOperation prepared = operationService.prepare(
                normalizedMemberNo,
                request,
                fingerprint
        );
        CouponNotificationOperationRow operation = prepared.operation();
        return toResponse(operation);
    }

    private static GrantAndNotifyMemberCouponResponse toResponse(CouponNotificationOperationRow operation) {
        return new GrantAndNotifyMemberCouponResponse(
                operation.idempotencyKey(),
                operation.memberNo(),
                operation.couponTemplateId(),
                emptyToNull(operation.couponTaskNo()),
                StringUtils.hasText(operation.couponNo()) ? java.util.List.of(operation.couponNo()) : java.util.List.of(),
                operation.couponStatus(),
                operation.messageStatus(),
                emptyToNull(operation.messageId()),
                emptyToNull(operation.messageErrorCode()),
                emptyToNull(operation.messageErrorMessage())
        );
    }

    private static void validateRequest(String memberNo, GrantAndNotifyMemberCouponRequest request) {
        if (!StringUtils.hasText(memberNo)) {
            throw new BizException("ADMIN_MARKETING_MEMBER_NOT_FOUND", "会员编号不能为空");
        }
        if (request == null || !StringUtils.hasText(request.couponTemplateId())) {
            throw new BizException("ADMIN_MARKETING_COUPON_TEMPLATE_REQUIRED", "优惠券模板编号不能为空");
        }
        if (request.couponTemplateId().trim().length() > 96) {
            throw new BizException("ADMIN_MARKETING_COUPON_TEMPLATE_INVALID", "优惠券模板编号长度不正确");
        }
        if (!StringUtils.hasText(request.idempotencyKey()) || request.idempotencyKey().trim().length() > 160) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_IDEMPOTENCY_KEY_REQUIRED", "幂等键不能为空且长度不能超过 160");
        }
        if (request.data() == null || request.data().isEmpty() || request.data().size() > 20) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_DATA_INVALID", "订阅消息字段不能为空，且最多支持 20 个字段");
        }
        for (Map.Entry<String, Map<String, String>> entry : request.data().entrySet()) {
            String field = entry.getKey();
            Map<String, String> value = entry.getValue();
            if (!StringUtils.hasText(field) || !field.matches("[A-Za-z0-9_]{1,64}")
                    || value == null || !StringUtils.hasText(value.get("value"))
                    || value.size() != 1 || value.get("value").length() > 200) {
                throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_DATA_INVALID", "订阅消息字段必须是字段名到 {value} 的映射");
            }
        }
        if (StringUtils.hasText(request.page())
                && (request.page().length() > 512 || request.page().contains("..")
                || request.page().contains("://"))) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_PAGE_INVALID", "小程序跳转路径不合法");
        }
        if (StringUtils.hasText(request.miniprogramState())
                && !java.util.Set.of("developer", "trial", "formal").contains(request.miniprogramState())) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_STATE_INVALID", "小程序环境必须是 developer、trial 或 formal");
        }
        if (StringUtils.hasText(request.lang())
                && !java.util.Set.of("zh_CN", "zh_TW", "en").contains(request.lang())) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_LANG_INVALID", "订阅消息语言必须是 zh_CN、zh_TW 或 en");
        }
        if (StringUtils.hasText(request.operator()) && request.operator().length() > 128) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_OPERATOR_INVALID", "操作人字段长度不能超过 128");
        }
        if (StringUtils.hasText(request.remark()) && request.remark().length() > 255) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_REMARK_INVALID", "发券备注长度不能超过 255");
        }
    }

    private static void validateAnonymousTestRequest(
            String memberNo,
            GrantAndNotifyMemberCouponRequest request
    ) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AdminConsoleUser) {
            return;
        }

        if (!AdminCouponGrantAnonymousTestAccess.MEMBER_NO.equals(memberNo)
                || !AdminCouponGrantAnonymousTestAccess.COUPON_TEMPLATE_ID.equals(request.couponTemplateId())
                || !AdminCouponGrantAnonymousTestAccess.IDEMPOTENCY_KEY.equals(request.idempotencyKey())
                || StringUtils.hasText(request.page())
                || StringUtils.hasText(request.miniprogramState())
                || StringUtils.hasText(request.lang())
                || StringUtils.hasText(request.operator())
                || StringUtils.hasText(request.remark())
                || !isExactAnonymousMessageData(request.data())) {
            throw new BizException(
                    "ADMIN_MARKETING_ANONYMOUS_TEST_REQUEST_FORBIDDEN",
                    "匿名联调请求仅允许指定会员、优惠券、幂等键和订阅消息内容"
            );
        }
    }

    private static boolean isExactAnonymousMessageData(Map<String, Map<String, String>> data) {
        if (data == null || data.isEmpty()) {
            return false;
        }
        java.util.Set<String> allowedFields = java.util.Set.of("thing1", "amount2", "thing4", "time3", "time6");
        if (data.keySet().stream().anyMatch(field -> !allowedFields.contains(field))) {
            return false;
        }
        return AdminCouponGrantAnonymousTestAccess.COUPON_NAME.equals(fieldValue(data, "thing1"))
                && AdminCouponGrantAnonymousTestAccess.DISCOUNT_TEXT.equals(fieldValue(data, "amount2"))
                && AdminCouponGrantAnonymousTestAccess.USAGE_TEXT.equals(fieldValue(data, "thing4"));
    }

    private static String fieldValue(Map<String, Map<String, String>> data, String fieldName) {
        Map<String, String> field = data.get(fieldName);
        return field == null ? null : field.get("value");
    }

    private static String requestFingerprint(String memberNo, GrantAndNotifyMemberCouponRequest request) {
        StringBuilder canonical = new StringBuilder();
        append(canonical, memberNo);
        append(canonical, request.couponTemplateId().trim());
        append(canonical, request.page());
        append(canonical, request.miniprogramState());
        append(canonical, request.lang());
        append(canonical, request.operator());
        append(canonical, request.remark());
        Map<String, Map<String, String>> fingerprintData = new TreeMap<>(request.data());
        fingerprintData.remove("time3");
        fingerprintData.remove("time6");
        for (Map.Entry<String, Map<String, String>> field : fingerprintData.entrySet()) {
            append(canonical, field.getKey());
            Map<String, String> values = field.getValue();
            for (Map.Entry<String, String> value : new TreeMap<>(values).entrySet()) {
                append(canonical, value.getKey());
                append(canonical, value.getValue());
            }
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 not available", exception);
        }
    }

    private static void append(StringBuilder target, String value) {
        String normalized = value == null ? "" : value;
        target.append(normalized.length()).append(':').append(normalized).append('|');
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private static String firstText(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private static String emptyToNull(String value) {
        return StringUtils.hasText(value) ? value : null;
    }

}
