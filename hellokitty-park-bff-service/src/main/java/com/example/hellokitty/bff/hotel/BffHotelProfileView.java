package com.example.hellokitty.bff.hotel;

import java.util.List;
import java.util.Map;

/**
 * 小程序酒店资料视图。
 */
public record BffHotelProfileView(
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
        List<Map<String, Object>> galleryImages,
        String checkInTimeText,
        String checkOutTimeText,
        int bookingWindowDays,
        int maxNights,
        int maxRooms,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator,
        String updatedAt
) {
}
