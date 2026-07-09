package com.example.hellokitty.bff.verifier;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hellokitty.bff.verifier-app")
public class VerifierAppConfigProperties {

    private String apiBaseUrl = "https://ty.hellokittypark.cn/";

    private int latestVersionCode = 10;

    private String latestVersionName = "0.3.7";

    private String apkUrl = "https://ty.hellokittypark.cn/ng/hkp-verifier/apk/hkp-verifier-v0.3.7-release-signed.apk";

    private boolean forceUpdate = false;

    private String releaseNotes = "核销员账号登录后核销，操作员记录为账号@设备号。";

    public String getApiBaseUrl() {
        return apiBaseUrl;
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        this.apiBaseUrl = apiBaseUrl;
    }

    public int getLatestVersionCode() {
        return latestVersionCode;
    }

    public void setLatestVersionCode(int latestVersionCode) {
        this.latestVersionCode = latestVersionCode;
    }

    public String getLatestVersionName() {
        return latestVersionName;
    }

    public void setLatestVersionName(String latestVersionName) {
        this.latestVersionName = latestVersionName;
    }

    public String getApkUrl() {
        return apkUrl;
    }

    public void setApkUrl(String apkUrl) {
        this.apkUrl = apkUrl;
    }

    public boolean isForceUpdate() {
        return forceUpdate;
    }

    public void setForceUpdate(boolean forceUpdate) {
        this.forceUpdate = forceUpdate;
    }

    public String getReleaseNotes() {
        return releaseNotes;
    }

    public void setReleaseNotes(String releaseNotes) {
        this.releaseNotes = releaseNotes;
    }
}
