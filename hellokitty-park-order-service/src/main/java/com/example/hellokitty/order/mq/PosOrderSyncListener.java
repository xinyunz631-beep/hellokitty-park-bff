package com.example.hellokitty.order.mq;

import com.example.hellokitty.common.order.PosReturnConfirmedMessage;
import com.example.hellokitty.common.order.PosSaleConfirmedMessage;
import com.example.hellokitty.order.config.OrderRabbitConfiguration;
import com.example.hellokitty.order.service.UnifiedOrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 消费 thirdparty-service 发布的申达 POS 销售/退货成交同步消息，落线下订单台账。
 */
@Component
public class PosOrderSyncListener {

    private static final Logger log = LoggerFactory.getLogger(PosOrderSyncListener.class);

    private final ObjectMapper objectMapper;

    private final UnifiedOrderService unifiedOrderService;

    public PosOrderSyncListener(ObjectMapper objectMapper, UnifiedOrderService unifiedOrderService) {
        this.objectMapper = objectMapper;
        this.unifiedOrderService = unifiedOrderService;
    }

    @RabbitListener(queues = OrderRabbitConfiguration.POS_SALE_CONFIRMED_QUEUE)
    public void onPosSaleConfirmed(String payload) {
        PosSaleConfirmedMessage message;
        try {
            message = objectMapper.readValue(payload, PosSaleConfirmedMessage.class);
        } catch (Exception exception) {
            log.warn("order.pos.sale.sync.rejected stage=parse errorType={} error={}",
                    exception.getClass().getSimpleName(), exception.getMessage());
            throw new AmqpRejectAndDontRequeueException("POS 销售同步消息解析失败", exception);
        }
        log.info("order.pos.sale.sync.received orderNo={} storeId={} sceneType={}",
                message.orderNo(), message.storeId(), message.sceneType());
        try {
            unifiedOrderService.recordOfflinePosSale(message);
            log.info("order.pos.sale.sync.success orderNo={}", message.orderNo());
        } catch (Exception exception) {
            // 拒绝且不重投，消息经队列 DLX 进 pos-sale DLQ，由人工核对 thirdparty_pos_mobile_order 后重放。
            log.warn("order.pos.sale.sync.failed orderNo={} errorType={} error={}",
                    message.orderNo(), exception.getClass().getSimpleName(), exception.getMessage());
            throw new AmqpRejectAndDontRequeueException("POS 销售同步处理失败", exception);
        }
    }

    @RabbitListener(queues = OrderRabbitConfiguration.POS_RETURN_CONFIRMED_QUEUE)
    public void onPosReturnConfirmed(String payload) {
        PosReturnConfirmedMessage message;
        try {
            message = objectMapper.readValue(payload, PosReturnConfirmedMessage.class);
        } catch (Exception exception) {
            log.warn("order.pos.return.sync.rejected stage=parse errorType={} error={}",
                    exception.getClass().getSimpleName(), exception.getMessage());
            throw new AmqpRejectAndDontRequeueException("POS 退货同步消息解析失败", exception);
        }
        log.info("order.pos.return.sync.received orderNo={} returnId={} isFull={}",
                message.orderNo(), message.returnId(), message.isFull());
        try {
            unifiedOrderService.recordOfflinePosReturn(message);
            log.info("order.pos.return.sync.success orderNo={} returnId={}", message.orderNo(), message.returnId());
        } catch (Exception exception) {
            // 拒绝且不重投，消息经队列 DLX 进 pos-return DLQ；原单可能尚未消费完，可人工重放。
            log.warn("order.pos.return.sync.failed orderNo={} returnId={} errorType={} error={}",
                    message.orderNo(), message.returnId(), exception.getClass().getSimpleName(), exception.getMessage());
            throw new AmqpRejectAndDontRequeueException("POS 退货同步处理失败", exception);
        }
    }
}
