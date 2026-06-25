package com.example.hellokitty.bff.security;

import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

    private final JwtTokenService jwtTokenService = new JwtTokenService(
            new MiniProgramSecurityProperties(),
            objectMapper
    );

    @Test
    void accessTokenPayloadShouldNotExposePlatformIdentity() throws Exception {
        IssuedAccessToken token = jwtTokenService.issue("wechat:session:opaque");

        String payloadPart = token.token().split("\\.")[1];
        Map<String, Object> payload = objectMapper.readValue(
                Base64.getUrlDecoder().decode(payloadPart),
                new TypeReference<>() {
                }
        );

        assertThat(payload).containsKeys("iss", "sub", "jti", "iat", "exp");
        assertThat(payload).doesNotContainKeys("ext", "plat", "appId", "externalUserId", "openId", "memberNo");

        ParsedAccessToken parsed = jwtTokenService.parse(token.token());
        assertThat(parsed.tokenId()).isEqualTo(token.tokenId());
    }
}
