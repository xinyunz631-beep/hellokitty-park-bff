package com.example.hellokitty.order.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 统一订单生命周期 Mapper。
 */
@Mapper
public interface OrderLifecycleMapper {

    int insertOrder(
            @Param("orderNo") String orderNo,
            @Param("userId") String userId,
            @Param("platform") String platform,
            @Param("appId") String appId,
            @Param("externalUserId") String externalUserId,
            @Param("sceneType") String sceneType,
            @Param("orderStatus") String orderStatus,
            @Param("paymentChannel") String paymentChannel,
            @Param("channel") String channel,
            @Param("memberLevel") String memberLevel,
            @Param("originalAmountCent") long originalAmountCent,
            @Param("freightAmountCent") long freightAmountCent,
            @Param("discountAmountCent") long discountAmountCent,
            @Param("freightDiscountCent") long freightDiscountCent,
            @Param("payableAmountCent") long payableAmountCent,
            @Param("quoteSnapshotNo") String quoteSnapshotNo,
            @Param("promotionSnapshotNo") String promotionSnapshotNo,
            @Param("selectedCouponNos") String selectedCouponNos,
            @Param("contextPayload") String contextPayload,
            @Param("contactName") String contactName,
            @Param("contactPhone") String contactPhone,
            @Param("remark") String remark
    );

    int insertOrderItem(
            @Param("orderNo") String orderNo,
            @Param("lineNo") String lineNo,
            @Param("itemId") String itemId,
            @Param("itemType") String itemType,
            @Param("itemName") String itemName,
            @Param("categoryId") String categoryId,
            @Param("brandId") String brandId,
            @Param("unitPriceCent") long unitPriceCent,
            @Param("quantity") int quantity,
            @Param("amountCent") long amountCent,
            @Param("attributes") String attributes
    );

    OrderRow findOrder(@Param("userId") String userId, @Param("orderNo") String orderNo);

    OrderRow findOrderByOrderNo(@Param("orderNo") String orderNo);

    OrderRow findScopedOrder(
            @Param("userId") String userId,
            @Param("memberNo") String memberNo,
            @Param("phone") String phone,
            @Param("idCard") String idCard,
            @Param("includeNonMemberOrders") boolean includeNonMemberOrders,
            @Param("orderNo") String orderNo
    );

    OrderRow findOrderForUpdate(@Param("orderNo") String orderNo);

    OrderRow findLinkedChildOrder(
            @Param("sourceOrderNo") String sourceOrderNo,
            @Param("sceneType") String sceneType
    );

    OrderRow findLinkedChildOrderForUpdate(
            @Param("sourceOrderNo") String sourceOrderNo,
            @Param("sceneType") String sceneType
    );

    String findMemberCertificateNo(
            @Param("externalUserId") String externalUserId,
            @Param("phone") String phone
    );

    String findMemberNo(
            @Param("externalUserId") String externalUserId,
            @Param("phone") String phone
    );

    List<String> findUserOrderNos(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countScopedUserOrders(
            @Param("userId") String userId,
            @Param("memberNo") String memberNo,
            @Param("phone") String phone,
            @Param("idCard") String idCard,
            @Param("includeNonMemberOrders") boolean includeNonMemberOrders,
            @Param("sceneType") String sceneType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<String> findScopedUserOrderNos(
            @Param("userId") String userId,
            @Param("memberNo") String memberNo,
            @Param("phone") String phone,
            @Param("idCard") String idCard,
            @Param("includeNonMemberOrders") boolean includeNonMemberOrders,
            @Param("sceneType") String sceneType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countScopedUserOrdersByStatus(
            @Param("userId") String userId,
            @Param("memberNo") String memberNo,
            @Param("phone") String phone,
            @Param("idCard") String idCard,
            @Param("includeNonMemberOrders") boolean includeNonMemberOrders,
            @Param("sceneType") String sceneType,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<String> findScopedUserOrderNosByStatus(
            @Param("userId") String userId,
            @Param("memberNo") String memberNo,
            @Param("phone") String phone,
            @Param("idCard") String idCard,
            @Param("includeNonMemberOrders") boolean includeNonMemberOrders,
            @Param("sceneType") String sceneType,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<OrderAggregateCountRow> aggregateScopedOrderCounts(
            @Param("userId") String userId,
            @Param("memberNo") String memberNo,
            @Param("phone") String phone,
            @Param("idCard") String idCard,
            @Param("includeNonMemberOrders") boolean includeNonMemberOrders,
            @Param("sceneType") String sceneType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<String> findAutoRefundableTicketOrderNos(
            @Param("visitDate") LocalDate visitDate,
            @Param("limit") int limit
    );

    List<String> findZhiyoubaoStatusSyncCandidateOrderNos(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("limit") int limit
    );

    long countUserOrders(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    OrderStatusCountsRow countUserOrderStatusSummary(@Param("userId") String userId);

    AuxiliaryStatusRow findLatestAftersaleStatus(@Param("orderNo") String orderNo);

    AftersaleApplicationRow findLatestRefundApplication(@Param("orderNo") String orderNo);

    AftersaleApplicationRow findAftersaleApplication(@Param("recordId") String recordId);

    AuxiliaryStatusRow findLatestLogisticsStatus(@Param("orderNo") String orderNo);

    LogisticsDetailRow findLatestLogisticsDetail(@Param("orderNo") String orderNo);

    AuxiliaryStatusRow findLatestReviewStatus(@Param("orderNo") String orderNo);

    List<OrderItemRow> findOrderItems(@Param("orderNo") String orderNo);

    boolean isFullyReturnedZhiyoubaoOrderAwaitingMoney(@Param("orderNo") String orderNo);

    int updatePaymentStarted(
            @Param("orderNo") String orderNo,
            @Param("userId") String userId,
            @Param("payNo") String payNo,
            @Param("paymentChannel") String paymentChannel,
            @Param("amountCent") long amountCent
    );

    int updatePaid(
            @Param("orderNo") String orderNo,
            @Param("payNo") String payNo,
            @Param("paymentChannel") String paymentChannel,
            @Param("paidAt") OffsetDateTime paidAt
    );

    int updateStatus(
            @Param("orderNo") String orderNo,
            @Param("fromStatuses") List<String> fromStatuses,
            @Param("toStatus") String toStatus,
            @Param("fulfillmentStatus") String fulfillmentStatus,
            @Param("refundStatus") String refundStatus,
            @Param("canceledAt") OffsetDateTime canceledAt
    );

    int insertStatusEvent(
            @Param("orderNo") String orderNo,
            @Param("eventType") String eventType,
            @Param("fromStatus") String fromStatus,
            @Param("toStatus") String toStatus,
            @Param("operatorType") String operatorType,
            @Param("operatorId") String operatorId,
            @Param("eventPayload") String eventPayload
    );

    int insertAftersaleApplication(
            @Param("recordId") String recordId,
            @Param("orderNo") String orderNo,
            @Param("businessType") String businessType,
            @Param("aftersaleType") String aftersaleType,
            @Param("aftersaleStatus") String aftersaleStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int completePendingRefundAftersales(
            @Param("orderNo") String orderNo,
            @Param("now") OffsetDateTime now
    );

    int updateAftersaleApplication(
            @Param("recordId") String recordId,
            @Param("aftersaleStatus") String aftersaleStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int insertInventoryLock(
            @Param("lockNo") String lockNo,
            @Param("orderNo") String orderNo,
            @Param("lineNo") String lineNo,
            @Param("sceneType") String sceneType,
            @Param("itemId") String itemId,
            @Param("skuId") String skuId,
            @Param("inventoryKey") String inventoryKey,
            @Param("inventoryDate") LocalDate inventoryDate,
            @Param("quantity") int quantity
    );

    int updateInventoryLocks(
            @Param("orderNo") String orderNo,
            @Param("fromStatuses") List<String> fromStatuses,
            @Param("toStatus") String toStatus,
            @Param("reason") String reason
    );

    int insertFulfillment(
            @Param("fulfillmentNo") String fulfillmentNo,
            @Param("orderNo") String orderNo,
            @Param("lineNo") String lineNo,
            @Param("sceneType") String sceneType,
            @Param("fulfillmentType") String fulfillmentType,
            @Param("fulfillmentStatus") String fulfillmentStatus,
            @Param("vendor") String vendor,
            @Param("vendorOrderNo") String vendorOrderNo,
            @Param("voucherCode") String voucherCode,
            @Param("voucherPayload") String voucherPayload,
            @Param("errorMessage") String errorMessage
    );

    int insertTicketInstance(
            @Param("ticketNo") String ticketNo,
            @Param("orderNo") String orderNo,
            @Param("orderItemId") String orderItemId,
            @Param("productId") String productId,
            @Param("productCode") String productCode,
            @Param("productName") String productName,
            @Param("skuId") String skuId,
            @Param("skuName") String skuName,
            @Param("memberNo") String memberNo,
            @Param("memberNameMasked") String memberNameMasked,
            @Param("holderNameMasked") String holderNameMasked,
            @Param("holderMobileMasked") String holderMobileMasked,
            @Param("holderIdCardMasked") String holderIdCardMasked,
            @Param("travelerSnapshot") String travelerSnapshot,
            @Param("visitDate") LocalDate visitDate,
            @Param("validStartAt") OffsetDateTime validStartAt,
            @Param("validEndAt") OffsetDateTime validEndAt,
            @Param("status") String status,
            @Param("qrCodePayload") String qrCodePayload,
            @Param("totalUseTimes") int totalUseTimes,
            @Param("remainingUseTimes") int remainingUseTimes,
            @Param("usedTimes") int usedTimes,
            @Param("refundStatus") String refundStatus,
            @Param("channel") String channel,
            @Param("verifyPoint") String verifyPoint,
            @Param("issuedAt") OffsetDateTime issuedAt,
            @Param("extraPayload") String extraPayload,
            @Param("operator") String operator
    );

    int updateFulfillment(
            @Param("fulfillmentNo") String fulfillmentNo,
            @Param("fulfillmentStatus") String fulfillmentStatus,
            @Param("vendorOrderNo") String vendorOrderNo,
            @Param("voucherCode") String voucherCode,
            @Param("voucherPayload") String voucherPayload,
            @Param("errorMessage") String errorMessage
    );

    List<FulfillmentRow> findFulfillments(
            @Param("orderNo") String orderNo,
            @Param("sceneType") String sceneType,
            @Param("vendor") String vendor
    );

    List<AnnualCardAssetRow> findAnnualCardsByOrder(@Param("orderNo") String orderNo);

    RefundRow findLatestRefund(@Param("orderNo") String orderNo);

    Long sumSuccessfulRefundAmountCent(@Param("orderNo") String orderNo);

    List<String> findSuccessfulRefundLineNos(@Param("orderNo") String orderNo);

    RefundRow findRefundByNo(@Param("refundNo") String refundNo);

    StatusEventRow findLatestRelevantStatusEvent(@Param("orderNo") String orderNo);

    FulfillmentRow findTicketFulfillmentForCallback(
            @Param("orderCode") String orderCode,
            @Param("subOrderCode") String subOrderCode,
            @Param("ticketCode") String ticketCode
    );

    int updateFulfillmentFromCallback(
            @Param("fulfillmentNo") String fulfillmentNo,
            @Param("fulfillmentStatus") String fulfillmentStatus,
            @Param("voucherCode") String voucherCode,
            @Param("voucherPayload") String voucherPayload,
            @Param("errorMessage") String errorMessage
    );

    List<TicketInstanceRow> findTicketInstancesByOrderNo(@Param("orderNo") String orderNo);

    TicketInstanceRow findTicketInstanceByTicketNo(@Param("ticketNo") String ticketNo);

    int updateTicketInstanceState(
            @Param("ticketNo") String ticketNo,
            @Param("status") String status,
            @Param("remainingUseTimes") int remainingUseTimes,
            @Param("usedTimes") int usedTimes,
            @Param("refundStatus") String refundStatus,
            @Param("verifyPoint") String verifyPoint,
            @Param("lastVerifiedAt") OffsetDateTime lastVerifiedAt,
            @Param("extraPayload") String extraPayload,
            @Param("operator") String operator,
            @Param("updatedAt") OffsetDateTime updatedAt
    );

    int updateTicketInstanceRefunded(
            @Param("ticketNo") String ticketNo,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateTicketInstanceVoided(
            @Param("ticketNo") String ticketNo,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int restoreTicketInstanceAfterRefundReject(
            @Param("ticketNo") String ticketNo,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int insertTicketInstanceOperationLog(
            @Param("logId") String logId,
            @Param("ticketNo") String ticketNo,
            @Param("orderNo") String orderNo,
            @Param("operationType") String operationType,
            @Param("operationStatus") String operationStatus,
            @Param("operatorType") String operatorType,
            @Param("operatorName") String operatorName,
            @Param("verifyPoint") String verifyPoint,
            @Param("beforeStatus") String beforeStatus,
            @Param("afterStatus") String afterStatus,
            @Param("reason") String reason,
            @Param("remark") String remark,
            @Param("requestSnapshot") String requestSnapshot,
            @Param("responseSnapshot") String responseSnapshot,
            @Param("operatedAt") OffsetDateTime operatedAt
    );

    int upsertAnnualCardAsset(
            @Param("cardId") String cardId,
            @Param("cardNo") String cardNo,
            @Param("memberNo") String memberNo,
            @Param("userId") String userId,
            @Param("externalUserId") String externalUserId,
            @Param("productCode") String productCode,
            @Param("productName") String productName,
            @Param("skuId") String skuId,
            @Param("skuName") String skuName,
            @Param("holderName") String holderName,
            @Param("holderMobile") String holderMobile,
            @Param("holderIdCard") String holderIdCard,
            @Param("holderIdCardMasked") String holderIdCardMasked,
            @Param("orderNo") String orderNo,
            @Param("orderItemNo") String orderItemNo,
            @Param("entryMethods") String entryMethods,
            @Param("usageInstructionHtml") String usageInstructionHtml,
            @Param("cardRuleSnapshot") String cardRuleSnapshot,
            @Param("sourceOrderSnapshot") String sourceOrderSnapshot,
            @Param("memberSnapshot") String memberSnapshot,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateAnnualCardsRefunded(
            @Param("orderNo") String orderNo,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int failAnnualCardAssetFulfillments(
            @Param("orderNo") String orderNo,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int insertRefund(
            @Param("refundNo") String refundNo,
            @Param("orderNo") String orderNo,
            @Param("payNo") String payNo,
            @Param("sceneType") String sceneType,
            @Param("refundAmountCent") long refundAmountCent,
            @Param("refundStatus") String refundStatus,
            @Param("reason") String reason,
            @Param("lineNos") String lineNos,
            @Param("thirdpartyPayload") String thirdpartyPayload
    );

    int updateRefund(
            @Param("refundNo") String refundNo,
            @Param("refundStatus") String refundStatus,
            @Param("payRefundNo") String payRefundNo,
            @Param("thirdpartyPayload") String thirdpartyPayload,
            @Param("errorMessage") String errorMessage
    );

    int insertThirdPartyCompensation(
            @Param("compensationNo") String compensationNo,
            @Param("orderNo") String orderNo,
            @Param("sceneType") String sceneType,
            @Param("vendor") String vendor,
            @Param("operation") String operation,
            @Param("businessNo") String businessNo,
            @Param("requestPayload") String requestPayload,
            @Param("responsePayload") String responsePayload,
            @Param("errorMessage") String errorMessage,
            @Param("nextRetryAt") OffsetDateTime nextRetryAt
    );

    int updateOrderPackageLink(
            @Param("orderNo") String orderNo,
            @Param("parentOrderNo") String parentOrderNo,
            @Param("orderType") String orderType
    );

    List<OrderRow> findChildOrders(@Param("parentOrderNo") String parentOrderNo);

    int insertPackageFulfillment(
            @Param("parentOrderNo") String parentOrderNo,
            @Param("childOrderNo") String childOrderNo,
            @Param("itemNo") String itemNo,
            @Param("itemType") String itemType,
            @Param("itemName") String itemName,
            @Param("quantity") int quantity,
            @Param("fulfillmentType") String fulfillmentType,
            @Param("verifySource") String verifySource,
            @Param("status") String status,
            @Param("couponNo") String couponNo,
            @Param("payload") String payload
    );

    List<PackageFulfillmentRow> findPackageFulfillments(@Param("parentOrderNo") String parentOrderNo);

    List<PackageFulfillmentRow> findPackageFulfillmentsByCouponNos(@Param("couponNos") List<String> couponNos);

    List<CouponStatusRow> findCouponStatuses(@Param("couponNos") List<String> couponNos);

    int markPackageFulfillmentUsed(
            @Param("parentOrderNo") String parentOrderNo,
            @Param("itemNo") String itemNo,
            @Param("usedQuantity") int usedQuantity,
            @Param("status") String status
    );

    int updatePackageFulfillmentPayload(
            @Param("parentOrderNo") String parentOrderNo,
            @Param("itemNo") String itemNo,
            @Param("couponNo") String couponNo,
            @Param("payload") String payload
    );

    record OrderRow(
            String orderNo,
            String userId,
            String platform,
            String appId,
            String externalUserId,
            String sceneType,
            String orderStatus,
            String paymentChannel,
            String channel,
            String memberLevel,
            long originalAmountCent,
            long freightAmountCent,
            long discountAmountCent,
            long freightDiscountCent,
            long payableAmountCent,
            String quoteSnapshotNo,
            String promotionSnapshotNo,
            String selectedCouponNos,
            String payNo,
            String fulfillmentStatus,
            String refundStatus,
            String contactName,
            String contactPhone,
            String remark,
            String contextPayload,
            OffsetDateTime paidAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            String parentOrderNo,
            String orderType
    ) {
        public OrderRow(
                String orderNo,
                String userId,
                String platform,
                String appId,
                String externalUserId,
                String sceneType,
                String orderStatus,
                String paymentChannel,
                String channel,
                String memberLevel,
                long originalAmountCent,
                long freightAmountCent,
                long discountAmountCent,
                long freightDiscountCent,
                long payableAmountCent,
                String quoteSnapshotNo,
                String promotionSnapshotNo,
                String selectedCouponNos,
                String payNo,
                String fulfillmentStatus,
                String refundStatus,
                String contactName,
                String contactPhone,
                String remark,
                String contextPayload,
                OffsetDateTime paidAt,
                OffsetDateTime createdAt,
                OffsetDateTime updatedAt
        ) {
            this(
                    orderNo, userId, platform, appId, externalUserId, sceneType, orderStatus, paymentChannel, channel,
                    memberLevel, originalAmountCent, freightAmountCent, discountAmountCent, freightDiscountCent,
                    payableAmountCent, quoteSnapshotNo, promotionSnapshotNo, selectedCouponNos, payNo, fulfillmentStatus,
                    refundStatus, contactName, contactPhone, remark, contextPayload, paidAt, createdAt, updatedAt,
                    null, null
            );
        }
    }

    record OrderItemRow(
            String lineNo,
            String itemId,
            String itemType,
            String itemName,
            String categoryId,
            String brandId,
            long unitPriceCent,
            int quantity,
            long amountCent,
            String attributes
    ) {
    }

    record FulfillmentRow(
            String fulfillmentNo,
            String orderNo,
            String lineNo,
            String sceneType,
            String fulfillmentType,
            String fulfillmentStatus,
            String vendor,
            String vendorOrderNo,
            String voucherCode,
            String voucherPayload,
            String errorMessage
    ) {
    }

    record AnnualCardAssetRow(
            String cardId,
            String cardNo,
            String orderNo,
            String orderItemNo,
            String productCode,
            String productName,
            String skuId,
            String skuName,
            String status,
            String holderName,
            String holderMobile,
            String holderIdCard,
            String holderIdCardMasked,
            OffsetDateTime validFrom,
            OffsetDateTime validTo,
            OffsetDateTime activatedAt,
            String entryMethods,
            String usageInstructionHtml
    ) {
    }

    record RefundRow(
            String refundNo,
            String refundStatus,
            long refundAmountCent,
            String reason,
            String errorMessage,
            String thirdpartyPayload
    ) {
    }

    record StatusEventRow(
            String eventType,
            String eventPayload,
            OffsetDateTime createdAt
    ) {
    }

    record TicketInstanceRow(
            String ticketNo,
            String orderNo,
            String productName,
            String status,
            int totalUseTimes,
            int remainingUseTimes,
            int usedTimes,
            String refundStatus
    ) {
    }

    record OrderStatusCountsRow(
            long pendingPayCount,
            long pendingReceiveCount,
            long pendingReviewCount,
            long aftersaleCount
    ) {
    }

    record OrderAggregateCountRow(
            String sceneType,
            String orderStatus,
            String tabKey,
            long count
    ) {
    }

    record AuxiliaryStatusRow(
            String status,
            OffsetDateTime updatedAt
    ) {
    }

    record AftersaleApplicationRow(
            String recordId,
            String aftersaleStatus,
            String payload,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record LogisticsDetailRow(
            String status,
            String statusText,
            String trackingNumber,
            String payload,
            OffsetDateTime updatedAt
    ) {
    }

    record PackageFulfillmentRow(
            String parentOrderNo,
            String childOrderNo,
            String itemNo,
            String itemType,
            String itemName,
            int quantity,
            int usedQuantity,
            String fulfillmentType,
            String verifySource,
            String status,
            String couponNo,
            String payload
    ) {
    }

    record CouponStatusRow(
            String couponNo,
            String couponStatus
    ) {
    }
}
