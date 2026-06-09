package com.example.hellokitty.adminconfig.dto.hotel;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * 酒店资料新增或编辑请求。
 */
public record HotelProfileUpsertRequest(
        @NotBlank(message = "hotelId 不能为空")
        String hotelId,
        @NotBlank(message = "hotelName 不能为空")
        String hotelName,
        String label,
        @NotBlank(message = "heroTitle 不能为空")
        String heroTitle,
        String heroSubtitle,
        @NotBlank(message = "address 不能为空")
        String address,
        String areaText,
        Double latitude,
        Double longitude,
        String locationName,
        String locationAddress,
        @NotBlank(message = "introText 不能为空")
        String introText,
        String introRichText,
        String phoneNumber,
        List<HotelSharedRecords.ImageAsset> galleryImages,
        String checkInTimeText,
        String checkOutTimeText,
        Integer bookingWindowDays,
        Integer maxNights,
        Integer maxRooms,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator
) {
}
