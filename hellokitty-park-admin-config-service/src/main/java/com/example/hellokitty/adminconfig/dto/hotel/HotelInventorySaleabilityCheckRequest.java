package com.example.hellokitty.adminconfig.dto.hotel;

/**
 * 酒店可售校验请求。
 */
public record HotelInventorySaleabilityCheckRequest(
        String hotelId,
        String roomTypeId,
        String ratePlanId,
        String checkInDate,
        String checkOutDate,
        Integer roomCount,
        Integer adultCount,
        Integer childCount
) {
}
