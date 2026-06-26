package com.example.hellokitty.order.mq;

import com.example.hellokitty.order.dto.OrderRefundSucceededMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * 退款成功后发布订单退款事件，会员服务据此扣减成长值和 K 币。
 */
@Component
public class OrderRefundPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderRefundPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper;

    private final String exchange;

    private final String refundSucceededRoutingKey;

    public OrderRefundPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            @Value("${hellokitty.order.mq.exchange:hellokitty.order.exchange}") String exchange,
            @Value("${hellokitty.order.mq.refund-succeeded-routing-key:order.refund.succeeded}") String refundSucceededRoutingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.exchange = exchange;
        this.refundSucceededRoutingKey = refundSucceededRoutingKey;
    }

    public void publishRefundSucceeded(OrderRefundSucceededMessage message) {
        try {
            String body = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(
                    exchange,
                    refundSucceededRoutingKey,
                    body,
                    rabbitMessage -> {
                        MessageProperties messageProperties = rabbitMessage.getMessageProperties();
                        messageProperties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                        messageProperties.setContentEncoding(StandardCharsets.UTF_8.name());
                        messageProperties.setMessageId(message.refundNo());
                        messageProperties.setHeader("eventType", "ORDER_REFUND_SUCCEEDED");
                        messageProperties.setHeader("refundNo", message.refundNo());
                        messageProperties.setHeader("orderNo", message.orderNo());
                        return rabbitMessage;
                    }
            );
            log.info("order.refund.succeeded.published exchange={} routingKey={} refundNo={} orderNo={}",
                    exchange, refundSucceededRoutingKey, message.refundNo(), message.orderNo());
        } catch (JacksonException exception) {
            log.warn("order.refund.succeeded.serialize.failed refundNo={} orderNo={} message={}",
                    message.refundNo(), message.orderNo(), exception.getMessage());
        }
    }
}
