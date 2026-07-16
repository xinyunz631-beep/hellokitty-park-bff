package com.example.hellokitty.adminconfig.audit;

import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminGovernanceService;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AdminOperationAuditInterceptorTest {

    private static final String ORDER_ID = "HKP_ORDER_20260714_001";

    private static final String PATH = "/api/admin-config/orders/" + ORDER_ID
            + "/sensitive-info/memberPhone/reveal";

    private static final AdminConsoleUser USER = new AdminConsoleUser(
            "HKP_ADMIN_001",
            "hkp_admin",
            "HelloKitty 管理员",
            "HKP_TOKEN_001",
            Instant.parse("2026-07-15T00:00:00Z"),
            false
    );

    private final AdminGovernanceService adminGovernanceService = mock(AdminGovernanceService.class);

    private final AdminOperationAuditInterceptor interceptor =
            new AdminOperationAuditInterceptor(adminGovernanceService);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void sensitiveRevealShouldUseDedicatedAuditTargetWithoutQueryOrResponseValue() throws Exception {
        authenticate();
        MockHttpServletRequest request = request();
        MockHttpServletResponse response = response(200);

        interceptor.preHandle(request, response, new Object());
        interceptor.afterCompletion(request, response, new Object(), null);

        verify(adminGovernanceService).recordAudit(
                same(USER),
                eq(OrderSensitiveRevealAudit.ACTION),
                eq("orders"),
                eq(ORDER_ID),
                eq("POST"),
                eq(PATH),
                isNull(),
                eq(200),
                eq(true),
                isNull(),
                isNull(),
                eq("10.20.30.40"),
                eq("HKP-Admin-Test"),
                eq("HKPTRACE20260714001"),
                anyLong()
        );
    }

    @Test
    void sensitiveRevealBusinessDenialShouldKeepDedicatedTargetAndOmitErrorMessage() throws Exception {
        authenticate();
        MockHttpServletRequest request = request();
        MockHttpServletResponse response = response(403);
        BizException denial = new BizException(
                "ADMIN_ORDER_DATA_SCOPE_DENIED",
                "无权访问该票务订单 HKP_PII_MARKER_13800000000"
        );

        interceptor.preHandle(request, response, new Object());
        interceptor.afterCompletion(request, response, new Object(), denial);

        verify(adminGovernanceService).recordAudit(
                same(USER),
                eq(OrderSensitiveRevealAudit.ACTION),
                eq("orders"),
                eq(ORDER_ID),
                eq("POST"),
                eq(PATH),
                isNull(),
                eq(403),
                eq(false),
                eq("ADMIN_ORDER_DATA_SCOPE_DENIED"),
                isNull(),
                eq("10.20.30.40"),
                eq("HKP-Admin-Test"),
                eq("HKPTRACE20260714001"),
                anyLong()
        );
    }

    private void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER, null, List.of())
        );
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", PATH);
        request.setQueryString("ignored=HKP_SAFE_MARKER");
        request.addHeader("X-Forwarded-For", "10.20.30.40, 10.20.30.41");
        request.addHeader("User-Agent", "HKP-Admin-Test");
        return request;
    }

    private MockHttpServletResponse response(int status) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(status);
        response.setHeader(TraceIdConstants.TRACE_ID_HEADER, "HKPTRACE20260714001");
        return response;
    }
}
