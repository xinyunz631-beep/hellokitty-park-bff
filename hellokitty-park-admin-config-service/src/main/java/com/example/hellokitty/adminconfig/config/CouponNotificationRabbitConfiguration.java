package com.example.hellokitty.adminconfig.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 会员券订阅消息 outbox 的 RabbitMQ 拓扑。
 */
@Configuration(proxyBeanMethods = false)
public class CouponNotificationRabbitConfiguration {

    public static final String QUEUE = "hellokitty.marketing.coupon-notification.queue";

    @Bean
    public TopicExchange couponNotificationExchange(
            @Value("${hellokitty.admin-config.coupon-notification.mq.exchange:hellokitty.marketing.exchange}") String exchange
    ) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue couponNotificationQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean
    public Binding couponNotificationBinding(
            Queue couponNotificationQueue,
            TopicExchange couponNotificationExchange,
            @Value("${hellokitty.admin-config.coupon-notification.mq.routing-key:marketing.coupon.notification}") String routingKey
    ) {
        return BindingBuilder.bind(couponNotificationQueue).to(couponNotificationExchange).with(routingKey);
    }
}
