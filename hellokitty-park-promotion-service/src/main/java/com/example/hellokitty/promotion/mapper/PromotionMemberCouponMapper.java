package com.example.hellokitty.promotion.mapper;

import com.example.hellokitty.promotion.repository.model.PromotionCouponRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponClaimOperationRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponTemplateRecord;
import com.example.hellokitty.promotion.repository.model.PromotionRefundReturnOperationRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 用户优惠券 MyBatis 查询和状态更新。
 */
@Mapper
public interface PromotionMemberCouponMapper {

    /**
     * 查询用户可用优惠券。
     */
    List<PromotionCouponRecord> selectAvailableCoupons(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("orderAmountCent") long orderAmountCent,
            @Param("bizTime") OffsetDateTime bizTime,
            @Param("holidayMode") boolean holidayMode,
            @Param("targetIds") List<String> targetIds
    );

    /**
     * 查询当前用户仍停留在 CRM、但未桥接到 promotion_member_coupon 的券实例。
     */
    List<PromotionCouponAssetRecord> selectMissingCrmCouponsForUser(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType
    );

    /**
     * 按小程序外部身份查询会员编号。
     */
    String selectMemberNoByExternalUserId(@Param("userId") String userId);

    /**
     * 查询用户券资产。
     */
    List<PromotionCouponAssetRecord> selectMemberCoupons(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("status") String status,
            @Param("bizTime") OffsetDateTime bizTime
    );

    /**
     * 查询单张用户券资产。
     */
    PromotionCouponAssetRecord selectMemberCoupon(
            @Param("userId") String userId,
            @Param("couponNo") String couponNo,
            @Param("bizTime") OffsetDateTime bizTime
    );

    /**
     * 按 CRM 券实例数据回填 promotion_member_coupon。
     */
    int upsertMemberCouponFromCrm(PromotionCouponAssetRecord coupon);

    /**
     * 查询当前可领取券模板。
     */
    List<PromotionCouponTemplateRecord> selectClaimableTemplates(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("bizTime") OffsetDateTime bizTime
    );

    /**
     * 锁定可领取券模板。
     */
    PromotionCouponTemplateRecord selectClaimableTemplateForUpdate(
            @Param("userId") String userId,
            @Param("templateNo") String templateNo,
            @Param("bizTime") OffsetDateTime bizTime
    );

    /**
     * 锁定兑换码对应的可领取券模板。
     */
    PromotionCouponTemplateRecord selectExchangeTemplateForUpdate(
            @Param("userId") String userId,
            @Param("exchangeCode") String exchangeCode,
            @Param("bizTime") OffsetDateTime bizTime
    );

    PromotionCouponTemplateRecord selectTemplateForPackageGrant(@Param("templateNo") String templateNo);

    /**
     * 增加模板已发券库存。
     */
    int increaseIssuedStock(@Param("templateNo") String templateNo);

    /**
     * 插入用户券实例。
     */
    int insertMemberCoupon(
            @Param("couponNo") String couponNo,
            @Param("templateNo") String templateNo,
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("issuedAt") OffsetDateTime issuedAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("source") String source,
            @Param("sourceName") String sourceName
    );

    /**
     * 同步写入 CRM 券实例，承接小程序直领/兑换产生的会员券事实。
     */
    int insertCrmCouponInstance(
            @Param("couponNo") String couponNo,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("memberNo") String memberNo,
            @Param("templateNo") String templateNo,
            @Param("templateName") String templateName,
            @Param("sceneType") String sceneType,
            @Param("issuedAt") OffsetDateTime issuedAt,
            @Param("validStartAt") OffsetDateTime validStartAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("source") String source,
            @Param("sourceName") String sourceName,
            @Param("activityId") String activityId,
            @Param("activityName") String activityName,
            @Param("giftId") String giftId,
            @Param("giftObjectId") String giftObjectId,
            @Param("batchId") String batchId,
            @Param("operationName") String operationName
    );

    /**
     * 累加领券活动的领取计数，保证后台活动统计可回读真实领取结果。
     */
    int increaseClaimActivityClaimedCount(
            @Param("activityId") String activityId,
            @Param("claimCount") int claimCount
    );

    /**
     * 标记兑换码已使用。
     */
    int markExchangeCodeUsed(
            @Param("exchangeCode") String exchangeCode,
            @Param("userId") String userId,
            @Param("couponNo") String couponNo
    );

    /**
     * 锁定优惠券。
     */
    int lockCoupon(
            @Param("couponNo") String couponNo,
            @Param("promotionSnapshotNo") String promotionSnapshotNo,
            @Param("orderNo") String orderNo
    );

    /**
     * 核销优惠券。
     */
    int useCoupon(@Param("couponNo") String couponNo, @Param("orderNo") String orderNo);

    /**
     * 将单张 promotion 券状态同步到 CRM 券实例。
     */
    int syncCrmCouponState(@Param("couponNo") String couponNo);

    /**
     * 将多张 promotion 券状态同步到 CRM 券实例。
     */
    int syncCrmCouponStates(@Param("couponNos") List<String> couponNos);

    /**
     * 增加券模板核销数量。
     */
    int increaseTemplateUsedStockByCouponNo(@Param("couponNo") String couponNo);

    /**
     * 释放优惠券。
     */
    int releaseCoupon(@Param("couponNo") String couponNo);

    /**
     * 查询订单下当前用户已核销券。
     */
    List<PromotionCouponAssetRecord> selectUsedCouponsForRefund(
            @Param("userId") String userId,
            @Param("orderNo") String orderNo,
            @Param("bizTime") OffsetDateTime bizTime
    );

    /**
     * 退款后退回已核销券。
     */
    int refundReturnCoupons(
            @Param("userId") String userId,
            @Param("orderNo") String orderNo,
            @Param("couponNos") java.util.List<String> couponNos
    );

    /**
     * 退款后仅更新返还处理状态。
     */
    int markRefundReturnStatus(
            @Param("userId") String userId,
            @Param("orderNo") String orderNo,
            @Param("couponNos") java.util.List<String> couponNos,
            @Param("refundReturnStatus") String refundReturnStatus
    );

    /**
     * 查询领券幂等记录。
     */
    PromotionCouponClaimOperationRecord selectCouponClaimOperation(
            @Param("userId") String userId,
            @Param("idempotencyKey") String idempotencyKey
    );

    /**
     * 创建领券幂等占位记录。
     */
    int insertCouponClaimOperation(
            @Param("userId") String userId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("templateNo") String templateNo,
            @Param("activityId") String activityId,
            @Param("requestHash") String requestHash
    );

    /**
     * 完成领券幂等记录。
     */
    int completeCouponClaimOperation(
            @Param("userId") String userId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("couponNo") String couponNo,
            @Param("responsePayload") String responsePayload,
            @Param("operatedAt") OffsetDateTime operatedAt
    );

    /**
     * 查询退款退券幂等记录。
     */
    PromotionRefundReturnOperationRecord selectRefundReturnOperation(
            @Param("userId") String userId,
            @Param("idempotencyKey") String idempotencyKey
    );

    /**
     * 按订单号查询退款退券操作记录。
     */
    List<PromotionRefundReturnOperationRecord> selectRefundReturnOperationsByOrderNo(
            @Param("userId") String userId,
            @Param("orderNo") String orderNo
    );

    /**
     * 创建退款退券幂等占位记录。
     */
    int insertRefundReturnOperation(
            @Param("userId") String userId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("orderNo") String orderNo,
            @Param("refundNo") String refundNo,
            @Param("requestCouponNos") String requestCouponNos
    );

    /**
     * 完成退款退券幂等记录。
     */
    int completeRefundReturnOperation(
            @Param("userId") String userId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("returnedCount") int returnedCount,
            @Param("returnedCouponNos") String returnedCouponNos,
            @Param("pendingReviewCount") int pendingReviewCount,
            @Param("pendingReviewCouponNos") String pendingReviewCouponNos,
            @Param("notReturnedCount") int notReturnedCount,
            @Param("notReturnedCouponNos") String notReturnedCouponNos,
            @Param("operatedAt") OffsetDateTime operatedAt
    );

    /**
     * 减少券模板核销数量。
     */
    int decreaseTemplateUsedStock(
            @Param("templateNo") String templateNo,
            @Param("count") long count
    );

    /**
     * 按套餐订单号作废尚未使用的套餐发放券（promotion 侧）。
     */
    int voidPackageGrantCoupons(
            @Param("orderNo") String orderNo,
            @Param("userId") String userId,
            @Param("couponNos") List<String> couponNos
    );

    /**
     * 按套餐订单号作废尚未使用的套餐发放券（CRM 侧）。
     */
    int voidPackageGrantCrmCoupons(
            @Param("orderNo") String orderNo,
            @Param("userId") String userId,
            @Param("couponNos") List<String> couponNos
    );

    /**
     * 恢复驳回退款时被作废的套餐发放券（promotion 侧）。
     */
    int restorePackageGrantCoupons(
            @Param("orderNo") String orderNo,
            @Param("userId") String userId,
            @Param("couponNos") List<String> couponNos
    );

    /**
     * 恢复驳回退款时被作废的套餐发放券（CRM 侧）。
     */
    int restorePackageGrantCrmCoupons(
            @Param("orderNo") String orderNo,
            @Param("userId") String userId,
            @Param("couponNos") List<String> couponNos
    );

    /**
     * 查询订单关联的套餐发放券号，便于日志与回写。
     */
    List<String> selectPackageGrantCouponNos(
            @Param("orderNo") String orderNo,
            @Param("userId") String userId
    );
}
