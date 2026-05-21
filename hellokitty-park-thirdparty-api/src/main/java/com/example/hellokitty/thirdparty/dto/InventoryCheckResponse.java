package com.example.hellokitty.thirdparty.dto;

/**
 * 外部库存系统返回的响应结果。
 */
public record InventoryCheckResponse(boolean available, String warehouseCode, String message) {
}
