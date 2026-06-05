package com.example.hellokitty.bff.controller.pay;

import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * BFF 支付接口，只做安全校验后的内部转发。
 */
@Tag(name = "BFF 支付接口", description = "小程序支付预下单入口")
@RestController
@RequestMapping("/api/bff/pay")
public class BffPayController {

    private static final Logger log = LoggerFactory.getLogger(BffPayController.class);

    private final PayClient payClient;

    public BffPayController(PayClient payClient) {
        this.payClient = payClient;
    }

    /**
     * 创建微信或支付宝预支付单。
     */
    @PostMapping("/prepay")
    @Operation(summary = "创建预支付单", description = "BFF 校验 JWT 和请求签名后，转发到 pay 服务创建支付流水。")
    public ApiResponse<Map<String, Object>> prepay(@RequestBody Map<String, Object> request) {
        log.info("bff.pay.prepay orderNo={} channel={} amountCent={}",
                request.get("orderNo"), request.get("channel"), request.get("amountCent"));
        return payClient.prepay(request);
    }

    /**
     * 主动查询支付状态。
     */
    @GetMapping("/payments/{payNo}")
    @Operation(summary = "查询支付状态", description = "BFF 转发到 pay 服务，pay 服务会主动查询渠道并同步本地支付流水。")
    public ApiResponse<Map<String, Object>> queryStatus(@PathVariable String payNo) {
        log.info("bff.pay.query payNo={}", payNo);
        return payClient.queryStatus(payNo);
    }
}
