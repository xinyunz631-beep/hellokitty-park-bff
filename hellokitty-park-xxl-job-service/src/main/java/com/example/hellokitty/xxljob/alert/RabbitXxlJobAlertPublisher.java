package com.example.hellokitty.xxljob.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * 将 XXL-JOB 执行告警发布到 RabbitMQ。
 */
@Component
public class RabbitXxlJobAlertPublisher implements XxlJobAlertPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitXxlJobAlertPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper;

    private final XxlJobAlertProperties properties;

    public RabbitXxlJobAlertPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            XxlJobAlertProperties properties
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Override
    public void publish(XxlJobExecutionAlertMessage message) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            String body = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(
                    properties.getMq().getExchange(),
                    properties.getMq().getRoutingKey(),
                    body,
                    rabbitMessage -> {
                        MessageProperties messageProperties = rabbitMessage.getMessageProperties();
                        messageProperties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                        messageProperties.setContentEncoding(StandardCharsets.UTF_8.name());
                        messageProperties.setMessageId(message.eventId());
                        messageProperties.setHeader("eventType", "XXL_JOB_EXECUTION");
                        messageProperties.setHeader("jobHandler", message.jobHandler());
                        messageProperties.setHeader("status", message.status().name());
                        return rabbitMessage;
                    }
            );
            log.info("xxl.job.alert.mq.published exchange={} routingKey={} eventId={} jobHandler={} status={}",
                    properties.getMq().getExchange(), properties.getMq().getRoutingKey(),
                    message.eventId(), message.jobHandler(), message.status());
        } catch (Exception exception) {
            log.warn("xxl.job.alert.mq.publish.failed eventId={} jobHandler={} errorType={} error={}",
                    message.eventId(), message.jobHandler(), exception.getClass().getSimpleName(), exception.getMessage());
        }
    }
}
