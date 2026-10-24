package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.client.AdminWechatSubscribeMessageClient;
import com.example.hellokitty.adminconfig.dto.marketing.GrantAndNotifyMemberCouponRequest;
import com.example.hellokitty.adminconfig.dto.marketing.GrantAndNotifyMemberCouponResponse;
import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessagePreflightRequest;
import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessageSendRequest;
import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessageSendResult;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponNotificationOperationRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MemberMiniProgramIdentityRow;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.security.AdminCouponGrantAnonymousTestAccess;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import feign.RetryableException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * 给指定会员发券并发送小程序订阅消息。
 */
@Service
public class MemberCouponGrantAndNotifyService {

    private static final String TEMPLATE_KEY = "coupon-issued";
    private static final String MESSAGE_IDEMPOTENCY_IN_PROGRESS = "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_IN_PROGRESS";
    private static final String MESSAGE_RESULT_UNKNOWN = "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN";
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter WECHAT_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(DEFAULT_ZONE);
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final CouponNotificationOperationService operationService;
    private final AdminWechatSubscribeMessageClient subscribeMessageClient;
    private final ObjectMapper objectMapper;

    public MemberCouponGrantAndNotifyService(
            CouponNotificationOperationService operationService,
            AdminWechatSubscribeMessageClient subscribeMessageClient,
            ObjectMapper objectMapper
    ) {
        this.operationService = operationService;
        this.subscribeMessageClient = subscribeMessageClient;
        this.objectMapper = objectMapper;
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

        if (existing == null) {
            MemberMiniProgramIdentityRow identity = operationService.requireWechatIdentity(normalizedMemberNo);
            preflight(identity.appId(), request);
        }

        CouponNotificationOperationService.PreparedOperation prepared = operationService.prepare(
                normalizedMemberNo,
                request,
                fingerprint
        );
        CouponNotificationOperationRow operation = prepared.operation();
        if (!"ISSUED".equals(operation.couponStatus())
                || "SENT".equals(operation.messageStatus())
                || "FAILED".equals(operation.messageStatus())) {
            return toResponse(operation);
        }

        MemberMiniProgramIdentityRow identity = prepared.identity();
        if (identity == null || !"WECHAT".equalsIgnoreCase(identity.platform())
                || !StringUtils.hasText(identity.appId()) || !StringUtils.hasText(identity.externalUserId())) {
            operation = operationService.updateMessageResult(
                    operation.idempotencyKey(),
                    "FAILED",
                    null,
                    "ADMIN_MARKETING_MEMBER_WECHAT_IDENTITY_REQUIRED",
                    "会员已发券，但当前微信身份不可用，未发送订阅消息"
            );
            return toResponse(operation);
        }

        if (operation.couponIssuedAt() == null || operation.couponExpiredAt() == null) {
            operation = operationService.updateMessageResult(
                    operation.idempotencyKey(),
                    "FAILED",
                    null,
                    "ADMIN_MARKETING_COUPON_NOTIFICATION_EXPIRY_REQUIRED",
                    "会员已发券，但券实例缺少实际发券或到期时间，未发送订阅消息"
            );
            return toResponse(operation);
        }

        try {
            ApiResponse<WechatSubscribeMessageSendResult> sent = subscribeMessageClient.send(
                    TEMPLATE_KEY,
                    new WechatSubscribeMessageSendRequest(
                            identity.appId(),
                            identity.externalUserId(),
                            sendDataWithCouponTimes(request.data(), operation),
                            request.page(),
                            request.miniprogramState(),
                            request.lang(),
                            request.idempotencyKey()
                    )
            );
            if (sent == null || !sent.success() || sent.data() == null || !sent.data().accepted()) {
                String errorCode = sent == null || !StringUtils.hasText(sent.code())
                        ? "WECHAT_SUBSCRIBE_MESSAGE_SEND_FAILED"
                        : sent.code();
                String errorMessage = sent == null ? "订阅消息发送没有返回结果" : sent.message();
                operation = saveMessageError(operation, errorCode, errorMessage, false);
                return toResponse(operation);
            }
            operation = operationService.updateMessageResult(
                    operation.idempotencyKey(),
                    "SENT",
                    sent.data().msgid(),
                    null,
                    null
            );
            return toResponse(operation);
        } catch (RuntimeException exception) {
            MessageError error = messageError(exception);
            operation = saveMessageError(operation, error.code(), error.message(), error.unknown());
            return toResponse(operation);
        }
    }

    private void preflight(String appId, GrantAndNotifyMemberCouponRequest request) {
        try {
            ApiResponse<Map<String, Object>> result = subscribeMessageClient.preflight(
                    TEMPLATE_KEY,
                    new WechatSubscribeMessagePreflightRequest(appId, preflightData(request.data()))
            );
            if (result == null || !result.success() || result.data() == null
                    || !Boolean.TRUE.equals(result.data().get("ready"))) {
                String code = result == null || !StringUtils.hasText(result.code())
                        ? "WECHAT_SUBSCRIBE_MESSAGE_PREFLIGHT_FAILED"
                        : result.code();
                String message = result == null ? "订阅消息模板预检没有返回结果" : result.message();
                throw new BizException(code, message);
            }
        } catch (FeignException exception) {
            MessageError error = messageError(exception);
            throw new BizException(error.code(), error.message());
        }
    }

    private CouponNotificationOperationRow saveMessageError(
            CouponNotificationOperationRow operation,
            String errorCode,
            String errorMessage,
            boolean unknown
    ) {
        String messageStatus = MESSAGE_IDEMPOTENCY_IN_PROGRESS.equals(errorCode)
                ? "IN_PROGRESS"
                : unknown || MESSAGE_RESULT_UNKNOWN.equals(errorCode) ? "UNKNOWN" : "FAILED";
        return operationService.updateMessageResult(
                operation.idempotencyKey(),
                messageStatus,
                null,
                errorCode,
                limit(errorMessage, 512)
        );
    }

    private MessageError messageError(RuntimeException exception) {
        if (exception instanceof FeignException feignException) {
            String body = feignException.contentUTF8();
            try {
                Map<String, Object> response = objectMapper.readValue(body, MAP_TYPE);
                String code = text(response.get("code"));
                String message = text(response.get("message"));
                if (StringUtils.hasText(code)) {
                    boolean unknown = MESSAGE_RESULT_UNKNOWN.equals(code)
                            || MESSAGE_IDEMPOTENCY_IN_PROGRESS.equals(code)
                            || feignException.status() >= 500;
                    return new MessageError(code, firstText(message, "微信订阅消息发送结果未确认"), unknown);
                }
            } catch (Exception ignored) {
                // Do not include raw Feign bodies because they can contain provider details.
            }
            boolean unknown = feignException.status() < 0 || feignException.status() >= 500;
            return new MessageError(
                    unknown ? MESSAGE_RESULT_UNKNOWN : "WECHAT_SUBSCRIBE_MESSAGE_SEND_REJECTED",
                    unknown ? "微信订阅消息发送结果未确认" : "微信订阅消息发送被拒绝",
                    unknown
            );
        }
        if (exception instanceof RetryableException) {
            return new MessageError(MESSAGE_RESULT_UNKNOWN, "微信订阅消息发送结果未确认", true);
        }
        return new MessageError(MESSAGE_RESULT_UNKNOWN, "微信订阅消息发送结果未确认", true);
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

    private static Map<String, Map<String, String>> preflightData(Map<String, Map<String, String>> requestData) {
        Map<String, Map<String, String>> data = new LinkedHashMap<>(requestData);
        String placeholderTime = WECHAT_TIME_FORMATTER.format(OffsetDateTime.now(DEFAULT_ZONE));
        data.put("time3", Map.of("value", placeholderTime));
        data.put("time6", Map.of("value", placeholderTime));
        if (data.size() > 20) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_DATA_INVALID", "订阅消息字段不能为空，且最多支持 20 个字段");
        }
        return data;
    }

    private static Map<String, Map<String, String>> sendDataWithCouponTimes(
            Map<String, Map<String, String>> requestData,
            CouponNotificationOperationRow operation
    ) {
        Map<String, Map<String, String>> data = new LinkedHashMap<>(requestData);
        data.put("time3", Map.of("value", WECHAT_TIME_FORMATTER.format(operation.couponExpiredAt())));
        data.put("time6", Map.of("value", WECHAT_TIME_FORMATTER.format(operation.couponIssuedAt())));
        return data;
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

    private static String limit(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private record MessageError(String code, String message, boolean unknown) {
    }
}
