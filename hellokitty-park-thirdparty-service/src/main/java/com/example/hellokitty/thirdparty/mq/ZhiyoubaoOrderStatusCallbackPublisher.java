package com.example.hellokitty.thirdparty.mq;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoOrderStatusCallbackMessage;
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
 * 智游宝订单状态回调 MQ 发布器，替代 Feign 直调 order-service。
 */
@Component
public class ZhiyoubaoOrderStatusCallbackPublisher {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoOrderStatusCallbackPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper;

    private final String exchange;

    private final String routingKey;

    public ZhiyoubaoOrderStatusCallbackPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            @Value("${hellokitty.thirdparty.mq.exchange:hellokitty.order.exchange}") String exchange,
            @Value("${hellokitty.thirdparty.mq.zhiyoubao-status-callback-routing-key:order.zhiyoubao.status.callback}") String routingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    public void publish(ZhiyoubaoOrderStatusCallbackMessage message) {
        try {
            String body = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(
                    exchange,
                    routingKey,
                    body,
                    rabbitMessage -> {
                        MessageProperties messageProperties = rabbitMessage.getMessageProperties();
                        messageProperties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                        messageProperties.setContentEncoding(StandardCharsets.UTF_8.name());
                        messageProperties.setHeader("eventType", "ZHIYOUBAO_ORDER_STATUS_CALLBACK");
                        if (message.orderCode() != null) {
                            messageProperties.setHeader("orderCode", message.orderCode());
                        }
                        return rabbitMessage;
                    }
            );
            log.info(
                    "thirdparty.zhiyoubao.callback.order-status.published exchange={} routingKey={} orderCode={} status={}",
                    exchange,
                    routingKey,
                    message.orderCode(),
                    message.status()
            );
        } catch (JacksonException exception) {
            throw new BizException("ZHIYOUBAO_CALLBACK_MQ_SERIALIZE_FAILED", "智游宝订单状态回调消息序列化失败");
        }
    }
}
