package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionSnapshotStatus;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import com.example.hellokitty.promotion.dto.PromotionQuoteResponse;

/**
 * Mock 阶段内存保存的促销快照。
 */
class StoredPromotionSnapshot {

    private final String quoteSnapshotNo;

    private String promotionSnapshotNo;

    private String orderNo;

    private PromotionSnapshotStatus status;

    private final PromotionQuoteRequest request;

    private final PromotionQuoteResponse response;

    StoredPromotionSnapshot(
            String quoteSnapshotNo,
            PromotionSnapshotStatus status,
            PromotionQuoteRequest request,
            PromotionQuoteResponse response
    ) {
        this.quoteSnapshotNo = quoteSnapshotNo;
        this.status = status;
        this.request = request;
        this.response = response;
    }

    String getQuoteSnapshotNo() {
        return quoteSnapshotNo;
    }

    String getPromotionSnapshotNo() {
        return promotionSnapshotNo;
    }

    void setPromotionSnapshotNo(String promotionSnapshotNo) {
        this.promotionSnapshotNo = promotionSnapshotNo;
    }

    String getOrderNo() {
        return orderNo;
    }

    void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    PromotionSnapshotStatus getStatus() {
        return status;
    }

    void setStatus(PromotionSnapshotStatus status) {
        this.status = status;
    }

    PromotionQuoteRequest getRequest() {
        return request;
    }

    PromotionQuoteResponse getResponse() {
        return response;
    }
}
