package com.example.hellokitty.adminconfig.dto.hotel;

import java.util.List;

/**
 * 管理后台酒店房型和套餐视图。
 */
public record HotelRoomView(
        String roomTypeId,
        String hotelId,
        String kind,
        String inventoryType,
        String titleTemplate,
        String subtitleTemplate,
        String imageUrl,
        List<HotelSharedRecords.ImageAsset> galleryImages,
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
        List<String> facilityTags,
        List<String> filterKeys,
        Integer sortOrder,
        List<HotelSharedRecords.RatePlan> ratePlans,
        List<HotelSharedRecords.AuditRecord> auditRecords,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator,
        String updatedAt
) {
}
