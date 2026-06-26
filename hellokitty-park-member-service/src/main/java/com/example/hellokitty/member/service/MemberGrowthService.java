package com.example.hellokitty.member.service;

import com.example.hellokitty.common.redis.CrmRedisKeys;
import com.example.hellokitty.member.dto.MemberOrderRefundSucceededMessage;
import com.example.hellokitty.member.dto.MemberPaymentPaidMessage;
import com.example.hellokitty.member.mapper.MemberGrowthMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * CRM 会员成长值支付入账服务。
 */
@Service
public class MemberGrowthService {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private final MemberGrowthMapper memberGrowthMapper;

    private final StringRedisTemplate redisTemplate;

    public MemberGrowthService(MemberGrowthMapper memberGrowthMapper, StringRedisTemplate redisTemplate) {
        this.memberGrowthMapper = memberGrowthMapper;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public GrowthPostingResult postPaymentGrowth(MemberPaymentPaidMessage message) {
        if (message == null || !StringUtils.hasText(message.orderNo())) {
            return GrowthPostingResult.skipped(null, "ORDER_NO_EMPTY");
        }
        String orderNo = message.orderNo().trim();
        if (!isProductionOrderNo(orderNo)) {
            return GrowthPostingResult.skipped(orderNo, "ORDER_NO_UNSUPPORTED");
        }
        MemberGrowthMapper.PaymentOrderRow order = memberGrowthMapper.findOrderByOrderNo(orderNo);
        if (order == null) {
            return GrowthPostingResult.skipped(orderNo, "ORDER_NOT_FOUND");
        }
        if (isTerminalUnqualified(order.orderStatus())) {
            return GrowthPostingResult.skipped(orderNo, "ORDER_STATUS_" + order.orderStatus());
        }
        String platform = normalizePlatform(order.platform(), order.channel(), order.paymentChannel(), message.channel());
        if (!StringUtils.hasText(platform)) {
            return GrowthPostingResult.skipped(orderNo, "PLATFORM_UNSUPPORTED");
        }
        String appId = blankToNull(order.appId());
        String externalUserId = blankToNull(order.externalUserId());
        if (appId == null || externalUserId == null) {
            return GrowthPostingResult.skipped(orderNo, "MEMBER_IDENTITY_MISSING");
        }

        MemberGrowthMapper.MemberProfileRow profile = findOrCreateAndLockProfile(platform, appId, externalUserId);
        String transactionType = transactionType(order.sceneType());
        List<MemberGrowthMapper.GrowthSchemeRow> schemes = memberGrowthMapper.findMatchingGrowthSchemes(
                profile.memberSchemeId(),
                profile.levelCode(),
                transactionType
        );
        if (schemes.isEmpty()) {
            return GrowthPostingResult.skipped(orderNo, "GROWTH_SCHEME_NOT_FOUND");
        }

        MemberGrowthMapper.GrowthSchemeRow scheme = schemes.get(0);
        long growthValue = calculateGrowthValue(order.payableAmountCent(), scheme);
        if (growthValue <= 0) {
            return GrowthPostingResult.skipped(orderNo, "GROWTH_VALUE_ZERO");
        }
        long pointsValue = calculatePointsValue(growthValue, scheme);
        OffsetDateTime occurredAt = firstNonNull(message.paidAt(), order.paidAt(), order.createdAt(), OffsetDateTime.now(DEFAULT_ZONE));
        MemberGrowthMapper.GrowthRecordInsert record = new MemberGrowthMapper.GrowthRecordInsert(
                growthRecordId(orderNo),
                profile.memberNo(),
                transactionType,
                orderNo,
                growthTitle(order.sceneType()),
                growthValue,
                pointsValue,
                "increase",
                pointsValue > 0 ? "COMPLETED" : null,
                profile.pointsBalance() + pointsValue,
                resolveExpireAt(scheme, occurredAt),
                "system",
                occurredAt,
                "schemeId=" + scheme.schemeId()
        );
        int inserted = memberGrowthMapper.insertGrowthRecord(record);
        if (inserted <= 0) {
            return GrowthPostingResult.skipped(orderNo, "ALREADY_POSTED");
        }

        memberGrowthMapper.updateProfileGrowth(new MemberGrowthMapper.ProfileGrowthChange(
                profile.memberNo(),
                growthValue,
                pointsValue,
                Math.max(0L, order.payableAmountCent()),
                occurredAt
        ));
        redisTemplate.delete(CrmRedisKeys.memberProfile(platform, appId, externalUserId));
        return new GrowthPostingResult(orderNo, profile.memberNo(), true, growthValue, pointsValue, null);
    }

    @Transactional
    public GrowthPostingResult reverseRefundGrowth(MemberOrderRefundSucceededMessage message) {
        if (message == null || !StringUtils.hasText(message.refundNo())) {
            return GrowthPostingResult.skipped(null, "REFUND_NO_EMPTY");
        }
        String refundNo = message.refundNo().trim();
        MemberGrowthMapper.RefundOrderRow refund = memberGrowthMapper.findRefundOrderByRefundNo(refundNo);
        if (refund == null) {
            return GrowthPostingResult.skipped(message.orderNo(), "REFUND_NOT_FOUND");
        }
        String orderNo = blankToNull(refund.orderNo());
        if (orderNo == null) {
            return GrowthPostingResult.skipped(null, "ORDER_NO_EMPTY");
        }
        if (!isProductionOrderNo(orderNo)) {
            return GrowthPostingResult.skipped(orderNo, "ORDER_NO_UNSUPPORTED");
        }
        if (!"SUCCESS".equalsIgnoreCase(blankToNull(refund.refundStatus()))) {
            return GrowthPostingResult.skipped(orderNo, "REFUND_STATUS_" + refund.refundStatus());
        }
        if (refund.refundAmountCent() <= 0) {
            return GrowthPostingResult.skipped(orderNo, "REFUND_AMOUNT_ZERO");
        }
        MemberGrowthMapper.PaymentGrowthRecordRow paymentGrowth = memberGrowthMapper.findPaymentGrowthRecordByOrderNo(orderNo);
        if (paymentGrowth == null) {
            return GrowthPostingResult.skipped(orderNo, "PAYMENT_GROWTH_NOT_FOUND");
        }
        MemberGrowthMapper.MemberProfileRow profile = memberGrowthMapper.lockProfileByMemberNo(paymentGrowth.memberNo());
        if (profile == null) {
            return GrowthPostingResult.skipped(orderNo, "MEMBER_PROFILE_NOT_FOUND");
        }
        MemberGrowthMapper.RefundDeductionSum deducted = memberGrowthMapper.sumRefundDeductedGrowthByOrderNo(orderNo);
        long alreadyGrowthDeducted = deducted == null ? 0L : Math.max(0L, deducted.growthValue());
        long alreadyPointsDeducted = deducted == null ? 0L : Math.max(0L, deducted.pointsValue());
        long remainingGrowth = Math.max(0L, paymentGrowth.growthValue() - alreadyGrowthDeducted);
        long remainingPoints = Math.max(0L, paymentGrowth.pointsValue() - alreadyPointsDeducted);
        if (remainingGrowth <= 0 && remainingPoints <= 0) {
            return GrowthPostingResult.skipped(orderNo, "REFUND_GROWTH_ALREADY_DEDUCTED");
        }

        boolean finalRefund = isFinalRefund(refund, message);
        long growthToDeduct = Math.min(
                remainingGrowth,
                prorateRefundValue(paymentGrowth.growthValue(), refund.refundAmountCent(), refund.orderPayableAmountCent(), finalRefund)
        );
        long pointsToDeduct = Math.min(
                remainingPoints,
                prorateRefundValue(paymentGrowth.pointsValue(), refund.refundAmountCent(), refund.orderPayableAmountCent(), finalRefund)
        );
        if (growthToDeduct <= 0 && pointsToDeduct <= 0) {
            return GrowthPostingResult.skipped(orderNo, "REFUND_GROWTH_VALUE_ZERO");
        }

        OffsetDateTime occurredAt = firstNonNull(
                message.refundedAt(),
                refund.completedAt(),
                refund.updatedAt(),
                OffsetDateTime.now(DEFAULT_ZONE)
        );
        MemberGrowthMapper.GrowthRecordInsert record = new MemberGrowthMapper.GrowthRecordInsert(
                refundRecordId(refundNo),
                profile.memberNo(),
                paymentGrowth.bizType(),
                orderNo,
                refundGrowthTitle(paymentGrowth.bizType()),
                -growthToDeduct,
                -pointsToDeduct,
                "decrease",
                pointsToDeduct > 0 ? "COMPLETED" : null,
                Math.max(0L, profile.pointsBalance() - pointsToDeduct),
                null,
                "system",
                occurredAt,
                "refundNo=" + refundNo + ";sourceRecord=" + paymentGrowth.recordId()
        );
        int inserted = memberGrowthMapper.insertGrowthRecord(record);
        if (inserted <= 0) {
            return GrowthPostingResult.skipped(orderNo, "ALREADY_DEDUCTED");
        }

        memberGrowthMapper.deductProfileGrowth(new MemberGrowthMapper.ProfileRefundGrowthChange(
                profile.memberNo(),
                growthToDeduct,
                pointsToDeduct,
                refund.refundAmountCent(),
                occurredAt
        ));
        redisTemplate.delete(CrmRedisKeys.memberProfile(profile.platform(), profile.appId(), profile.externalUserId()));
        return new GrowthPostingResult(orderNo, profile.memberNo(), true, growthToDeduct, pointsToDeduct, null);
    }

    private MemberGrowthMapper.MemberProfileRow findOrCreateAndLockProfile(
            String platform,
            String appId,
            String externalUserId
    ) {
        MemberGrowthMapper.MemberProfileRow profile = memberGrowthMapper.lockProfileByIdentity(platform, appId, externalUserId);
        if (profile != null) {
            return profile;
        }
        String memberNo = "MBR_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        memberGrowthMapper.insertProfileIfAbsent(memberNo, platform, appId, externalUserId);
        profile = memberGrowthMapper.lockProfileByIdentity(platform, appId, externalUserId);
        if (profile != null) {
            memberGrowthMapper.insertMemberStatIfAbsent(profile.memberNo());
            return profile;
        }
        throw new IllegalStateException("CRM member profile create failed for appId=" + appId);
    }

    private long calculateGrowthValue(long paidAmountCent, MemberGrowthMapper.GrowthSchemeRow scheme) {
        if (!"paidAmount".equalsIgnoreCase(blankToNull(scheme.settlementBase()))) {
            return 0L;
        }
        long baseAmountCent = scheme.baseAmountCent() != null && scheme.baseAmountCent() > 0
                ? scheme.baseAmountCent()
                : 100L;
        long units = Math.max(0L, paidAmountCent) / baseAmountCent;
        return units * Math.max(0L, scheme.growthValue());
    }

    private long calculatePointsValue(long growthValue, MemberGrowthMapper.GrowthSchemeRow scheme) {
        if (!scheme.pointsLinked()) {
            return 0L;
        }
        double multiplier = scheme.pointsMultiplier() != null && scheme.pointsMultiplier() > 0
                ? scheme.pointsMultiplier()
                : 1.0D;
        return Math.max(0L, Math.round(growthValue * multiplier));
    }

    private long prorateRefundValue(long originalValue, long refundAmountCent, long payableAmountCent, boolean finalRefund) {
        if (originalValue <= 0 || refundAmountCent <= 0) {
            return 0L;
        }
        if (finalRefund || payableAmountCent <= 0 || refundAmountCent >= payableAmountCent) {
            return originalValue;
        }
        long prorated = BigDecimal.valueOf(originalValue)
                .multiply(BigDecimal.valueOf(refundAmountCent))
                .divide(BigDecimal.valueOf(payableAmountCent), 0, RoundingMode.FLOOR)
                .longValue();
        return Math.max(1L, prorated);
    }

    private boolean isFinalRefund(
            MemberGrowthMapper.RefundOrderRow refund,
            MemberOrderRefundSucceededMessage message
    ) {
        return refund.refundAmountCent() >= refund.orderPayableAmountCent()
                || "REFUNDED".equalsIgnoreCase(blankToNull(refund.orderStatus()))
                || "REFUNDED".equalsIgnoreCase(blankToNull(refund.orderRefundStatus()))
                || (message != null && "REFUNDED".equalsIgnoreCase(blankToNull(message.refundStatus())));
    }

    private OffsetDateTime resolveExpireAt(MemberGrowthMapper.GrowthSchemeRow scheme, OffsetDateTime occurredAt) {
        String expireMode = blankToNull(scheme.expireMode());
        if (expireMode == null || "never".equalsIgnoreCase(expireMode)) {
            return null;
        }
        if ("afterDays".equalsIgnoreCase(expireMode) && scheme.expireAfterDays() != null && scheme.expireAfterDays() > 0) {
            return occurredAt.plusDays(scheme.expireAfterDays());
        }
        LocalDate expireAt = scheme.expireAt();
        if (expireAt != null) {
            return expireAt.atTime(LocalTime.MAX).atZone(DEFAULT_ZONE).toOffsetDateTime();
        }
        return null;
    }

    private String normalizePlatform(String... candidates) {
        if (candidates == null) {
            return null;
        }
        for (String candidate : candidates) {
            String value = blankToNull(candidate);
            if (value == null) {
                continue;
            }
            String normalized = value.toUpperCase(Locale.ROOT);
            if ("WECHAT".equals(normalized) || "WX".equals(normalized) || "WECHAT_PAY".equals(normalized)) {
                return "WECHAT";
            }
            if ("ALIPAY".equals(normalized) || "ALI_PAY".equals(normalized)) {
                return "ALIPAY";
            }
        }
        return null;
    }

    private boolean isTerminalUnqualified(String status) {
        String normalized = blankToNull(status);
        if (normalized == null) {
            return false;
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case "CANCELED", "CLOSED", "REFUNDED" -> true;
            default -> false;
        };
    }

    private String transactionType(String sceneType) {
        String normalized = blankToNull(sceneType);
        if (normalized == null) {
            return "order";
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case "TICKET" -> "ticketOrder";
            case "MALL" -> "mallOrder";
            case "HOTEL" -> "hotelOrder";
            case "DINING" -> "diningOrder";
            default -> normalized.toLowerCase(Locale.ROOT) + "Order";
        };
    }

    private String growthTitle(String sceneType) {
        String normalized = blankToNull(sceneType);
        if (normalized == null) {
            return "交易支付成长值";
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case "TICKET" -> "门票订单支付成长值";
            case "MALL" -> "商城订单支付成长值";
            case "HOTEL" -> "酒店订单支付成长值";
            case "DINING" -> "餐饮订单支付成长值";
            default -> "交易支付成长值";
        };
    }

    private String growthRecordId(String orderNo) {
        return "GROWTH_PAY_" + orderNo;
    }

    private String refundRecordId(String refundNo) {
        return "GROWTH_REFUND_" + refundNo;
    }

    private String refundGrowthTitle(String bizType) {
        String normalized = blankToNull(bizType);
        if (normalized == null) {
            return "订单退款成长值扣减";
        }
        return switch (normalized) {
            case "ticketOrder" -> "门票订单退款成长值扣减";
            case "mallOrder" -> "商城订单退款成长值扣减";
            case "hotelOrder" -> "酒店订单退款成长值扣减";
            case "diningOrder" -> "餐饮订单退款成长值扣减";
            default -> "订单退款成长值扣减";
        };
    }

    private boolean isProductionOrderNo(String orderNo) {
        return orderNo.startsWith("TKT") || orderNo.startsWith("MAL") || orderNo.startsWith("HTL");
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    @SafeVarargs
    private <T> T firstNonNull(T... values) {
        if (values == null) {
            return null;
        }
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    public record GrowthPostingResult(
            String orderNo,
            String memberNo,
            boolean posted,
            long growthValue,
            long pointsValue,
            String reason
    ) {

        static GrowthPostingResult skipped(String orderNo, String reason) {
            return new GrowthPostingResult(orderNo, null, false, 0L, 0L, reason);
        }
    }
}
