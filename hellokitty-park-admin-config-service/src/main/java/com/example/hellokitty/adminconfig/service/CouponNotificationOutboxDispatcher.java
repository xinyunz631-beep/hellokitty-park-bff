package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.config.CouponNotificationRabbitConfiguration;
import com.example.hellokitty.adminconfig.mapper.CouponNotificationMapper;
import com.example.hellokitty.adminconfig.mapper.CouponNotificationEventRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 定时将事务 outbox 中的会员券通知事件投递到 RabbitMQ。
 */
@Component
public class CouponNotificationOutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(CouponNotificationOutboxDispatcher.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final int BATCH_SIZE = 50;

    private final CouponNotificationMapper mapper;
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String routingKey;

    public CouponNotificationOutboxDispatcher(
            CouponNotificationMapper mapper,
            RabbitTemplate rabbitTemplate,
            @Value("${hellokitty.admin-config.coupon-notification.mq.exchange:hellokitty.marketing.exchange}") String exchange,
            @Value("${hellokitty.admin-config.coupon-notification.mq.routing-key:marketing.coupon.notification}") String routingKey
    ) {
        this.mapper = mapper;
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    /** 每秒投递一批待处理 outbox 事件，MQ 消息体只包含内部事件编号。 */
    @Scheduled(fixedDelayString = "${hellokitty.admin-config.coupon-notification.mq.poll-delay-ms:1000}")
    public void dispatchPendingEvents() {
        OffsetDateTime now = OffsetDateTime.now(SHANGHAI);
        List<CouponNotificationEventRow> events = mapper.findPendingEvents(now, BATCH_SIZE);
        for (CouponNotificationEventRow event : events) {
            try {
                rabbitTemplate.convertAndSend(exchange, routingKey, event.eventId());
                mapper.markQueued(event.eventId(), OffsetDateTime.now(SHANGHAI));
            } catch (RuntimeException exception) {
                int attempt = event.attemptCount() == null ? 0 : event.attemptCount();
                long retrySeconds = Math.min(300, 1L << Math.min(attempt, 8));
                mapper.schedulePublishRetry(
                        event.eventId(),
                        "COUPON_NOTIFICATION_MQ_PUBLISH_FAILED",
                        "会员券通知事件暂未投递到消息队列",
                        OffsetDateTime.now(SHANGHAI).plus(Duration.ofSeconds(retrySeconds)),
                        OffsetDateTime.now(SHANGHAI)
                );
                log.warn("admin-config.coupon-notification.mq.publish-failed eventType={} errorType={}",
                        event.eventType(), exception.getClass().getSimpleName());
            }
        }
    }
}
