package com.example.hellokitty.thirdparty.client.zhiyoubao;

import com.example.hellokitty.thirdparty.config.zhiyoubao.ZhiyoubaoApiProperties;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ZhiyoubaoGatewayClientSmsTest {

    @Test
    void sendSmsShouldOmitTemplateElementWhenDefaultTemplateIsRequested() {
        CapturingZhiyoubaoGatewayClient client = new CapturingZhiyoubaoGatewayClient();

        client.sendSms("HKP-SMS-ORDER-20260714-001", null);

        assertThat(client.capturedRequest().transactionName())
                .isEqualTo(ZhiyoubaoGatewayClient.SEND_SM_REQ);
        assertThat(client.capturedRequest().payloadXml())
                .contains("<orderCode>HKP-SMS-ORDER-20260714-001</orderCode>")
                .doesNotContain("<tplCode>");
    }

    @Test
    void sendSmsShouldIncludeSpecifiedTemplateElement() {
        CapturingZhiyoubaoGatewayClient client = new CapturingZhiyoubaoGatewayClient();

        client.sendSms("HKP-SMS-ORDER-20260714-002", "20130914000000001");

        assertThat(client.capturedRequest().transactionName())
                .isEqualTo(ZhiyoubaoGatewayClient.SEND_SM_REQ);
        assertThat(client.capturedRequest().payloadXml())
                .contains("<orderCode>HKP-SMS-ORDER-20260714-002</orderCode>")
                .contains("<tplCode>20130914000000001</tplCode>");
    }

    private static final class CapturingZhiyoubaoGatewayClient extends ZhiyoubaoGatewayClient {

        private ZhiyoubaoGatewayRequest capturedRequest;

        private CapturingZhiyoubaoGatewayClient() {
            super(new ZhiyoubaoApiProperties(), mock(ThirdPartyApiCallLogRepository.class));
        }

        @Override
        public ZhiyoubaoGatewayResponse send(ZhiyoubaoGatewayRequest request) {
            capturedRequest = request;
            return new ZhiyoubaoGatewayResponse(
                    "SEND_SM_RES",
                    "0",
                    "成功",
                    "<PWBResponse/>",
                    Map.of()
            );
        }

        private ZhiyoubaoGatewayRequest capturedRequest() {
            return capturedRequest;
        }
    }
}
