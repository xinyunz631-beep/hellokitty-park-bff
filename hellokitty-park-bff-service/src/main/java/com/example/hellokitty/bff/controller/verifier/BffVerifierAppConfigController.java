package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.verifier.VerifierAppConfigProperties;
import com.example.hellokitty.bff.verifier.VerifierAppConfigResponse;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "BFF 核券系统 APK 配置", description = "商米核券系统 APK 在线更新和运行时服务地址配置")
@RestController
@RequestMapping("/api/bff/verifier/app")
public class BffVerifierAppConfigController {

    private static final Logger log = LoggerFactory.getLogger(BffVerifierAppConfigController.class);

    private final VerifierAppConfigProperties properties;

    public BffVerifierAppConfigController(VerifierAppConfigProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/config")
    @Operation(summary = "查询 APK 更新配置", description = "APK 用当前版本和设备号查询最新版本、下载地址和运行时 BFF 地址。")
    public ApiResponse<VerifierAppConfigResponse> config(
            @RequestParam(required = false) Integer versionCode,
            @RequestParam(required = false) String versionName,
            @RequestParam(required = false) String deviceNo
    ) {
        log.info("bff.verifier.app.config versionCode={} versionName={} deviceNo={}",
                versionCode, versionName, deviceNo);
        return ApiResponse.ok(new VerifierAppConfigResponse(
                properties.getApiBaseUrl(),
                properties.getLatestVersionCode(),
                properties.getLatestVersionName(),
                properties.getApkUrl(),
                properties.isForceUpdate(),
                properties.getReleaseNotes()
        ));
    }
}
