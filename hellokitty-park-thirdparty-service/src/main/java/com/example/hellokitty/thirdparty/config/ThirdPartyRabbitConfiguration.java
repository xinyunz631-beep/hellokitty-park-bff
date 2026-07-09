package com.example.hellokitty.thirdparty.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 三方服务发布订单相关 MQ 事件的拓扑配置。
 */
@Configuration(proxyBeanMethods = false)
public class ThirdPartyRabbitConfiguration {

    @Bean
    public TopicExchange thirdPartyOrderExchange(
            @Value("${hellokitty.thirdparty.mq.exchange:hellokitty.order.exchange}") String exchange
    ) {
        return new TopicExchange(exchange, true, false);
    }
}
