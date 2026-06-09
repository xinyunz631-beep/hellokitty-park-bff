package com.example.hellokitty.order.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 订单服务消费支付成功消息。
 */
@Configuration
public class OrderRabbitConfiguration {

    public static final String PAYMENT_PAID_QUEUE = "hellokitty.order.payment-paid.queue";

    @Bean
    public TopicExchange orderPaymentExchange(
            @Value("${hellokitty.order.mq.exchange:hellokitty.order.exchange}") String exchange
    ) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue orderPaymentPaidQueue() {
        return new Queue(PAYMENT_PAID_QUEUE, true);
    }

    @Bean
    public Binding orderPaymentPaidBinding(
            Queue orderPaymentPaidQueue,
            TopicExchange orderPaymentExchange,
            @Value("${hellokitty.order.mq.payment-paid-routing-key:order.payment.paid}") String routingKey
    ) {
        return BindingBuilder.bind(orderPaymentPaidQueue).to(orderPaymentExchange).with(routingKey);
    }
}
