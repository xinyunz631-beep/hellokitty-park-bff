package com.example.hellokitty.thirdparty.mq;

import com.example.hellokitty.common.order.PosReturnConfirmedMessage;
import com.example.hellokitty.common.order.PosSaleConfirmedMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * POS 线下销售/退货成交同步 MQ 发布器，替代 Feign 直调 order-service。
 * POS 收银已成功，同步失败只告警不阻断，原单数据在 thirdparty_pos_mobile_order 可重放补偿。
 */
@Component
public class PosOrderSyncPublisher {

    private static final Logger log = LoggerFactory.getLogger(PosOrderSyncPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper;

    private final String exchange;

    private final String saleRoutingKey;

    private final String returnRoutingKey;

    public PosOrderSyncPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            @Value("${hellokitty.thirdparty.mq.exchange:hellokitty.order.exchange}") String exchange,
            @Value("${hellokitty.thirdparty.mq.pos-sale-confirmed-routing-key:order.pos.sale.confirmed}") String saleRoutingKey,
            @Value("${hellokitty.thirdparty.mq.pos-return-confirmed-routing-key:order.pos.return.confirmed}") String returnRoutingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.exchange = exchange;
        this.saleRoutingKey = saleRoutingKey;
        this.returnRoutingKey = returnRoutingKey;
    }

    /**
     * 发布 POS 销售成交事件，order-service 消费后落 park_order 线下已履约单。
     */
    public void publishSale(PosSaleConfirmedMessage message) {
        publish(saleRoutingKey, "POS_SALE_CONFIRMED", message.orderNo(), message, "sale");
    }

    /**
     * 发布 POS 退货成交事件，order-service 消费后落 park_order_refund 并推进退款状态。
     */
    public void publishReturn(PosReturnConfirmedMessage message) {
        publish(returnRoutingKey, "POS_RETURN_CONFIRMED", message.orderNo(), message, "return");
    }

    private void publish(String routingKey, String eventType, String orderNo, Object message, String operation) {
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
                        messageProperties.setHeader("eventType", eventType);
                        if (orderNo != null) {
                            messageProperties.setHeader("orderCode", orderNo);
                        }
                        return rabbitMessage;
                    }
            );
            log.info(
                    "thirdparty.pos.order.sync.{}.published exchange={} routingKey={} orderNo={}",
                    operation,
                    exchange,
                    routingKey,
                    orderNo
            );
        } catch (Exception exception) {
            // 不向上抛出：POS 收银已成交，同步失败由告警和 thirdparty_pos_mobile_order 重放兜底。
            log.warn(
                    "thirdparty.pos.order.sync.{}.failed exchange={} routingKey={} orderNo={} errorType={} error={}",
                    operation,
                    exchange,
                    routingKey,
                    orderNo,
                    exception.getClass().getSimpleName(),
                    exception.getMessage()
            );
        }
    }
}
