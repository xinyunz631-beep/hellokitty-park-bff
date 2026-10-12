package com.example.hellokitty.pay.provider;

import com.example.hellokitty.pay.config.PayProperties;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.dto.PrepayGoodsDetail;
import com.example.hellokitty.pay.dto.PrepayRequest;
import com.wechat.pay.java.core.Config;
import com.wechat.pay.java.core.RSAPublicKeyConfig;
import com.wechat.pay.java.core.notification.NotificationConfig;
import com.wechat.pay.java.core.notification.RSAPublicKeyNotificationConfig;
import com.wechat.pay.java.service.payments.jsapi.model.Detail;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WechatPaymentProviderTest {

    @Test
    void shouldMapTicketDescriptionAttachAndGoodsDetailsToWechatRequest() {
        WechatPaymentProvider provider = new WechatPaymentProvider(
                new PayProperties(),
                JsonMapper.builder().findAndAddModules().build()
        );
        PayProperties.Wechat wechat = new PayProperties.Wechat();
        wechat.setMchId("1483212702");
        wechat.setNotifyUrl("https://example.com/pay/notify");
        PaymentRecord record = new PaymentRecord();
        record.setSceneType("TICKET");
        record.setPayNo("PAY20261012153045a1b2c3d4e5f6");
        record.setSubject("十周年单人年卡-安吉Hello Kitty乐园");
        record.setAmountCent(25600L);
        record.setCurrency("CNY");
        record.setChannelOpenId("wx-open-id");
        PrepayRequest prepayRequest = new PrepayRequest(
                "TKT202610120001",
                "TICKET",
                PaymentChannel.WECHAT,
                25600L,
                "十周年单人年卡-安吉Hello Kitty乐园",
                "Hello Kitty Park 小程序订单",
                "orderNo=TKT202610120001;goods=十周年单人年卡",
                "wx-mini-app",
                "member-uuid",
                "wx-open-id",
                "wx-open-id",
                List.of(new PrepayGoodsDetail("11060", "十周年单人年卡", 2, 12800L))
        );

        var request = provider.buildWechatPrepayRequest(record, prepayRequest, wechat, "wx-mini-app");

        assertThat(request.getDescription()).isEqualTo("十周年单人年卡-安吉Hello Kitty乐园");
        assertThat(request.getAttach()).isEqualTo("orderNo=TKT202610120001;goods=十周年单人年卡");
        assertThat(request.getOutTradeNo()).isEqualTo("PAY20261012153045a1b2c3d4e5f6");
        Detail detail = request.getDetail();
        assertThat(detail).isNotNull();
        assertThat(detail.getGoodsDetail()).hasSize(1);
        assertThat(detail.getGoodsDetail().get(0).getMerchantGoodsId()).isEqualTo("11060");
        assertThat(detail.getGoodsDetail().get(0).getGoodsName()).isEqualTo("十周年单人年卡");
        assertThat(detail.getGoodsDetail().get(0).getQuantity()).isEqualTo(2);
        assertThat(detail.getGoodsDetail().get(0).getUnitPrice()).isEqualTo(12800);
    }

    @Test
    void shouldBuildWechatPayPublicKeyConfigsForHotelMerchant() throws Exception {
        KeyPair merchantKeyPair = rsaKeyPair();
        KeyPair wechatPayKeyPair = rsaKeyPair();
        PayProperties.Wechat wechat = new PayProperties.Wechat();
        wechat.setAppId("wx-hotel-prod");
        wechat.setMchId("1103216654");
        wechat.setMerchantSerialNumber("5A7B72D3F56AC4CCA9CFE9DED5141EA308352700");
        wechat.setPrivateKey(privateKeyPem(merchantKeyPair));
        wechat.setPublicKey(publicKeyPem(wechatPayKeyPair));
        wechat.setPublicKeyId("PUB_KEY_ID_HOTEL");
        wechat.setApiV3Key("0123456789abcdef0123456789abcdef");

        WechatPaymentProvider provider = new WechatPaymentProvider(
                new PayProperties(),
                JsonMapper.builder().findAndAddModules().build()
        );

        Config requestConfig = provider.wechatConfig(wechat);
        NotificationConfig notificationConfig = provider.notificationConfig(wechat);

        assertThat(requestConfig).isInstanceOf(RSAPublicKeyConfig.class);
        assertThat(notificationConfig).isInstanceOf(RSAPublicKeyNotificationConfig.class);
    }

    private KeyPair rsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private String privateKeyPem(KeyPair keyPair) {
        return pem("PRIVATE KEY", keyPair.getPrivate().getEncoded());
    }

    private String publicKeyPem(KeyPair keyPair) {
        return pem("PUBLIC KEY", keyPair.getPublic().getEncoded());
    }

    private String pem(String type, byte[] encoded) {
        String base64 = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded);
        return "-----BEGIN " + type + "-----\n" + base64 + "\n-----END " + type + "-----";
    }
}
