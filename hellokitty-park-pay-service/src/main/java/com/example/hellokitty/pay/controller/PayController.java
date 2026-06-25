package com.example.hellokitty.pay.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentStatusResponse;
import com.example.hellokitty.pay.dto.PrepayRequest;
import com.example.hellokitty.pay.dto.PrepayResponse;
import com.example.hellokitty.pay.dto.RefundRequest;
import com.example.hellokitty.pay.dto.RefundResponse;
import com.example.hellokitty.pay.provider.PaymentProviderRouter;
import com.example.hellokitty.pay.service.PayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * 支付服务对 BFF 暴露的内部接口。
 */
@Tag(name = "Pay 支付接口", description = "支付预下单、主动查询和渠道回调")
@RestController
@RequestMapping("/api/pay")
public class PayController {

    private static final Logger log = LoggerFactory.getLogger(PayController.class);

    private final PayService payService;

    private final PaymentProviderRouter providerRouter;

    private final ObjectMapper objectMapper;

    public PayController(PayService payService, PaymentProviderRouter providerRouter, ObjectMapper objectMapper) {
        this.payService = payService;
        this.providerRouter = providerRouter;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/status")
    @Operation(summary = "查询支付服务状态", description = "BFF 聚合模块状态时调用。")
    public ApiResponse<ModuleStatus> status() {
        log.info("pay.http.status");
        return ApiResponse.ok(payService.status());
    }

    /**
     * 创建微信或支付宝预支付单。
     */
    @PostMapping("/prepay")
    @Operation(summary = "创建预支付单", description = "创建本地支付流水并向微信或支付宝发起预支付。")
    public ApiResponse<PrepayResponse> prepay(@Valid @RequestBody PrepayRequest request) {
        log.info("pay.prepay orderNo={} channel={} amountCent={}",
                request.orderNo(), request.channel(), request.amountCent());
        return ApiResponse.ok(payService.prepay(request));
    }

    @PostMapping("/refunds")
    @Operation(summary = "创建支付退款", description = "记录支付退款流水，UAT mock 模式直接返回退款成功。")
    public ApiResponse<RefundResponse> refund(@Valid @RequestBody RefundRequest request) {
        log.info("pay.refund orderNo={} payNo={} refundNo={} amountCent={}",
                request.orderNo(), request.payNo(), request.refundNo(), request.amountCent());
        return ApiResponse.ok(payService.refund(request));
    }

    @GetMapping("/refunds/{refundNo}")
    @Operation(summary = "查询支付退款", description = "主动查询渠道退款状态，并同步本地支付退款流水。")
    public ApiResponse<RefundResponse> queryRefund(@PathVariable String refundNo) {
        log.info("pay.refund.query refundNo={}", refundNo);
        return ApiResponse.ok(payService.queryRefund(refundNo));
    }

    /**
     * 主动查询支付状态，必要时同步渠道已支付结果。
     */
    @GetMapping("/payments/{payNo}")
    @Operation(summary = "查询支付状态", description = "主动查询渠道支付状态，必要时同步本地支付流水并发布支付成功消息。")
    public ApiResponse<PaymentStatusResponse> queryStatus(
            @PathVariable String payNo,
            @RequestParam String userUuid
    ) {
        log.info("pay.query payNo={}", payNo);
        return ApiResponse.ok(payService.queryStatus(payNo, userUuid));
    }

    /**
     * 微信支付成功回调。
     */
    @PostMapping("/callback/wechat")
    @Operation(summary = "微信支付回调", description = "解析微信支付回调，幂等更新支付流水并发布支付成功消息。")
    public Map<String, String> wechatCallback(
            HttpServletRequest request,
            @RequestBody String rawBody
    ) {
        log.info("pay.callback.wechat bodySize={}", rawBody == null ? 0 : rawBody.length());
        PaymentCallbackResult result;
        try {
            result = providerRouter.get(PaymentChannel.WECHAT)
                    .parseCallback(request, rawBody, Map.of());
            log.info("pay.callback.wechat.parsed payNo={} amountCent={}",
                    result.payNo(), result.amountCent());
        } catch (RuntimeException exception) {
            payService.recordCallbackParseFailure(PaymentChannel.WECHAT, null, rawBody, exception);
            throw exception;
        }
        payService.handlePaidCallback(result);
        return Map.of("code", "SUCCESS", "message", "成功");
    }

    /**
     * 支付宝支付成功回调。
     */
    @PostMapping("/callback/alipay")
    @Operation(summary = "支付宝支付回调", description = "解析支付宝支付回调，幂等更新支付流水并发布支付成功消息。")
    public String alipayCallback(
            HttpServletRequest request,
            @RequestParam Map<String, String> formParams
    ) {
        log.info("pay.callback.alipay formKeys={}", formParams.keySet());
        PaymentCallbackResult result;
        try {
            result = providerRouter.get(PaymentChannel.ALIPAY)
                    .parseCallback(request, "", formParams);
            log.info("pay.callback.alipay.parsed payNo={} amountCent={}",
                    result.payNo(), result.amountCent());
        } catch (RuntimeException exception) {
            payService.recordCallbackParseFailure(
                    PaymentChannel.ALIPAY,
                    formParams.get("out_trade_no"),
                    safeJson(formParams),
                    exception
            );
            throw exception;
        }
        payService.handlePaidCallback(result);
        return "success";
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            return "{\"serializationFailed\":true}";
        }
    }
}
