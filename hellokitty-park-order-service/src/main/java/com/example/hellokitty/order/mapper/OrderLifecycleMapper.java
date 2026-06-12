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

    OrderRow findOrderForUpdate(@Param("orderNo") String orderNo);

    List<String> findUserOrderNos(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("limit") int limit
    );

    List<OrderItemRow> findOrderItems(@Param("orderNo") String orderNo);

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

    record OrderRow(
            String orderNo,
            String userId,
            String sceneType,
            String orderStatus,
            String paymentChannel,
            String channel,
            long originalAmountCent,
            long freightAmountCent,
            long discountAmountCent,
            long freightDiscountCent,
            long payableAmountCent,
            String quoteSnapshotNo,
            String promotionSnapshotNo,
            String payNo,
            String fulfillmentStatus,
            String refundStatus,
            String contactName,
            String contactPhone,
            String remark,
            String contextPayload,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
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
}
