package com.example.hellokitty.bff.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class JwtAuthenticationFilterTest {

    private final MiniProgramSecurityProperties properties = new MiniProgramSecurityProperties();

    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
            mock(JwtTokenService.class),
            mock(AuthTokenStore.class),
            properties,
            new SecurityResponseWriter(JsonMapper.builder().findAndAddModules().build())
    );

    @Test
    void shouldKeepConfiguredEntrypointsPublic() throws Exception {
        assertPublic("POST", "/api/bff/auth/mini-program/login");
        assertPublic("POST", "/api/bff/auth/refresh");
        assertPublic("POST", "/api/bff/verifier/auth/login");
        assertPublic("GET", "/api/bff/verifier/app/config");
        assertPublic("GET", "/api/bff/content/mini-program/ads");
        assertPublic("GET", "/api/bff/content/mini-program/ads/1001");
        assertPublic("GET", "/api/bff/content/mini-program/slots/index_hot_project/ads");

        assertVerifierProtected("POST", "/api/bff/verifier/ticket-verifications/verify");
        assertVerifierProtected("GET", "/api/bff/verifier/ticket-verifications");
        assertVerifierProtected("POST", "/api/bff/verifier/coupon-verifications/verify");
        assertVerifierProtected("GET", "/api/bff/verifier/coupon-verifications");

        assertProtected("GET", "/api/bff/purchase/menus");
        assertProtected("GET", "/api/bff/purchase/resources");
        assertProtected("GET", "/api/bff/content/mini-program/ads/1001/like");
        assertProtected("POST", "/api/bff/content/mini-program/ads/1001/like");
    }

    private void assertVerifierProtected(String method, String path) throws Exception {
        MockHttpServletResponse response = invoke(method, path);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getContentAsString()).isEmpty();
    }

    private void assertPublic(String method, String path) throws Exception {
        MockHttpServletResponse response = invoke(method, path);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getContentAsString()).isEmpty();
    }

    private void assertProtected(String method, String path) throws Exception {
        MockHttpServletResponse response = invoke(method, path);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(response.getContentAsString()).contains("AUTH_TOKEN_MISSING");
    }

    private MockHttpServletResponse invoke(String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
