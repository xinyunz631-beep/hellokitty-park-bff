package com.example.hellokitty.pay.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 支付服务发送给订单服务的 MQ 拓扑。
 */
@Configuration(proxyBeanMethods = false)
public class PayRabbitConfiguration {

    /**
     * 支付成功事件交换机，订单服务后续绑定自己的队列消费。
     */
    @Bean
    public TopicExchange orderPaymentExchange(PayProperties properties) {
        return new TopicExchange(properties.getOrderMq().getExchange(), true, false);
    }
}
