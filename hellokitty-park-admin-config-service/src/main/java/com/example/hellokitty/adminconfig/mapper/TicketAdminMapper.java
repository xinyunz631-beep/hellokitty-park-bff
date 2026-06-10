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
            @Param("productType") String productType,
            @Param("channel") String channel
    );

    List<TicketProductRow> findProductRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("productType") String productType,
            @Param("channel") String channel,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<TicketProductRow> findProductsForInventory(@Param("productCode") String productCode);

    TicketProductRow findProductRowByIdentity(@Param("identity") String identity);

    int upsertProduct(
            @Param("productCode") String productCode,
            @Param("title") String title,
            @Param("subtitle") String subtitle,
            @Param("productType") String productType,
            @Param("categorySection") String categorySection,
            @Param("admissionMode") String admissionMode,
            @Param("capacityMode") String capacityMode,
            @Param("coverImages") String coverImages,
            @Param("tags") String tags,
            @Param("badgeText") String badgeText,
            @Param("minPrice") long minPrice,
            @Param("maxPrice") long maxPrice,
            @Param("stockMode") String stockMode,
            @Param("saleStartAt") OffsetDateTime saleStartAt,
            @Param("saleEndAt") OffsetDateTime saleEndAt,
            @Param("visitStartAt") LocalDate visitStartAt,
            @Param("visitEndAt") LocalDate visitEndAt,
            @Param("blackoutDates") String blackoutDates,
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
            @Param("now") OffsetDateTime now
    );

    int updateProductStatus(
            @Param("productCode") String productCode,
            @Param("publishStatus") String publishStatus,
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

    TicketInventoryRow findInventoryRowByNo(@Param("inventoryNo") String inventoryNo);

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

    record TicketProductRow(
            String id,
            String productCode,
            String title,
            String subtitle,
            String productType,
            String categorySection,
            String admissionMode,
            String capacityMode,
            String coverImages,
            String tags,
            String badgeText,
            long minPrice,
            long maxPrice,
            String stockMode,
            OffsetDateTime saleStartAt,
            OffsetDateTime saleEndAt,
            LocalDate visitStartAt,
            LocalDate visitEndAt,
            String blackoutDates,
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
}
