package com.example.hellokitty.adminconfig.mq;

import com.example.hellokitty.adminconfig.client.AdminWechatSubscribeMessageClient;
import com.example.hellokitty.adminconfig.config.CouponNotificationRabbitConfiguration;
import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessageSendRequest;
import com.example.hellokitty.adminconfig.dto.thirdparty.WechatSubscribeMessageSendResult;
import com.example.hellokitty.adminconfig.mapper.CouponNotificationCouponRow;
import com.example.hellokitty.adminconfig.mapper.CouponNotificationEventRow;
import com.example.hellokitty.adminconfig.mapper.CouponNotificationMapper;
import com.example.hellokitty.adminconfig.service.CouponNotificationMessageDataFactory;
import com.example.hellokitty.common.api.ApiResponse;
import feign.FeignException;
import feign.RetryableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;

/**
 * 消费会员券通知 MQ 事件，查询真实券实例后调用微信订阅消息适配器。
 */
@Component
public class CouponNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(CouponNotificationListener.class);
    private static final String COUPON_ISSUED = "COUPON_ISSUED";
    private static final String COUPON_EXPIRY_REMINDER = "COUPON_EXPIRY_REMINDER";
    private static final String ISSUED_TEMPLATE_KEY = "coupon-issued";
    private static final String EXPIRY_TEMPLATE_KEY = "coupon-expiry-reminder";
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final CouponNotificationMapper mapper;
    private final AdminWechatSubscribeMessageClient subscribeMessageClient;
    private final CouponNotificationMessageDataFactory dataFactory;

    public CouponNotificationListener(
            CouponNotificationMapper mapper,
            AdminWechatSubscribeMessageClient subscribeMessageClient,
            CouponNotificationMessageDataFactory dataFactory
    ) {
        this.mapper = mapper;
        this.subscribeMessageClient = subscribeMessageClient;
        this.dataFactory = dataFactory;
    }

    /** 处理一条券通知事件；微信拒绝或结果不明时落账，不自动重复消耗一次性授权。 */
    @RabbitListener(queues = CouponNotificationRabbitConfiguration.QUEUE)
    public void consume(String eventId) {
        CouponNotificationEventRow event = mapper.findEventById(eventId);
        if (event == null || terminal(event.notificationStatus())) {
            return;
        }
        CouponNotificationCouponRow coupon = mapper.findCouponDetailsByCouponNo(event.couponNo());
        if (coupon == null) {
            complete(event, "FAILED", null, "COUPON_NOTIFICATION_COUPON_NOT_FOUND", "优惠券实例不存在");
            return;
        }
        if (COUPON_EXPIRY_REMINDER.equals(event.eventType()) && !isCurrentExpiryReminder(event, coupon)) {
            complete(event, "SKIPPED", null, "COUPON_NOTIFICATION_NO_LONGER_ELIGIBLE", "券状态或到期日已变化，跳过过期提醒");
            return;
        }
        if (!StringUtils.hasText(coupon.appId()) || !StringUtils.hasText(coupon.openId())
                || !"WECHAT".equalsIgnoreCase(coupon.platform())) {
            complete(event, "FAILED", null, "COUPON_NOTIFICATION_WECHAT_IDENTITY_REQUIRED", "会员当前没有可用的小程序微信身份");
            return;
        }
        if (coupon.validEndAt() == null || coupon.issuedAt() == null) {
            complete(event, "FAILED", null, "COUPON_NOTIFICATION_VALIDITY_REQUIRED", "券实例缺少实际发放时间或到期时间");
            return;
        }

        String templateKey;
        Map<String, Map<String, String>> data;
        if (COUPON_ISSUED.equals(event.eventType())) {
            templateKey = ISSUED_TEMPLATE_KEY;
            data = dataFactory.issued(coupon);
        } else if (COUPON_EXPIRY_REMINDER.equals(event.eventType())) {
            templateKey = EXPIRY_TEMPLATE_KEY;
            data = dataFactory.expiryReminder(coupon);
        } else {
            complete(event, "FAILED", null, "COUPON_NOTIFICATION_EVENT_TYPE_INVALID", "会员券通知事件类型无效");
            return;
        }

        try {
            ApiResponse<WechatSubscribeMessageSendResult> response = subscribeMessageClient.send(
                    templateKey,
                    new WechatSubscribeMessageSendRequest(
                            coupon.appId(),
                            coupon.openId(),
                            data,
                            null,
                            null,
                            "zh_CN",
                            event.eventId()
                    )
            );
            if (response == null || !response.success() || response.data() == null || !response.data().accepted()) {
                complete(event, "FAILED", null,
                        response == null ? "WECHAT_SUBSCRIBE_MESSAGE_SEND_FAILED" : safeCode(response.code()),
                        "微信未受理会员券订阅消息");
                return;
            }
            complete(event, "SENT", response.data().msgid(), null, null);
            log.info("admin-config.coupon-notification.sent eventType={} replayed={}",
                    event.eventType(), response.data().replayed());
        } catch (RuntimeException exception) {
            boolean unknown = exception instanceof RetryableException
                    || exception instanceof FeignException feignException
                    && (feignException.status() < 0 || feignException.status() >= 500);
            complete(event,
                    unknown ? "UNKNOWN" : "FAILED",
                    null,
                    unknown ? "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN" : "WECHAT_SUBSCRIBE_MESSAGE_SEND_REJECTED",
                    unknown ? "微信发送结果不确定，未自动重发" : "微信拒绝会员券订阅消息");
            log.warn("admin-config.coupon-notification.send-failed eventType={} status={} errorType={}",
                    event.eventType(), unknown ? "UNKNOWN" : "FAILED", exception.getClass().getSimpleName());
        }
    }

    private boolean isCurrentExpiryReminder(CouponNotificationEventRow event, CouponNotificationCouponRow coupon) {
        if (!"AVAILABLE".equals(coupon.couponStatus()) && !"LOCKED".equals(coupon.couponStatus())) {
            return false;
        }
        LocalDate currentExpiryDate = coupon.validEndAt().atZoneSameInstant(SHANGHAI).toLocalDate();
        return event.targetExpiryDate() != null && event.targetExpiryDate().equals(currentExpiryDate);
    }

    private void complete(
            CouponNotificationEventRow event,
            String status,
            String messageId,
            String errorCode,
            String errorMessage
    ) {
        OffsetDateTime now = OffsetDateTime.now(SHANGHAI);
        mapper.completeEvent(event.eventId(), status, messageId, errorCode, errorMessage, now);
        if (COUPON_ISSUED.equals(event.eventType())) {
            mapper.updateGrantOperationResult(event.couponNo(),
                    "SENT".equals(status) ? "SENT" : "FAILED".equals(status) ? "FAILED" : "UNKNOWN",
                    messageId,
                    errorCode,
                    errorMessage,
                    now);
        }
    }

    private static boolean terminal(String status) {
        return "SENT".equals(status) || "FAILED".equals(status) || "UNKNOWN".equals(status) || "SKIPPED".equals(status);
    }

    private static String safeCode(String code) {
        return StringUtils.hasText(code) ? code.substring(0, Math.min(96, code.length())) : "WECHAT_SUBSCRIBE_MESSAGE_SEND_FAILED";
    }
}
