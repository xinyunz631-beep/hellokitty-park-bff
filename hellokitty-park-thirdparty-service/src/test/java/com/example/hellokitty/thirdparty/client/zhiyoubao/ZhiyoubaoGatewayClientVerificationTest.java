package com.example.hellokitty.thirdparty.client.zhiyoubao;

import com.example.hellokitty.thirdparty.config.zhiyoubao.ZhiyoubaoApiProperties;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoVerifyCouponRequest;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ZhiyoubaoGatewayClientVerificationTest {

    @Test
    void verifyCouponRequiresVendorTransactionConfiguration() {
        ZhiyoubaoApiProperties properties = new ZhiyoubaoApiProperties();
        ZhiyoubaoGatewayClient client = new ZhiyoubaoGatewayClient(
                properties,
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThatThrownBy(() -> client.verifyCoupon(new ZhiyoubaoVerifyCouponRequest("CODE-1", "SUNMI-T2")))
                .hasMessage("智游宝核销交易名未配置");
    }

    @Test
    void verifyCouponRequiresBothTemplatePlaceholders() {
        ZhiyoubaoApiProperties properties = new ZhiyoubaoApiProperties();
        properties.getVerification().setTransactionName("VERIFY_REQ");
        properties.getVerification().setPayloadTemplate("<verify><code>${couponCode}</code></verify>");
        ZhiyoubaoGatewayClient client = new ZhiyoubaoGatewayClient(
                properties,
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThatThrownBy(() -> client.verifyCoupon(new ZhiyoubaoVerifyCouponRequest("CODE-1", "SUNMI-T2")))
                .hasMessage("智游宝核销 XML 模板必须包含设备占位符：${deviceNo} 或 ${deviceCode} 或 ${terminalNo}");
    }

    @Test
    void verifyCouponAcceptsAnyDevicePlaceholder() {
        ZhiyoubaoApiProperties properties = new ZhiyoubaoApiProperties();
        properties.setEnabled(true);
        properties.getVerification().setTransactionName("VERIFY_REQ");
        properties.getVerification().setPayloadTemplate("<verify><code>${couponCode}</code><device>${deviceCode}</device></verify>");
        ZhiyoubaoGatewayClient client = new ZhiyoubaoGatewayClient(
                properties,
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThatThrownBy(() -> client.verifyCoupon(new ZhiyoubaoVerifyCouponRequest("CODE-1", "SUNMI-T2")))
                .hasMessage("智游宝网关地址未配置");
    }
}
