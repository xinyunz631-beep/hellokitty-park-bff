package com.example.hellokitty.pay.dto;

import com.example.hellokitty.pay.domain.PaymentChannel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * BFF 调用支付服务创建预支付单的请求。
 *
 * @param orderNo     订单号
 * @param sceneType   业务场景，TICKET/MALL/HOTEL，用于分场景选择商户号
 * @param channel     支付渠道
 * @param amountCent  支付金额，单位分
 * @param subject     支付标题；微信支付时映射到微信 API description（账单商品描述）
 * @param description 支付描述
 * @param attach      微信商户数据包，最长 128 个字符
 * @param appId         兼容字段；微信 JSAPI 下单主体以 pay 服务 Nacos active-app 配置为准
 * @param userUuid      本系统会员 UUID
 * @param channelOpenId 微信 openid 或支付宝 user_id/open_id
 * @param payerId       兼容字段，未传 channelOpenId 时作为渠道用户标识
 * @param goodsDetails  微信支付 detail.goods_detail 商品明细，可选
 */
public record PrepayRequest(
        @NotBlank(message = "订单号不能为空")
        String orderNo,

        String sceneType,

        @NotNull(message = "支付渠道不能为空")
        PaymentChannel channel,

        @Min(value = 1, message = "支付金额必须大于 0")
        long amountCent,

        @NotBlank(message = "支付标题不能为空")
        String subject,

        String description,

        @Size(max = 128, message = "微信商户数据不能超过128个字符")
        String attach,

        String appId,

        String userUuid,

        String channelOpenId,

        String payerId,

        @Valid
        List<PrepayGoodsDetail> goodsDetails
) {
}
