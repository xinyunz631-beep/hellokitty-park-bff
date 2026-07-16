package com.example.hellokitty.common.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 生产环境启动时校验关键密钥是否仍为仓库默认值。
 */
public class ProductionSecretValidator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProductionSecretValidator.class);

    private static final String DEFAULT_POSTGRES_PASSWORD = "hellokitty";

    private static final String DEFAULT_RABBITMQ_PASSWORD = "hellokitty";

    private static final String DEFAULT_BFF_JWT_SECRET_MARKER = "please-change-this-hellokitty-park-bff-jwt-secret";

    private static final String DEFAULT_ADMIN_JWT_SECRET_MARKER = "please-change-this-hellokitty-admin-console-jwt-secret";

    private static final String BFF_SERVICE_NAME = "hellokitty-park-bff-service";

    private static final String ADMIN_CONFIG_SERVICE_NAME = "hellokitty-park-admin-config-service";

    private final Environment environment;

    public ProductionSecretValidator(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> violations = new ArrayList<>();
        validatePostgresPassword(violations);
        validateRabbitMqPassword(violations);
        validateServiceJwtSecrets(violations);
        if (!violations.isEmpty()) {
            String message = "Refusing to start with default secrets: " + String.join("; ", violations);
            log.error(message);
            throw new IllegalStateException(message);
        }
    }

    private void validatePostgresPassword(List<String> violations) {
        String password = environment.getProperty("spring.datasource.password");
        if (StringUtils.hasText(password) && DEFAULT_POSTGRES_PASSWORD.equals(password)) {
            violations.add("POSTGRES_PASSWORD must not use default value 'hellokitty'");
        }
    }

    private void validateRabbitMqPassword(List<String> violations) {
        String password = environment.getProperty("spring.rabbitmq.password");
        if (StringUtils.hasText(password) && DEFAULT_RABBITMQ_PASSWORD.equals(password)) {
            violations.add("RABBITMQ_PASSWORD must not use default value 'hellokitty'");
        }
    }

    private void validateServiceJwtSecrets(List<String> violations) {
        String applicationName = environment.getProperty("spring.application.name", "");
        if (BFF_SERVICE_NAME.equals(applicationName)) {
            String secret = environment.getProperty("hellokitty.security.jwt.secret", "");
            if (secret.contains(DEFAULT_BFF_JWT_SECRET_MARKER)) {
                violations.add("BFF_JWT_SECRET must be changed from the default placeholder");
            }
            String verifierSecret = environment.getProperty("hellokitty.bff.verifier-auth.jwt.secret", "");
            if (verifierSecret.contains(DEFAULT_ADMIN_JWT_SECRET_MARKER)) {
                violations.add("VERIFIER_JWT_SECRET must be changed from the default placeholder");
            }
        }
        if (ADMIN_CONFIG_SERVICE_NAME.equals(applicationName)) {
            String secret = environment.getProperty("hellokitty.admin.security.jwt.secret", "");
            if (secret.contains(DEFAULT_ADMIN_JWT_SECRET_MARKER)) {
                violations.add("ADMIN_CONSOLE_JWT_SECRET must be changed from the default placeholder");
            }
        }
    }
}
