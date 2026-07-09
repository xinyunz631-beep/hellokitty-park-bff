package com.example.hellokitty.common.feign;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.PropertySource;

/**
 * 注册 HelloKitty Feign 默认超时与 Resilience4j 配置片段。
 */
@AutoConfiguration
@ConditionalOnClass(name = "org.springframework.cloud.openfeign.FeignClient")
@Import(HellokittyFeignConfiguration.class)
@PropertySource("classpath:hellokitty-feign-resilience-defaults.properties")
public class HellokittyFeignAutoConfiguration {
}
