package com.example.hellokitty.bff.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class InternalApiBlockFilterTest {

    private final InternalApiBlockFilter filter = new InternalApiBlockFilter(
            new SecurityResponseWriter(JsonMapper.builder().findAndAddModules().build())
    );

    @Test
    void shouldBlockMemberServicePathsAtBffEntry() throws Exception {
        assertBlocked("GET", "/api/member/status");
        assertBlocked("POST", "/api/member/crm/profile");
    }

    @Test
    void shouldPassBffPaths() throws Exception {
        MockHttpServletResponse response = invoke("GET", "/api/bff/crm/profile");

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getContentAsString()).isEmpty();
    }

    private void assertBlocked(String method, String path) throws Exception {
        MockHttpServletResponse response = invoke(method, path);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(response.getContentAsString()).contains("BFF_ROUTE_NOT_FOUND");
    }

    private MockHttpServletResponse invoke(String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
