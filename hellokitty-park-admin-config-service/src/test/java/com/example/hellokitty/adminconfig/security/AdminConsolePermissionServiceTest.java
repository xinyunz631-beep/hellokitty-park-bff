package com.example.hellokitty.adminconfig.security;

import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminConsolePermissionServiceTest {

    private static final AdminConsoleUser USER = new AdminConsoleUser(
            "ACC_TEST",
            "tester",
            "Tester",
            "TOKEN_TEST",
            Instant.parse("2026-06-10T00:00:00Z"),
            false
    );

    private static final AdminConsoleUser HKP_ORDER_USER = new AdminConsoleUser(
            "HKP_ACCOUNT_001",
            "hkp_ticket_operator",
            "HelloKitty 票务运营",
            "HKP_TOKEN_003",
            Instant.parse("2026-07-15T00:00:00Z"),
            false
    );

    private static final String HKP_ORDER_ID = "HKP-ORDER-1";

    private static final String HKP_ORDER_DETAIL_PATH = "/api/admin-config/orders/" + HKP_ORDER_ID;

    private static final String HKP_ORDER_REVEAL_PATH = HKP_ORDER_DETAIL_PATH
            + "/sensitive-info/contactPhone/reveal";

    private final AdminAccessRepository adminAccessRepository = mock(AdminAccessRepository.class);

    private final AdminConsolePermissionService permissionService =
            new AdminConsolePermissionService(adminAccessRepository);

    @Test
    void legacyCrmP1ItemsShouldUseEntryItemPermission() {
        when(adminAccessRepository.findEnabledApiPermissions("POST")).thenReturn(List.of(
                new AdminConsoleApiPermission(
                        "API_ADMIN_CRM_ENTRY_ITEM_WRITE",
                        "/api/admin-config/crm/entries/items/**"
                )
        ));
        when(adminAccessRepository.findPermissionCodesByAccount("ACC_TEST")).thenReturn(Set.of());

        assertThatThrownBy(() -> permissionService.verify(USER, "POST", "/api/admin-config/crm/p1/items"))
                .isInstanceOf(BizException.class)
                .satisfies(exception -> assertThat(((BizException) exception).code())
                        .isEqualTo("ADMIN_AUTH_ACCESS_DENIED"));
        verify(adminAccessRepository).findPermissionCodesByAccount("ACC_TEST");
    }

    @Test
    void legacyCrmP1ItemsShouldAllowOwnedEntryItemPermission() {
        when(adminAccessRepository.findEnabledApiPermissions("POST")).thenReturn(List.of(
                new AdminConsoleApiPermission(
                        "API_ADMIN_CRM_ENTRY_ITEM_WRITE",
                        "/api/admin-config/crm/entries/items/**"
                )
        ));
        when(adminAccessRepository.findPermissionCodesByAccount("ACC_TEST"))
                .thenReturn(Set.of("API_ADMIN_CRM_ENTRY_ITEM_WRITE"));

        assertThatCode(() -> permissionService.verify(USER, "POST", "/api/admin-config/crm/p1/items"))
                .doesNotThrowAnyException();
    }

    @Test
    void orderReadPermissionShouldNotAuthorizeSensitiveReveal() {
        when(adminAccessRepository.findEnabledApiPermissions("POST")).thenReturn(List.of(
                new AdminConsoleApiPermission(
                        "API_ADMIN_ORDER_SENSITIVE_READ",
                        "/api/admin-config/orders/*/sensitive-info/**"
                )
        ));
        when(adminAccessRepository.findPermissionCodesByAccount("HKP_ACCOUNT_001"))
                .thenReturn(Set.of("API_ADMIN_ORDER_READ"));

        assertThatThrownBy(() -> permissionService.verify(HKP_ORDER_USER, "POST", HKP_ORDER_REVEAL_PATH))
                .isInstanceOf(BizException.class)
                .satisfies(exception -> assertThat(((BizException) exception).code())
                        .isEqualTo("ADMIN_AUTH_ACCESS_DENIED"));
    }

    @Test
    void sensitiveReadPermissionShouldAuthorizeSensitiveReveal() {
        when(adminAccessRepository.findEnabledApiPermissions("POST")).thenReturn(List.of(
                new AdminConsoleApiPermission(
                        "API_ADMIN_ORDER_SENSITIVE_READ",
                        "/api/admin-config/orders/*/sensitive-info/**"
                )
        ));
        when(adminAccessRepository.findPermissionCodesByAccount("HKP_ACCOUNT_001"))
                .thenReturn(Set.of("API_ADMIN_ORDER_SENSITIVE_READ"));

        assertThatCode(() -> permissionService.verify(HKP_ORDER_USER, "POST", HKP_ORDER_REVEAL_PATH))
                .doesNotThrowAnyException();
    }

    @Test
    void orderReadPermissionShouldContinueToAuthorizeOrderDetail() {
        when(adminAccessRepository.findEnabledApiPermissions("GET")).thenReturn(List.of(
                new AdminConsoleApiPermission(
                        "API_ADMIN_ORDER_READ",
                        "/api/admin-config/orders/**"
                )
        ));
        when(adminAccessRepository.findPermissionCodesByAccount("HKP_ACCOUNT_001"))
                .thenReturn(Set.of("API_ADMIN_ORDER_READ"));

        assertThatCode(() -> permissionService.verify(HKP_ORDER_USER, "GET", HKP_ORDER_DETAIL_PATH))
                .doesNotThrowAnyException();
    }
}
