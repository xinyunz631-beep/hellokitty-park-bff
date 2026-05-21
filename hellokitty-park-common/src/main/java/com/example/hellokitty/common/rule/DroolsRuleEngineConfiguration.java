package com.example.hellokitty.common.rule;

import org.kie.api.KieServices;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 为需要规则执行能力的模块提供 Drools 基础入口。
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(KieServices.class)
public class DroolsRuleEngineConfiguration {

    /**
     * 将 Drools 服务暴露为可注入的 Spring Bean。
     */
    @Bean
    @ConditionalOnMissingBean
    public KieServices kieServices() {
        return KieServices.Factory.get();
    }
}
