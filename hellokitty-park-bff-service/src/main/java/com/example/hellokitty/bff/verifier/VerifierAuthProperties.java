package com.example.hellokitty.bff.verifier;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 商米核销应用 JWT 校验配置，与管理后台 admin-config 使用同一套密钥。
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

        private String issuer = "hellokitty-park-admin-config-service";

        private String secret = "please-change-this-hellokitty-admin-console-jwt-secret";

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
    }
}
