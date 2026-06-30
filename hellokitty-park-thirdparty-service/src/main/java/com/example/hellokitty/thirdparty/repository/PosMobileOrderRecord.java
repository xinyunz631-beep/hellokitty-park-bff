package com.example.hellokitty.thirdparty.repository;

import java.util.Map;

/**
 * POS legacy mobileapi 已确认订单记录。
 */
public record PosMobileOrderRecord(
        String orderId,
        String memberNo,
        String userId,
        String partyId,
        String productStoreId,
        String storeType,
        String quoteSnapshotNo,
        String promotionSnapshotNo,
        String productInfo,
        Map<String, Object> quoteResponse,
        Map<String, Object> confirmResponse
) {
}
