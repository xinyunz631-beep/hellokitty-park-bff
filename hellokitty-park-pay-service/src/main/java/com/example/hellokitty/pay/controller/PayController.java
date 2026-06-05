package com.example.hellokitty.pay.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentStatusResponse;
import com.example.hellokitty.pay.dto.PrepayRequest;
import com.example.hellokitty.pay.dto.PrepayResponse;
import com.example.hellokitty.pay.provider.PaymentProviderRouter;
import com.example.hellokitty.pay.service.PayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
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
@RestController
@RequestMapping("/api/pay")
public class PayController {

    private final PayService payService;

    private final PaymentProviderRouter providerRouter;

    private final ObjectMapper objectMapper;

    public PayController(PayService payService, PaymentProviderRouter providerRouter, ObjectMapper objectMapper) {
        this.payService = payService;
        this.providerRouter = providerRouter;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/status")
    public ApiResponse<ModuleStatus> status() {
        return ApiResponse.ok(payService.status());
    }

    /**
     * 创建微信或支付宝预支付单。
     */
    @PostMapping("/prepay")
    public ApiResponse<PrepayResponse> prepay(@Valid @RequestBody PrepayRequest request) {
        return ApiResponse.ok(payService.prepay(request));
    }

    /**
     * 主动查询支付状态，必要时同步渠道已支付结果。
     */
    @GetMapping("/payments/{payNo}")
    public ApiResponse<PaymentStatusResponse> queryStatus(@PathVariable String payNo) {
        return ApiResponse.ok(payService.queryStatus(payNo));
    }

    /**
     * 微信支付成功回调。
     */
    @PostMapping("/callback/wechat")
    public Map<String, String> wechatCallback(
            HttpServletRequest request,
            @RequestBody String rawBody
    ) {
        PaymentCallbackResult result;
        try {
            result = providerRouter.get(PaymentChannel.WECHAT)
                    .parseCallback(request, rawBody, Map.of());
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
    public String alipayCallback(
            HttpServletRequest request,
            @RequestParam Map<String, String> formParams
    ) {
        PaymentCallbackResult result;
        try {
            result = providerRouter.get(PaymentChannel.ALIPAY)
                    .parseCallback(request, "", formParams);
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
