package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponClaimOperationRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponTemplateRecord;
import com.example.hellokitty.promotion.repository.model.PromotionRefundReturnOperationRecord;
import com.example.hellokitty.promotion.service.PromotionMockData;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单元测试用内存促销数据仓库。
 */
public class MockPromotionDataRepository implements PromotionDataRepository {

    private final PromotionMockData mockData;

    private final Map<String, PromotionCouponClaimOperationRecord> couponClaimOperations = new ConcurrentHashMap<>();

    private final Map<String, PromotionRefundReturnOperationRecord> refundReturnOperations = new ConcurrentHashMap<>();

    public MockPromotionDataRepository(PromotionMockData mockData) {
        this.mockData = mockData;
    }

    @Override
    public List<PromotionActivity> findActivities(PromotionSceneType sceneType, OffsetDateTime bizTime, boolean holidayMode) {
        return mockData.findActivities(sceneType).stream()
                .filter(activity -> !holidayMode || activity.holidayAvailable())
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
        return mockData.findCoupons(userId, sceneType).stream()
                .filter(coupon -> coupon.getStatus() == CouponStatus.AVAILABLE)
                .filter(coupon -> coupon.getThresholdAmountCent() <= orderAmountCent)
                .filter(coupon -> !holidayMode || coupon.isHolidayAvailable())
                .toList();
    }

    @Override
    public int backfillMemberCoupons(String userId, PromotionSceneType sceneType) {
        return 0;
    }

    @Override
    public List<PromotionCouponAssetRecord> findMemberCoupons(
            String userId,
            PromotionSceneType sceneType,
            CouponStatus status,
            OffsetDateTime bizTime
    ) {
        return mockData.findAllCoupons(userId).stream()
                .filter(coupon -> sceneType == null || coupon.getSceneType() == sceneType)
                .filter(coupon -> status == null || coupon.getStatus() == status)
                .map(this::toAssetRecord)
                .toList();
    }

    @Override
    public PromotionCouponAssetRecord findMemberCoupon(String userId, String couponNo, OffsetDateTime bizTime) {
        MemberCoupon coupon = mockData.getCoupon(couponNo);
        if (!coupon.getUserId().equals(userId)) {
            return null;
        }
        return toAssetRecord(coupon);
    }

    @Override
    public List<PromotionCouponTemplateRecord> findClaimableTemplates(
            String userId,
            PromotionSceneType sceneType,
            OffsetDateTime bizTime
    ) {
        return List.of();
    }

    @Override
    public PromotionCouponTemplateRecord lockClaimableTemplate(
            String userId,
            String templateNo,
            OffsetDateTime bizTime
    ) {
        return null;
    }

    @Override
    public PromotionCouponTemplateRecord lockExchangeTemplate(
            String userId,
            String exchangeCode,
            OffsetDateTime bizTime
    ) {
        return null;
    }

    @Override
    public PromotionCouponTemplateRecord lockTemplateForPackageGrant(String templateNo) {
        return null;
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
        throw new BizException("PROMOTION_COUPON_REAL_SOURCE_REQUIRED", "优惠券领取需要真实 promotion 数据源");
    }

    @Override
    public void markExchangeCodeUsed(String exchangeCode, String userId, String couponNo) {
        throw new BizException("PROMOTION_COUPON_REAL_SOURCE_REQUIRED", "优惠券兑换需要真实 promotion 数据源");
    }

    @Override
    public PromotionCouponClaimOperationRecord findCouponClaimOperation(String userId, String idempotencyKey) {
        return couponClaimOperations.get(operationKey(userId, idempotencyKey));
    }

    @Override
    public boolean createCouponClaimOperation(
            String userId,
            String idempotencyKey,
            String templateNo,
            String activityId,
            String requestHash
    ) {
        PromotionCouponClaimOperationRecord record = new PromotionCouponClaimOperationRecord();
        record.setUserId(userId);
        record.setIdempotencyKey(idempotencyKey);
        record.setTemplateNo(templateNo);
        record.setActivityId(activityId);
        record.setRequestHash(requestHash);
        record.setStatus("processing");
        return couponClaimOperations.putIfAbsent(operationKey(userId, idempotencyKey), record) == null;
    }

    @Override
    public void completeCouponClaimOperation(
            String userId,
            String idempotencyKey,
            String couponNo,
            String responsePayload,
            OffsetDateTime operatedAt
    ) {
        PromotionCouponClaimOperationRecord record = couponClaimOperations.get(operationKey(userId, idempotencyKey));
        if (record == null) {
            return;
        }
        record.setStatus("completed");
        record.setCouponNo(couponNo);
        record.setResponsePayload(responsePayload);
        record.setOperatedAt(operatedAt);
    }

    @Override
    public Optional<PromotionHolidayInfo> findHoliday(PromotionSceneType sceneType, LocalDate holidayDate) {
        return mockData.findHoliday(sceneType, holidayDate).stream()
                .max(Comparator.comparingLong(PromotionHolidayInfo::syncVersion));
    }

    @Override
    public void lockCoupon(String couponNo, String promotionSnapshotNo, String orderNo) {
        mockData.lockCoupon(couponNo);
    }

    @Override
    public void useCoupon(String couponNo, String orderNo) {
        mockData.useCoupon(couponNo);
    }

    @Override
    public void releaseCoupon(String couponNo) {
        mockData.releaseCoupon(couponNo);
    }

    @Override
    public List<PromotionCouponAssetRecord> findUsedCouponsForRefund(
            String userId,
            String orderNo,
            OffsetDateTime bizTime
    ) {
        return mockData.findAllCoupons(userId).stream()
                .filter(coupon -> coupon.getStatus() == CouponStatus.USED)
                .map(this::toAssetRecord)
                .toList();
    }

    @Override
    public int refundReturnCoupons(String userId, String orderNo, List<String> couponNos) {
        return mockData.refundReturnCoupons(userId);
    }

    @Override
    public int markRefundReturnStatus(String userId, String orderNo, List<String> couponNos, String refundReturnStatus) {
        return couponNos == null ? 0 : couponNos.size();
    }

    @Override
    public PromotionRefundReturnOperationRecord findRefundReturnOperation(String userId, String idempotencyKey) {
        return refundReturnOperations.get(operationKey(userId, idempotencyKey));
    }

    @Override
    public List<PromotionRefundReturnOperationRecord> findRefundReturnOperationsByOrderNo(String userId, String orderNo) {
        return refundReturnOperations.values().stream()
                .filter(record -> userId.equals(record.getUserId()))
                .filter(record -> orderNo.equals(record.getOrderNo()))
                .sorted(Comparator.comparing(PromotionRefundReturnOperationRecord::getOperatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    @Override
    public boolean createRefundReturnOperation(
            String userId,
            String idempotencyKey,
            String orderNo,
            String refundNo,
            String requestCouponNos
    ) {
        PromotionRefundReturnOperationRecord record = new PromotionRefundReturnOperationRecord();
        record.setUserId(userId);
        record.setIdempotencyKey(idempotencyKey);
        record.setOrderNo(orderNo);
        record.setRefundNo(refundNo);
        record.setRequestCouponNos(requestCouponNos);
        record.setStatus("processing");
        return refundReturnOperations.putIfAbsent(operationKey(userId, idempotencyKey), record) == null;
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
        PromotionRefundReturnOperationRecord record = refundReturnOperations.get(operationKey(userId, idempotencyKey));
        if (record == null) {
            return;
        }
        record.setStatus("completed");
        record.setReturnedCount(returnedCount);
        record.setReturnedCouponNos(returnedCouponNos);
        record.setPendingReviewCount(pendingReviewCount);
        record.setPendingReviewCouponNos(pendingReviewCouponNos);
        record.setNotReturnedCount(notReturnedCount);
        record.setNotReturnedCouponNos(notReturnedCouponNos);
        record.setOperatedAt(operatedAt);
    }

    @Override
    public void decreaseTemplateUsedStock(String templateNo, long count) {
        // Mock repository does not track template stock.
    }

    @Override
    public Map<String, Object> voidPackageGrantCoupons(String userId, String orderNo) {
        return Map.of(
                "orderNo", orderNo,
                "couponNos", List.of(),
                "crmVoidedCount", 0,
                "promotionVoidedCount", 0
        );
    }

    @Override
    public Map<String, Object> restorePackageGrantCoupons(String userId, String orderNo) {
        return Map.of(
                "orderNo", orderNo,
                "couponNos", List.of(),
                "crmRestoredCount", 0,
                "promotionRestoredCount", 0
        );
    }

    private String operationKey(String userId, String idempotencyKey) {
        return userId + ":" + idempotencyKey;
    }

    private PromotionCouponAssetRecord toAssetRecord(MemberCoupon coupon) {
        PromotionCouponAssetRecord record = new PromotionCouponAssetRecord();
        record.setCouponNo(coupon.getCouponNo());
        record.setTemplateNo(coupon.getTemplateNo());
        record.setCouponName(coupon.getCouponName());
        record.setUserId(coupon.getUserId());
        record.setSceneType(coupon.getSceneType().name());
        record.setCouponType("AMOUNT");
        record.setThresholdAmountCent(coupon.getThresholdAmountCent());
        record.setDiscountAmountCent(coupon.getDiscountAmountCent());
        record.setMutualGroupCode(coupon.getMutualGroupCode());
        record.setStackable(coupon.isStackable());
        record.setHolidayAvailable(coupon.isHolidayAvailable());
        record.setValidStartAt(OffsetDateTime.now().minusDays(1));
        record.setValidEndAt(coupon.getValidEndAt());
        record.setCouponStatus(coupon.getStatus().name());
        record.setIssuedAt(OffsetDateTime.now());
        return record;
    }
}
