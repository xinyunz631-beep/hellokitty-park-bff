package com.example.hellokitty.bff.hotel;

import java.util.List;
import java.util.Map;

/**
 * 小程序酒店房型和价规视图。
 */
public record BffHotelRoomView(
        String roomTypeId,
        String hotelId,
        String kind,
        String inventoryType,
        String titleTemplate,
        String subtitleTemplate,
        String imageUrl,
        List<Map<String, Object>> galleryImages,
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
        List<Map<String, Object>> ratePlans,
        List<Map<String, Object>> auditRecords,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator,
        String updatedAt
) {
}
