package com.example.hellokitty.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecretValidatorTest {

    @Test
    void shouldAcceptNonDefaultSecrets() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.password", "prod-postgres-secret")
                .withProperty("spring.rabbitmq.password", "prod-rabbit-secret")
                .withProperty("spring.application.name", "hellokitty-park-order-service");

        ProductionSecretValidator validator = new ProductionSecretValidator(environment);

        assertThatCode(() -> validator.run(new DefaultApplicationArguments())).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectDefaultPostgresPassword() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.password", "hellokitty");

        ProductionSecretValidator validator = new ProductionSecretValidator(environment);

        assertThatThrownBy(() -> validator.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POSTGRES_PASSWORD");
    }

    @Test
    void shouldRejectDefaultBffJwtSecret() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", "hellokitty-park-bff-service")
                .withProperty("hellokitty.security.jwt.secret", "please-change-this-hellokitty-park-bff-jwt-secret");

        ProductionSecretValidator validator = new ProductionSecretValidator(environment);

        assertThatThrownBy(() -> validator.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BFF_JWT_SECRET");
    }

    @Test
    void shouldRejectDefaultVerifierJwtSecretInBff() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", "hellokitty-park-bff-service")
                .withProperty("hellokitty.security.jwt.secret", "hkp-bff-production-secret")
                .withProperty(
                        "hellokitty.bff.verifier-auth.jwt.secret",
                        "please-change-this-hellokitty-admin-console-jwt-secret"
                );

        ProductionSecretValidator validator = new ProductionSecretValidator(environment);

        assertThatThrownBy(() -> validator.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("VERIFIER_JWT_SECRET");
    }

    @Test
    void shouldRejectDefaultAdminJwtSecret() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", "hellokitty-park-admin-config-service")
                .withProperty("hellokitty.admin.security.jwt.secret", "please-change-this-hellokitty-admin-console-jwt-secret");

        ProductionSecretValidator validator = new ProductionSecretValidator(environment);

        assertThatThrownBy(() -> validator.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_CONSOLE_JWT_SECRET");
    }
}
