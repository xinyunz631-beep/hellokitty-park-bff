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

    public OffsetDateTime getOperatedAt() {
        return operatedAt;
    }

    public void setOperatedAt(OffsetDateTime operatedAt) {
        this.operatedAt = operatedAt;
    }
}
