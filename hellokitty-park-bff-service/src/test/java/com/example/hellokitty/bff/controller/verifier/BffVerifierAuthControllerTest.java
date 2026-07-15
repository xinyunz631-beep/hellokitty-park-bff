package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.verifier.BffVerifierAccountView;
import com.example.hellokitty.bff.verifier.BffVerifierLoginRequest;
import com.example.hellokitty.bff.verifier.BffVerifierSessionView;
import com.example.hellokitty.bff.verifier.BffVerifierTokenResponse;
import com.example.hellokitty.bff.verifier.VerifierJwtTokenService;
import com.example.hellokitty.common.api.ApiResponse;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BffVerifierAuthControllerTest {

    @Test
    void loginShouldIssueBffTokenAfterOrderRuntimeAuthentication() {
        OrderClient client = mock(OrderClient.class);
        VerifierJwtTokenService tokenService = mock(VerifierJwtTokenService.class);
        BffVerifierLoginRequest request = new BffVerifierLoginRequest("operator", "password");
        BffVerifierSessionView session = new BffVerifierSessionView(
                new BffVerifierAccountView("ACC-1", "operator", "核销员", "ENABLED"),
                List.of(),
                List.of()
        );
        BffVerifierTokenResponse token = new BffVerifierTokenResponse(
                "Bearer",
                "access-token",
                1800,
                "refresh-token",
                43200,
                session
        );
        when(client.verifierLogin(request)).thenReturn(ApiResponse.ok(session));
        when(tokenService.issue(session)).thenReturn(token);
        BffVerifierAuthController controller = new BffVerifierAuthController(
                client,
                tokenService,
                JsonMapper.builder().findAndAddModules().build()
        );

        ApiResponse<BffVerifierTokenResponse> response = controller.login(request);

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isSameAs(token);
    }

    @Test
    void loginShouldRestoreBusinessErrorFromWrappedFeignException() {
        OrderClient client = mock(OrderClient.class);
        BffVerifierLoginRequest request = new BffVerifierLoginRequest("admin", "wrong-password");
        FeignException feignException = feignBadRequest(
                "{\"success\":false,\"code\":\"ADMIN_AUTH_LOGIN_FAILED\","
                        + "\"message\":\"控制台用户名或密码错误\",\"data\":null}"
        );
        when(client.verifierLogin(request))
                .thenThrow(new IllegalStateException("No fallback available", feignException));
        BffVerifierAuthController controller = new BffVerifierAuthController(
                client,
                mock(VerifierJwtTokenService.class),
                JsonMapper.builder().findAndAddModules().build()
        );

        ApiResponse<?> response = controller.login(request);

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("ADMIN_AUTH_LOGIN_FAILED");
        assertThat(response.message()).isEqualTo("控制台用户名或密码错误");
    }

    @Test
    void loginShouldKeepUnexpectedRuntimeException() {
        OrderClient client = mock(OrderClient.class);
        BffVerifierLoginRequest request = new BffVerifierLoginRequest("admin", "password");
        IllegalStateException failure = new IllegalStateException("unexpected");
        when(client.verifierLogin(request)).thenThrow(failure);
        BffVerifierAuthController controller = new BffVerifierAuthController(
                client,
                mock(VerifierJwtTokenService.class),
                JsonMapper.builder().findAndAddModules().build()
        );

        assertThatThrownBy(() -> controller.login(request)).isSameAs(failure);
    }

    private FeignException feignBadRequest(String body) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "http://order-service/api/order/runtime/verifier/auth/login",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response response = Response.builder()
                .request(request)
                .status(400)
                .reason("Bad Request")
                .headers(Map.of("Content-Type", List.of("application/json")))
                .body(body, StandardCharsets.UTF_8)
                .build();
        return FeignException.errorStatus("verifierLogin", response);
    }
}
