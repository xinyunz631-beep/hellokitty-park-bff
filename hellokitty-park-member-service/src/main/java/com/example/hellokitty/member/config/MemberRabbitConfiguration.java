package com.example.hellokitty.member.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 会员服务消费支付成功消息，用于 CRM 成长值入账。
 */
@Configuration
public class MemberRabbitConfiguration {

    public static final String PAYMENT_PAID_GROWTH_QUEUE = "hellokitty.member.payment-paid-growth.queue";

    @Bean
    public TopicExchange memberPaymentExchange(
            @Value("${hellokitty.member.mq.exchange:hellokitty.order.exchange}") String exchange
    ) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue memberPaymentPaidGrowthQueue() {
        return new Queue(PAYMENT_PAID_GROWTH_QUEUE, true);
    }

    @Bean
    public Binding memberPaymentPaidGrowthBinding(
            Queue memberPaymentPaidGrowthQueue,
            TopicExchange memberPaymentExchange,
            @Value("${hellokitty.member.mq.payment-paid-routing-key:order.payment.paid}") String routingKey
    ) {
        return BindingBuilder.bind(memberPaymentPaidGrowthQueue).to(memberPaymentExchange).with(routingKey);
    }
}
