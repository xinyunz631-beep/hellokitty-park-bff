package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.service.OrderAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InternalOrderAftersaleControllerTest {

    @Test
    void createRefundApplicationShouldRequireInternalToken() {
        OrderAdminService service = mock(OrderAdminService.class);
        InternalOrderAftersaleController controller = new InternalOrderAftersaleController(
                service,
                "token-1"
        );

        assertThatThrownBy(() -> controller.createRefundApplication(
                "TKT2026071511282001285222Y",
                "bad-token",
                Map.of("amountCent", 18000L)
        ))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_INTERNAL_TOKEN_INVALID");
        verifyNoInteractions(service);
    }

    @Test
    void createRefundApplicationShouldDelegateToManualRefund() {
        OrderAdminService service = mock(OrderAdminService.class);
        InternalOrderAftersaleController controller = new InternalOrderAftersaleController(
                service,
                "token-1"
        );
        Map<String, Object> request = Map.of("amountCent", 18000L, "reason", "小程序提交退款申请");
        when(service.manualRefund(eq("TKT2026071511282001285222Y"), eq(request)))
                .thenReturn(Map.of("aftersaleStatus", "pendingReview"));

        ApiResponse<Map<String, Object>> response = controller.createRefundApplication(
                "TKT2026071511282001285222Y",
                "token-1",
                request
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("aftersaleStatus", "pendingReview");
        verify(service).manualRefund(eq("TKT2026071511282001285222Y"), eq(request));
    }
}
