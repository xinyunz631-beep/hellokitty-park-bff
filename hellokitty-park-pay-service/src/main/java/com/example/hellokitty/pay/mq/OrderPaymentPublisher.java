package com.example.hellokitty.pay.mq;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.pay.config.PayProperties;
import com.example.hellokitty.pay.dto.PaymentNotifyMessage;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * 支付成功后向订单服务发送 MQ 消息。
 */
@Component
public class OrderPaymentPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderPaymentPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper;

    private final PayProperties properties;

    public OrderPaymentPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper, PayProperties properties) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    /**
     * 发送支付成功事件，订单服务后续绑定队列消费。
     */
    public void publishPaid(PaymentNotifyMessage message) {
        try {
            String body = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(
                    properties.getOrderMq().getExchange(),
                    properties.getOrderMq().getPaymentPaidRoutingKey(),
                    body,
                    rabbitMessage -> {
                        MessageProperties messageProperties = rabbitMessage.getMessageProperties();
                        messageProperties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                        messageProperties.setContentEncoding(StandardCharsets.UTF_8.name());
                        messageProperties.setMessageId(message.payNo());
                        messageProperties.setHeader("eventType", "PAYMENT_PAID");
                        messageProperties.setHeader("payNo", message.payNo());
                        messageProperties.setHeader("orderNo", message.orderNo());
                        return rabbitMessage;
                    }
            );
            log.info(
                    "已发送支付成功订单消息 exchange={} routingKey={} payNo={} orderNo={}",
                    properties.getOrderMq().getExchange(),
                    properties.getOrderMq().getPaymentPaidRoutingKey(),
                    message.payNo(),
                    message.orderNo()
            );
        } catch (JacksonException exception) {
            throw new BizException("PAY_ORDER_MQ_SERIALIZE_FAILED", "支付成功消息序列化失败");
        }
    }
}
