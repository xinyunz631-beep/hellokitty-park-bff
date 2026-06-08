package com.example.hellokitty.adminconfig.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AdminConsoleSecurityPropertiesTest {

    @Test
    void crmEntryWritePathsShouldNotBePublicByPathOnly() {
        assertThat(new AdminConsoleSecurityProperties().getPublicPaths())
                .doesNotContain("/api/admin-config/crm/entries/items/**");
    }
}
