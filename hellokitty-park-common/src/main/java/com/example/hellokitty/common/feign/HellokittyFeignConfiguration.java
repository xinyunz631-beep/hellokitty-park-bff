package com.example.hellokitty.common.feign;

import feign.Request;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * HelloKitty 全局 Feign 超时默认值。
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(Request.Options.class)
public class HellokittyFeignConfiguration {

    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 3000;

    private static final int DEFAULT_READ_TIMEOUT_MS = 15000;

    /**
     * 默认 connectTimeout 3000ms、readTimeout 15000ms。
     * 三方服务 readTimeout 30000ms 通过 hellokitty-feign-resilience-defaults.yaml 覆盖。
     */
    @Bean
    @ConditionalOnMissingBean
    public Request.Options hellokittyFeignRequestOptions() {
        return new Request.Options(
                DEFAULT_CONNECT_TIMEOUT_MS,
                TimeUnit.MILLISECONDS,
                DEFAULT_READ_TIMEOUT_MS,
                TimeUnit.MILLISECONDS,
                true
        );
    }
}
