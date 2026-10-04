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
            @Param("productType") String productType,
            @Param("orderStatuses") List<String> orderStatuses,
            @Param("channel") String channel,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("businessTypes") List<String> businessTypes
    );

    List<OrderRow> findOrders(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("productType") String productType,
            @Param("orderStatuses") List<String> orderStatuses,
            @Param("channel") String channel,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset,
            @Param("businessTypes") List<String> businessTypes
    );

    OrderListSummaryRow orderListSummary(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("productType") String productType,
            @Param("orderStatuses") List<String> orderStatuses,
            @Param("channel") String channel,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("businessTypes") List<String> businessTypes
    );

    OrderRow findOrderByIdentity(@Param("identity") String identity);

    List<OrderItemRow> findOrderItems(@Param("orderNo") String orderNo);

    List<PackageFulfillmentRow> findPackageFulfillments(@Param("orderNo") String orderNo);

    TicketFulfillmentHint findTicketFulfillmentHint(@Param("orderNo") String orderNo);

    TicketFulfillmentUsage findTicketFulfillmentUsage(@Param("orderNo") String orderNo);

    int countRefundedFulfillmentsByLine(
            @Param("orderNo") String orderNo,
            @Param("lineNo") String lineNo
    );

    int countOpenFulfillmentsByLine(
            @Param("orderNo") String orderNo,
            @Param("lineNo") String lineNo
    );

    boolean isFullyReturnedZhiyoubaoOrderAwaitingMoney(@Param("orderNo") String orderNo);

    String findOrderAnnualCardIdCard(@Param("orderNo") String orderNo);

    String findOrderMemberIdCard(@Param("orderNo") String orderNo);

    long countAftersales(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("aftersaleType") String aftersaleType,
            @Param("aftersaleStatus") String aftersaleStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<AftersaleRow> findAftersales(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("aftersaleType") String aftersaleType,
            @Param("aftersaleStatus") String aftersaleStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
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
            @Param("logisticsStatus") String logisticsStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<LogisticsRow> findLogistics(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("statusText") String statusText,
            @Param("logisticsStatus") String logisticsStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    LogisticsRow findLogisticsByIdentity(@Param("identity") String identity);

    int insertLogistics(
            @Param("logisticsId") String logisticsId,
            @Param("orderNo") String orderNo,
            @Param("businessType") String businessType,
            @Param("trackingNumber") String trackingNumber,
            @Param("logisticsStatus") String logisticsStatus,
            @Param("statusText") String statusText,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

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
            @Param("reviewStatus") String reviewStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<ReviewRow> findReviews(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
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

    long countMiniProgramReviews(
            @Param("memberNo") String memberNo,
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus
    );

    List<ReviewRow> findMiniProgramReviews(
            @Param("memberNo") String memberNo,
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    ReviewRow findReviewByOrderAndItem(
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("memberNo") String memberNo
    );

    int insertReview(
            @Param("reviewId") String reviewId,
            @Param("orderNo") String orderNo,
            @Param("itemId") String itemId,
            @Param("businessType") String businessType,
            @Param("reviewStatus") String reviewStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    AnalyticsSummaryRow analyticsSummary();

    DashboardSummaryRow dashboardSummary(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<DashboardTrendRow> dashboardOrderTrend(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<DashboardTrendRow> dashboardEntryTrend(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<DashboardDimensionRow> dashboardChannelOrders(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<DashboardDimensionRow> dashboardBusinessRevenue(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<DashboardRankRow> dashboardAttractionRanks(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    WorkbenchSummaryRow workbenchSummary(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("businessType") String businessType,
            @Param("channel") String channel
    );

    List<WorkbenchTodoRow> findWorkbenchTodos(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("businessType") String businessType,
            @Param("channel") String channel,
            @Param("limit") int limit
    );

    List<TimelineEventRow> findOrderTimelineEvents(@Param("orderNo") String orderNo);

    int updateOrderRemark(
            @Param("orderNo") String orderNo,
            @Param("remark") String remark,
            @Param("now") OffsetDateTime now
    );

    int updateOrderSystemRemark(
            @Param("orderNo") String orderNo,
            @Param("systemRemark") String systemRemark,
            @Param("now") OffsetDateTime now
    );

    int insertOrderRemark(
            @Param("remarkId") String remarkId,
            @Param("orderNo") String orderNo,
            @Param("visibility") String visibility,
            @Param("tags") String tags,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateOrderCancelled(
            @Param("orderNo") String orderNo,
            @Param("fromStatuses") List<String> fromStatuses,
            @Param("remark") String remark,
            @Param("now") OffsetDateTime now
    );

    int insertOrderStatusEvent(
            @Param("orderNo") String orderNo,
            @Param("eventType") String eventType,
            @Param("fromStatus") String fromStatus,
            @Param("toStatus") String toStatus,
            @Param("operatorType") String operatorType,
            @Param("operatorId") String operatorId,
            @Param("eventPayload") String eventPayload
    );

    int insertAftersale(
            @Param("recordId") String recordId,
            @Param("orderNo") String orderNo,
            @Param("businessType") String businessType,
            @Param("aftersaleType") String aftersaleType,
            @Param("aftersaleStatus") String aftersaleStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    List<CouponSnapshotRow> findOrderCouponSnapshots(@Param("orderNo") String orderNo);

    List<PaymentEventRow> findOrderPaymentEvents(@Param("orderNo") String orderNo);

    long countOrderRisks(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("riskLevel") String riskLevel,
            @Param("riskStatus") String riskStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<OrderRiskRow> findOrderRisks(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("riskLevel") String riskLevel,
            @Param("riskStatus") String riskStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    OrderRiskRow findOrderRiskByIdentity(@Param("identity") String identity);

    OrderRiskRow findActiveOrderRiskByOrderNo(@Param("orderNo") String orderNo);

    List<OrderRiskRow> findActiveOrderRisksByOrderNos(@Param("orderNos") List<String> orderNos);

    int completeRefundedAftersaleCandidates(
            @Param("businessType") String businessType,
            @Param("now") OffsetDateTime now
    );

    int resolveCompletedOrderRiskCandidates(
            @Param("businessType") String businessType,
            @Param("now") OffsetDateTime now
    );

    int upsertOrderRiskCandidates(
            @Param("businessType") String businessType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("now") OffsetDateTime now
    );

    int upsertManualOrderRisk(
            @Param("riskId") String riskId,
            @Param("orderNo") String orderNo,
            @Param("businessType") String businessType,
            @Param("riskLevel") String riskLevel,
            @Param("riskStatus") String riskStatus,
            @Param("riskTitle") String riskTitle,
            @Param("riskReason") String riskReason,
            @Param("memberText") String memberText,
            @Param("amountCent") long amountCent,
            @Param("orderCreatedAt") OffsetDateTime orderCreatedAt,
            @Param("operator") String operator,
            @Param("riskPayload") String riskPayload,
            @Param("now") OffsetDateTime now
    );

    int updateOrderRisk(
            @Param("riskId") String riskId,
            @Param("riskStatus") String riskStatus,
            @Param("processor") String processor,
            @Param("handleRemark") String handleRemark,
            @Param("now") OffsetDateTime now
    );

    long countReconciliationRows(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("channel") String channel,
            @Param("paymentStatus") String paymentStatus,
            @Param("refundStatus") String refundStatus,
            @Param("reconciliationStatus") String reconciliationStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("refundStartAt") OffsetDateTime refundStartAt,
            @Param("refundEndExclusive") OffsetDateTime refundEndExclusive
    );

    List<ReconciliationRow> findReconciliationRows(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("channel") String channel,
            @Param("paymentStatus") String paymentStatus,
            @Param("refundStatus") String refundStatus,
            @Param("reconciliationStatus") String reconciliationStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("refundStartAt") OffsetDateTime refundStartAt,
            @Param("refundEndExclusive") OffsetDateTime refundEndExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    ReconciliationSummaryRow summarizeReconciliationRows(
            @Param("keyword") String keyword,
            @Param("businessType") String businessType,
            @Param("channel") String channel,
            @Param("paymentStatus") String paymentStatus,
            @Param("refundStatus") String refundStatus,
            @Param("reconciliationStatus") String reconciliationStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("refundStartAt") OffsetDateTime refundStartAt,
            @Param("refundEndExclusive") OffsetDateTime refundEndExclusive
    );

    int insertReconciliationExportTask(
            @Param("taskId") String taskId,
            @Param("taskName") String taskName,
            @Param("exportType") String exportType,
            @Param("exportFormat") String exportFormat,
            @Param("status") String status,
            @Param("totalCount") long totalCount,
            @Param("timeRangeStartAt") OffsetDateTime timeRangeStartAt,
            @Param("timeRangeEndAt") OffsetDateTime timeRangeEndAt,
            @Param("operator") String operator,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("filtersSnapshot") String filtersSnapshot,
            @Param("columnsSnapshot") String columnsSnapshot,
            @Param("now") OffsetDateTime now
    );

    long countReconciliationExportTasks(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<ReconciliationExportTaskRow> findReconciliationExportTasks(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    ReconciliationExportTaskRow findReconciliationExportTaskByIdentity(@Param("identity") String identity);

    int completeReconciliationExportTask(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("totalCount") Long totalCount,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("fileSizeBytes") Long fileSizeBytes,
            @Param("failureReason") String failureReason,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt
    );

    int startReconciliationExportTask(
            @Param("taskId") String taskId,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countTicketVerifications(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<TicketVerificationRow> findTicketVerifications(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countHotelStays(
            @Param("keyword") String keyword,
            @Param("stayStatus") String stayStatus,
            @Param("checkInDate") String checkInDate,
            @Param("checkOutDate") String checkOutDate
    );

    List<HotelStayRow> findHotelStays(
            @Param("keyword") String keyword,
            @Param("stayStatus") String stayStatus,
            @Param("checkInDate") String checkInDate,
            @Param("checkOutDate") String checkOutDate,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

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
            String channelTradeNo,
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
            String memberNo,
            String memberName,
            String memberPhone,
            String contactName,
            String contactPhone,
            String remark,
            String systemRemark,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            OffsetDateTime paidAt,
            OffsetDateTime canceledAt
    ) {
    }

    record OrderListSummaryRow(
            long orderCount,
            long paidAmountCent,
            long refundingCount,
            long riskCount,
            long fulfilledCount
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

    record PackageFulfillmentRow(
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
            String payload,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record TicketFulfillmentHint(
            String fulfillmentStatus,
            String errorMessage,
            String voucherPayload,
            OffsetDateTime updatedAt
    ) {
    }

    record TicketFulfillmentUsage(
            int totalCount,
            int usedCount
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
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            OffsetDateTime orderCreatedAt,
            String contactName,
            String contactPhone,
            String latestRefundNo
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

    record DashboardSummaryRow(
            long totalOrders,
            long paidOrders,
            long pendingPaymentOrders,
            long paidAmountCent,
            long ticketOrders,
            long mallOrders,
            long hotelOrders,
            long diningOrders,
            long pendingEntryCount,
            long enteredCount,
            long pendingAftersales,
            long pendingLogistics,
            long pendingReviews,
            long riskOrders,
            long newMembers
    ) {
    }

    record DashboardTrendRow(
            int hourValue,
            long value
    ) {
    }

    record DashboardDimensionRow(
            String dimension,
            long orders,
            long amountCent
    ) {
    }

    record DashboardRankRow(
            String itemId,
            String itemName,
            long verificationCount,
            long verifiedTickets,
            OffsetDateTime lastVerifiedAt
    ) {
    }

    record WorkbenchSummaryRow(
            long pendingPaymentCount,
            long aftersalePendingReviewCount,
            long fulfillmentPendingCount,
            long logisticsExceptionCount,
            long reviewPendingCount,
            long riskOrderCount,
            long paidAmountCent,
            long refundAmountCent
    ) {
    }

    record WorkbenchTodoRow(
            String todoType,
            String priority,
            String orderNo,
            String bizNo,
            String businessType,
            String title,
            String status,
            long amountCent,
            OffsetDateTime createdAt,
            String routePath
    ) {
    }

    record TimelineEventRow(
            String eventId,
            String eventType,
            String eventName,
            String eventStatus,
            OffsetDateTime occurredAt,
            String operatorType,
            String operatorName,
            String bizNo,
            Long amountCent,
            String remark
    ) {
    }

    record CouponSnapshotRow(
            String couponNo,
            String templateNo,
            String couponName,
            String couponStatus,
            String sceneType,
            Long thresholdAmountCent,
            Long discountAmountCent,
            String source,
            String sourceName,
            String refundReturnStatus,
            OffsetDateTime issuedAt,
            OffsetDateTime lockedAt,
            OffsetDateTime usedAt,
            OffsetDateTime expiredAt
    ) {
    }

    record PaymentEventRow(
            String eventId,
            String eventType,
            String eventStatus,
            String bizNo,
            Long amountCent,
            String channel,
            String remark,
            OffsetDateTime occurredAt
    ) {
    }

    record OrderRiskRow(
            String riskId,
            String orderNo,
            String businessType,
            String riskLevel,
            String riskStatus,
            String riskTitle,
            String riskReason,
            String memberText,
            long amountCent,
            OffsetDateTime orderCreatedAt,
            String processor,
            String handleRemark,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record ReconciliationRow(
            String rowId,
            String orderNo,
            String businessType,
            String channel,
            String paymentTradeNo,
            String refundTradeNo,
            long paidAmountCent,
            long refundAmountCent,
            long netAmountCent,
            long feeCent,
            long couponAmountCent,
            String paymentStatus,
            String refundStatus,
            String reconciliationStatus,
            String exceptionReason,
            OffsetDateTime paidAt,
            OffsetDateTime refundedAt,
            String entryType,
            Long totalCount
    ) {
    }

    record ReconciliationSummaryRow(
            long paidAmountCent,
            long refundAmountCent,
            long netAmountCent,
            long paymentEntryCount,
            long refundEntryCount
    ) {
    }

    record ReconciliationExportTaskRow(
            String taskId,
            String taskName,
            String exportType,
            String exportFormat,
            String status,
            long totalCount,
            OffsetDateTime timeRangeStartAt,
            OffsetDateTime timeRangeEndAt,
            String operator,
            String downloadUrl,
            String filePath,
            Long fileSizeBytes,
            String failureReason,
            OffsetDateTime createdAt,
            OffsetDateTime finishedAt
    ) {
    }

    record TicketVerificationRow(
            String verificationId,
            String orderNo,
            String ticketCode,
            String itemName,
            String holderName,
            String holderMobile,
            String verificationStatus,
            String gateName,
            OffsetDateTime verifiedAt,
            String refundStatus
    ) {
    }

    record HotelStayRow(
            String stayRecordId,
            String orderNo,
            String hotelName,
            String roomName,
            String guestName,
            String guestMobile,
            String checkInDate,
            String checkOutDate,
            String stayStatus,
            long paidAmountCent,
            String refundStatus
    ) {
    }
}
