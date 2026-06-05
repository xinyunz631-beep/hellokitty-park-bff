package com.example.hellokitty.thirdparty.dto.zhiyoubao;

/**
 * 智游宝通用交易请求。
 *
 * @param transactionName 智游宝交易名
 * @param payloadXml      PWBRequest 中 identityInfo 之后的业务 XML 片段
 */
public record ZhiyoubaoGatewayRequest(
        String transactionName,
        String payloadXml
) {
}
