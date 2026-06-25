package com.example.hellokitty.order.mq;

import com.example.hellokitty.order.config.OrderRabbitConfiguration;
import com.example.hellokitty.order.dto.OrderPaymentPaidMessage;
import com.example.hellokitty.order.service.UnifiedOrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 支付成功后推动订单优惠券确认、库存确认和履约。
 */
@Component
public class OrderPaymentListener {

    private static final Logger log = LoggerFactory.getLogger(OrderPaymentListener.class);

    private final ObjectMapper objectMapper;

    private final UnifiedOrderService unifiedOrderService;

    public OrderPaymentListener(ObjectMapper objectMapper, UnifiedOrderService unifiedOrderService) {
        this.objectMapper = objectMapper;
        this.unifiedOrderService = unifiedOrderService;
    }

    @RabbitListener(queues = OrderRabbitConfiguration.PAYMENT_PAID_QUEUE)
    public void onPaymentPaid(String payload) throws Exception {
        OrderPaymentPaidMessage message = objectMapper.readValue(payload, OrderPaymentPaidMessage.class);
        log.info("order.payment.paid.received orderNo={} payNo={} amountCent={}",
                message.orderNo(), message.payNo(), message.amountCent());
        unifiedOrderService.handlePaymentPaid(message);
    }
}
