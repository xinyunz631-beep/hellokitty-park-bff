package com.example.hellokitty.order.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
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

    public static final String ZHIYOUBAO_STATUS_CALLBACK_QUEUE = "hellokitty.order.zhiyoubao-status.queue";

    public static final String ZHIYOUBAO_STATUS_DEAD_LETTER_EXCHANGE =
            "hellokitty.order.zhiyoubao-status.dlx";

    public static final String ZHIYOUBAO_STATUS_DEAD_LETTER_QUEUE =
            "hellokitty.order.zhiyoubao-status.dlq";

    public static final String ZHIYOUBAO_STATUS_DEAD_LETTER_ROUTING_KEY =
            "order.zhiyoubao.status.dead";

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

    @Bean
    public Queue zhiyoubaoStatusCallbackQueue() {
        return new Queue(ZHIYOUBAO_STATUS_CALLBACK_QUEUE, true);
    }

    @Bean
    public Binding zhiyoubaoStatusCallbackBinding(
            Queue zhiyoubaoStatusCallbackQueue,
            TopicExchange orderPaymentExchange,
            @Value("${hellokitty.order.mq.zhiyoubao-status-callback-routing-key:order.zhiyoubao.status.callback}") String routingKey
    ) {
        return BindingBuilder.bind(zhiyoubaoStatusCallbackQueue).to(orderPaymentExchange).with(routingKey);
    }

    @Bean
    public DirectExchange zhiyoubaoStatusDeadLetterExchange() {
        return new DirectExchange(ZHIYOUBAO_STATUS_DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue zhiyoubaoStatusDeadLetterQueue() {
        return new Queue(ZHIYOUBAO_STATUS_DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Binding zhiyoubaoStatusDeadLetterBinding(
            Queue zhiyoubaoStatusDeadLetterQueue,
            DirectExchange zhiyoubaoStatusDeadLetterExchange
    ) {
        return BindingBuilder.bind(zhiyoubaoStatusDeadLetterQueue)
                .to(zhiyoubaoStatusDeadLetterExchange)
                .with(ZHIYOUBAO_STATUS_DEAD_LETTER_ROUTING_KEY);
    }
}
