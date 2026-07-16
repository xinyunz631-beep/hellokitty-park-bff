package com.example.hellokitty.adminconfig.security;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.audit.OrderSensitiveRevealAudit;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.service.AdminGovernanceService;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminConsoleJwtAuthenticationFilterTest {

    private static final String ORDER_ID = "HKP_ORDER_20260714_002";

    private static final String PATH = "/api/admin-config/orders/" + ORDER_ID
            + "/sensitive-info/ticketIdCard/reveal";

    private static final AdminConsoleUser TOKEN_USER = new AdminConsoleUser(
            "HKP_ADMIN_002",
            "hkp_ticket_operator",
            "",
            "HKP_TOKEN_002",
            Instant.parse("2026-07-15T00:00:00Z"),
            false
    );

    private static final AdminConsoleUser AUTHENTICATED_USER = new AdminConsoleUser(
            "HKP_ADMIN_002",
            "hkp_ticket_operator",
            "HelloKitty 票务运营",
            "HKP_TOKEN_002",
            Instant.parse("2026-07-15T00:00:00Z"),
            false
    );

    private final AdminConsoleJwtTokenService jwtTokenService = mock(AdminConsoleJwtTokenService.class);

    private final AdminConsoleTokenStore tokenStore = mock(AdminConsoleTokenStore.class);

    private final AdminAccessRepository adminAccessRepository = mock(AdminAccessRepository.class);

    private final AdminConsolePermissionService permissionService = mock(AdminConsolePermissionService.class);

    private final AdminConsoleSecurityResponseWriter responseWriter = mock(AdminConsoleSecurityResponseWriter.class);

    private final AdminGovernanceService adminGovernanceService = mock(AdminGovernanceService.class);

    private final AdminConsoleJwtAuthenticationFilter filter = new AdminConsoleJwtAuthenticationFilter(
            jwtTokenService,
            tokenStore,
            adminAccessRepository,
            permissionService,
            new AdminConsoleSecurityProperties(),
            responseWriter,
            adminGovernanceService
    );

    @Test
    void sensitiveRevealPermissionDenialShouldWriteDedicatedFailureAudit() throws Exception {
        denySensitiveReveal();
        MockHttpServletRequest request = request();
        MockHttpServletResponse response = response();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, filterChain);

        verify(responseWriter).write(
                response,
                HttpStatus.FORBIDDEN,
                "ADMIN_AUTH_ACCESS_DENIED",
                "没有控制台接口访问权限"
        );
        verify(adminGovernanceService).recordAudit(
                eq(AUTHENTICATED_USER),
                eq(OrderSensitiveRevealAudit.ACTION),
                eq("orders"),
                eq(ORDER_ID),
                eq("POST"),
                eq(PATH),
                isNull(),
                eq(403),
                eq(false),
                eq("ADMIN_AUTH_ACCESS_DENIED"),
                isNull(),
                eq("10.30.40.50"),
                eq("HKP-Admin-Test"),
                eq("HKPTRACE20260714002"),
                anyLong()
        );
        verify(filterChain, never()).doFilter(request, response);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL))
                .isEqualTo("no-store, no-cache, must-revalidate");
        assertThat(response.getHeader(HttpHeaders.PRAGMA))
                .isEqualTo("no-cache");
    }

    @Test
    void sensitiveRevealAuditFailureShouldNotReplaceForbiddenResponse() throws Exception {
        denySensitiveReveal();
        doThrow(new IllegalStateException("HKP_AUDIT_STORE_UNAVAILABLE"))
                .when(adminGovernanceService)
                .recordAudit(
                        any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean(),
                        any(), any(), any(), any(), any(), any()
                );
        MockHttpServletRequest request = request();
        MockHttpServletResponse response = response();

        assertThatCode(() -> filter.doFilterInternal(request, response, mock(FilterChain.class)))
                .doesNotThrowAnyException();
        verify(responseWriter).write(
                response,
                HttpStatus.FORBIDDEN,
                "ADMIN_AUTH_ACCESS_DENIED",
                "没有控制台接口访问权限"
        );
    }

    private void denySensitiveReveal() {
        when(jwtTokenService.parse("HKP_ACCESS_TOKEN")).thenReturn(TOKEN_USER);
        when(adminAccessRepository.findLoginAccountByAccountNo("HKP_ADMIN_002")).thenReturn(Optional.of(
                new AdminConsoleLoginAccount(
                        "HKP_ADMIN_002",
                        "hkp_ticket_operator",
                        "HelloKitty 票务运营",
                        "HKP_PASSWORD_HASH",
                        "ENABLED",
                        false
                )
        ));
        doThrow(new BizException("ADMIN_AUTH_ACCESS_DENIED", "没有控制台接口访问权限"))
                .when(permissionService)
                .verify(AUTHENTICATED_USER, "POST", PATH);
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", PATH);
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer HKP_ACCESS_TOKEN");
        request.addHeader("X-Forwarded-For", "10.30.40.50, 10.30.40.51");
        request.addHeader("User-Agent", "HKP-Admin-Test");
        request.setQueryString("ignored=HKP_SAFE_MARKER");
        return request;
    }

    private MockHttpServletResponse response() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setHeader(TraceIdConstants.TRACE_ID_HEADER, "HKPTRACE20260714002");
        return response;
    }
}
