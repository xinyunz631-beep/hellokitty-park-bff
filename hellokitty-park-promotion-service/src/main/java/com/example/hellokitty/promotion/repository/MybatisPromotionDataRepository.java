package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.mapper.PromotionActivityMapper;
import com.example.hellokitty.promotion.mapper.PromotionHolidayCalendarMapper;
import com.example.hellokitty.promotion.mapper.PromotionMemberCouponMapper;
import com.example.hellokitty.promotion.repository.model.PromotionActivityRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponClaimOperationRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponTemplateRecord;
import com.example.hellokitty.promotion.repository.model.PromotionHolidayRecord;
import com.example.hellokitty.promotion.repository.model.PromotionRefundReturnOperationRecord;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 基于 MyBatis XML SQL 的促销数据仓库。
 */
@Repository
public class MybatisPromotionDataRepository implements PromotionDataRepository {

    private static final String VALIDITY_TYPE_AFTER_CLAIM = "AFTER_CLAIM";

    private final PromotionActivityMapper activityMapper;

    private final PromotionMemberCouponMapper memberCouponMapper;

    private final PromotionHolidayCalendarMapper holidayCalendarMapper;

    public MybatisPromotionDataRepository(
            PromotionActivityMapper activityMapper,
            PromotionMemberCouponMapper memberCouponMapper,
            PromotionHolidayCalendarMapper holidayCalendarMapper
    ) {
        this.activityMapper = activityMapper;
        this.memberCouponMapper = memberCouponMapper;
        this.holidayCalendarMapper = holidayCalendarMapper;
    }

    @Override
    public List<PromotionActivity> findActivities(PromotionSceneType sceneType, OffsetDateTime bizTime, boolean holidayMode) {
        return activityMapper.selectAvailableActivities(sceneType.name(), bizTime, holidayMode).stream()
                .map(this::toActivity)
                .toList();
    }

    @Override
    public List<MemberCoupon> findCoupons(
            String userId,
            PromotionSceneType sceneType,
            long orderAmountCent,
            OffsetDateTime bizTime,
            boolean holidayMode,
            List<String> targetIds
    ) {
        return memberCouponMapper.selectAvailableCoupons(userId, sceneType.name(), orderAmountCent, bizTime, holidayMode, targetIds).stream()
                .map(this::toCoupon)
                .toList();
    }

    @Override
    public int backfillMemberCoupons(String userId, PromotionSceneType sceneType) {
        if (!StringUtils.hasText(userId)) {
            return 0;
        }
        String scene = sceneType == null ? null : sceneType.name();
        List<PromotionCouponAssetRecord> missingCoupons = memberCouponMapper.selectMissingCrmCouponsForUser(userId.trim(), scene);
        int repaired = 0;
        for (PromotionCouponAssetRecord coupon : missingCoupons) {
            repaired += memberCouponMapper.upsertMemberCouponFromCrm(coupon);
        }
        return repaired;
    }

    @Override
    public List<PromotionCouponAssetRecord> findMemberCoupons(
            String userId,
            PromotionSceneType sceneType,
            CouponStatus status,
            OffsetDateTime bizTime
    ) {
        String scene = sceneType == null ? null : sceneType.name();
        String couponStatus = status == null ? null : status.name();
        return memberCouponMapper.selectMemberCoupons(userId, scene, couponStatus, bizTime);
    }

    @Override
    public PromotionCouponAssetRecord findMemberCoupon(String userId, String couponNo, OffsetDateTime bizTime) {
        return memberCouponMapper.selectMemberCoupon(userId, couponNo, bizTime);
    }

    @Override
    public List<PromotionCouponTemplateRecord> findClaimableTemplates(
            String userId,
            PromotionSceneType sceneType,
            OffsetDateTime bizTime
    ) {
        String scene = sceneType == null ? null : sceneType.name();
        return memberCouponMapper.selectClaimableTemplates(userId, scene, bizTime);
    }

    @Override
    public PromotionCouponTemplateRecord lockClaimableTemplate(
            String userId,
            String templateNo,
            OffsetDateTime bizTime
    ) {
        return memberCouponMapper.selectClaimableTemplateForUpdate(userId, templateNo, bizTime);
    }

    @Override
    public PromotionCouponTemplateRecord lockExchangeTemplate(
            String userId,
            String exchangeCode,
            OffsetDateTime bizTime
    ) {
        return memberCouponMapper.selectExchangeTemplateForUpdate(userId, exchangeCode, bizTime);
    }

    @Override
    public PromotionCouponTemplateRecord lockTemplateForPackageGrant(String templateNo) {
        return memberCouponMapper.selectTemplateForPackageGrant(templateNo);
    }

    @Override
    public void issueCoupon(
            String couponNo,
            PromotionCouponTemplateRecord template,
            String userId,
            String source,
            String sourceName,
            String activityId,
            String activityName,
            String giftId,
            String giftObjectId,
            String batchId,
            OffsetDateTime validStartAt,
            OffsetDateTime validEndAt
    ) {
        int stockAffected = memberCouponMapper.increaseIssuedStock(template.getTemplateNo());
        if (stockAffected == 0) {
            throw new BizException("PROMOTION_COUPON_STOCK_EMPTY", "优惠券库存不足");
        }
        OffsetDateTime issuedAt = OffsetDateTime.now();
        OffsetDateTime expiredAt = validEndAt != null ? validEndAt : resolveExpiredAt(template, issuedAt);
        // 显式覆盖 > AFTER_CLAIM 领取起算 > FIXED 跟模板开始日 > 领取时刻
        OffsetDateTime resolvedValidStartAt;
        if (validStartAt != null) {
            resolvedValidStartAt = validStartAt;
        } else if (VALIDITY_TYPE_AFTER_CLAIM.equalsIgnoreCase(template.getValidityType())
                || template.getValidStartAt() == null) {
            resolvedValidStartAt = issuedAt;
        } else {
            resolvedValidStartAt = template.getValidStartAt();
        }
        int inserted = memberCouponMapper.insertMemberCoupon(
                couponNo,
                template.getTemplateNo(),
                userId,
                template.getSceneType(),
                issuedAt,
                expiredAt,
                source,
                sourceName
        );
        if (inserted == 0) {
            throw new BizException("PROMOTION_COUPON_ISSUE_FAILED", "优惠券发放失败");
        }
        String memberNo = memberCouponMapper.selectMemberNoByExternalUserId(userId);
        if (!StringUtils.hasText(memberNo)) {
            throw new BizException("PROMOTION_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在，不能生成同源券实例");
        }
        int crmInserted = memberCouponMapper.insertCrmCouponInstance(
                couponNo,
                couponNo,
                memberNo.trim(),
                template.getTemplateNo(),
                template.getTemplateName(),
                template.getSceneType(),
                issuedAt,
                resolvedValidStartAt,
                expiredAt,
                source,
                sourceName,
                activityId,
                activityName,
                giftId,
                giftObjectId,
                batchId,
                claimOperationName(source, sourceName)
        );
        if (crmInserted == 0) {
            throw new BizException("PROMOTION_COUPON_ISSUE_FAILED", "CRM 券实例写入失败");
        }
        if (StringUtils.hasText(activityId)) {
            memberCouponMapper.increaseClaimActivityClaimedCount(activityId.trim(), 1);
        }
    }

    @Override
    public void markExchangeCodeUsed(String exchangeCode, String userId, String couponNo) {
        int affected = memberCouponMapper.markExchangeCodeUsed(exchangeCode, userId, couponNo);
        if (affected == 0) {
            throw new BizException("PROMOTION_COUPON_EXCHANGE_NOT_AVAILABLE", "兑换码不可用");
        }
    }

    @Override
    public PromotionCouponClaimOperationRecord findCouponClaimOperation(String userId, String idempotencyKey) {
        return memberCouponMapper.selectCouponClaimOperation(userId, idempotencyKey);
    }

    @Override
    public boolean createCouponClaimOperation(
            String userId,
            String idempotencyKey,
            String templateNo,
            String activityId,
            String requestHash
    ) {
        return memberCouponMapper.insertCouponClaimOperation(
                userId,
                idempotencyKey,
                templateNo,
                activityId,
                requestHash
        ) > 0;
    }

    @Override
    public void completeCouponClaimOperation(
            String userId,
            String idempotencyKey,
            String couponNo,
            String responsePayload,
            OffsetDateTime operatedAt
    ) {
        memberCouponMapper.completeCouponClaimOperation(
                userId,
                idempotencyKey,
                couponNo,
                responsePayload,
                operatedAt
        );
    }

    @Override
    public Optional<PromotionHolidayInfo> findHoliday(PromotionSceneType sceneType, LocalDate holidayDate) {
        PromotionHolidayRecord record = holidayCalendarMapper.selectHoliday(sceneType.name(), holidayDate);
        if (record == null) {
            return Optional.empty();
        }
        return Optional.of(new PromotionHolidayInfo(
                PromotionSceneType.valueOf(record.getSceneType()),
                record.getHolidayDate(),
                record.getHolidayName(),
                record.getHolidayType(),
                Boolean.TRUE.equals(record.getPromotionAvailable()),
                record.getSyncVersion() == null ? 0 : record.getSyncVersion()
        ));
    }

    @Override
    public void lockCoupon(String couponNo, String promotionSnapshotNo, String orderNo) {
        int affected = memberCouponMapper.lockCoupon(couponNo, promotionSnapshotNo, orderNo);
        if (affected == 0) {
            throw new BizException("PROMOTION_COUPON_NOT_AVAILABLE", "优惠券不可用");
        }
        memberCouponMapper.syncCrmCouponState(couponNo);
    }

    @Override
    public void useCoupon(String couponNo, String orderNo) {
        int affected = memberCouponMapper.useCoupon(couponNo, orderNo);
        if (affected == 0) {
            throw new BizException("PROMOTION_COUPON_NOT_LOCKED", "优惠券未锁定，不能核销");
        }
        memberCouponMapper.increaseTemplateUsedStockByCouponNo(couponNo);
        memberCouponMapper.syncCrmCouponState(couponNo);
    }

    @Override
    public void releaseCoupon(String couponNo) {
        int affected = memberCouponMapper.releaseCoupon(couponNo);
        if (affected > 0) {
            memberCouponMapper.syncCrmCouponState(couponNo);
        }
    }

    @Override
    public List<PromotionCouponAssetRecord> findUsedCouponsForRefund(
            String userId,
            String orderNo,
            OffsetDateTime bizTime
    ) {
        return memberCouponMapper.selectUsedCouponsForRefund(userId, orderNo, bizTime);
    }

    @Override
    public int refundReturnCoupons(String userId, String orderNo, List<String> couponNos) {
        int affected = memberCouponMapper.refundReturnCoupons(userId, orderNo, couponNos);
        if (affected > 0) {
            memberCouponMapper.syncCrmCouponStates(couponNos);
        }
        return affected;
    }

    @Override
    public int markRefundReturnStatus(String userId, String orderNo, List<String> couponNos, String refundReturnStatus) {
        return memberCouponMapper.markRefundReturnStatus(userId, orderNo, couponNos, refundReturnStatus);
    }

    @Override
    public PromotionRefundReturnOperationRecord findRefundReturnOperation(String userId, String idempotencyKey) {
        return memberCouponMapper.selectRefundReturnOperation(userId, idempotencyKey);
    }

    @Override
    public List<PromotionRefundReturnOperationRecord> findRefundReturnOperationsByOrderNo(String userId, String orderNo) {
        return memberCouponMapper.selectRefundReturnOperationsByOrderNo(userId, orderNo);
    }

    @Override
    public boolean createRefundReturnOperation(
            String userId,
            String idempotencyKey,
            String orderNo,
            String refundNo,
            String requestCouponNos
    ) {
        return memberCouponMapper.insertRefundReturnOperation(
                userId,
                idempotencyKey,
                orderNo,
                refundNo,
                requestCouponNos
        ) > 0;
    }

    @Override
    public void completeRefundReturnOperation(
            String userId,
            String idempotencyKey,
            int returnedCount,
            String returnedCouponNos,
            int pendingReviewCount,
            String pendingReviewCouponNos,
            int notReturnedCount,
            String notReturnedCouponNos,
            OffsetDateTime operatedAt
    ) {
        memberCouponMapper.completeRefundReturnOperation(
                userId,
                idempotencyKey,
                returnedCount,
                returnedCouponNos,
                pendingReviewCount,
                pendingReviewCouponNos,
                notReturnedCount,
                notReturnedCouponNos,
                operatedAt
        );
    }

    @Override
    public void decreaseTemplateUsedStock(String templateNo, long count) {
        if (count > 0) {
            memberCouponMapper.decreaseTemplateUsedStock(templateNo, count);
        }
    }

    @Override
    public Map<String, Object> voidPackageGrantCoupons(String userId, String orderNo) {
        return voidPackageGrantCoupons(userId, orderNo, List.of());
    }

    @Override
    public Map<String, Object> voidPackageGrantCoupons(String userId, String orderNo, List<String> couponNos) {
        List<String> selected = couponNos == null ? List.of() : couponNos.stream().filter(org.springframework.util.StringUtils::hasText).toList();
        List<String> voidedNos = memberCouponMapper.selectPackageGrantCouponNos(orderNo, userId);
        if (!selected.isEmpty() && voidedNos != null) {
            voidedNos = voidedNos.stream().filter(selected::contains).toList();
        }
        int crmAffected = memberCouponMapper.voidPackageGrantCrmCoupons(orderNo, userId, selected.isEmpty() ? null : selected);
        int promotionAffected = memberCouponMapper.voidPackageGrantCoupons(orderNo, userId, selected.isEmpty() ? null : selected);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("couponNos", voidedNos == null ? List.of() : voidedNos);
        result.put("crmVoidedCount", crmAffected);
        result.put("promotionVoidedCount", promotionAffected);
        return result;
    }

    @Override
    public Map<String, Object> restorePackageGrantCoupons(String userId, String orderNo) {
        return restorePackageGrantCoupons(userId, orderNo, List.of());
    }

    @Override
    public Map<String, Object> restorePackageGrantCoupons(String userId, String orderNo, List<String> couponNos) {
        List<String> selected = couponNos == null ? List.of() : couponNos.stream().filter(org.springframework.util.StringUtils::hasText).toList();
        int crmAffected = memberCouponMapper.restorePackageGrantCrmCoupons(orderNo, userId, selected.isEmpty() ? null : selected);
        int promotionAffected = memberCouponMapper.restorePackageGrantCoupons(orderNo, userId, selected.isEmpty() ? null : selected);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("couponNos", selected);
        result.put("crmRestoredCount", crmAffected);
        result.put("promotionRestoredCount", promotionAffected);
        return result;
    }

    private PromotionActivity toActivity(PromotionActivityRecord record) {
        return new PromotionActivity(
                record.getActivityNo(),
                PromotionSceneType.valueOf(record.getSceneType()),
                record.getActivityName(),
                record.getDiscountType(),
                record.getTargetScope(),
                record.getTargetId() == null ? "" : record.getTargetId(),
                value(record.getThresholdAmountCent()),
                value(record.getDiscountAmountCent()),
                record.getDiscountPercent() == null ? 0 : record.getDiscountPercent().intValue(),
                value(record.getMaxDiscountCent()),
                record.getMutualGroupCode(),
                Boolean.TRUE.equals(record.getHolidayAvailable()),
                Boolean.TRUE.equals(record.getStackable()),
                Boolean.TRUE.equals(record.getItemOccupy()),
                record.getPriority() == null ? 0 : record.getPriority()
        );
    }

    private MemberCoupon toCoupon(PromotionCouponRecord record) {
        return new MemberCoupon(
                record.getCouponNo(),
                record.getTemplateNo(),
                record.getCouponName(),
                record.getUserId(),
                PromotionSceneType.valueOf(record.getSceneType()),
                defaultText(record.getCouponType()),
                value(record.getThresholdAmountCent()),
                value(record.getDiscountAmountCent()),
                record.getDiscountPercent(),
                record.getMaxDiscountCent(),
                record.getMutualGroupCode(),
                defaultText(record.getTargetScope()),
                readTargetIds(record.getTargetIdsJson()),
                Boolean.TRUE.equals(record.getStackable()),
                Boolean.TRUE.equals(record.getHolidayAvailable()),
                record.getValidEndAt(),
                CouponStatus.valueOf(record.getCouponStatus())
        );
    }

    private List<String> readTargetIds(String targetIdsJson) {
        if (!StringUtils.hasText(targetIdsJson)) {
            return List.of();
        }
        String text = targetIdsJson.trim();
        if ("[]".equals(text) || "{}".equals(text)) {
            return List.of();
        }
        if (text.startsWith("[") && text.endsWith("]")) {
            text = text.substring(1, text.length() - 1);
        }
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String item : text.split(",")) {
            String normalized = item.trim();
            if (normalized.startsWith("\"") && normalized.endsWith("\"") && normalized.length() >= 2) {
                normalized = normalized.substring(1, normalized.length() - 1);
            }
            normalized = normalized.replace("\\\"", "\"").trim();
            if (StringUtils.hasText(normalized)) {
                ids.add(normalized);
            }
        }
        return new ArrayList<>(ids);
    }

    private String defaultText(String value) {
        return value == null ? "" : value.trim();
    }

    private long value(Long value) {
        return value == null ? 0 : value;
    }

    private OffsetDateTime resolveExpiredAt(PromotionCouponTemplateRecord template, OffsetDateTime issuedAt) {
        if (VALIDITY_TYPE_AFTER_CLAIM.equalsIgnoreCase(template.getValidityType())) {
            Integer validDaysAfterClaim = template.getValidDaysAfterClaim();
            if (validDaysAfterClaim != null && validDaysAfterClaim > 0) {
                return issuedAt.plusDays(validDaysAfterClaim);
            }
        }
        return template.getValidEndAt();
    }

    private String claimOperationName(String source, String sourceName) {
        if ("claimActivity".equals(source)) {
            return "领券活动领取";
        }
        if ("exchange".equals(source)) {
            return "兑换码兑换";
        }
        return firstNonBlank(sourceName, "手工领取");
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }
}
