package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionView;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper.AccountRow;
import com.example.hellokitty.adminconfig.mapper.AdminAccessMapper.RoleRow;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminAccessRepositoryTest {

    private final AdminAccessMapper mapper = mock(AdminAccessMapper.class);

    private final AdminAccessRepository repository = new AdminAccessRepository(mapper);

    @Test
    void accountSessionReturnsFullPermissionResourcesForMenuFiltering() {
        OffsetDateTime now = OffsetDateTime.parse("2026-07-07T14:40:00+08:00");
        when(mapper.findAccountRow("ACC_MENU")).thenReturn(new AccountRow(
                "ACC_MENU",
                "13059936193",
                "朱利芬",
                "13059936193",
                null,
                "ENABLED",
                false,
                null,
                null,
                now,
                now
        ));
        when(mapper.findEnabledRoleRowsByAccount("ACC_MENU")).thenReturn(List.of(new RoleRow(
                "MALL_OPERATOR",
                "商城管理员",
                "CUSTOM",
                "ALL",
                100,
                "ENABLED",
                null,
                now,
                now
        )));
        when(mapper.findPermissionsByAccount("ACC_MENU")).thenReturn(List.of(new AdminAccessPermissionView(
                "ORDER_LIST",
                "ORDER_CENTER",
                "MENU",
                "订单列表",
                "/trade/order/list",
                "order/index",
                null,
                null,
                "list-ordered",
                500,
                true,
                "ENABLED",
                "跨业态订单查询页面",
                now,
                now
        )));

        AdminAccessSessionView session = repository.findAccountSession("ACC_MENU");

        assertThat(session.permissions())
                .extracting(AdminAccessPermissionView::permissionCode)
                .containsExactly("ORDER_LIST");
        assertThat(session.permissions())
                .extracting(AdminAccessPermissionView::routePath)
                .containsExactly("/trade/order/list");
    }
}
