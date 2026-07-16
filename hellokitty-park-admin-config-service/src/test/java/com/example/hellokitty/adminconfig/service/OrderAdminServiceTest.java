package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionRoleView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionView;
import com.example.hellokitty.adminconfig.dto.order.AdminOrderListSummary;
import com.example.hellokitty.adminconfig.dto.order.AdminOrderPageResult;
import com.example.hellokitty.adminconfig.dto.order.OrderSensitiveInfoRevealView;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.repository.OrderAdminRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderAdminServiceTest {

    private static final Set<String> SENSITIVE_PERMISSIONS = Set.of(
            "API_ADMIN_ORDER_READ",
            "ORDER_SENSITIVE_VIEW",
            "API_ADMIN_ORDER_SENSITIVE_READ"
    );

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
                isNull(),
                eq(1),
                eq(20),
                eq(List.of("mall"))
        )).thenReturn(emptyOrderPageResult());

        AdminOrderPageResult<Map<String, Object>> response = service.orders(user, null, null, null, null, null, null, null, 1, 20);

        assertThat(response.total()).isZero();
        verify(orderAdminRepository).orders(
                isNull(),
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
                isNull(),
                eq(1),
                eq(20),
                eq(List.of())
        )).thenReturn(emptyOrderPageResult());

        AdminOrderPageResult<Map<String, Object>> response = service.orders(user, null, "mall", null, null, null, null, null, 1, 20);

        assertThat(response.total()).isZero();
        verify(orderAdminRepository).orders(
                isNull(),
                eq("mall"),
                isNull(),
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
                isNull(),
                eq(1),
                eq(20),
                isNull()
        )).thenReturn(emptyOrderPageResult());

        AdminOrderPageResult<Map<String, Object>> response = service.orders(user, null, null, null, null, null, null, null, 1, 20);

        assertThat(response.total()).isZero();
        verify(orderAdminRepository).orders(
                isNull(),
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

    @Test
    void ordersForwardsProductType() {
        AdminConsoleUser user = user("HKP_ACC_ADMIN_UAT", true);
        when(orderAdminRepository.orders(
                isNull(),
                isNull(),
                eq("fastPass"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                isNull()
        )).thenReturn(emptyOrderPageResult());

        AdminOrderPageResult<Map<String, Object>> response = service.orders(
                user, null, null, "fastPass", null, null, null, null, 1, 20
        );

        assertThat(response.total()).isZero();
        verify(orderAdminRepository).orders(
                isNull(),
                isNull(),
                eq("fastPass"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(1),
                eq(20),
                isNull()
        );
    }

    @Test
    void orderDetailExportForwardsRoleLimitedBusinessTypes() {
        AdminConsoleUser user = user("HKP_ACC_MALL_UAT", false);
        when(adminAccessRepository.findAccountSession("HKP_ACC_MALL_UAT"))
                .thenReturn(session("HKP_ACC_MALL_UAT", "MALL_OPERATOR"));

        service.createReconciliationExport(user, Map.of("exportType", "orders"));

        verify(orderAdminRepository).createReconciliationExport(anyMap(), eq(List.of("mall")));
    }

    @Test
    void auditAftersaleUsesAuthenticatedAccountInsteadOfRequestOperator() {
        AdminConsoleUser user = user("HKP_ACC_ADMIN_UAT", true);
        Map<String, Object> request = Map.of(
                "aftersaleStatus", "approved",
                "operator", "mini-program",
                "processor", "当前用户",
                "remark", "审核通过"
        );
        when(orderAdminRepository.auditAftersale(
                "AFTERSALE_HKP_UAT_001",
                request,
                "HKP_ACC_ADMIN_UAT/hkp_acc_admin_uat"
        )).thenReturn(Map.of("aftersaleStatus", "approved"));

        service.auditAftersale(user, "AFTERSALE_HKP_UAT_001", request);

        verify(orderAdminRepository).auditAftersale(
                "AFTERSALE_HKP_UAT_001",
                request,
                "HKP_ACC_ADMIN_UAT/hkp_acc_admin_uat"
        );
    }

    @Test
    void auditAftersaleRejectsMissingAuthenticatedAccount() {
        assertThatThrownBy(() -> service.auditAftersale(
                null,
                "AFTERSALE_HKP_UAT_001",
                Map.of("aftersaleStatus", "approved", "remark", "审核通过")
        ))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AUTH_ACCESS_DENIED");

        verify(orderAdminRepository, never()).auditAftersale(anyString(), anyMap(), anyString());
    }

    @Test
    void revealSensitiveInfoRequiresTicketRoleAndAllPermissions() {
        AdminConsoleUser user = user("ACC_TICKET_UAT", false);
        when(adminAccessRepository.findAccountSession("ACC_TICKET_UAT"))
                .thenReturn(session("ACC_TICKET_UAT", "TICKET_OPERATOR"));
        when(adminAccessRepository.findPermissionCodesByAccount("ACC_TICKET_UAT"))
                .thenReturn(SENSITIVE_PERMISSIONS);
        when(orderAdminRepository.revealSensitiveInfo("TKT-HKP-001", "contactPhone"))
                .thenReturn(new OrderSensitiveInfoRevealView("contactPhone", "13800138000"));

        OrderSensitiveInfoRevealView response = service.revealSensitiveInfo(
                user,
                "TKT-HKP-001",
                "contactPhone"
        );

        assertThat(response.value()).isEqualTo("13800138000");
        verify(orderAdminRepository).revealSensitiveInfo("TKT-HKP-001", "contactPhone");
    }

    @Test
    void revealSensitiveInfoRejectsWithoutOrderReadPermission() {
        assertSensitiveRevealDenied(Set.of("ORDER_SENSITIVE_VIEW", "API_ADMIN_ORDER_SENSITIVE_READ"));
    }

    @Test
    void revealSensitiveInfoRejectsWithoutSensitiveButtonPermission() {
        assertSensitiveRevealDenied(Set.of("API_ADMIN_ORDER_READ", "API_ADMIN_ORDER_SENSITIVE_READ"));
    }

    @Test
    void revealSensitiveInfoRejectsWithoutSensitiveApiPermission() {
        assertSensitiveRevealDenied(Set.of("API_ADMIN_ORDER_READ", "ORDER_SENSITIVE_VIEW"));
    }

    @Test
    void revealSensitiveInfoRejectsNonTicketRoleEvenWithPermissions() {
        AdminConsoleUser user = user("ACC_MALL_UAT", false);
        when(adminAccessRepository.findAccountSession("ACC_MALL_UAT"))
                .thenReturn(session("ACC_MALL_UAT", "MALL_OPERATOR"));
        when(adminAccessRepository.findPermissionCodesByAccount("ACC_MALL_UAT"))
                .thenReturn(SENSITIVE_PERMISSIONS);

        assertThatThrownBy(() -> service.revealSensitiveInfo(user, "TKT-HKP-001", "memberPhone"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AUTH_ACCESS_DENIED");
    }

    @Test
    void revealSensitiveInfoAllowsSuperAdminWithoutRoleLookup() {
        AdminConsoleUser user = user("ACC_ADMIN_UAT", true);
        when(orderAdminRepository.revealSensitiveInfo("TKT-HKP-001", "ticketIdCard"))
                .thenReturn(new OrderSensitiveInfoRevealView("ticketIdCard", "33010619900101123X"));

        OrderSensitiveInfoRevealView response = service.revealSensitiveInfo(
                user,
                "TKT-HKP-001",
                "ticketIdCard"
        );

        assertThat(response.value()).isEqualTo("33010619900101123X");
        verify(orderAdminRepository).revealSensitiveInfo("TKT-HKP-001", "ticketIdCard");
    }

    private void assertSensitiveRevealDenied(Set<String> permissionCodes) {
        AdminConsoleUser user = user("ACC_TICKET_UAT", false);
        when(adminAccessRepository.findAccountSession("ACC_TICKET_UAT"))
                .thenReturn(session("ACC_TICKET_UAT", "TICKET_OPERATOR"));
        when(adminAccessRepository.findPermissionCodesByAccount("ACC_TICKET_UAT"))
                .thenReturn(permissionCodes);

        assertThatThrownBy(() -> service.revealSensitiveInfo(user, "TKT-HKP-001", "memberPhone"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AUTH_ACCESS_DENIED");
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
