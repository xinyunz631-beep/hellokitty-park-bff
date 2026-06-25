package com.example.hellokitty.member.mq;

import com.example.hellokitty.member.config.MemberRabbitConfiguration;
import com.example.hellokitty.member.dto.MemberPaymentPaidMessage;
import com.example.hellokitty.member.service.MemberGrowthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 支付成功后推动 CRM 成长值和 K 币入账。
 */
@Component
public class MemberPaymentPaidListener {

    private static final Logger log = LoggerFactory.getLogger(MemberPaymentPaidListener.class);

    private final ObjectMapper objectMapper;

    private final MemberGrowthService memberGrowthService;

    public MemberPaymentPaidListener(ObjectMapper objectMapper, MemberGrowthService memberGrowthService) {
        this.objectMapper = objectMapper;
        this.memberGrowthService = memberGrowthService;
    }

    @RabbitListener(queues = MemberRabbitConfiguration.PAYMENT_PAID_GROWTH_QUEUE)
    public void onPaymentPaid(String payload) throws Exception {
        MemberPaymentPaidMessage message = objectMapper.readValue(payload, MemberPaymentPaidMessage.class);
        MemberGrowthService.GrowthPostingResult result = memberGrowthService.postPaymentGrowth(message);
        if (result.posted()) {
            log.info("member.growth.payment.paid.posted orderNo={} memberNo={} growthValue={} pointsValue={}",
                    result.orderNo(), result.memberNo(), result.growthValue(), result.pointsValue());
            return;
        }
        log.info("member.growth.payment.paid.skipped orderNo={} reason={}", result.orderNo(), result.reason());
    }
}
