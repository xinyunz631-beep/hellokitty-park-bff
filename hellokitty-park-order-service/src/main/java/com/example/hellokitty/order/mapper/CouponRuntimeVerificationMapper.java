package com.example.hellokitty.order.mapper;

import com.example.hellokitty.order.runtime.verifier.CouponVerificationRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 商米核销记录 MyBatis Mapper。
 */
@Mapper
public interface CouponRuntimeVerificationMapper {

    int insertProcessing(
            @Param("verificationNo") String verificationNo,
            @Param("couponCode") String couponCode,
            @Param("operatorAccountNo") String operatorAccountNo,
            @Param("operatorName") String operatorName,
            @Param("deviceNo") String deviceNo,
            @Param("recordedAt") OffsetDateTime recordedAt
    );

    CouponVerificationRecord findByCouponCode(@Param("couponCode") String couponCode);

    CrmCouponCodeRow findCrmCouponCodeForVerify(@Param("couponCode") String couponCode);

    int markCrmCouponCodeUsed(
            @Param("recordId") String recordId,
            @Param("verificationNo") String verificationNo,
            @Param("deviceNo") String deviceNo,
            @Param("usedAt") OffsetDateTime usedAt
    );

    int retryFailed(
            @Param("verificationNo") String verificationNo,
            @Param("couponCode") String couponCode,
            @Param("operatorAccountNo") String operatorAccountNo,
            @Param("operatorName") String operatorName,
            @Param("deviceNo") String deviceNo,
            @Param("recordedAt") OffsetDateTime recordedAt
    );

    int markSuccess(
            @Param("verificationNo") String verificationNo,
            @Param("couponName") String couponName,
            @Param("vendorCode") String vendorCode,
            @Param("vendorMessage") String vendorMessage,
            @Param("vendorTransaction") String vendorTransaction,
            @Param("vendorReference") String vendorReference,
            @Param("message") String message,
            @Param("verifiedAt") OffsetDateTime verifiedAt
    );

    int markFailed(
            @Param("verificationNo") String verificationNo,
            @Param("vendorCode") String vendorCode,
            @Param("vendorMessage") String vendorMessage,
            @Param("vendorTransaction") String vendorTransaction,
            @Param("message") String message,
            @Param("recordedAt") OffsetDateTime recordedAt
    );

    CouponVerificationRecord findByVerificationNo(@Param("verificationNo") String verificationNo);

    List<CouponVerificationRecord> findByOperator(
            @Param("operatorAccountNo") String operatorAccountNo,
            @Param("offset") int offset,
            @Param("limit") int limit
    );

    List<CouponVerificationRecord> findByDevice(
            @Param("deviceNo") String deviceNo,
            @Param("offset") int offset,
            @Param("limit") int limit
    );

    record CrmCouponCodeRow(
            String recordId,
            String couponNo,
            String couponName,
            String couponType,
            long discountAmountCent,
            String codeStatus,
            String payload,
            String goodsCode
    ) {
    }
}
