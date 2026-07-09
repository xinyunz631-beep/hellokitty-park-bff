package com.example.hellokitty.bff.hotel;

import java.util.List;

/**
 * 小程序酒店详情聚合响应。
 */
public record BffHotelDetailResponse(
        BffHotelProfileView profile,
        List<BffHotelRoomView> rooms
) {
}
