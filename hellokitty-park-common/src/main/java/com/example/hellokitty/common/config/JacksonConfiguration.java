package com.example.hellokitty.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 公共 Jackson 配置，避免各服务里构造注入 ObjectMapper 时 IDE 无法识别 Bean。
 */
@Configuration(proxyBeanMethods = false)
public class JacksonConfiguration {

    /**
     * 提供统一 ObjectMapper，Spring Boot 已有 Bean 时不会重复创建。
     */
    @Bean
    @ConditionalOnMissingBean(ObjectMapper.class)
    public ObjectMapper objectMapper() {
        return JsonMapper.builder()
                .findAndAddModules()
                .build();
    }
}
