package com.example.hellokitty.xxljob.alert;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RabbitXxlJobAlertPublisherTest {

    @Test
    void publishShouldSendJsonMessageToConfiguredRoutingKey() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        XxlJobAlertProperties properties = new XxlJobAlertProperties();
        RabbitXxlJobAlertPublisher publisher = new RabbitXxlJobAlertPublisher(
                rabbitTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                properties
        );

        publisher.publish(successMessage());

        verify(rabbitTemplate).convertAndSend(
                eq("hellokitty.alert.exchange"),
                eq("alert.xxl-job.execution"),
                org.mockito.ArgumentMatchers.contains("\"jobHandler\":\"holidaySyncJobHandler\""),
                any(MessagePostProcessor.class)
        );
    }

    @Test
    void publishShouldSwallowRabbitFailuresSoJobResultIsNotChanged() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        XxlJobAlertProperties properties = new XxlJobAlertProperties();
        RabbitXxlJobAlertPublisher publisher = new RabbitXxlJobAlertPublisher(
                rabbitTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                properties
        );
        doThrow(new IllegalStateException("rabbit unavailable"))
                .when(rabbitTemplate)
                .convertAndSend(
                        any(String.class),
                        any(String.class),
                        any(String.class),
                        any(MessagePostProcessor.class)
                );

        assertThatCode(() -> publisher.publish(successMessage())).doesNotThrowAnyException();
    }

    private XxlJobExecutionAlertMessage successMessage() {
        return new XxlJobExecutionAlertMessage(
                "HKP-XXL-20260706051000001",
                "PROD",
                "holidaySyncJobHandler",
                "节假日同步",
                "2026,2027",
                XxlJobExecutionStatus.SUCCESS,
                OffsetDateTime.parse("2026-07-06T13:10:00+08:00"),
                OffsetDateTime.parse("2026-07-06T13:10:01+08:00"),
                1000L,
                Map.of("savedCount", 2),
                null,
                null
        );
    }
}
