package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponClaimOperationRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponTemplateRecord;
import com.example.hellokitty.promotion.repository.model.PromotionRefundReturnOperationRecord;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 促销数据读取与优惠券状态写入仓库。
 */
public interface PromotionDataRepository {

    /**
     * 查询当前可参与试算的自动促销活动。
     */
    List<PromotionActivity> findActivities(PromotionSceneType sceneType, OffsetDateTime bizTime, boolean holidayMode);

    /**
     * 查询用户当前可用的优惠券。
     */
    List<MemberCoupon> findCoupons(
            String userId,
            PromotionSceneType sceneType,
            long orderAmountCent,
            OffsetDateTime bizTime,
            boolean holidayMode,
            List<String> targetIds
    );

    /**
     * 把当前用户缺失在 promotion_member_coupon 的历史 CRM 券实例回填到 promotion 侧。
     */
    int backfillMemberCoupons(String userId, PromotionSceneType sceneType);

    /**
     * 查询用户券资产。
     */
    List<PromotionCouponAssetRecord> findMemberCoupons(
            String userId,
            PromotionSceneType sceneType,
            CouponStatus status,
            OffsetDateTime bizTime
    );

    /**
     * 查询单张用户券资产。
     */
    PromotionCouponAssetRecord findMemberCoupon(String userId, String couponNo, OffsetDateTime bizTime);

    /**
     * 查询当前可领取券模板。
     */
    List<PromotionCouponTemplateRecord> findClaimableTemplates(
            String userId,
            PromotionSceneType sceneType,
            OffsetDateTime bizTime
    );

    /**
     * 锁定可领取券模板。
     */
    PromotionCouponTemplateRecord lockClaimableTemplate(String userId, String templateNo, OffsetDateTime bizTime);

    /**
     * 锁定套餐发放用券模板，不要求在领券活动窗口内。
     */
    PromotionCouponTemplateRecord lockTemplateForPackageGrant(String templateNo);

    /**
     * 锁定兑换码对应券模板。
     */
    PromotionCouponTemplateRecord lockExchangeTemplate(String userId, String exchangeCode, OffsetDateTime bizTime);

    /**
     * 发放用户券实例（有效期跟随模板或 AFTER_CLAIM 规则）。
     */
    default void issueCoupon(
            String couponNo,
            PromotionCouponTemplateRecord template,
            String userId,
            String source,
            String sourceName,
            String activityId,
            String activityName,
            String giftId,
            String giftObjectId,
            String batchId
    ) {
        issueCoupon(
                couponNo,
                template,
                userId,
                source,
                sourceName,
                activityId,
                activityName,
                giftId,
                giftObjectId,
                batchId,
                null,
                null
        );
    }

    /**
     * 发放用户券实例；可覆盖生效起止（套餐发券按游玩日起、模板截止日期止）。
     */
    void issueCoupon(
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
    );

    /**
     * 标记兑换码已使用。
     */
    void markExchangeCodeUsed(String exchangeCode, String userId, String couponNo);

    /**
     * 查询领券幂等记录。
     */
    PromotionCouponClaimOperationRecord findCouponClaimOperation(String userId, String idempotencyKey);

    /**
     * 创建领券幂等占位。
     */
    boolean createCouponClaimOperation(
            String userId,
            String idempotencyKey,
            String templateNo,
            String activityId,
            String requestHash
    );

    /**
     * 完成领券幂等记录。
     */
    void completeCouponClaimOperation(
            String userId,
            String idempotencyKey,
            String couponNo,
            String responsePayload,
            OffsetDateTime operatedAt
    );

    /**
     * 查询某个业务日期的节假日促销配置。
     */
    Optional<PromotionHolidayInfo> findHoliday(PromotionSceneType sceneType, LocalDate holidayDate);

    /**
     * 锁定优惠券，防止重复下单使用。
     */
    void lockCoupon(String couponNo, String promotionSnapshotNo, String orderNo);

    /**
     * 支付成功后核销优惠券。
     */
    void useCoupon(String couponNo, String orderNo);

    /**
     * 订单取消或支付超时后释放优惠券。
     */
    void releaseCoupon(String couponNo);

    /**
     * 查询订单下当前用户已核销券。
     */
    List<PromotionCouponAssetRecord> findUsedCouponsForRefund(String userId, String orderNo, OffsetDateTime bizTime);

    /**
     * 退款成功后退回已核销券。
     */
    int refundReturnCoupons(String userId, String orderNo, List<String> couponNos);

    /**
     * 退款后仅更新券返还处理状态，不直接回退已核销券。
     */
    int markRefundReturnStatus(String userId, String orderNo, List<String> couponNos, String refundReturnStatus);

    /**
     * 查询退款退券幂等记录。
     */
    PromotionRefundReturnOperationRecord findRefundReturnOperation(String userId, String idempotencyKey);

    /**
     * 按订单查询退款退券操作记录。
     */
    List<PromotionRefundReturnOperationRecord> findRefundReturnOperationsByOrderNo(String userId, String orderNo);

    /**
     * 创建退款退券幂等占位。
     */
    boolean createRefundReturnOperation(
            String userId,
            String idempotencyKey,
            String orderNo,
            String refundNo,
            String requestCouponNos
    );

    /**
     * 完成退款退券幂等记录。
     */
    void completeRefundReturnOperation(
            String userId,
            String idempotencyKey,
            int returnedCount,
            String returnedCouponNos,
            int pendingReviewCount,
            String pendingReviewCouponNos,
            int notReturnedCount,
            String notReturnedCouponNos,
            OffsetDateTime operatedAt
    );

    /**
     * 回退模板核销数量。
     */
    void decreaseTemplateUsedStock(String templateNo, long count);

    /**
     * 套餐整单退款后作废未使用的 PACKAGE_GRANT 券。
     */
    Map<String, Object> voidPackageGrantCoupons(String userId, String orderNo);

    default Map<String, Object> voidPackageGrantCoupons(String userId, String orderNo, List<String> couponNos) {
        return voidPackageGrantCoupons(userId, orderNo);
    }

    Map<String, Object> restorePackageGrantCoupons(String userId, String orderNo);

    default Map<String, Object> restorePackageGrantCoupons(String userId, String orderNo, List<String> couponNos) {
        return restorePackageGrantCoupons(userId, orderNo);
    }
}
