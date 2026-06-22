package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台酒店配置 Mapper。
 */
@Mapper
public interface HotelAdminMapper {

    long countProfiles(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus
    );

    List<HotelProfileRow> findProfileRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    HotelProfileRow findProfileRowByIdentity(@Param("identity") String identity);

    String findFirstHotelId();

    int upsertProfile(
            @Param("hotelId") String hotelId,
            @Param("hotelName") String hotelName,
            @Param("label") String label,
            @Param("heroTitle") String heroTitle,
            @Param("heroSubtitle") String heroSubtitle,
            @Param("address") String address,
            @Param("areaText") String areaText,
            @Param("latitude") Double latitude,
            @Param("longitude") Double longitude,
            @Param("locationName") String locationName,
            @Param("locationAddress") String locationAddress,
            @Param("introText") String introText,
            @Param("introRichText") String introRichText,
            @Param("phoneNumber") String phoneNumber,
            @Param("galleryImages") String galleryImages,
            @Param("checkInTimeText") String checkInTimeText,
            @Param("checkOutTimeText") String checkOutTimeText,
            @Param("bookingWindowDays") int bookingWindowDays,
            @Param("maxNights") int maxNights,
            @Param("maxRooms") int maxRooms,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateProfileStatus(
            @Param("hotelId") String hotelId,
            @Param("publishStatus") String publishStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countRooms(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus
    );

    List<HotelRoomRow> findRoomRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<HotelRoomRow> findRoomsForInventory(
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId
    );

    HotelRoomRow findRoomRowByIdentity(@Param("identity") String identity);

    int upsertRoom(
            @Param("roomTypeId") String roomTypeId,
            @Param("hotelId") String hotelId,
            @Param("kind") String kind,
            @Param("inventoryType") String inventoryType,
            @Param("titleTemplate") String titleTemplate,
            @Param("subtitleTemplate") String subtitleTemplate,
            @Param("imageUrl") String imageUrl,
            @Param("galleryImages") String galleryImages,
            @Param("floorText") String floorText,
            @Param("areaText") String areaText,
            @Param("bedText") String bedText,
            @Param("breakfastText") String breakfastText,
            @Param("baseAdultCount") Integer baseAdultCount,
            @Param("baseChildCount") Integer baseChildCount,
            @Param("maxAdultCount") Integer maxAdultCount,
            @Param("maxChildCount") Integer maxChildCount,
            @Param("capacityText") String capacityText,
            @Param("includeText") String includeText,
            @Param("facilityTags") String facilityTags,
            @Param("filterKeys") String filterKeys,
            @Param("sortOrder") int sortOrder,
            @Param("auditRecords") String auditRecords,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int softDeleteRatePlansByRoomType(
            @Param("roomTypeId") String roomTypeId,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertRatePlan(
            @Param("ratePlanId") String ratePlanId,
            @Param("roomTypeId") String roomTypeId,
            @Param("title") String title,
            @Param("ratePlanType") String ratePlanType,
            @Param("pricingMode") String pricingMode,
            @Param("breakfastText") String breakfastText,
            @Param("bedText") String bedText,
            @Param("cancelRule") String cancelRule,
            @Param("cancelPolicyType") String cancelPolicyType,
            @Param("policyText") String policyText,
            @Param("policyHtml") String policyHtml,
            @Param("basePrice") long basePrice,
            @Param("marketPrice") Long marketPrice,
            @Param("baseStock") int baseStock,
            @Param("includedTicketIds") String includedTicketIds,
            @Param("includedTicketRule") String includedTicketRule,
            @Param("includedMealRule") String includedMealRule,
            @Param("benefitItems") String benefitItems,
            @Param("applicableDateRange") String applicableDateRange,
            @Param("bookingLeadTimeHours") Integer bookingLeadTimeHours,
            @Param("minLos") Integer minLos,
            @Param("maxLos") Integer maxLos,
            @Param("filterKeys") String filterKeys,
            @Param("channels") String channels,
            @Param("status") String status,
            @Param("sortOrder") int sortOrder,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateRoomStatus(
            @Param("roomTypeId") String roomTypeId,
            @Param("publishStatus") String publishStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    List<HotelInventoryRow> findInventoryRows(
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("saleStatus") String saleStatus
    );

    HotelInventoryRow findInventoryRowByNo(@Param("inventoryNo") String inventoryNo);

    int upsertInventoryDay(
            @Param("inventoryNo") String inventoryNo,
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("inventoryDate") LocalDate inventoryDate,
            @Param("price") long price,
            @Param("marketPrice") Long marketPrice,
            @Param("totalStock") int totalStock,
            @Param("soldStock") int soldStock,
            @Param("lockedStock") int lockedStock,
            @Param("safetyStock") int safetyStock,
            @Param("saleStatus") String saleStatus,
            @Param("stopSell") boolean stopSell,
            @Param("closedToArrival") boolean closedToArrival,
            @Param("closedToDeparture") boolean closedToDeparture,
            @Param("minLos") Integer minLos,
            @Param("maxLos") Integer maxLos,
            @Param("restrictionReason") String restrictionReason,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countInventoryAuditLogs(
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    List<HotelInventoryAuditLogRow> findInventoryAuditLogRows(
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    int insertInventoryAuditLog(
            @Param("auditNo") String auditNo,
            @Param("batchNo") String batchNo,
            @Param("inventoryNo") String inventoryNo,
            @Param("hotelId") String hotelId,
            @Param("roomTypeId") String roomTypeId,
            @Param("ratePlanId") String ratePlanId,
            @Param("inventoryDate") LocalDate inventoryDate,
            @Param("action") String action,
            @Param("beforeText") String beforeText,
            @Param("afterText") String afterText,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countRules(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus
    );

    List<HotelBookingRuleRow> findRuleRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    HotelBookingRuleRow findRuleRowByIdentity(@Param("identity") String identity);

    int upsertRule(
            @Param("ruleId") String ruleId,
            @Param("maxRooms") int maxRooms,
            @Param("maxNights") int maxNights,
            @Param("maxAdultsPerRoom") int maxAdultsPerRoom,
            @Param("maxChildrenPerRoom") int maxChildrenPerRoom,
            @Param("childAgeRange") String childAgeRange,
            @Param("childAgeMin") Integer childAgeMin,
            @Param("childAgeMax") Integer childAgeMax,
            @Param("guestNameRequired") boolean guestNameRequired,
            @Param("guestCertificateRequired") boolean guestCertificateRequired,
            @Param("contactMobileRequired") boolean contactMobileRequired,
            @Param("invoiceText") String invoiceText,
            @Param("cancelPolicyType") String cancelPolicyType,
            @Param("cancelDeadlineHours") Integer cancelDeadlineHours,
            @Param("cancelRule") String cancelRule,
            @Param("frontDeskSaleEnabled") boolean frontDeskSaleEnabled,
            @Param("posTerminalScope") String posTerminalScope,
            @Param("verificationMethods") String verificationMethods,
            @Param("memberCodeVerificationEnabled") boolean memberCodeVerificationEnabled,
            @Param("idCardVerificationEnabled") boolean idCardVerificationEnabled,
            @Param("manualFallbackEnabled") boolean manualFallbackEnabled,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateRuleStatus(
            @Param("ruleId") String ruleId,
            @Param("publishStatus") String publishStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    record HotelProfileRow(
            String id,
            String hotelId,
            String hotelName,
            String label,
            String heroTitle,
            String heroSubtitle,
            String address,
            String areaText,
            Double latitude,
            Double longitude,
            String locationName,
            String locationAddress,
            String introText,
            String introRichText,
            String phoneNumber,
            String galleryImages,
            String checkInTimeText,
            String checkOutTimeText,
            int bookingWindowDays,
            int maxNights,
            int maxRooms,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record HotelRoomRow(
            String id,
            String roomTypeId,
            String hotelId,
            String hotelName,
            String kind,
            String inventoryType,
            String titleTemplate,
            String subtitleTemplate,
            String imageUrl,
            String galleryImages,
            String floorText,
            String areaText,
            String bedText,
            String breakfastText,
            Integer baseAdultCount,
            Integer baseChildCount,
            Integer maxAdultCount,
            Integer maxChildCount,
            String capacityText,
            String includeText,
            String facilityTags,
            String filterKeys,
            int sortOrder,
            String ratePlans,
            String auditRecords,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record HotelInventoryRow(
            String id,
            String inventoryNo,
            String hotelId,
            String hotelName,
            String roomTypeId,
            String roomTypeTitle,
            String ratePlanId,
            String ratePlanTitle,
            LocalDate inventoryDate,
            long price,
            Long marketPrice,
            int totalStock,
            int soldStock,
            int lockedStock,
            int safetyStock,
            String saleStatus,
            boolean stopSell,
            boolean closedToArrival,
            boolean closedToDeparture,
            Integer minLos,
            Integer maxLos,
            String restrictionReason,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record HotelInventoryAuditLogRow(
            String id,
            String auditNo,
            String batchNo,
            String inventoryNo,
            String hotelId,
            String hotelName,
            String roomTypeId,
            String roomTypeTitle,
            String ratePlanId,
            String ratePlanTitle,
            LocalDate inventoryDate,
            String action,
            String beforeText,
            String afterText,
            String operator,
            OffsetDateTime operatedAt,
            String remark
    ) {
    }

    record HotelBookingRuleRow(
            String id,
            String ruleId,
            int maxRooms,
            int maxNights,
            int maxAdultsPerRoom,
            int maxChildrenPerRoom,
            String childAgeRange,
            Integer childAgeMin,
            Integer childAgeMax,
            boolean guestNameRequired,
            boolean guestCertificateRequired,
            boolean contactMobileRequired,
            String invoiceText,
            String cancelPolicyType,
            Integer cancelDeadlineHours,
            String cancelRule,
            boolean frontDeskSaleEnabled,
            String posTerminalScope,
            String verificationMethods,
            boolean memberCodeVerificationEnabled,
            boolean idCardVerificationEnabled,
            boolean manualFallbackEnabled,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }
}
