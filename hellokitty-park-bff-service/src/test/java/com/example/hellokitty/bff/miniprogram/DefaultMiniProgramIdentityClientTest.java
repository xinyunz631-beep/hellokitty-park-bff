package com.example.hellokitty.bff.miniprogram;

import com.example.hellokitty.bff.security.MiniProgramSecurityProperties;
import com.example.hellokitty.common.error.BizException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultMiniProgramIdentityClientTest {

    private HttpServer server;

    private String baseUrl;

    private final List<CapturedRequest> capturedRequests = new ArrayList<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void wechatPhoneRequestsSendExplicitContentLength() {
        server.createContext("/stable_token", exchange -> respond(exchange, 200,
                "{\"access_token\":\"ACCESS-TOKEN\",\"expires_in\":7200}"));
        server.createContext("/phone", exchange -> respond(exchange, 200,
                "{\"errcode\":0,\"phone_info\":{\"phoneNumber\":\"13000000000\",\"purePhoneNumber\":\"13000000000\",\"countryCode\":\"86\"}}"));
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties(),
                JsonMapper.builder().findAndAddModules().build()
        );

        MiniProgramPhoneNumber phoneNumber = client.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-test",
                new MiniProgramPhoneCredential("phone-code", null, null, null, null)
        );

        assertThat(phoneNumber.purePhoneNumber()).isEqualTo("13000000000");
        assertThat(capturedRequests).hasSize(2);
        assertThat(capturedRequests)
                .allSatisfy(request -> {
                    assertThat(request.contentType()).startsWith("application/json");
                    assertThat(request.contentLength()).isEqualTo(String.valueOf(request.bodyBytes()));
                    assertThat(request.bodyBytes()).isGreaterThan(0);
                });
        assertThat(capturedRequests.get(0).body()).contains("\"grant_type\":\"client_credential\"");
        assertThat(capturedRequests.get(1).body()).contains("\"code\":\"phone-code\"");
    }

    @Test
    void wechatStableTokenHttpErrorMapsToBusinessCode() {
        server.createContext("/stable_token", exchange -> respond(exchange, 412, ""));
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties(),
                JsonMapper.builder().findAndAddModules().build()
        );

        assertThatThrownBy(() -> client.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-test",
                new MiniProgramPhoneCredential("phone-code", null, null, null, null)
        ))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("MINI_PROGRAM_WECHAT_TOKEN_HTTP_ERROR");
    }

    private MiniProgramSecurityProperties properties() {
        MiniProgramSecurityProperties properties = new MiniProgramSecurityProperties();
        MiniProgramSecurityProperties.Wechat wechat = properties.getMiniProgram().getWechat();
        wechat.setAppId("wx-test");
        wechat.setAppSecret("secret");
        wechat.setStableAccessTokenUrl(baseUrl + "/stable_token");
        wechat.setPhoneNumberUrl(baseUrl + "/phone");
        properties.getMiniProgram().setMockEnabled(false);
        return properties;
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] requestBody = exchange.getRequestBody().readAllBytes();
        capturedRequests.add(new CapturedRequest(
                exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                exchange.getRequestHeaders().getFirst("Content-Length"),
                new String(requestBody, StandardCharsets.UTF_8),
                requestBody.length
        ));
        byte[] responseBody = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(status, responseBody.length);
        exchange.getResponseBody().write(responseBody);
        exchange.close();
    }

    private record CapturedRequest(
            String path,
            String contentType,
            String contentLength,
            String body,
            int bodyBytes
    ) {
    }
}
