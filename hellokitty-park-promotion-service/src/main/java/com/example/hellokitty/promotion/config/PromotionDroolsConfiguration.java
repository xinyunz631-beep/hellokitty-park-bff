package com.example.hellokitty.promotion.config;

import org.kie.api.KieServices;
import org.kie.api.runtime.KieContainer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 促销服务 Drools 规则容器配置。
 */
@Configuration(proxyBeanMethods = false)
public class PromotionDroolsConfiguration {

    @Bean
    public KieContainer promotionKieContainer(KieServices kieServices) {
        return PromotionKieContainerFactory.create(kieServices);
    }
}
