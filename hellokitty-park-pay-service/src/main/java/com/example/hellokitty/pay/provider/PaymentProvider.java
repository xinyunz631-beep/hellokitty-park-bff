package com.example.hellokitty.pay.provider;

import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentQueryResult;
import com.example.hellokitty.pay.dto.PrepayRequest;
import com.example.hellokitty.pay.dto.RefundRequest;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

/**
 * 支付渠道适配器。
 */
public interface PaymentProvider {

    /**
     * 当前适配器支持的支付渠道。
     */
    PaymentChannel channel();

    /**
     * 向渠道发起预支付。
     */
    ChannelPrepayResult prepay(PaymentRecord record);

    /**
     * 向渠道发起预支付，并允许渠道适配器读取额外的下单明细。
     */
    default ChannelPrepayResult prepay(PaymentRecord record, PrepayRequest request) {
        return prepay(record);
    }

    /**
     * 向渠道发起退款。
     */
    ChannelRefundResult refund(PaymentRecord record, RefundRequest request);

    /**
     * 主动向渠道查询退款状态。
     */
    ChannelRefundResult queryRefund(PaymentRecord record, String refundNo);

    /**
     * 解析并验签支付渠道回调。
     */
    PaymentCallbackResult parseCallback(HttpServletRequest request, String rawBody, Map<String, String> formParams);

    /**
     * 主动向支付渠道查询支付状态。
     */
    PaymentQueryResult queryStatus(PaymentRecord record);
}
