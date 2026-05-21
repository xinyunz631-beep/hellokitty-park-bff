package com.example.hellokitty.thirdparty.dto;

/**
 * 发送给外部库存系统的请求参数。
 */
public record InventoryCheckRequest(String skuId, Integer quantity) {
}
