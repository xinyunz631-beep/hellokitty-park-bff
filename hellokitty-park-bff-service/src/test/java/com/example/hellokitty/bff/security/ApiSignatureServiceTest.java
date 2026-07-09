package com.example.hellokitty.bff.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ApiSignatureServiceTest {

    private final MiniProgramSecurityProperties properties = new MiniProgramSecurityProperties();

    private final ApiSignatureService service = new ApiSignatureService(properties, mock(AuthTokenStore.class));

    @Test
    void shouldSkipMultipartUploadSignature() {
        properties.getSignature().setExcludedPaths(List.of("/api/bff/files/images"));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/bff/files/images");

        assertThat(service.shouldVerify(request)).isFalse();
    }

    @Test
    void shouldVerifyUnifiedOrderWriteSignatureAndSkipExplicitExceptions() {
        properties.getSignature().setExcludedPaths(List.of(
                "/api/bff/files/images",
                "/api/bff/orders/*/confirm-receive",
                "/api/bff/tickets/products/calendar-batch"
        ));

        assertThat(service.shouldVerify(new MockHttpServletRequest("POST", "/api/bff/orders/confirm")))
                .isTrue();
        assertThat(service.shouldVerify(new MockHttpServletRequest("POST", "/api/bff/orders")))
                .isTrue();
        assertThat(service.shouldVerify(new MockHttpServletRequest("POST", "/api/bff/orders/TKT202606130001/pay")))
                .isTrue();
        assertThat(service.shouldVerify(new MockHttpServletRequest("POST", "/api/bff/orders/TKT202606130001/confirm-receive")))
                .isFalse();
        assertThat(service.shouldVerify(new MockHttpServletRequest("POST", "/api/bff/tickets/products/calendar-batch")))
                .isFalse();
        assertThat(service.shouldVerify(new MockHttpServletRequest("POST", "/api/bff/pay/prepay")))
                .isTrue();
    }

    @Test
    void shouldVerifyOtherProtectedPostRequest() {
        properties.getSignature().setExcludedPaths(List.of("/api/bff/files/images"));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/bff/crm/profile");

        assertThat(service.shouldVerify(request)).isTrue();
    }
}
