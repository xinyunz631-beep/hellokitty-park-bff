package com.example.hellokitty.thirdparty.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PosLegacyResponseEncoderTest {

    private final PosLegacyResponseEncoder encoder = new PosLegacyResponseEncoder(
            JsonMapper.builder().findAndAddModules().build()
    );

    @Test
    void shouldEncodeChineseBusinessMessageWithGb18030() {
        ResponseEntity<byte[]> response = encoder.encode(Map.of(
                "_ERROR_MESSAGE_", "会员码已过期，请刷新会员码后重试"
        ));

        assertThat(response.getHeaders().getContentType().toString())
                .isEqualTo("application/json;charset=GB18030");
        assertThat(new String(response.getBody(), PosLegacyResponseEncoder.POS_CHARSET))
                .isEqualTo("{\"_ERROR_MESSAGE_\":\"会员码已过期，请刷新会员码后重试\"}");
    }
}
