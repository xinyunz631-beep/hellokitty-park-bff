package com.example.hellokitty.thirdparty.client.zhiyoubao;

import com.example.hellokitty.thirdparty.config.zhiyoubao.ZhiyoubaoApiProperties;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoVerifyCouponRequest;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ZhiyoubaoGatewayClientVerificationTest {

    @Test
    void responseParserShouldPreserveRepeatedTicketAndScenicOrders() {
        ZhiyoubaoGatewayClient client = new ZhiyoubaoGatewayClient(
                new ZhiyoubaoApiProperties(),
                mock(ThirdPartyApiCallLogRepository.class)
        );
        String responseXml = """
                <PWBResponse>
                  <transactionName>QUERY_ORDER_RES</transactionName>
                  <code>0</code>
                  <description>success</description>
                  <order>
                    <ticketOrders>
                      <ticketOrder><orderCode>HKP-TICKET-1</orderCode><quantity>1</quantity></ticketOrder>
                      <ticketOrder><orderCode>HKP-TICKET-2</orderCode><quantity>1</quantity></ticketOrder>
                    </ticketOrders>
                    <scenicOrders>
                      <scenicOrder><scenicThirdCode>HKP-TICKET-1</scenicThirdCode><alreadyCheckNum>0</alreadyCheckNum></scenicOrder>
                      <scenicOrder><scenicThirdCode>HKP-TICKET-2</scenicThirdCode><alreadyCheckNum>1</alreadyCheckNum></scenicOrder>
                    </scenicOrders>
                  </order>
                </PWBResponse>
                """;

        ZhiyoubaoGatewayResponse response = client.parseResponse(responseXml);

        assertThat(response.success()).isTrue();
        assertThat(response.fields()).containsEntry("scenicThirdCode", "HKP-TICKET-2");
        assertThat(response.ticketOrdersOrEmpty())
                .extracting(fields -> fields.get("orderCode"))
                .containsExactly("HKP-TICKET-1", "HKP-TICKET-2");
        assertThat(response.scenicOrdersOrEmpty())
                .extracting(fields -> fields.get("alreadyCheckNum"))
                .containsExactly("0", "1");
    }

    @Test
    void verifyCouponDefaultsToPdfCheckStatusTransaction() {
        ZhiyoubaoApiProperties properties = new ZhiyoubaoApiProperties();
        ZhiyoubaoGatewayClient client = new ZhiyoubaoGatewayClient(
                properties,
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThatThrownBy(() -> client.verifyCoupon(new ZhiyoubaoVerifyCouponRequest("CODE-1", "SUNMI-T2")))
                .hasMessage("智游宝接口未启用");
    }

    @Test
    void verifyCouponRequiresCouponPlaceholderForCustomTemplate() {
        ZhiyoubaoApiProperties properties = new ZhiyoubaoApiProperties();
        properties.getVerification().setTransactionName("VERIFY_REQ");
        properties.getVerification().setPayloadTemplate("<verify><device>${deviceCode}</device></verify>");
        ZhiyoubaoGatewayClient client = new ZhiyoubaoGatewayClient(
                properties,
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThatThrownBy(() -> client.verifyCoupon(new ZhiyoubaoVerifyCouponRequest("CODE-1", "SUNMI-T2")))
                .hasMessage("智游宝核销 XML 模板必须包含 ${couponCode}");
    }

    @Test
    void verifyCouponFallsBackWhenNacosTemplateIsBlank() {
        ZhiyoubaoApiProperties properties = new ZhiyoubaoApiProperties();
        properties.setEnabled(true);
        properties.getVerification().setTransactionName("");
        properties.getVerification().setPayloadTemplate("");
        ZhiyoubaoGatewayClient client = new ZhiyoubaoGatewayClient(
                properties,
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThatThrownBy(() -> client.verifyCoupon(new ZhiyoubaoVerifyCouponRequest("CODE-1", "SUNMI-T2")))
                .hasMessage("智游宝网关地址未配置");
    }
}
