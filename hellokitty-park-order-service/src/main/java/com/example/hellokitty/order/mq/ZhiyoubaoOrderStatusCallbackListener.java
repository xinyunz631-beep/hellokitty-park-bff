package com.example.hellokitty.order.mq;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoOrderStatusCallbackMessage;
import com.example.hellokitty.order.config.OrderRabbitConfiguration;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoOrderStatusCallbackRequest;
import com.example.hellokitty.order.service.UnifiedOrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;

/**
 * 消费 thirdparty-service 发布的智游宝订单状态回调消息。
 */
@Component
public class ZhiyoubaoOrderStatusCallbackListener {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoOrderStatusCallbackListener.class);

    private static final Set<String> NON_RETRYABLE_CALLBACK_CODES = Set.of(
            "ORDER_ZHIYOUBAO_CALLBACK_INVALID",
            "ORDER_ZHIYOUBAO_CALLBACK_IDENTIFIER_MISSING",
            "ORDER_ZHIYOUBAO_CALLBACK_ORDER_NOT_FOUND"
    );

    private final ObjectMapper objectMapper;

    private final UnifiedOrderService unifiedOrderService;

    public ZhiyoubaoOrderStatusCallbackListener(ObjectMapper objectMapper, UnifiedOrderService unifiedOrderService) {
        this.objectMapper = objectMapper;
        this.unifiedOrderService = unifiedOrderService;
    }

    @RabbitListener(queues = OrderRabbitConfiguration.ZHIYOUBAO_STATUS_CALLBACK_QUEUE)
    public void onZhiyoubaoOrderStatusCallback(String payload) throws Exception {
        ZhiyoubaoOrderStatusCallbackMessage message = objectMapper.readValue(payload, ZhiyoubaoOrderStatusCallbackMessage.class);
        log.info("order.zhiyoubao.status.callback.received orderCode={} subOrderCode={} status={}",
                message.orderCode(), message.subOrderCode(), message.status());
        try {
            unifiedOrderService.handleZhiyoubaoOrderStatusCallback(new ZhiyoubaoOrderStatusCallbackRequest(
                    message.orderCode(),
                    message.subOrderCode(),
                    message.ticketCode(),
                    message.voucherCode(),
                    message.orderStatus(),
                    message.ticketStatus(),
                    message.status(),
                    message.usedNum(),
                    message.totalNum(),
                    message.returnNum(),
                    message.callbackType(),
                    message.fields()
            ));
        } catch (BizException exception) {
            if (!NON_RETRYABLE_CALLBACK_CODES.contains(exception.code())) {
                throw exception;
            }
            log.warn("order.zhiyoubao.status.callback.non-retryable orderCode={} subOrderCode={} ticketCode={} "
                            + "voucherCode={} status={} code={} message={}",
                    message.orderCode(), message.subOrderCode(), message.ticketCode(), message.voucherCode(),
                    message.status(), exception.code(), exception.getMessage());
        }
    }
}
