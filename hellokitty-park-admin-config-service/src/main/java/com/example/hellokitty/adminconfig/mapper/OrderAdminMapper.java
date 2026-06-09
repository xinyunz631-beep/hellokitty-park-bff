package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台订单中心 Mapper。
 */
@Mapper
public interface OrderAdminMapper {

    long countOrders(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("orderStatus") String orderStatus,
            @Param("channel") String channel
    );

    List<OrderRow> findOrders(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("orderStatus") String orderStatus,
            @Param("channel") String channel,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    OrderRow findOrderByIdentity(@Param("identity") String identity);

    List<OrderItemRow> findOrderItems(@Param("orderNo") String orderNo);

    long countAftersales(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("aftersaleType") String aftersaleType,
            @Param("aftersaleStatus") String aftersaleStatus
    );

    List<AftersaleRow> findAftersales(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("aftersaleType") String aftersaleType,
            @Param("aftersaleStatus") String aftersaleStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    AftersaleRow findAftersaleByIdentity(@Param("identity") String identity);

    int updateAftersale(
            @Param("recordId") String recordId,
            @Param("aftersaleStatus") String aftersaleStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countLogistics(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("statusText") String statusText,
            @Param("logisticsStatus") String logisticsStatus
    );

    List<LogisticsRow> findLogistics(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("statusText") String statusText,
            @Param("logisticsStatus") String logisticsStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    LogisticsRow findLogisticsByIdentity(@Param("identity") String identity);

    int updateLogistics(
            @Param("logisticsId") String logisticsId,
            @Param("logisticsStatus") String logisticsStatus,
            @Param("statusText") String statusText,
            @Param("trackingNumber") String trackingNumber,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countReviews(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus
    );

    List<ReviewRow> findReviews(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    ReviewRow findReviewByIdentity(@Param("identity") String identity);

    int updateReview(
            @Param("reviewId") String reviewId,
            @Param("reviewStatus") String reviewStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    AnalyticsSummaryRow analyticsSummary();

    record OrderRow(
            String id,
            String orderNo,
            String userId,
            String sceneType,
            String businessType,
            String orderStatus,
            String frontendOrderStatus,
            String paymentStatus,
            String fulfillmentStatus,
            String paymentChannel,
            String payNo,
            String refundStatus,
            long refundAmountCent,
            String refundNo,
            String payRefundNo,
            String channel,
            String frontendChannel,
            long originalAmountCent,
            long freightAmountCent,
            long discountAmountCent,
            long freightDiscountCent,
            long payableAmountCent,
            String quoteSnapshotNo,
            String promotionSnapshotNo,
            String selectedCouponNos,
            String contextPayload,
            String contactName,
            String contactPhone,
            String remark,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            OffsetDateTime paidAt,
            OffsetDateTime canceledAt
    ) {
    }

    record OrderItemRow(
            String id,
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

    record AftersaleRow(
            String recordId,
            String orderNo,
            String businessType,
            String aftersaleType,
            String aftersaleStatus,
            String payload,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record LogisticsRow(
            String logisticsId,
            String orderNo,
            String businessType,
            String logisticsStatus,
            String statusText,
            String payload,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record ReviewRow(
            String reviewId,
            String orderNo,
            String itemId,
            String businessType,
            String reviewStatus,
            String payload,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record AnalyticsSummaryRow(
            long totalOrders,
            long paidOrders,
            long pendingPaymentOrders,
            long ticketOrders,
            long mallOrders,
            long diningOrders,
            long paidAmountCent,
            long pendingAftersales,
            long pendingLogistics,
            long pendingReviews
    ) {
    }
}
