package com.example.hellokitty.pay.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PayPropertiesTest {

    @Test
    void shouldOverrideTicketMerchantAndInheritWechatDefaults() {
        PayProperties properties = new PayProperties();
        properties.getWechat().setAppId("wx-default");
        properties.getWechat().setMchId("default-mch");
        properties.getWechat().setMerchantSerialNumber("serial-default");
        properties.getWechat().setPrivateKeyPath("/secure/apiclient_key.pem");
        properties.getWechat().setApiV3Key("api-v3-key");
        properties.getWechat().setNotifyUrl("https://example.com/api/pay/callback/wechat");

        PayProperties.Wechat ticketWechat = new PayProperties.Wechat();
        ticketWechat.setMchId("1483212702");
        properties.setScenes(Map.of("TICKET", ticketWechat));

        PayProperties.Wechat resolved = properties.resolveWechat("ticket");

        assertThat(resolved.getMchId()).isEqualTo("1483212702");
        assertThat(resolved.getAppId()).isEqualTo("wx-default");
        assertThat(resolved.getMerchantSerialNumber()).isEqualTo("serial-default");
        assertThat(resolved.getPrivateKeyPath()).isEqualTo("/secure/apiclient_key.pem");
        assertThat(resolved.getApiV3Key()).isEqualTo("api-v3-key");
        assertThat(resolved.getNotifyUrl()).isEqualTo("https://example.com/api/pay/callback/wechat");
    }

    @Test
    void shouldUseDefaultWechatForUnknownScene() {
        PayProperties properties = new PayProperties();
        properties.getWechat().setMchId("default-mch");

        assertThat(properties.resolveWechat("MALL").getMchId()).isEqualTo("default-mch");
    }
}
