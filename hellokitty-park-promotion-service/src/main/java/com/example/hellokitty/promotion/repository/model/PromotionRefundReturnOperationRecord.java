package com.example.hellokitty.promotion.repository.model;

import java.time.OffsetDateTime;

/**
 * 优惠券退款返还幂等记录。
 */
public class PromotionRefundReturnOperationRecord {

    private String userId;

    private String idempotencyKey;

    private String orderNo;

    private String refundNo;

    private String requestCouponNos;

    private String status;

    private Integer returnedCount;

    private String returnedCouponNos;

    private Integer pendingReviewCount;

    private String pendingReviewCouponNos;

    private Integer notReturnedCount;

    private String notReturnedCouponNos;

    private OffsetDateTime operatedAt;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getRefundNo() {
        return refundNo;
    }

    public void setRefundNo(String refundNo) {
        this.refundNo = refundNo;
    }

    public String getRequestCouponNos() {
        return requestCouponNos;
    }

    public void setRequestCouponNos(String requestCouponNos) {
        this.requestCouponNos = requestCouponNos;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getReturnedCount() {
        return returnedCount;
    }

    public void setReturnedCount(Integer returnedCount) {
        this.returnedCount = returnedCount;
    }

    public String getReturnedCouponNos() {
        return returnedCouponNos;
    }

    public void setReturnedCouponNos(String returnedCouponNos) {
        this.returnedCouponNos = returnedCouponNos;
    }

    public Integer getPendingReviewCount() {
        return pendingReviewCount;
    }

    public void setPendingReviewCount(Integer pendingReviewCount) {
        this.pendingReviewCount = pendingReviewCount;
    }

    public String getPendingReviewCouponNos() {
        return pendingReviewCouponNos;
    }

    public void setPendingReviewCouponNos(String pendingReviewCouponNos) {
        this.pendingReviewCouponNos = pendingReviewCouponNos;
    }

    public Integer getNotReturnedCount() {
        return notReturnedCount;
    }

    public void setNotReturnedCount(Integer notReturnedCount) {
        this.notReturnedCount = notReturnedCount;
    }

    public String getNotReturnedCouponNos() {
        return notReturnedCouponNos;
    }

    public void setNotReturnedCouponNos(String notReturnedCouponNos) {
        this.notReturnedCouponNos = notReturnedCouponNos;
    }

    public OffsetDateTime getOperatedAt() {
        return operatedAt;
    }

    public void setOperatedAt(OffsetDateTime operatedAt) {
        this.operatedAt = operatedAt;
    }
}
