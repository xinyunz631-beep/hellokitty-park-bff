package com.example.hellokitty.xxljob.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 从 MQ 消费 XXL-JOB 执行结果并转发飞书。
 */
@Component
public class XxlJobAlertListener {

    private static final Logger log = LoggerFactory.getLogger(XxlJobAlertListener.class);

    private final ObjectMapper objectMapper;

    private final XxlJobAlertSender sender;

    public XxlJobAlertListener(ObjectMapper objectMapper, XxlJobAlertSender sender) {
        this.objectMapper = objectMapper;
        this.sender = sender;
    }

    @RabbitListener(queues = "${hellokitty.xxl-job.alert.mq.queue:hellokitty.alert.feishu.xxl-job.queue}")
    public void consume(String payload) {
        try {
            XxlJobExecutionAlertMessage message = objectMapper.readValue(payload, XxlJobExecutionAlertMessage.class);
            sender.send(message);
            log.info("xxl.job.alert.feishu.sent eventId={} jobHandler={} status={}",
                    message.eventId(), message.jobHandler(), message.status());
        } catch (Exception exception) {
            log.warn("xxl.job.alert.consume.failed errorType={} error={}",
                    exception.getClass().getSimpleName(), exception.getMessage());
        }
    }
}
