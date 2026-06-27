package com.example.hellokitty.bff.verifier;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hellokitty.bff.verifier-app")
public class VerifierAppConfigProperties {

    private String apiBaseUrl = "https://hellokitty-uat.yoursite.xin/";

    private int latestVersionCode = 4;

    private String latestVersionName = "0.3.1";

    private String apkUrl = "https://hellokitty-uat.yoursite.xin/ng/hkp-verifier/apk/hkp-verifier-v0.3.1-release-signed.apk";

    private boolean forceUpdate = false;

    private String releaseNotes = "进入核销页默认打开扫码器，保留手工输入能力。";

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
