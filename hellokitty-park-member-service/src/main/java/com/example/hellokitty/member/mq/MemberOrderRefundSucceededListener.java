package com.example.hellokitty.member.mq;

import com.example.hellokitty.member.config.MemberRabbitConfiguration;
import com.example.hellokitty.member.dto.MemberOrderRefundSucceededMessage;
import com.example.hellokitty.member.service.MemberGrowthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 订单退款成功后扣减 CRM 成长值和 K 币。
 */
@Component
public class MemberOrderRefundSucceededListener {

    private static final Logger log = LoggerFactory.getLogger(MemberOrderRefundSucceededListener.class);

    private final ObjectMapper objectMapper;

    private final MemberGrowthService memberGrowthService;

    public MemberOrderRefundSucceededListener(ObjectMapper objectMapper, MemberGrowthService memberGrowthService) {
        this.objectMapper = objectMapper;
        this.memberGrowthService = memberGrowthService;
    }

    @RabbitListener(queues = MemberRabbitConfiguration.REFUND_SUCCEEDED_GROWTH_QUEUE)
    public void onRefundSucceeded(String payload) throws Exception {
        MemberOrderRefundSucceededMessage message = objectMapper.readValue(payload, MemberOrderRefundSucceededMessage.class);
        MemberGrowthService.GrowthPostingResult result = memberGrowthService.reverseRefundGrowth(message);
        if (result.posted()) {
            log.info("member.growth.refund.deducted orderNo={} refundNo={} memberNo={} growthValue={} pointsValue={}",
                    result.orderNo(), message.refundNo(), result.memberNo(), result.growthValue(), result.pointsValue());
            return;
        }
        log.info("member.growth.refund.skipped orderNo={} refundNo={} reason={}",
                result.orderNo(), message.refundNo(), result.reason());
    }
}
