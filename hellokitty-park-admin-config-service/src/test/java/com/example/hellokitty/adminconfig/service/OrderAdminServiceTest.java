package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionRoleView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionView;
import com.example.hellokitty.adminconfig.dto.order.AdminOrderListSummary;
import com.example.hellokitty.adminconfig.dto.order.AdminOrderPageResult;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.repository.OrderAdminRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderAdminServiceTest {

    private final OrderAdminRepository orderAdminRepository = mock(OrderAdminRepository.class);

    private final AdminAccessRepository adminAccessRepository = mock(AdminAccessRepository.class);

    private final OrderAdminService service = new OrderAdminService(orderAdminRepository, adminAccessRepository);

    @Test
    void ordersLimitsMallOperatorToMallBusinessType() {
        AdminConsoleUser user = user("ACC_MALL_UAT", false);
        when(adminAccessRepository.findAccountSession("ACC_MALL_UAT"))
                .thenReturn(session("ACC_MALL_UAT", "MALL_OPERATOR"));
        when(orderAdminRepository.orders(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                eq(List.of("mall"))
        )).thenReturn(emptyOrderPageResult());

        AdminOrderPageResult<Map<String, Object>> response = service.orders(user, null, null, null, null, null, null, 1, 20);

        assertThat(response.total()).isZero();
        verify(orderAdminRepository).orders(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                eq(List.of("mall"))
        );
    }

    @Test
    void ordersReturnsEmptyScopeWhenRoleDoesNotMatchRequestedBusinessType() {
        AdminConsoleUser user = user("ACC_TICKET_UAT", false);
        when(adminAccessRepository.findAccountSession("ACC_TICKET_UAT"))
                .thenReturn(session("ACC_TICKET_UAT", "TICKET_OPERATOR"));
        when(orderAdminRepository.orders(
                isNull(),
                eq("mall"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                eq(List.of())
        )).thenReturn(emptyOrderPageResult());

        AdminOrderPageResult<Map<String, Object>> response = service.orders(user, null, "mall", null, null, null, null, 1, 20);

        assertThat(response.total()).isZero();
        verify(orderAdminRepository).orders(
                isNull(),
                eq("mall"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                eq(List.of())
        );
    }

    @Test
    void ordersDoesNotLimitSuperAdmin() {
        AdminConsoleUser user = user("ACC_ADMIN_UAT", true);
        when(orderAdminRepository.orders(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                isNull()
        )).thenReturn(emptyOrderPageResult());

        AdminOrderPageResult<Map<String, Object>> response = service.orders(user, null, null, null, null, null, null, 1, 20);

        assertThat(response.total()).isZero();
        verify(orderAdminRepository).orders(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                isNull()
        );
    }

    private AdminConsoleUser user(String accountNo, boolean superAdmin) {
        return new AdminConsoleUser(
                accountNo,
                accountNo.toLowerCase(),
                "后台账号",
                "token-1",
                Instant.parse("2026-07-07T12:00:00Z"),
                superAdmin
        );
    }

    private AdminOrderPageResult<Map<String, Object>> emptyOrderPageResult() {
        return new AdminOrderPageResult<>(0, List.of(), 1, 1, 20, new AdminOrderListSummary(0, 0, 0, 0, 0));
    }

    private AdminAccessSessionView session(String accountNo, String roleCode) {
        return new AdminAccessSessionView(
                new AdminAccessAccountView(
                        accountNo,
                        accountNo.toLowerCase(),
                        "后台账号",
                        null,
                        null,
                        "ENABLED",
                        false,
                        null,
                        List.of(roleCode),
                        List.of(roleCode),
                        null,
                        null,
                        null
                ),
                List.of(new AdminAccessSessionRoleView(roleCode, roleCode, "CUSTOM", "ENABLED")),
                List.of()
        );
    }
}
