package com.example.hellokitty.adminconfig.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class AdminConsoleSecurityPropertiesTest {

    @Test
    void crmEntryWritePathsShouldNotBePublicByPathOnly() {
        assertThat(new AdminConsoleSecurityProperties().getPublicPaths())
                .doesNotContain("/api/admin-config/crm/entries/items/**");
    }

    @Test
    void crmEntryPublicMatcherShouldOnlyAllowReadRequests() {
        assertThat(matches("GET", "/api/admin-config/crm/entries/items/active")).isTrue();
        assertThat(matches("GET", "/api/admin-config/crm/entries/items/COUPON_NEW_USER")).isTrue();
        assertThat(matches("GET", "/api/admin-config/crm/p1/items/active")).isTrue();
        assertThat(matches("GET", "/api/admin-config/crm/p1/items/COUPON_NEW_USER")).isTrue();
        assertThat(matches("POST", "/api/admin-config/crm/entries/items")).isFalse();
        assertThat(matches("POST", "/api/admin-config/crm/p1/items")).isFalse();
        assertThat(matches("DELETE", "/api/admin-config/crm/entries/items/COUPON_NEW_USER")).isFalse();
        assertThat(matches("DELETE", "/api/admin-config/crm/p1/items/COUPON_NEW_USER")).isFalse();
    }

    private boolean matches(String method, String path) {
        return AdminConsoleSecurityConfiguration.isPublicCrmEntryRead(new MockHttpServletRequest(method, path));
    }
}
