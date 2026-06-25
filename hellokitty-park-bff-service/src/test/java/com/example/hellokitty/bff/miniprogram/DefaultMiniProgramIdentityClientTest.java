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
    void wechatLoginUsesLegacyCredentialWhenRequestAppIdMissing() {
        server.createContext("/session", exchange -> respond(exchange, 200,
                "{\"openid\":\"OPENID-DEFAULT\",\"session_key\":\"SESSION-DEFAULT\"}"));
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties(),
                JsonMapper.builder().findAndAddModules().build()
        );

        MiniProgramIdentity identity = client.exchangeCode(MiniProgramPlatform.WECHAT, null, "login-code");

        assertThat(identity.appId()).isEqualTo("wx-test");
        assertThat(identity.externalUserId()).isEqualTo("OPENID-DEFAULT");
        assertThat(capturedRequests).hasSize(1);
        assertThat(capturedRequests.get(0).query())
                .contains("appid=wx-test")
                .contains("secret=secret")
                .contains("js_code=login-code");
    }

    @Test
    void wechatLoginUsesActiveUatCredentialWhenRequestAppIdMissing() {
        server.createContext("/session", exchange -> respond(exchange, 200,
                "{\"openid\":\"OPENID-ACTIVE-UAT\",\"session_key\":\"SESSION-ACTIVE-UAT\"}"));
        MiniProgramSecurityProperties properties = properties();
        properties.getMiniProgram().getWechat().setAppId("wx-prod");
        properties.getMiniProgram().getWechat().setAppSecret("prod-legacy-secret");
        properties.getMiniProgram().getWechat().setActiveApp("uat");
        addWechatApp(properties, "uat", "wx-uat", "uat-secret");
        addWechatApp(properties, "prod", "wx-prod", "prod-secret");
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );

        MiniProgramIdentity identity = client.exchangeCode(MiniProgramPlatform.WECHAT, null, "uat-code");

        assertThat(identity.appId()).isEqualTo("wx-uat");
        assertThat(identity.externalUserId()).isEqualTo("OPENID-ACTIVE-UAT");
        assertThat(capturedRequests).hasSize(1);
        assertThat(capturedRequests.get(0).query())
                .contains("appid=wx-uat")
                .contains("secret=uat-secret")
                .contains("js_code=uat-code");
    }

    @Test
    void wechatLoginUsesActiveProductionCredentialWhenRequestAppIdMissing() {
        server.createContext("/session", exchange -> respond(exchange, 200,
                "{\"openid\":\"OPENID-ACTIVE-PROD\",\"session_key\":\"SESSION-ACTIVE-PROD\"}"));
        MiniProgramSecurityProperties properties = properties();
        properties.getMiniProgram().getWechat().setActiveApp("prod");
        addWechatApp(properties, "uat", "wx-uat", "uat-secret");
        addWechatApp(properties, "prod", "wx-prod", "prod-secret");
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );

        MiniProgramIdentity identity = client.exchangeCode(MiniProgramPlatform.WECHAT, null, "prod-code");

        assertThat(identity.appId()).isEqualTo("wx-prod");
        assertThat(identity.externalUserId()).isEqualTo("OPENID-ACTIVE-PROD");
        assertThat(capturedRequests).hasSize(1);
        assertThat(capturedRequests.get(0).query())
                .contains("appid=wx-prod")
                .contains("secret=prod-secret")
                .contains("js_code=prod-code");
    }

    @Test
    void wechatLoginRejectsUnknownActiveApp() {
        MiniProgramSecurityProperties properties = properties();
        properties.getMiniProgram().getWechat().setActiveApp("qa");
        addWechatApp(properties, "uat", "wx-uat", "uat-secret");
        addWechatApp(properties, "prod", "wx-prod", "prod-secret");
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );

        assertThatThrownBy(() -> client.exchangeCode(MiniProgramPlatform.WECHAT, null, "login-code"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("MINI_PROGRAM_WECHAT_ACTIVE_APP_NOT_CONFIGURED");
        assertThat(capturedRequests).isEmpty();
    }

    @Test
    void wechatLoginSelectsUatCredentialByRequestAppId() {
        server.createContext("/session", exchange -> respond(exchange, 200,
                "{\"openid\":\"OPENID-UAT\",\"session_key\":\"SESSION-UAT\"}"));
        MiniProgramSecurityProperties properties = properties();
        addWechatApp(properties, "wx-uat", "uat-secret");
        addWechatApp(properties, "wx-prod", "prod-secret");
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );

        MiniProgramIdentity identity = client.exchangeCode(MiniProgramPlatform.WECHAT, "wx-uat", "uat-code");

        assertThat(identity.appId()).isEqualTo("wx-uat");
        assertThat(identity.externalUserId()).isEqualTo("OPENID-UAT");
        assertThat(capturedRequests).hasSize(1);
        assertThat(capturedRequests.get(0).query())
                .contains("appid=wx-uat")
                .contains("secret=uat-secret")
                .contains("js_code=uat-code");
    }

    @Test
    void wechatLoginSelectsProductionCredentialByRequestAppId() {
        server.createContext("/session", exchange -> respond(exchange, 200,
                "{\"openid\":\"OPENID-PROD\",\"session_key\":\"SESSION-PROD\"}"));
        MiniProgramSecurityProperties properties = properties();
        addWechatApp(properties, "wx-uat", "uat-secret");
        addWechatApp(properties, "wx-prod", "prod-secret");
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );

        MiniProgramIdentity identity = client.exchangeCode(MiniProgramPlatform.WECHAT, "wx-prod", "prod-code");

        assertThat(identity.appId()).isEqualTo("wx-prod");
        assertThat(identity.externalUserId()).isEqualTo("OPENID-PROD");
        assertThat(capturedRequests).hasSize(1);
        assertThat(capturedRequests.get(0).query())
                .contains("appid=wx-prod")
                .contains("secret=prod-secret")
                .contains("js_code=prod-code");
    }

    @Test
    void wechatLoginRejectsUnknownRequestAppId() {
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties(),
                JsonMapper.builder().findAndAddModules().build()
        );

        assertThatThrownBy(() -> client.exchangeCode(MiniProgramPlatform.WECHAT, "wx-unknown", "login-code"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("MINI_PROGRAM_WECHAT_APP_NOT_CONFIGURED");
        assertThat(capturedRequests).isEmpty();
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
    void wechatAccessTokenCacheIsSeparatedByAppId() {
        server.createContext("/stable_token", exchange -> {
            CapturedRequest request = capture(exchange);
            String token = request.body().contains("\"appid\":\"wx-prod\"") ? "TOKEN-PROD" : "TOKEN-UAT";
            sendJson(exchange, 200, "{\"access_token\":\"" + token + "\",\"expires_in\":7200}");
        });
        server.createContext("/phone", exchange -> respond(exchange, 200,
                "{\"errcode\":0,\"phone_info\":{\"phoneNumber\":\"13000000000\",\"purePhoneNumber\":\"13000000000\",\"countryCode\":\"86\"}}"));
        MiniProgramSecurityProperties properties = properties();
        addWechatApp(properties, "wx-uat", "uat-secret");
        addWechatApp(properties, "wx-prod", "prod-secret");
        DefaultMiniProgramIdentityClient client = new DefaultMiniProgramIdentityClient(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );

        client.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-uat",
                new MiniProgramPhoneCredential("uat-phone-code", null, null, null, null)
        );
        client.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-prod",
                new MiniProgramPhoneCredential("prod-phone-code", null, null, null, null)
        );
        client.getPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-uat",
                new MiniProgramPhoneCredential("uat-phone-code-2", null, null, null, null)
        );

        List<CapturedRequest> tokenRequests = capturedRequests.stream()
                .filter(request -> "/stable_token".equals(request.path()))
                .toList();
        List<CapturedRequest> phoneRequests = capturedRequests.stream()
                .filter(request -> "/phone".equals(request.path()))
                .toList();
        assertThat(tokenRequests).hasSize(2);
        assertThat(tokenRequests.get(0).body())
                .contains("\"appid\":\"wx-uat\"")
                .contains("\"secret\":\"uat-secret\"");
        assertThat(tokenRequests.get(1).body())
                .contains("\"appid\":\"wx-prod\"")
                .contains("\"secret\":\"prod-secret\"");
        assertThat(phoneRequests).hasSize(3);
        assertThat(phoneRequests.get(0).query()).contains("access_token=TOKEN-UAT");
        assertThat(phoneRequests.get(1).query()).contains("access_token=TOKEN-PROD");
        assertThat(phoneRequests.get(2).query()).contains("access_token=TOKEN-UAT");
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
        wechat.setCode2SessionUrl(baseUrl + "/session");
        wechat.setStableAccessTokenUrl(baseUrl + "/stable_token");
        wechat.setPhoneNumberUrl(baseUrl + "/phone");
        properties.getMiniProgram().setMockEnabled(false);
        return properties;
    }

    private void addWechatApp(MiniProgramSecurityProperties properties, String appId, String appSecret) {
        addWechatApp(properties, "", appId, appSecret);
    }

    private void addWechatApp(MiniProgramSecurityProperties properties, String name, String appId, String appSecret) {
        MiniProgramSecurityProperties.Wechat.AppCredential credential =
                new MiniProgramSecurityProperties.Wechat.AppCredential();
        credential.setName(name);
        credential.setAppId(appId);
        credential.setAppSecret(appSecret);
        properties.getMiniProgram().getWechat().getApps().add(credential);
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        capture(exchange);
        sendJson(exchange, status, body);
    }

    private CapturedRequest capture(HttpExchange exchange) throws IOException {
        byte[] requestBody = exchange.getRequestBody().readAllBytes();
        CapturedRequest capturedRequest = new CapturedRequest(
                exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getRawQuery(),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                exchange.getRequestHeaders().getFirst("Content-Length"),
                new String(requestBody, StandardCharsets.UTF_8),
                requestBody.length
        );
        capturedRequests.add(capturedRequest);
        return capturedRequest;
    }

    private void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] responseBody = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(status, responseBody.length);
        exchange.getResponseBody().write(responseBody);
        exchange.close();
    }

    private record CapturedRequest(
            String path,
            String query,
            String contentType,
            String contentLength,
            String body,
            int bodyBytes
    ) {
    }
}
