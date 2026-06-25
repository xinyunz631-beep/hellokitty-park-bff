package com.example.hellokitty.adminconfig.dto.hotel;

import java.util.List;

/**
 * 管理后台酒店资料视图。
 */
public record HotelProfileView(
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
        List<HotelSharedRecords.ImageAsset> galleryImages,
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
