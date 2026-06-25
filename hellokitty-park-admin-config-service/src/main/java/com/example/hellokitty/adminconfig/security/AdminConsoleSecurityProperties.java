package com.example.hellokitty.adminconfig.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理后台安全配置。
 */
@ConfigurationProperties(prefix = "hellokitty.admin.security")
public class AdminConsoleSecurityProperties {

    private List<String> publicPaths = new ArrayList<>(List.of(
            "/api/admin-config/auth/captcha",
            "/api/admin-config/auth/login",
            "/api/admin-config/auth/refresh",
            "/api/admin-config/verifier/auth/login",
            "/api/admin-config/status",
            "/api/admin-config/defaults",
            "/api/admin-config/coupon-verifications",
            "/api/admin-config/coupon-verifications/**",
            "/api/admin-config/ticket-verifications",
            "/api/admin-config/ticket-verifications/**",
            "/api/admin-config/cms/resources/active",
            "/api/admin-config/cms/resources/**",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/actuator/health",
            "/actuator/health/**",
            "/api/admin-config/content/mini-program/ads",
            "/api/admin-config/content/mini-program/ads/**",
            "/api/admin-config/content/mini-program/slots/**",
            "/api/admin-config/mini-program/hotels",
            "/api/admin-config/mini-program/hotels/**",
            "/api/admin-config/mini-program/mall/products",
            "/api/admin-config/mini-program/mall/products/**",
            "/api/admin-config/mini-program/mall/categories",
            "/api/admin-config/mini-program/mall/categories/**",
            "/api/admin-config/mini-program/mall/recommendations",
            "/api/admin-config/mini-program/mall/recommendations/**",
            "/api/admin-config/mini-program/mall/gifts",
            "/api/admin-config/mini-program/mall/gifts/**",
            "/api/admin-config/mini-program/orders/reviews",
            "/api/admin-config/mini-program/orders/reviews/**",
            "/api/admin-config/mini-program/tickets/products",
            "/api/admin-config/mini-program/tickets/products/**",
            "/api/admin-config/mini-program/members/annual-cards",
            "/api/admin-config/mini-program/members/annual-cards/**",
            "/api/admin-config/mini-program/marketing/claim-activities/**",
            "/api/admin-config/mini-program/marketing/new-user-gift",
            "/api/admin-config/mini-program/marketing/new-user-gift/**",
            "/error"
    ));

    private Jwt jwt = new Jwt();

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

    public static class Jwt {

        private String issuer = "hellokitty-park-admin-config-service";

        private String secret = "please-change-this-hellokitty-admin-console-jwt-secret";

        private Duration accessTokenTtl = Duration.ofMinutes(30);

        private Duration refreshTokenTtl = Duration.ofHours(12);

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
}
