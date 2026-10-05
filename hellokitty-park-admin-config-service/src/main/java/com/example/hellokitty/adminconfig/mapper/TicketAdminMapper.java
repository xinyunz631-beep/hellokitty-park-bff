package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台票务配置 Mapper。
 */
@Mapper
public interface TicketAdminMapper {

    long countProducts(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("publishStatuses") List<String> publishStatuses,
            @Param("productType") String productType,
            @Param("categorySection") String categorySection,
            @Param("channel") String channel
    );

    List<TicketProductRow> findProductRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("publishStatuses") List<String> publishStatuses,
            @Param("productType") String productType,
            @Param("categorySection") String categorySection,
            @Param("channel") String channel,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<TicketProductRow> findProductsForInventory(@Param("productCode") String productCode);

    List<TicketProductRow> findProductsForInventoryBatch(@Param("productCodes") List<String> productCodes);

    TicketProductRow findProductRowByIdentity(@Param("identity") String identity);

    List<String> findAllActiveProductIds();

    int updateProductSortOrder(
            @Param("id") String id,
            @Param("sortOrder") int sortOrder,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertProduct(
            @Param("productCode") String productCode,
            @Param("title") String title,
            @Param("subtitle") String subtitle,
            @Param("productType") String productType,
            @Param("categorySection") String categorySection,
            @Param("classifyName") String classifyName,
            @Param("admissionMode") String admissionMode,
            @Param("capacityMode") String capacityMode,
            @Param("fulfillmentType") String fulfillmentType,
            @Param("realNameRequired") boolean realNameRequired,
            @Param("requiredFields") String requiredFields,
            @Param("travelerSlotMode") String travelerSlotMode,
            @Param("verificationMethods") String verificationMethods,
            @Param("entryMethods") String entryMethods,
            @Param("usageInstructionHtml") String usageInstructionHtml,
            @Param("cardRule") String cardRule,
            @Param("coverImages") String coverImages,
            @Param("tags") String tags,
            @Param("badgeText") String badgeText,
            @Param("minPrice") long minPrice,
            @Param("maxPrice") long maxPrice,
            @Param("stockMode") String stockMode,
            @Param("saleStartAt") OffsetDateTime saleStartAt,
            @Param("saleEndAt") OffsetDateTime saleEndAt,
            @Param("dailySaleStartTime") String dailySaleStartTime,
            @Param("dailySaleEndTime") String dailySaleEndTime,
            @Param("visitStartAt") LocalDate visitStartAt,
            @Param("visitEndAt") LocalDate visitEndAt,
            @Param("blackoutDates") String blackoutDates,
            @Param("entryTimeText") String entryTimeText,
            @Param("entryAddress") String entryAddress,
            @Param("servicePhone") String servicePhone,
            @Param("notice") String notice,
            @Param("refundRule") String refundRule,
            @Param("offlineSaleEnabled") boolean offlineSaleEnabled,
            @Param("offlineIssueMode") String offlineIssueMode,
            @Param("posTerminalScope") String posTerminalScope,
            @Param("gateDeviceScope") String gateDeviceScope,
            @Param("verificationChannels") String verificationChannels,
            @Param("idCardVerificationRequired") boolean idCardVerificationRequired,
            @Param("memberCodeVerificationRequired") boolean memberCodeVerificationRequired,
            @Param("manualFallbackEnabled") boolean manualFallbackEnabled,
            @Param("addons") String addons,
            @Param("auditRecords") String auditRecords,
            @Param("skuRules") String skuRules,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now,
            @Param("packageItems") String packageItems
    );

    int updateProductStatus(
            @Param("productCode") String productCode,
            @Param("publishStatus") String publishStatus,
            @Param("auditRecords") String auditRecords,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    List<TicketInventoryRow> findInventoryRows(
            @Param("productCode") String productCode,
            @Param("skuId") String skuId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus
    );

    List<TicketInventoryRow> findInventoryRowsByProductCodes(
            @Param("productCodes") List<String> productCodes,
            @Param("skuId") String skuId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus
    );

    TicketInventoryRow findInventoryRowByNo(@Param("inventoryNo") String inventoryNo);

    List<TicketInventoryRow> findInventoryDisplayRows(
            @Param("productCode") String productCode,
            @Param("skuId") String skuId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus
    );

    List<TicketInventoryRow> findInventoryDisplayRowsByProductCodes(
            @Param("productCodes") List<String> productCodes,
            @Param("skuId") String skuId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus
    );

    TicketInventoryRow findInventoryDisplayRowByNo(@Param("inventoryNo") String inventoryNo);

    int upsertInventoryDay(
            @Param("inventoryNo") String inventoryNo,
            @Param("productCode") String productCode,
            @Param("skuId") String skuId,
            @Param("inventoryDate") LocalDate inventoryDate,
            @Param("timeSlot") String timeSlot,
            @Param("price") long price,
            @Param("totalStock") int totalStock,
            @Param("soldStock") int soldStock,
            @Param("lockedStock") int lockedStock,
            @Param("safetyStock") int safetyStock,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus,
            @Param("restrictionReason") String restrictionReason,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateExistingInventoryDay(
            @Param("inventoryNo") String inventoryNo,
            @Param("price") long price,
            @Param("totalStock") int totalStock,
            @Param("safetyStock") int safetyStock,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus,
            @Param("restrictionReason") String restrictionReason,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countTicketInstances(
            @Param("ticketNo") String ticketNo,
            @Param("orderNo") String orderNo,
            @Param("productId") String productId,
            @Param("status") String status
    );

    List<TicketInstanceRow> findTicketInstances(
            @Param("ticketNo") String ticketNo,
            @Param("orderNo") String orderNo,
            @Param("productId") String productId,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    TicketInstanceRow findTicketInstanceByNo(@Param("ticketNo") String ticketNo);

    int updateTicketInstanceVoided(
            @Param("ticketNo") String ticketNo,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateTicketInstanceResent(
            @Param("ticketNo") String ticketNo,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateTicketInstanceVerified(
            @Param("ticketNo") String ticketNo,
            @Param("afterStatus") String afterStatus,
            @Param("verifyPoint") String verifyPoint,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int insertTicketInstanceOperationLog(
            @Param("logId") String logId,
            @Param("ticketNo") String ticketNo,
            @Param("orderNo") String orderNo,
            @Param("operationType") String operationType,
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

    List<TicketInstanceOperationLogRow> findTicketInstanceOperationLogs(@Param("ticketNo") String ticketNo);

    long countTicketVerificationRows(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("productType") String productType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("verifyPoint") String verifyPoint
    );

    List<TicketVerificationRow> findTicketVerificationRows(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("productType") String productType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("verifyPoint") String verifyPoint,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    TicketVerificationRow findLatestTicketVerificationRow(
            @Param("ticketNo") String ticketNo,
            @Param("verifyPoint") String verifyPoint
    );

    long countAnnualCards(
            @Param("keyword") String keyword,
            @Param("mobile") String mobile,
            @Param("idCard") String idCard,
            @Param("orderNo") String orderNo,
            @Param("memberNo") String memberNo,
            @Param("externalUserId") String externalUserId,
            @Param("cardNo") String cardNo,
            @Param("status") String status,
            @Param("productCode") String productCode,
            @Param("createdAtStart") OffsetDateTime createdAtStart,
            @Param("createdAtEnd") OffsetDateTime createdAtEnd,
            @Param("activatedAtStart") OffsetDateTime activatedAtStart,
            @Param("activatedAtEnd") OffsetDateTime activatedAtEnd
    );

    List<java.util.Map<String, Object>> findAnnualCards(
            @Param("keyword") String keyword,
            @Param("mobile") String mobile,
            @Param("idCard") String idCard,
            @Param("orderNo") String orderNo,
            @Param("memberNo") String memberNo,
            @Param("externalUserId") String externalUserId,
            @Param("cardNo") String cardNo,
            @Param("status") String status,
            @Param("productCode") String productCode,
            @Param("createdAtStart") OffsetDateTime createdAtStart,
            @Param("createdAtEnd") OffsetDateTime createdAtEnd,
            @Param("activatedAtStart") OffsetDateTime activatedAtStart,
            @Param("activatedAtEnd") OffsetDateTime activatedAtEnd,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    java.util.Map<String, Object> findAnnualCardByIdentity(@Param("identity") String identity);

    int activateAnnualCard(
            @Param("cardId") String cardId,
            @Param("physicalCardNo") String physicalCardNo,
            @Param("activationStoreId") String activationStoreId,
            @Param("activationStoreName") String activationStoreName,
            @Param("activatedBy") String activatedBy,
            @Param("validFrom") OffsetDateTime validFrom,
            @Param("validTo") OffsetDateTime validTo,
            @Param("remark") String remark,
            @Param("now") OffsetDateTime now
    );

    int updateAnnualCardFulfillmentActivated(
            @Param("cardId") String cardId,
            @Param("now") OffsetDateTime now
    );

    int updateLocalFulfillmentAfterVerify(
            @Param("ticketNo") String ticketNo,
            @Param("fulfillmentStatus") String fulfillmentStatus,
            @Param("ticketStatus") String ticketStatus,
            @Param("usedNum") int usedNum,
            @Param("totalNum") int totalNum,
            @Param("now") OffsetDateTime now
    );

    int updateLocalOrderStatusAfterVerify(
            @Param("orderNo") String orderNo,
            @Param("orderStatus") String orderStatus,
            @Param("fulfillmentStatus") String fulfillmentStatus,
            @Param("now") OffsetDateTime now
    );

    record TicketProductRow(
            String id,
            String productCode,
            int sortOrder,
            String title,
            String subtitle,
            String productType,
            String categorySection,
            String classifyName,
            String admissionMode,
            String capacityMode,
            String fulfillmentType,
            boolean realNameRequired,
            String requiredFields,
            String travelerSlotMode,
            String verificationMethods,
            String entryMethods,
            String usageInstructionHtml,
            String cardRule,
            String coverImages,
            String tags,
            String badgeText,
            long minPrice,
            long maxPrice,
            String stockMode,
            OffsetDateTime saleStartAt,
            OffsetDateTime saleEndAt,
            String dailySaleStartTime,
            String dailySaleEndTime,
            LocalDate visitStartAt,
            LocalDate visitEndAt,
            String blackoutDates,
            String entryTimeText,
            String entryAddress,
            String servicePhone,
            String notice,
            String refundRule,
            boolean offlineSaleEnabled,
            String offlineIssueMode,
            String posTerminalScope,
            String gateDeviceScope,
            String verificationChannels,
            boolean idCardVerificationRequired,
            boolean memberCodeVerificationRequired,
            boolean manualFallbackEnabled,
            String addons,
            String auditRecords,
            String skuRules,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt,
            String packageItems
    ) {
        public TicketProductRow(
                String id,
                String productCode,
                int sortOrder,
                String title,
                String subtitle,
                String productType,
                String categorySection,
                String classifyName,
                String admissionMode,
                String capacityMode,
                String fulfillmentType,
                boolean realNameRequired,
                String requiredFields,
                String travelerSlotMode,
                String verificationMethods,
                String entryMethods,
                String usageInstructionHtml,
                String cardRule,
                String coverImages,
                String tags,
                String badgeText,
                long minPrice,
                long maxPrice,
                String stockMode,
                OffsetDateTime saleStartAt,
                OffsetDateTime saleEndAt,
                String dailySaleStartTime,
                String dailySaleEndTime,
                LocalDate visitStartAt,
                LocalDate visitEndAt,
                String blackoutDates,
                String entryTimeText,
                String entryAddress,
                String servicePhone,
                String notice,
                String refundRule,
                boolean offlineSaleEnabled,
                String offlineIssueMode,
                String posTerminalScope,
                String gateDeviceScope,
                String verificationChannels,
                boolean idCardVerificationRequired,
                boolean memberCodeVerificationRequired,
                boolean manualFallbackEnabled,
                String addons,
                String auditRecords,
                String skuRules,
                String publishStatus,
                String channels,
                OffsetDateTime effectiveAt,
                OffsetDateTime expiredAt,
                String operator,
                OffsetDateTime updatedAt
        ) {
            this(
                    id, productCode, sortOrder, title, subtitle, productType, categorySection, classifyName,
                    admissionMode, capacityMode, fulfillmentType, realNameRequired, requiredFields, travelerSlotMode,
                    verificationMethods, entryMethods, usageInstructionHtml, cardRule, coverImages, tags, badgeText,
                    minPrice, maxPrice, stockMode, saleStartAt, saleEndAt, dailySaleStartTime, dailySaleEndTime,
                    visitStartAt, visitEndAt, blackoutDates, entryTimeText, entryAddress, servicePhone, notice,
                    refundRule, offlineSaleEnabled, offlineIssueMode, posTerminalScope, gateDeviceScope,
                    verificationChannels, idCardVerificationRequired, memberCodeVerificationRequired,
                    manualFallbackEnabled, addons, auditRecords, skuRules, publishStatus, channels, effectiveAt,
                    expiredAt, operator, updatedAt, "[]"
            );
        }
    }

    record TicketInventoryRow(
            String id,
            String inventoryNo,
            String productCode,
            String skuId,
            LocalDate inventoryDate,
            String timeSlot,
            long price,
            int totalStock,
            int soldStock,
            int lockedStock,
            int safetyStock,
            String publishStatus,
            String saleStatus,
            String restrictionReason,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record TicketInstanceRow(
            String ticketNo,
            String orderNo,
            String orderItemId,
            String productId,
            String productCode,
            String productName,
            String skuId,
            String skuName,
            String memberNo,
            String memberNameMasked,
            String holderNameMasked,
            String holderMobileMasked,
            String holderIdCardMasked,
            LocalDate visitDate,
            OffsetDateTime validStartAt,
            OffsetDateTime validEndAt,
            String status,
            int totalUseTimes,
            int remainingUseTimes,
            int usedTimes,
            String refundStatus,
            String channel,
            String verifyPoint,
            OffsetDateTime lastVerifiedAt,
            OffsetDateTime issuedAt,
            OffsetDateTime voidedAt,
            OffsetDateTime refundedAt,
            OffsetDateTime expiredAt,
            OffsetDateTime lastResendAt,
            int resendCount,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record TicketInstanceOperationLogRow(
            String logId,
            String ticketNo,
            String orderNo,
            String operationType,
            String operationStatus,
            String operatorType,
            String operatorName,
            String verifyPoint,
            String beforeStatus,
            String afterStatus,
            String reason,
            String remark,
            OffsetDateTime operatedAt
    ) {
    }

    record TicketVerificationRow(
            String logId,
            String ticketNo,
            String orderNo,
            String productName,
            String operationStatus,
            String operatorName,
            String verifyPoint,
            String beforeStatus,
            String afterStatus,
            String reason,
            String remark,
            OffsetDateTime operatedAt
    ) {
    }
}
