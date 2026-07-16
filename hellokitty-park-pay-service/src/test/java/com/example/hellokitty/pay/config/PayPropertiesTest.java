package com.example.hellokitty.pay.config;

import org.junit.jupiter.api.Test;

import java.util.List;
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

    @Test
    void shouldResolveActiveWechatApp() {
        PayProperties properties = new PayProperties();
        properties.getWechat().setActiveApp("prod");
        properties.getWechat().setAppId("wx-legacy");
        properties.getWechat().setMchId("mch-legacy");

        PayProperties.Wechat uat = new PayProperties.Wechat();
        uat.setName("uat");
        uat.setAppId("wx-uat");
        PayProperties.Wechat prod = new PayProperties.Wechat();
        prod.setName("prod");
        prod.setAppId("wx-prod");
        prod.setMchId("mch-prod");
        properties.getWechat().setApps(List.of(uat, prod));

        PayProperties.Wechat resolved = properties.resolveWechat(null);

        assertThat(resolved.getAppId()).isEqualTo("wx-prod");
        assertThat(resolved.getMchId()).isEqualTo("mch-prod");
    }

    @Test
    void shouldNotFallbackToLegacyWechatWhenActiveAppIsUnknown() {
        PayProperties properties = new PayProperties();
        properties.getWechat().setActiveApp("missing");
        properties.getWechat().setAppId("wx-legacy");

        PayProperties.Wechat uat = new PayProperties.Wechat();
        uat.setName("uat");
        uat.setAppId("wx-uat");
        properties.getWechat().setApps(List.of(uat));

        assertThat(properties.resolveWechat(null).getAppId()).isBlank();
    }

    @Test
    void shouldResolveActiveSceneWechatAppAndInheritSharedKeys() {
        PayProperties properties = new PayProperties();
        properties.getWechat().setActiveApp("prod");
        properties.getWechat().setAppId("wx-legacy");
        properties.getWechat().setMchId("mch-legacy");
        properties.getWechat().setMerchantSerialNumber("serial-default");
        properties.getWechat().setPrivateKeyPath("/secure/apiclient_key.pem");
        properties.getWechat().setApiV3Key("api-v3-key");

        PayProperties.Wechat ticket = new PayProperties.Wechat();
        ticket.setMchId("ticket-mch-legacy");
        PayProperties.Wechat ticketUat = new PayProperties.Wechat();
        ticketUat.setName("uat");
        ticketUat.setAppId("wx-ticket-uat");
        PayProperties.Wechat ticketProd = new PayProperties.Wechat();
        ticketProd.setName("prod");
        ticketProd.setAppId("wx-ticket-prod");
        ticketProd.setMchId("ticket-mch-prod");
        ticket.setApps(List.of(ticketUat, ticketProd));
        properties.setScenes(Map.of("TICKET", ticket));

        PayProperties.Wechat resolved = properties.resolveWechat("ticket");

        assertThat(resolved.getAppId()).isEqualTo("wx-ticket-prod");
        assertThat(resolved.getMchId()).isEqualTo("ticket-mch-prod");
        assertThat(resolved.getMerchantSerialNumber()).isEqualTo("serial-default");
        assertThat(resolved.getPrivateKeyPath()).isEqualTo("/secure/apiclient_key.pem");
        assertThat(resolved.getApiV3Key()).isEqualTo("api-v3-key");
    }

    @Test
    void shouldResolveHotelMerchantAndWechatPayPublicKeyWithoutFallingBackToDefaultMerchant() {
        PayProperties properties = new PayProperties();
        properties.getWechat().setActiveApp("prod");
        properties.getWechat().setAppId("wx-default");
        properties.getWechat().setMchId("1483462312");
        properties.getWechat().setMerchantSerialNumber("serial-default");
        properties.getWechat().setPrivateKeyPath("/secure/default-apiclient-key.pem");
        properties.getWechat().setApiV3Key("default-api-v3-key");

        PayProperties.Wechat hotel = new PayProperties.Wechat();
        hotel.setMchId("1103216654");
        hotel.setMerchantSerialNumber("serial-hotel");
        hotel.setPrivateKeyPath("/secure/hotel-apiclient-key.pem");
        hotel.setPublicKeyPath("/secure/hotel-wechatpay-public-key.pem");
        hotel.setPublicKeyId("PUB_KEY_ID_HOTEL");
        hotel.setApiV3Key("hotel-api-v3-key");
        PayProperties.Wechat hotelProd = new PayProperties.Wechat();
        hotelProd.setName("prod");
        hotelProd.setAppId("wx-hotel-prod");
        hotel.setApps(List.of(hotelProd));
        properties.setScenes(Map.of("HOTEL", hotel));

        PayProperties.Wechat resolved = properties.resolveWechat("hotel");

        assertThat(resolved.getAppId()).isEqualTo("wx-hotel-prod");
        assertThat(resolved.getMchId()).isEqualTo("1103216654");
        assertThat(resolved.getMerchantSerialNumber()).isEqualTo("serial-hotel");
        assertThat(resolved.getPrivateKeyPath()).isEqualTo("/secure/hotel-apiclient-key.pem");
        assertThat(resolved.getPublicKeyPath()).isEqualTo("/secure/hotel-wechatpay-public-key.pem");
        assertThat(resolved.getPublicKeyId()).isEqualTo("PUB_KEY_ID_HOTEL");
        assertThat(resolved.getApiV3Key()).isEqualTo("hotel-api-v3-key");
    }
}
