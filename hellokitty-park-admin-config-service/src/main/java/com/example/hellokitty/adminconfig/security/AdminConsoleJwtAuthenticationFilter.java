package com.example.hellokitty.adminconfig.security;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.audit.OrderSensitiveRevealAudit;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.service.AdminGovernanceService;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 管理后台 Bearer JWT 鉴权过滤器。
 */
@Component
public class AdminConsoleJwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AdminConsoleJwtAuthenticationFilter.class);

    private static final String BEARER_PREFIX = "Bearer ";

    private final AdminConsoleJwtTokenService jwtTokenService;

    private final AdminConsoleTokenStore tokenStore;

    private final AdminAccessRepository adminAccessRepository;

    private final AdminConsolePermissionService permissionService;

    private final AdminConsoleSecurityProperties properties;

    private final AdminConsoleSecurityResponseWriter responseWriter;

    private final AdminGovernanceService adminGovernanceService;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public AdminConsoleJwtAuthenticationFilter(
            AdminConsoleJwtTokenService jwtTokenService,
            AdminConsoleTokenStore tokenStore,
            AdminAccessRepository adminAccessRepository,
            AdminConsolePermissionService permissionService,
            AdminConsoleSecurityProperties properties,
            AdminConsoleSecurityResponseWriter responseWriter,
            AdminGovernanceService adminGovernanceService
    ) {
        this.jwtTokenService = jwtTokenService;
        this.tokenStore = tokenStore;
        this.adminAccessRepository = adminAccessRepository;
        this.permissionService = permissionService;
        this.properties = properties;
        this.responseWriter = responseWriter;
        this.adminGovernanceService = adminGovernanceService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (AdminCouponGrantAnonymousTestAccess.shouldSkipJwt(request)) {
            return true;
        }
        String path = request.getRequestURI();
        return properties.getPublicPaths().stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        long startTime = System.currentTimeMillis();
        AdminConsoleUser authenticatedUser = null;
        OrderSensitiveRevealAudit.Target sensitiveRevealTarget = OrderSensitiveRevealAudit.resolve(
                request.getMethod(),
                request.getRequestURI()
        );
        if (sensitiveRevealTarget != null) {
            disableSensitiveRevealCaching(response);
        }
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            responseWriter.write(response, HttpStatus.UNAUTHORIZED, "ADMIN_AUTH_TOKEN_MISSING", "缺少控制台登录令牌");
            return;
        }

        try {
            AdminConsoleUser tokenUser = jwtTokenService.parse(authorization.substring(BEARER_PREFIX.length()));
            if (tokenStore.isBlacklisted(tokenUser.tokenId())) {
                throw new BizException("ADMIN_AUTH_TOKEN_LOGGED_OUT", "控制台登录令牌已登出");
            }

            AdminConsoleLoginAccount account = adminAccessRepository.findLoginAccountByAccountNo(tokenUser.accountNo())
                    .orElseThrow(() -> new BizException("ADMIN_AUTH_ACCOUNT_NOT_FOUND", "控制台账号不存在"));
            if (!"ENABLED".equals(account.status())) {
                throw new BizException("ADMIN_AUTH_ACCOUNT_DISABLED", "控制台账号已禁用");
            }

            AdminConsoleUser user = new AdminConsoleUser(
                    account.accountNo(),
                    account.username(),
                    account.displayName(),
                    tokenUser.tokenId(),
                    tokenUser.expiresAt(),
                    account.superAdmin()
            );
            authenticatedUser = user;
            permissionService.verify(user, request.getMethod(), request.getRequestURI());

            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    user,
                    null,
                    List.of()
            );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (BizException exception) {
            HttpStatus status = "ADMIN_AUTH_ACCESS_DENIED".equals(exception.code())
                    ? HttpStatus.FORBIDDEN
                    : HttpStatus.UNAUTHORIZED;
            try {
                responseWriter.write(response, status, exception.code(), exception.getMessage());
            } finally {
                if (status == HttpStatus.FORBIDDEN) {
                    recordSensitiveRevealDeniedSafely(
                            authenticatedUser,
                            sensitiveRevealTarget,
                            request,
                            response,
                            exception.code(),
                            System.currentTimeMillis() - startTime
                    );
                }
            }
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void recordSensitiveRevealDeniedSafely(
            AdminConsoleUser user,
            OrderSensitiveRevealAudit.Target target,
            HttpServletRequest request,
            HttpServletResponse response,
            String errorCode,
            long durationMs
    ) {
        if (user == null || target == null) {
            return;
        }
        try {
            adminGovernanceService.recordAudit(
                    user,
                    OrderSensitiveRevealAudit.ACTION,
                    "orders",
                    target.orderId(),
                    request.getMethod(),
                    request.getRequestURI(),
                    null,
                    HttpStatus.FORBIDDEN.value(),
                    false,
                    errorCode,
                    null,
                    clientIp(request),
                    request.getHeader("User-Agent"),
                    traceId(request, response),
                    durationMs
            );
        } catch (RuntimeException auditException) {
            log.warn(
                    "记录订单敏感信息拒绝审计失败 orderId={} field={} exception={}",
                    target.orderId(),
                    target.field(),
                    auditException.getClass().getSimpleName()
            );
        }
    }

    private void disableSensitiveRevealCaching(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
    }

    private String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwardedFor)) {
            return forwardedFor.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private String traceId(HttpServletRequest request, HttpServletResponse response) {
        String responseTraceId = response.getHeader(TraceIdConstants.TRACE_ID_HEADER);
        return StringUtils.hasText(responseTraceId)
                ? responseTraceId
                : request.getHeader(TraceIdConstants.TRACE_ID_HEADER);
    }
}
