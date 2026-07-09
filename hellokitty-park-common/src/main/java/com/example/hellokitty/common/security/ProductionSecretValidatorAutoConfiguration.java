package com.example.hellokitty.common.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * 注册生产密钥校验器。
 */
@AutoConfiguration
@ConditionalOnProperty(
        name = "hellokitty.security.enforce-secrets",
        havingValue = "true",
        matchIfMissing = true
)
public class ProductionSecretValidatorAutoConfiguration {

    @Bean
    public ProductionSecretValidator productionSecretValidator(Environment environment) {
        return new ProductionSecretValidator(environment);
    }
}
