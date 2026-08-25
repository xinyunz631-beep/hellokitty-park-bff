package com.example.hellokitty.order.runtime.verifier;

import com.example.hellokitty.order.service.OrderThirdPartyService;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.runtime.verifier.CouponVerificationResponse;
import com.example.hellokitty.order.runtime.verifier.VerifyCouponRequest;
import com.example.hellokitty.order.mapper.CouponRuntimeVerificationMapper;
import com.example.hellokitty.order.runtime.verifier.CouponVerificationRecord;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 商米核销应用 CRM 券码核销和记录查询服务。
 */
@Service
public class CouponRuntimeVerificationService {

    private static final Logger log = LoggerFactory.getLogger(CouponRuntimeVerificationService.class);

    private static final DateTimeFormatter SHENDA_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final CouponRuntimeVerificationMapper mapper;

    private final OrderThirdPartyService orderThirdPartyService;

    public CouponRuntimeVerificationService(
            CouponRuntimeVerificationMapper mapper,
            OrderThirdPartyService orderThirdPartyService
    ) {
        this.mapper = mapper;
        this.orderThirdPartyService = orderThirdPartyService;
    }

    @Transactional
    public CouponVerificationResponse verify(VerifyCouponRequest request) {
        String couponCode = request.couponCode().trim();
        String deviceNo = request.deviceNo().trim();
        String operatorAccountNo = operatorAccountNoByDevice(deviceNo);
        String operatorName = resolveOperatorName(request, deviceNo);
        CouponRuntimeVerificationMapper.CrmCouponCodeRow coupon = requireCrmCoupon(couponCode);
        ensureCouponUsable(coupon);
        String verificationNo = claim(couponCode, deviceNo, operatorAccountNo, operatorName);
        log.info(
                "admin.coupon.verify.start verificationNo={} coupon={} deviceNo={} operator={}",
                verificationNo,
                maskedCoupon(couponCode),
                deviceNo,
                operatorName
        );

        OffsetDateTime verifiedAt = OffsetDateTime.now();
        int used = mapper.markCrmCouponCodeUsed(coupon.recordId(), verificationNo, deviceNo, verifiedAt);
        if (used != 1) {
            markFailed(verificationNo, "CRM_STATE_CONFLICT", "券码状态已变化", "CRM", "券码状态已变化，请刷新后重试");
            throw new BizException("ADMIN_COUPON_VERIFICATION_STATE_CONFLICT", "券码状态已变化，请刷新后重试");
        }

        ShendaMobileApiResponse shendaResponse = null;
        String shendaMessage = "深大券订单上报成功";
        try {
            shendaResponse = orderThirdPartyService.uploadShendaBill(shendaCouponBill(verificationNo, coupon, deviceNo, verifiedAt));
        } catch (RuntimeException exception) {
            shendaMessage = "深大券订单待补偿：" + firstNonBlank(exception.getMessage(), "上报失败");
            log.error(
                    "admin.coupon.verify.shenda.compensation.required verificationNo={} coupon={} error={}",
                    verificationNo,
                    maskedCoupon(couponCode),
                    firstNonBlank(exception.getMessage(), "上报失败"),
                    exception
            );
        }

        String message = firstNonBlank(shendaMessage, "核销成功");
        int updated = mapper.markSuccess(
                verificationNo,
                limited(coupon.couponName(), 255),
                limited(shendaResponse == null ? "PENDING_COMPENSATION" : "SUCCESS", 64),
                limited(shendaMessage, 512),
                "SHENDA_COUPON_BILL",
                limited(verificationNo, 128),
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
                shendaResponse == null ? "PENDING_COMPENSATION" : "SUCCESS"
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

    private CouponRuntimeVerificationMapper.CrmCouponCodeRow requireCrmCoupon(String couponCode) {
        CouponRuntimeVerificationMapper.CrmCouponCodeRow coupon = mapper.findCrmCouponCodeForVerify(couponCode);
        if (coupon == null) {
            throw new BizException("ADMIN_COUPON_NOT_FOUND", "CRM券码不存在");
        }
        return coupon;
    }

    private void ensureCouponUsable(CouponRuntimeVerificationMapper.CrmCouponCodeRow coupon) {
        String status = firstNonBlank(coupon.codeStatus(), "").toLowerCase();
        if (List.of("used", "redeemed", "void", "disabled", "expired").contains(status)) {
            throw new BizException("ADMIN_COUPON_NOT_USABLE", "CRM券码不可核销，当前状态：" + coupon.codeStatus());
        }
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

    private ShendaBillUploadRequest shendaCouponBill(
            String verificationNo,
            CouponRuntimeVerificationMapper.CrmCouponCodeRow coupon,
            String deviceNo,
            OffsetDateTime verifiedAt
    ) {
        String timestamp = SHENDA_TIME_FORMATTER.format(LocalDateTime.now());
        return new ShendaBillUploadRequest(
                timestamp,
                verificationNo,
                timestamp,
                "PARK",
                "CRM",
                List.of(shendaCouponGoods(coupon, deviceNo, verificationNo)),
                List.of(shendaCouponPay(coupon, verificationNo, verifiedAt))
        );
    }

    private Map<String, Object> shendaCouponGoods(
            CouponRuntimeVerificationMapper.CrmCouponCodeRow coupon,
            String deviceNo,
            String verificationNo
    ) {
        Map<String, Object> goods = new LinkedHashMap<>();
        goods.put("lineNo", "1");
        goods.put("goodsCode", firstNonBlank(coupon.goodsCode(), coupon.couponNo()));
        goods.put("goodsName", coupon.couponName());
        goods.put("goodsType", "CRM_COUPON");
        goods.put("quantity", 1);
        goods.put("price", yuan(coupon.discountAmountCent()));
        goods.put("amount", yuan(coupon.discountAmountCent()));
        goods.put("discountAmount", yuan(coupon.discountAmountCent()));
        goods.put("deviceNo", deviceNo);
        goods.put("verificationNo", verificationNo);
        return goods;
    }

    private Map<String, Object> shendaCouponPay(
            CouponRuntimeVerificationMapper.CrmCouponCodeRow coupon,
            String verificationNo,
            OffsetDateTime verifiedAt
    ) {
        Map<String, Object> pay = new LinkedHashMap<>();
        pay.put("payNo", verificationNo);
        pay.put("payType", "CRM_COUPON");
        pay.put("amount", BigDecimal.ZERO);
        pay.put("discountAmount", yuan(coupon.discountAmountCent()));
        pay.put("verifiedAt", verifiedAt.toString());
        return pay;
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
                firstNonBlank(record.couponName(), "CRM优惠券"),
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

    private String resolveOperatorName(VerifyCouponRequest request, String deviceNo) {
        if (StringUtils.hasText(request.operatorName())) {
            return limited(request.operatorName().trim(), 128);
        }
        return operatorNameByDevice(deviceNo);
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

    private BigDecimal yuan(long amountCent) {
        return BigDecimal.valueOf(amountCent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
