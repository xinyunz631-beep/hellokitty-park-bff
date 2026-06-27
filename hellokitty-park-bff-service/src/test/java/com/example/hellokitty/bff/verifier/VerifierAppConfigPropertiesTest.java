package com.example.hellokitty.bff.verifier;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VerifierAppConfigPropertiesTest {

    @Test
    void shouldExposeDefaultOnlineUpdateConfig() {
        VerifierAppConfigProperties properties = new VerifierAppConfigProperties();

        assertThat(properties.getApiBaseUrl()).isEqualTo("https://hellokitty-uat.yoursite.xin/");
        assertThat(properties.getLatestVersionCode()).isEqualTo(4);
        assertThat(properties.getLatestVersionName()).isEqualTo("0.3.1");
        assertThat(properties.getApkUrl())
                .isEqualTo("https://hellokitty-uat.yoursite.xin/ng/hkp-verifier/apk/hkp-verifier-v0.3.1-release-signed.apk");
        assertThat(properties.isForceUpdate()).isFalse();
        assertThat(properties.getReleaseNotes()).contains("默认打开扫码器");
    }
}
