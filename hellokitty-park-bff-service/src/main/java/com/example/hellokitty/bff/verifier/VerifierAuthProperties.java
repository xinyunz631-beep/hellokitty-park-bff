package com.example.hellokitty.bff.verifier;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 商米核销应用 JWT 签发与校验配置。
 */
@ConfigurationProperties(prefix = "hellokitty.bff.verifier-auth")
public class VerifierAuthProperties {

    private Jwt jwt = new Jwt();

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public static class Jwt {

        private String issuer = "hellokitty-park-bff-service";

        private String legacyIssuer = "hellokitty-park-admin-config-service";

        private String secret = "please-change-this-hellokitty-admin-console-jwt-secret";

        private Duration accessTokenTtl = Duration.ofMinutes(30);

        private Duration refreshTokenTtl = Duration.ofHours(12);

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getLegacyIssuer() {
            return legacyIssuer;
        }

        public void setLegacyIssuer(String legacyIssuer) {
            this.legacyIssuer = legacyIssuer;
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
