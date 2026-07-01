package com.example.hellokitty.thirdparty.config.pos;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * POS 旧 CRM mobileapi 兼容接口配置。
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.pos-mobile-api")
public class PosMobileApiProperties {

    /**
     * 是否启用 POS 旧 mobileapi 兼容入口。
     */
    private boolean enabled;

    /**
     * POS 登录用户名。
     */
    private String username;

    /**
     * POS 登录密码的 SHA-256 小写十六进制摘要。
     */
    private String passwordSha256;

    /**
     * externalLoginKey 有效期。
     */
    private Duration tokenTtl = Duration.ofMinutes(30);

    /**
     * POS 餐饮券深大上报默认场所编码。
     */
    private String shendaLocationCode = "";

    /**
     * POS 餐饮券深大上报默认仓库编码。
     */
    private String shendaStorageCode = "";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordSha256() {
        return passwordSha256;
    }

    public void setPasswordSha256(String passwordSha256) {
        this.passwordSha256 = passwordSha256;
    }

    public Duration getTokenTtl() {
        return tokenTtl;
    }

    public void setTokenTtl(Duration tokenTtl) {
        this.tokenTtl = tokenTtl;
    }

    public String getShendaLocationCode() {
        return shendaLocationCode;
    }

    public void setShendaLocationCode(String shendaLocationCode) {
        this.shendaLocationCode = shendaLocationCode;
    }

    public String getShendaStorageCode() {
        return shendaStorageCode;
    }

    public void setShendaStorageCode(String shendaStorageCode) {
        this.shendaStorageCode = shendaStorageCode;
    }
}
