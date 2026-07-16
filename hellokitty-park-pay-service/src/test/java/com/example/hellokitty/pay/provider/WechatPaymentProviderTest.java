package com.example.hellokitty.pay.provider;

import com.example.hellokitty.pay.config.PayProperties;
import com.wechat.pay.java.core.Config;
import com.wechat.pay.java.core.RSAPublicKeyConfig;
import com.wechat.pay.java.core.notification.NotificationConfig;
import com.wechat.pay.java.core.notification.RSAPublicKeyNotificationConfig;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class WechatPaymentProviderTest {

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
