package com.example.hellokitty.xxljob.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * XXL-JOB 执行器外部化配置。
 */
@ConfigurationProperties(prefix = "xxl.job")
public record XxlJobProperties(
        boolean enabled,
        String adminAddresses,
        String accessToken,
        String appname,
        String address,
        String ip,
        int port,
        String logPath,
        int logRetentionDays
) {

    public XxlJobProperties {
        if (appname == null || appname.isBlank()) {
            appname = "hellokitty-park-job-executor";
        }
        if (logPath == null || logPath.isBlank()) {
            logPath = "./logs/xxl-job";
        }
        if (logRetentionDays == 0) {
            logRetentionDays = 30;
        }
    }
}
