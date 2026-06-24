package com.example.hellokitty.adminconfig.dto.hotel;

/**
 * 酒店房态审计日志视图。
 */
public record HotelInventoryAuditLogView(
        String auditId,
        String batchNo,
        String inventoryId,
        String hotelId,
        String hotelName,
        String roomTypeId,
        String roomTypeTitle,
        String ratePlanId,
        String ratePlanTitle,
        String date,
        String bizObject,
        String action,
        String beforeText,
        String afterText,
        String operator,
        String operatedAt,
        String remark
) {
}
