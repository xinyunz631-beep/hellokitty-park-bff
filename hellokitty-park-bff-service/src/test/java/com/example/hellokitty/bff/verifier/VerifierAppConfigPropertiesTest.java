package com.example.hellokitty.bff.verifier;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VerifierAppConfigPropertiesTest {

    @Test
    void shouldExposeDefaultOnlineUpdateConfig() {
        VerifierAppConfigProperties properties = new VerifierAppConfigProperties();

        assertThat(properties.getApiBaseUrl()).isEqualTo("https://ty.hellokittypark.cn/");
        assertThat(properties.getLatestVersionCode()).isEqualTo(10);
        assertThat(properties.getLatestVersionName()).isEqualTo("0.3.7");
        assertThat(properties.getApkUrl())
                .isEqualTo("https://ty.hellokittypark.cn/ng/hkp-verifier/apk/hkp-verifier-v0.3.7-release-signed.apk");
        assertThat(properties.isForceUpdate()).isFalse();
        assertThat(properties.getReleaseNotes()).contains("账号登录");
    }
}
