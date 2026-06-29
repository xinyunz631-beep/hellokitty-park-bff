package com.example.hellokitty.bff.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BFF 小程序接口安全配置。
 */
@ConfigurationProperties(prefix = "hellokitty.security")
public class MiniProgramSecurityProperties {

    /**
     * 不需要登录即可访问的接口路径。
     */
    private List<String> publicPaths = new ArrayList<>(List.of(
            "/api/bff/auth/mini-program/login",
            "/api/bff/auth/refresh",
            "/api/bff/verifier/coupon-verifications",
            "/api/bff/verifier/coupon-verifications/**",
            "/api/bff/verifier/ticket-verifications",
            "/api/bff/verifier/ticket-verifications/**",
            "/api/bff/verifier/app/config",
            "/api/bff/content/mini-program/park-guide",
            "/api/bff/content/mini-program/ads",
            "/api/bff/content/mini-program/ads/*",
            "/api/bff/content/mini-program/slots/*/ads",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/actuator/health",
            "/actuator/health/**",
            "/error"
    ));

    /**
     * JWT 配置。
     */
    private Jwt jwt = new Jwt();

    /**
     * 请求签名配置。
     */
    private Signature signature = new Signature();

    /**
     * 小程序官方接口配置。
     */
    private MiniProgram miniProgram = new MiniProgram();

    public List<String> getPublicPaths() {
        return publicPaths;
    }

    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths;
    }

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Signature getSignature() {
        return signature;
    }

    public void setSignature(Signature signature) {
        this.signature = signature;
    }

    public MiniProgram getMiniProgram() {
        return miniProgram;
    }

    public void setMiniProgram(MiniProgram miniProgram) {
        this.miniProgram = miniProgram;
    }

    /**
     * JWT 签发和过期时间配置。
     */
    public static class Jwt {

        private String issuer = "hellokitty-park-bff-service";

        private String secret = "please-change-this-hellokitty-park-bff-jwt-secret";

        private Duration accessTokenTtl = Duration.ofMinutes(30);

        private Duration refreshTokenTtl = Duration.ofDays(30);

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public Duration getAccessTokenTtl() {
            return accessTokenTtl;
        }

        public void setAccessTokenTtl(Duration accessTokenTtl) {
            this.accessTokenTtl = accessTokenTtl;
        }

        public Duration getRefreshTokenTtl() {
            return refreshTokenTtl;
        }

        public void setRefreshTokenTtl(Duration refreshTokenTtl) {
            this.refreshTokenTtl = refreshTokenTtl;
        }
    }

    /**
     * 高风险接口签名配置。
     */
    public static class Signature {

        private boolean enabled = true;

        private Duration window = Duration.ofMinutes(5);

        private List<String> protectedMethods = new ArrayList<>(List.of("POST", "PUT", "PATCH", "DELETE"));

        private List<String> protectedPaths = new ArrayList<>(List.of("/api/bff/**"));

        private List<String> excludedPaths = new ArrayList<>(List.of(
                "/api/bff/files/images",
                "/api/bff/orders/*/confirm-receive",
                "/api/bff/tickets/products/calendar-batch"
        ));

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public Duration getWindow() {
            return window;
        }

        public void setWindow(Duration window) {
            this.window = window;
        }

        public List<String> getProtectedMethods() {
            return protectedMethods;
        }

        public void setProtectedMethods(List<String> protectedMethods) {
            this.protectedMethods = protectedMethods;
        }

        public List<String> getProtectedPaths() {
            return protectedPaths;
        }

        public void setProtectedPaths(List<String> protectedPaths) {
            this.protectedPaths = protectedPaths;
        }

        public List<String> getExcludedPaths() {
            return excludedPaths;
        }

        public void setExcludedPaths(List<String> excludedPaths) {
            this.excludedPaths = excludedPaths;
        }
    }

    /**
     * 小程序官方登录配置。
     */
    public static class MiniProgram {

        private boolean mockEnabled = false;

        private Wechat wechat = new Wechat();

        private Alipay alipay = new Alipay();

        public boolean isMockEnabled() {
            return mockEnabled;
        }

        public void setMockEnabled(boolean mockEnabled) {
            this.mockEnabled = mockEnabled;
        }

        public Wechat getWechat() {
            return wechat;
        }

        public void setWechat(Wechat wechat) {
            this.wechat = wechat;
        }

        public Alipay getAlipay() {
            return alipay;
        }

        public void setAlipay(Alipay alipay) {
            this.alipay = alipay;
        }
    }

    /**
     * 微信小程序配置。
     */
    public static class Wechat {

        private String appId = "";

        private String appSecret = "";

        private String activeApp = "";

        private List<AppCredential> apps = new ArrayList<>();

        private Map<String, String> credentials = new LinkedHashMap<>();

        private String code2SessionUrl = "https://api.weixin.qq.com/sns/jscode2session";

        private String stableAccessTokenUrl = "https://api.weixin.qq.com/cgi-bin/stable_token";

        private String phoneNumberUrl = "https://api.weixin.qq.com/wxa/business/getuserphonenumber";

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getAppSecret() {
            return appSecret;
        }

        public void setAppSecret(String appSecret) {
            this.appSecret = appSecret;
        }

        public String getActiveApp() {
            return activeApp;
        }

        public void setActiveApp(String activeApp) {
            this.activeApp = activeApp;
        }

        public List<AppCredential> getApps() {
            return apps;
        }

        public void setApps(List<AppCredential> apps) {
            this.apps = apps == null ? new ArrayList<>() : apps;
        }

        public Map<String, String> getCredentials() {
            return credentials;
        }

        public void setCredentials(Map<String, String> credentials) {
            this.credentials = credentials == null ? new LinkedHashMap<>() : credentials;
        }

        public String getCode2SessionUrl() {
            return code2SessionUrl;
        }

        public void setCode2SessionUrl(String code2SessionUrl) {
            this.code2SessionUrl = code2SessionUrl;
        }

        public String getStableAccessTokenUrl() {
            return stableAccessTokenUrl;
        }

        public void setStableAccessTokenUrl(String stableAccessTokenUrl) {
            this.stableAccessTokenUrl = stableAccessTokenUrl;
        }

        public String getPhoneNumberUrl() {
            return phoneNumberUrl;
        }

        public void setPhoneNumberUrl(String phoneNumberUrl) {
            this.phoneNumberUrl = phoneNumberUrl;
        }

        public static class AppCredential {

            private String name = "";

            private String appId = "";

            private String appSecret = "";

            public String getName() {
                return name;
            }

            public void setName(String name) {
                this.name = name;
            }

            public String getAppId() {
                return appId;
            }

            public void setAppId(String appId) {
                this.appId = appId;
            }

            public String getAppSecret() {
                return appSecret;
            }

            public void setAppSecret(String appSecret) {
                this.appSecret = appSecret;
            }
        }
    }

    /**
     * 支付宝小程序配置。
     */
    public static class Alipay {

        private String appId = "";

        private String privateKey = "";

        private String encryptKey = "";

        private String alipayPublicKey = "";

        private String signType = "RSA2";

        private String gatewayUrl = "https://openapi.alipay.com/gateway.do";

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getPrivateKey() {
            return privateKey;
        }

        public void setPrivateKey(String privateKey) {
            this.privateKey = privateKey;
        }

        public String getEncryptKey() {
            return encryptKey;
        }

        public void setEncryptKey(String encryptKey) {
            this.encryptKey = encryptKey;
        }

        public String getAlipayPublicKey() {
            return alipayPublicKey;
        }

        public void setAlipayPublicKey(String alipayPublicKey) {
            this.alipayPublicKey = alipayPublicKey;
        }

        public String getSignType() {
            return signType;
        }

        public void setSignType(String signType) {
            this.signType = signType;
        }

        public String getGatewayUrl() {
            return gatewayUrl;
        }

        public void setGatewayUrl(String gatewayUrl) {
            this.gatewayUrl = gatewayUrl;
        }
    }
}
