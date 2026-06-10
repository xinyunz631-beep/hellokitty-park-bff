package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.client.ZhiyoubaoVerificationClient;
import com.example.hellokitty.adminconfig.client.ZhiyoubaoVerificationResult;
import com.example.hellokitty.adminconfig.dto.verifier.CouponVerificationResponse;
import com.example.hellokitty.adminconfig.dto.verifier.VerifyCouponRequest;
import com.example.hellokitty.adminconfig.mapper.CouponVerificationMapper;
import com.example.hellokitty.adminconfig.repository.model.CouponVerificationRecord;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 商米核销应用券码核销和记录查询服务。
 */
@Service
public class CouponVerificationService {

    private static final Logger log = LoggerFactory.getLogger(CouponVerificationService.class);

    private final CouponVerificationMapper mapper;

    private final ZhiyoubaoVerificationClient verificationClient;

    public CouponVerificationService(
            CouponVerificationMapper mapper,
            ZhiyoubaoVerificationClient verificationClient
    ) {
        this.mapper = mapper;
        this.verificationClient = verificationClient;
    }

    public CouponVerificationResponse verify(VerifyCouponRequest request) {
        String couponCode = request.couponCode().trim();
        String deviceNo = request.deviceNo().trim();
        String operatorAccountNo = operatorAccountNoByDevice(deviceNo);
        String operatorName = operatorNameByDevice(deviceNo);
        String verificationNo = claim(couponCode, deviceNo, operatorAccountNo, operatorName);
        log.info(
                "admin.coupon.verify.start verificationNo={} coupon={} deviceNo={} operator={}",
                verificationNo,
                maskedCoupon(couponCode),
                deviceNo,
                operatorName
        );

        ZhiyoubaoVerificationResult vendorResult;
        try {
            vendorResult = verificationClient.verify(couponCode, deviceNo);
        } catch (RuntimeException exception) {
            markFailed(verificationNo, "", exception.getMessage(), "", exception.getMessage());
            log.warn(
                    "admin.coupon.verify.failed verificationNo={} coupon={} error={}",
                    verificationNo,
                    maskedCoupon(couponCode),
                    exception.getMessage()
            );
            throw exception;
        }

        if (!vendorResult.success()) {
            String message = firstNonBlank(vendorResult.description(), "智游宝拒绝核销");
            markFailed(
                    verificationNo,
                    vendorResult.code(),
                    vendorResult.description(),
                    vendorResult.transactionName(),
                    message
            );
            throw new BizException("ADMIN_COUPON_VERIFICATION_REJECTED", message);
        }

        OffsetDateTime verifiedAt = OffsetDateTime.now();
        Map<String, String> fields = vendorResult.fields() == null ? Map.of() : vendorResult.fields();
        String couponName = firstNonBlank(
                fields.get("goodsName"),
                fields.get("ticketName"),
                fields.get("productName"),
                "智游宝电子券"
        );
        String vendorReference = firstNonBlank(
                fields.get("subOrderCode"),
                fields.get("orderCode"),
                fields.get("checkNo"),
                fields.get("verificationNo"),
                ""
        );
        String message = firstNonBlank(vendorResult.description(), "核销成功");
        int updated = mapper.markSuccess(
                verificationNo,
                limited(couponName, 255),
                limited(vendorResult.code(), 64),
                limited(vendorResult.description(), 512),
                limited(vendorResult.transactionName(), 128),
                limited(vendorReference, 128),
                limited(message, 512),
                verifiedAt
        );
        if (updated != 1) {
            throw new BizException("ADMIN_COUPON_VERIFICATION_STATE_CONFLICT", "核销记录状态已变化，请刷新记录");
        }
        log.info(
                "admin.coupon.verify.success verificationNo={} coupon={} vendorCode={}",
                verificationNo,
                maskedCoupon(couponCode),
                vendorResult.code()
        );
        return toResponse(requireRecord(verificationNo));
    }

    public List<CouponVerificationResponse> records(String deviceNo, int page, int pageSize) {
        String normalizedDeviceNo = StringUtils.hasText(deviceNo) ? deviceNo.trim() : "";
        if (!StringUtils.hasText(normalizedDeviceNo)) {
            throw new BizException("ADMIN_COUPON_DEVICE_NO_MISSING", "设备编号不能为空");
        }
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.min(Math.max(pageSize, 1), 100);
        int offset = (normalizedPage - 1) * normalizedSize;
        return mapper.findByDevice(normalizedDeviceNo, offset, normalizedSize)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private String claim(String couponCode, String deviceNo, String operatorAccountNo, String operatorName) {
        String verificationNo = nextVerificationNo();
        OffsetDateTime now = OffsetDateTime.now();
        int inserted = mapper.insertProcessing(
                verificationNo,
                couponCode,
                operatorAccountNo,
                operatorName,
                deviceNo,
                now
        );
        if (inserted == 1) {
            return verificationNo;
        }

        CouponVerificationRecord current = mapper.findByCouponCode(couponCode);
        if (current == null) {
            throw new BizException("ADMIN_COUPON_VERIFICATION_BUSY", "券码正在处理中，请稍后重试");
        }
        if ("SUCCESS".equals(current.status())) {
            throw new BizException("ADMIN_COUPON_ALREADY_VERIFIED", "该券已核销，请勿重复操作");
        }
        if ("PROCESSING".equals(current.status())) {
            throw new BizException("ADMIN_COUPON_VERIFICATION_BUSY", "券码正在处理中，请稍后重试");
        }

        int retried = mapper.retryFailed(
                verificationNo,
                couponCode,
                operatorAccountNo,
                operatorName,
                deviceNo,
                now
        );
        if (retried != 1) {
            throw new BizException("ADMIN_COUPON_VERIFICATION_BUSY", "券码状态已变化，请稍后重试");
        }
        return verificationNo;
    }

    private void markFailed(
            String verificationNo,
            String vendorCode,
            String vendorMessage,
            String vendorTransaction,
            String message
    ) {
        mapper.markFailed(
                verificationNo,
                limited(vendorCode, 64),
                limited(vendorMessage, 512),
                limited(vendorTransaction, 128),
                limited(firstNonBlank(message, "核销失败"), 512),
                OffsetDateTime.now()
        );
    }

    private CouponVerificationRecord requireRecord(String verificationNo) {
        CouponVerificationRecord record = mapper.findByVerificationNo(verificationNo);
        if (record == null) {
            throw new BizException("ADMIN_COUPON_RECORD_NOT_FOUND", "核销记录不存在");
        }
        return record;
    }

    private CouponVerificationResponse toResponse(CouponVerificationRecord record) {
        return new CouponVerificationResponse(
                record.verificationNo(),
                record.couponCode(),
                firstNonBlank(record.couponName(), "智游宝电子券"),
                record.status(),
                record.operatorName(),
                record.recordedAt().toInstant().toEpochMilli(),
                record.message()
        );
    }

    private String operatorAccountNoByDevice(String deviceNo) {
        return limited(deviceNo, 64);
    }

    private String operatorNameByDevice(String deviceNo) {
        return "设备-" + limited(deviceNo, 122);
    }

    private String nextVerificationNo() {
        String time = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "HX-" + time + "-" + random;
    }

    private String maskedCoupon(String couponCode) {
        if (couponCode.length() <= 6) {
            return "***";
        }
        return couponCode.substring(0, 3) + "***" + couponCode.substring(couponCode.length() - 3);
    }

    private String limited(String value, int maxLength) {
        String text = value == null ? "" : value;
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }
}
