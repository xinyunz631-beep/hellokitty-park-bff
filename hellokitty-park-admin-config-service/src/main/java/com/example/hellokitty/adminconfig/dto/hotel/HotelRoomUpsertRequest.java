package com.example.hellokitty.adminconfig.dto.hotel;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * 酒店房型和套餐新增或编辑请求。
 */
public record HotelRoomUpsertRequest(
        @NotBlank(message = "roomTypeId 不能为空")
        String roomTypeId,
        String hotelId,
        @NotBlank(message = "kind 不能为空")
        String kind,
        @NotBlank(message = "inventoryType 不能为空")
        String inventoryType,
        @NotBlank(message = "titleTemplate 不能为空")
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
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator
) {
}
