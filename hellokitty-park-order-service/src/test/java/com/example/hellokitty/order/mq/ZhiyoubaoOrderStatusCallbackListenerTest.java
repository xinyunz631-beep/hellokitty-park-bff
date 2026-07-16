package com.example.hellokitty.order.mq;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.order.service.UnifiedOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ZhiyoubaoOrderStatusCallbackListenerTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

    @Test
    void callbackShouldRejectOrderNotFoundWithoutRequeue() throws Exception {
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoOrderStatusCallbackListener listener = new ZhiyoubaoOrderStatusCallbackListener(
                objectMapper,
                unifiedOrderService
        );
        doThrow(new BizException(
                "ORDER_ZHIYOUBAO_CALLBACK_ORDER_NOT_FOUND",
                "智游宝回调未匹配到本地票务履约记录"
        )).when(unifiedOrderService).handleZhiyoubaoOrderStatusCallback(any());

        assertThatThrownBy(() -> listener.onZhiyoubaoOrderStatusCallback(callbackPayload()))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasMessage("智游宝回调处理失败")
                .hasCauseInstanceOf(BizException.class);

        verify(unifiedOrderService).handleZhiyoubaoOrderStatusCallback(any());
    }

    @Test
    void callbackShouldRejectRetryableBizExceptionWithoutRequeue() {
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoOrderStatusCallbackListener listener = new ZhiyoubaoOrderStatusCallbackListener(
                objectMapper,
                unifiedOrderService
        );
        doThrow(new BizException("ORDER_ZHIYOUBAO_CALLBACK_TEMPORARY_FAILED", "临时失败"))
                .when(unifiedOrderService).handleZhiyoubaoOrderStatusCallback(any());

        assertThatThrownBy(() -> listener.onZhiyoubaoOrderStatusCallback(callbackPayload()))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasMessage("智游宝回调处理失败")
                .hasCauseInstanceOf(BizException.class);
    }

    @Test
    void callbackShouldRejectInvalidPayloadWithoutRequeue() {
        ZhiyoubaoOrderStatusCallbackListener listener = new ZhiyoubaoOrderStatusCallbackListener(
                objectMapper,
                mock(UnifiedOrderService.class)
        );

        assertThatThrownBy(() -> listener.onZhiyoubaoOrderStatusCallback("not-json"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasMessage("智游宝回调消息解析失败");
    }

    private String callbackPayload() {
        return """
                {
                  "orderCode": "HKPZB202607150001",
                  "subOrderCode": "HKPZB202607150001-1",
                  "ticketCode": "HKPZBTICKET202607150001",
                  "voucherCode": "HKPZBTICKET202607150001",
                  "orderStatus": "check",
                  "ticketStatus": "check",
                  "status": "check",
                  "usedNum": 1,
                  "totalNum": 1,
                  "fields": {
                    "orderCode": "HKPZB202607150001",
                    "subOrderCode": "HKPZB202607150001-1"
                  }
                }
                """;
    }
}
