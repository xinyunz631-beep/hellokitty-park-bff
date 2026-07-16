package com.example.hellokitty.adminconfig.security;

import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.service.AdminGovernanceService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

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

    @Test
    void miniProgramAnnualCardPublicMatcherShouldOnlyAllowReadRequests() {
        assertThat(matchesAnnualCard("GET", "/api/admin-config/mini-program/members/annual-cards")).isTrue();
        assertThat(matchesAnnualCard("GET", "/api/admin-config/mini-program/members/annual-cards/AC202606251844049726BA7C")).isTrue();
        assertThat(matchesAnnualCard("POST", "/api/admin-config/mini-program/members/annual-cards")).isFalse();
        assertThat(matchesAnnualCard("POST", "/api/admin-config/mini-program/members/annual-cards/AC202606251844049726BA7C")).isFalse();
        assertThat(matchesAnnualCard("GET", "/api/admin-config/ticket/annual-cards/AC202606251844049726BA7C")).isFalse();
    }

    @Test
    void jwtFilterShouldSkipAnnualCardReadWhenConfiguredPublicPathsAreOverridden() {
        AdminConsoleSecurityProperties properties = new AdminConsoleSecurityProperties();
        properties.setPublicPaths(List.of());
        AdminConsoleJwtAuthenticationFilter filter = new AdminConsoleJwtAuthenticationFilter(
                mock(AdminConsoleJwtTokenService.class),
                mock(AdminConsoleTokenStore.class),
                mock(AdminAccessRepository.class),
                mock(AdminConsolePermissionService.class),
                properties,
                mock(AdminConsoleSecurityResponseWriter.class),
                mock(AdminGovernanceService.class)
        );

        assertThat(filter.shouldNotFilter(new MockHttpServletRequest(
                "GET",
                "/api/admin-config/mini-program/members/annual-cards/AC202606251844049726BA7C"
        ))).isTrue();
        assertThat(filter.shouldNotFilter(new MockHttpServletRequest(
                "POST",
                "/api/admin-config/mini-program/members/annual-cards/AC202606251844049726BA7C"
        ))).isFalse();
    }

    private boolean matches(String method, String path) {
        return AdminConsoleSecurityConfiguration.isPublicCrmEntryRead(new MockHttpServletRequest(method, path));
    }

    private boolean matchesAnnualCard(String method, String path) {
        return AdminConsoleSecurityConfiguration.isPublicMiniProgramAnnualCardRead(new MockHttpServletRequest(method, path));
    }
}
