package com.example.hellokitty.thirdparty.controller;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import com.example.hellokitty.thirdparty.service.pos.PosMobileApiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * POS 旧 CRM mobileapi 兼容入口；POS 切换域名后仍按原表单协议调用。
 */
@Tag(name = "POS 旧 CRM mobileapi 兼容接口", description = "提供旧 CRM 表单协议兼容入口，供 POS 只切换域名接入")
@RestController
public class PosMobileApiController {

    private static final Logger log = LoggerFactory.getLogger(PosMobileApiController.class);

    private final PosMobileApiService posMobileApiService;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final PosLegacyResponseEncoder responseEncoder;

    public PosMobileApiController(PosMobileApiService posMobileApiService,
                                  ThirdPartyApiCallLogRepository callLogRepository,
                                  PosLegacyResponseEncoder responseEncoder) {
        this.posMobileApiService = posMobileApiService;
        this.callLogRepository = callLogRepository;
        this.responseEncoder = responseEncoder;
    }

    /**
     * POS 登录接口，返回旧系统 externalLoginKey。
     */
    @PostMapping({"/mobileapi/control/login", "/control/mobileapi/login"})
    @Operation(summary = "POS 登录", description = "兼容旧 CRM mobileapi 登录协议，返回 externalLoginKey。")
    public ResponseEntity<byte[]> login(@RequestParam MultiValueMap<String, String> form) {
        return legacyCall("login", form, () -> posMobileApiService.login(form));
    }

    /**
     * POS 订单试算接口，按会员码、商品、门店和优惠券计算可用优惠。
     */
    @PostMapping({"/mobileapi/control/tryCalcOrder", "/control/mobileapi/tryCalcOrder"})
    @Operation(summary = "POS 订单试算", description = "兼容旧 CRM tryCalcOrder 表单协议。")
    public ResponseEntity<byte[]> tryCalcOrder(@RequestParam MultiValueMap<String, String> form) {
        return legacyCall("tryCalcOrder", form, () -> posMobileApiService.tryCalcOrder(form));
    }

    /**
     * POS 下单确认接口，核销本次订单使用的优惠。
     */
    @PostMapping({"/mobileapi/control/confirmOrder", "/control/mobileapi/confirmOrder"})
    @Operation(summary = "POS 下单确认", description = "兼容旧 CRM confirmOrder 表单协议。")
    public ResponseEntity<byte[]> confirmOrder(@RequestParam MultiValueMap<String, String> form) {
        return legacyCall("confirmOrder", form, () -> posMobileApiService.confirmOrder(form));
    }

    /**
     * POS 退货试算接口，只计算本次退货可退金额，不变更券状态。
     */
    @PostMapping({"/mobileapi/control/tryCalcReturnGoods", "/control/mobileapi/tryCalcReturnGoods"})
    @Operation(summary = "POS 退货试算", description = "兼容旧 CRM tryCalcReturnGoods 表单协议。")
    public ResponseEntity<byte[]> tryCalcReturnGoods(@RequestParam MultiValueMap<String, String> form) {
        return legacyCall("tryCalcReturnGoods", form, () -> posMobileApiService.tryCalcReturnGoods(form));
    }

    /**
     * POS 退货确认接口，退回订单已核销的优惠券。
     */
    @PostMapping({"/mobileapi/control/confirmReturnGoods", "/control/mobileapi/confirmReturnGoods"})
    @Operation(summary = "POS 退货确认", description = "兼容旧 CRM confirmReturnGoods 表单协议。")
    public ResponseEntity<byte[]> confirmReturnGoods(@RequestParam MultiValueMap<String, String> form) {
        return legacyCall("confirmReturnGoods", form, () -> posMobileApiService.confirmReturnGoods(form));
    }

    private ResponseEntity<byte[]> legacyCall(
            String operation,
            MultiValueMap<String, String> form,
            Supplier<Map<String, Object>> supplier
    ) {
        log.info("thirdparty.pos.mobileapi.call.start operation={}", operation);
        Instant start = Instant.now();
        try {
            Map<String, Object> response = supplier.get();
            log.info("thirdparty.pos.mobileapi.call.success operation={} responseKeys={}",
                    operation, response.keySet());
            saveCallLog(operation, form, response, "SUCCESS", null, null, start);
            return responseEncoder.encode(response);
        } catch (BizException exception) {
            log.warn("thirdparty.pos.mobileapi.call.failed operation={} code={} error={}",
                    operation, exception.code(), exception.getMessage());
            Map<String, Object> response = error(exception.getMessage());
            saveCallLog(operation, form, response, "FAILED", exception.code(), exception.getMessage(), start);
            return responseEncoder.encode(response);
        } catch (RuntimeException exception) {
            log.error("thirdparty.pos.mobileapi.call.failed operation={} error={}",
                    operation, exception.getMessage(), exception);
            Map<String, Object> response = error("系统繁忙，请稍后重试");
            saveCallLog(operation, form, response, "FAILED", exception.getClass().getSimpleName(), exception.getMessage(), start);
            return responseEncoder.encode(response);
        }
    }

    private Map<String, Object> error(String message) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("_ERROR_MESSAGE_", message);
        return response;
    }

    private void saveCallLog(String operation, MultiValueMap<String, String> form, Map<String, Object> response,
                             String status, String errorCode, String errorMessage, Instant start) {
        callLogRepository.save(new ThirdPartyApiCallLogRecord(
                "POS_LEGACY_MOBILEAPI",
                operation,
                "/mobileapi/control/" + operation,
                "POST",
                first(form, "billNum", "orderId"),
                sanitize(form),
                sanitize(response),
                null,
                status,
                null,
                errorCode,
                errorMessage,
                Duration.between(start, Instant.now()).toMillis()
        ));
    }

    private Map<String, Object> sanitize(MultiValueMap<String, String> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (form == null) {
            return payload;
        }
        form.forEach((key, value) -> payload.put(key, sensitiveKey(key) ? "***" : value));
        return payload;
    }

    private Map<String, Object> sanitize(Map<String, Object> source) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (source == null) {
            return payload;
        }
        source.forEach((key, value) -> payload.put(key, sensitiveKey(key) ? "***" : value));
        return payload;
    }

    private boolean sensitiveKey(String key) {
        String normalized = key == null ? "" : key.toLowerCase();
        return normalized.contains("password")
                || normalized.contains("token")
                || normalized.contains("key")
                || normalized.contains("partyid");
    }

    private String first(MultiValueMap<String, String> form, String firstKey, String secondKey) {
        if (form == null) {
            return null;
        }
        String firstValue = form.getFirst(firstKey);
        return firstValue == null || firstValue.isBlank() ? form.getFirst(secondKey) : firstValue;
    }
}
