package com.example.hellokitty.bff.security;

import com.example.hellokitty.bff.verifier.VerifierAuthProperties;
import com.example.hellokitty.bff.verifier.VerifierJwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VerifierJwtAuthenticationFilterTest {

    private static final String SECRET = "test-verifier-jwt-secret";

    private static final String ISSUER = "hellokitty-park-bff-service";

    private static final String LEGACY_ISSUER = "hellokitty-park-admin-config-service";

    private VerifierJwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        VerifierAuthProperties properties = new VerifierAuthProperties();
        properties.getJwt().setSecret(SECRET);
        properties.getJwt().setIssuer(ISSUER);
        properties.getJwt().setLegacyIssuer(LEGACY_ISSUER);
        filter = new VerifierJwtAuthenticationFilter(
                new VerifierJwtTokenService(properties, JsonMapper.builder().findAndAddModules().build()),
                new SecurityResponseWriter(JsonMapper.builder().findAndAddModules().build())
        );
    }

    @Test
    void shouldAcceptValidTokenOnVerifierVerifyPath() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST",
                "/api/bff/verifier/ticket-verifications/verify"
        );
        request.addHeader("Authorization", "Bearer " + issueToken("acct-001", "verifier01"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    @Test
    void shouldRejectMissingTokenOnVerifierPath() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST",
                "/api/bff/verifier/ticket-verifications/verify"
        );
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(response.getContentAsString()).contains("VERIFIER_AUTH_TOKEN_MISSING");
    }

    @Test
    void shouldSkipNonVerifierPaths() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bff/verifier/app/config");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    private String issueToken(String accountNo, String username) throws Exception {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Instant now = Instant.now();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("iss", LEGACY_ISSUER);
        payload.put("sub", accountNo);
        payload.put("username", username);
        payload.put("jti", "token-id-001");
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", now.plusSeconds(3600).getEpochSecond());

        JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
        String signingInput = base64UrlJson(mapper, header) + "." + base64UrlJson(mapper, payload);
        return signingInput + "." + hmacSha256(signingInput);
    }

    private String base64UrlJson(JsonMapper mapper, Map<String, Object> value) throws Exception {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(mapper.writeValueAsBytes(value));
    }

    private String hmacSha256(String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
    }
}
