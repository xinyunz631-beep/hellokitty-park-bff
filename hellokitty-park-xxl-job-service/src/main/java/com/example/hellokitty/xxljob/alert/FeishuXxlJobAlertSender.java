package com.example.hellokitty.xxljob.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 将 XXL-JOB 执行结果发送成飞书卡片。
 */
@Component
public class FeishuXxlJobAlertSender implements XxlJobAlertSender {

    private static final Logger log = LoggerFactory.getLogger(FeishuXxlJobAlertSender.class);

    private final XxlJobAlertProperties properties;

    private final FeishuCredentialResolver credentialResolver;

    private final XxlJobFeishuCardBuilder cardBuilder;

    private final FeishuAlertClient alertClient;

    public FeishuXxlJobAlertSender(
            XxlJobAlertProperties properties,
            FeishuCredentialResolver credentialResolver,
            XxlJobFeishuCardBuilder cardBuilder,
            FeishuAlertClient alertClient
    ) {
        this.properties = properties;
        this.credentialResolver = credentialResolver;
        this.cardBuilder = cardBuilder;
        this.alertClient = alertClient;
    }

    @Override
    public void send(XxlJobExecutionAlertMessage message) {
        if (!properties.getFeishu().isEnabled()) {
            return;
        }
        FeishuCredentials credentials = credentialResolver.resolve()
                .orElseThrow(() -> new IllegalStateException("Feishu credentials are not configured"));
        alertClient.sendCard(credentials, cardBuilder.build(message));
        log.info("xxl.job.alert.feishu.card.sent eventId={} jobHandler={} status={}",
                message.eventId(), message.jobHandler(), message.status());
    }
}
