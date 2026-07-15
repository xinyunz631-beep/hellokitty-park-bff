package com.example.hellokitty.thirdparty.controller;

import com.example.hellokitty.common.order.ZhiyoubaoCallbackBusinessType;
import com.example.hellokitty.common.order.ZhiyoubaoOrderStatusCallbackMessage;
import com.example.hellokitty.thirdparty.client.zhiyoubao.ZhiyoubaoGatewayClient;
import com.example.hellokitty.thirdparty.mq.ZhiyoubaoOrderStatusCallbackPublisher;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ZhiyoubaoCallbackControllerTest {

    @Test
    void cancelWithReturnNumShouldPublishTicketReturnCallback() {
        ZhiyoubaoGatewayClient gatewayClient = mock(ZhiyoubaoGatewayClient.class);
        ZhiyoubaoOrderStatusCallbackPublisher publisher = mock(ZhiyoubaoOrderStatusCallbackPublisher.class);
        ThirdPartyApiCallLogRepository callLogRepository = mock(ThirdPartyApiCallLogRepository.class);
        ZhiyoubaoCallbackController controller = new ZhiyoubaoCallbackController(
                gatewayClient,
                publisher,
                callLogRepository,
                JsonMapper.builder().build()
        );
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameterMap()).thenReturn(Map.of(
                "order_no", new String[]{"TKT2026071511282001285222Y"},
                "status", new String[]{"cancel"},
                "checkNum", new String[]{"0"},
                "returnNum", new String[]{"1"},
                "total", new String[]{"1"},
                "sign", new String[]{"signed-value"}
        ));
        when(request.getMethod()).thenReturn("GET");
        when(gatewayClient.verifyCallbackOrderSign(
                "order_no",
                "TKT2026071511282001285222Y",
                "signed-value"
        )).thenReturn(true);

        assertThat(controller.orderStatus(request)).isEqualTo("success");

        ArgumentCaptor<ZhiyoubaoOrderStatusCallbackMessage> messageCaptor =
                ArgumentCaptor.forClass(ZhiyoubaoOrderStatusCallbackMessage.class);
        verify(publisher).publish(messageCaptor.capture());
        ZhiyoubaoOrderStatusCallbackMessage message = messageCaptor.getValue();
        assertThat(message.returnNum()).isEqualTo(1);
        assertThat(message.callbackType()).isEqualTo(ZhiyoubaoCallbackBusinessType.TICKET_RETURN);
        assertThat(message.fields())
                .containsEntry("callbackType", "TICKET_RETURN")
                .containsEntry("callbackTypeDisplay", "智游宝退票回调");
    }
}
