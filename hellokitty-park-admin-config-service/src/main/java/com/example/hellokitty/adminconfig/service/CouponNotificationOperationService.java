package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.marketing.GrantAndNotifyMemberCouponRequest;
import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponIssueTimingRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponNotificationOperationRow;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 持久化组合发券操作，确保同一幂等键只会发放一次会员券。
 */
@Service
public class CouponNotificationOperationService {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private final MarketingAdminMapper mapper;
    private final MarketingAdminRepository marketingAdminRepository;

    public CouponNotificationOperationService(
            MarketingAdminMapper mapper,
            MarketingAdminRepository marketingAdminRepository
    ) {
        this.mapper = mapper;
        this.marketingAdminRepository = marketingAdminRepository;
    }

    public CouponNotificationOperationRow findExisting(String idempotencyKey, String requestFingerprint) {
        CouponNotificationOperationRow row = mapper.findCouponNotificationOperation(idempotencyKey);
        assertSameRequest(row, requestFingerprint);
        return row;
    }

    @Transactional
    public PreparedOperation prepare(
            String memberNo,
            GrantAndNotifyMemberCouponRequest request,
            String requestFingerprint
    ) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        mapper.insertCouponNotificationOperationIfAbsent(
                request.idempotencyKey(),
                requestFingerprint,
                memberNo,
                request.couponTemplateId(),
                now
        );
        CouponNotificationOperationRow row = mapper.findCouponNotificationOperationForUpdate(request.idempotencyKey());
        if (row == null) {
            throw new BizException("ADMIN_MARKETING_COUPON_NOTIFICATION_OPERATION_MISSING", "发券通知操作记录未创建");
        }
        assertSameRequest(row, requestFingerprint);

        if ("PENDING".equals(row.couponStatus())) {
            MarketingAdminRecords.MarketingRecord issueResult = marketingAdminRepository.grantMemberCouponAsset(
                    memberNo,
                    couponGrantPayload(request)
            );
            int successCount = intValue(issueResult.get("successCount"));
            String couponTaskNo = text(issueResult.get("taskId"));
            String couponNo = firstCouponNo(issueResult.get("couponNos"));
            String couponStatus = successCount > 0 && couponNo != null ? "ISSUED" : "FAILED";
            CouponIssueTimingRow couponTiming = null;
            if (successCount > 0 && couponNo == null) {
                throw new BizException(
                        "ADMIN_MARKETING_COUPON_NOTIFICATION_INSTANCE_MISSING",
                        "发券结果缺少券实例编号，无法保存订阅消息时效"
                );
            }
            if ("ISSUED".equals(couponStatus)) {
                couponTiming = mapper.findCouponIssueTimingByCouponNo(couponNo);
            }
            int updated = mapper.updateCouponNotificationCouponResult(
                    request.idempotencyKey(),
                    couponTaskNo,
                    couponNo,
                    couponTiming == null ? null : couponTiming.issuedAt(),
                    couponTiming == null ? null : couponTiming.expiredAt(),
                    couponStatus,
                    OffsetDateTime.now(DEFAULT_ZONE)
            );
            if (updated != 1) {
                throw new BizException(
                        "ADMIN_MARKETING_COUPON_NOTIFICATION_OPERATION_UPDATE_FAILED",
                        "会员券结果未能写入幂等操作记录"
                );
            }
            row = mapper.findCouponNotificationOperationForUpdate(request.idempotencyKey());
        }
        return new PreparedOperation(row);
    }

    @Transactional
    public CouponNotificationOperationRow updateMessageResult(
            String idempotencyKey,
            String messageStatus,
            String messageId,
            String errorCode,
            String errorMessage
    ) {
        mapper.updateCouponNotificationMessageResult(
                idempotencyKey,
                messageStatus,
                messageId,
                errorCode,
                errorMessage,
                OffsetDateTime.now(DEFAULT_ZONE)
        );
        return mapper.findCouponNotificationOperation(idempotencyKey);
    }

    private static Map<String, Object> couponGrantPayload(GrantAndNotifyMemberCouponRequest request) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("couponTemplateId", request.couponTemplateId());
        payload.put("quantity", 1);
        payload.put("sourceName", "后台订阅消息发券");
        payload.put("operator", firstText(request.operator(), "admin"));
        payload.put("remark", firstText(request.remark(), "发券并推送订阅消息"));
        return payload;
    }

    private static void assertSameRequest(CouponNotificationOperationRow row, String requestFingerprint) {
        if (row != null && !Objects.equals(row.requestFingerprint(), requestFingerprint)) {
            throw new BizException(
                    "ADMIN_MARKETING_COUPON_NOTIFICATION_IDEMPOTENCY_CONFLICT",
                    "幂等键已用于不同的发券或消息参数"
            );
        }
    }

    private static int intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(text(value));
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    private static String firstCouponNo(Object value) {
        if (value instanceof List<?> list && !list.isEmpty()) {
            return text(list.getFirst());
        }
        if (value instanceof String string && hasText(string)) {
            return string;
        }
        return null;
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private static String firstText(String first, String fallback) {
        return hasText(first) ? first.trim() : fallback;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record PreparedOperation(
            CouponNotificationOperationRow operation
    ) {
    }
}
