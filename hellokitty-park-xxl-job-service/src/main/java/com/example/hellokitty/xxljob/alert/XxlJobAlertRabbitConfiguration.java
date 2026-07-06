package com.example.hellokitty.xxljob.alert;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * XXL-JOB 告警 MQ 拓扑。
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(XxlJobAlertProperties.class)
public class XxlJobAlertRabbitConfiguration {

    @Bean
    public TopicExchange xxlJobAlertExchange(XxlJobAlertProperties properties) {
        return new TopicExchange(properties.getMq().getExchange(), true, false);
    }

    @Bean
    public Queue xxlJobFeishuAlertQueue(XxlJobAlertProperties properties) {
        return new Queue(properties.getMq().getQueue(), true);
    }

    @Bean
    public Binding xxlJobFeishuAlertBinding(
            Queue xxlJobFeishuAlertQueue,
            TopicExchange xxlJobAlertExchange,
            XxlJobAlertProperties properties
    ) {
        return BindingBuilder.bind(xxlJobFeishuAlertQueue)
                .to(xxlJobAlertExchange)
                .with(properties.getMq().getRoutingKey());
    }

    @Bean
    public XxlJobExecutionNotifier xxlJobExecutionNotifier(
            XxlJobAlertPublisher publisher,
            XxlJobAlertProperties properties
    ) {
        return new XxlJobExecutionNotifier(publisher, properties);
    }
}
