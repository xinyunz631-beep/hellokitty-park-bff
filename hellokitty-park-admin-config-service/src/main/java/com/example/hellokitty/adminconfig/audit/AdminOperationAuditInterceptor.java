package com.example.hellokitty.adminconfig.audit;

import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminGovernanceService;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Locale;

/**
 * 自动记录后台管理写操作审计日志。
 */
@Component
public class AdminOperationAuditInterceptor implements HandlerInterceptor {

    private static final String START_TIME_ATTRIBUTE = "adminOperationAuditStartTime";

    private final AdminGovernanceService adminGovernanceService;

    public AdminOperationAuditInterceptor(AdminGovernanceService adminGovernanceService) {
        this.adminGovernanceService = adminGovernanceService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (shouldAudit(request)) {
            request.setAttribute(START_TIME_ATTRIBUTE, System.currentTimeMillis());
        }
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception exception
    ) {
        if (!shouldAudit(request)) {
            return;
        }
        AdminConsoleUser user = currentUser();
        if (user == null) {
            return;
        }
        long start = request.getAttribute(START_TIME_ATTRIBUTE) instanceof Long value
                ? value
                : System.currentTimeMillis();
        String errorCode = null;
        String errorMessage = null;
        if (exception instanceof BizException bizException) {
            errorCode = bizException.code();
            errorMessage = bizException.getMessage();
        } else if (exception != null) {
            errorCode = exception.getClass().getSimpleName();
            errorMessage = exception.getMessage();
        }
        int status = response.getStatus();
        OrderSensitiveRevealAudit.Target sensitiveRevealTarget = OrderSensitiveRevealAudit.resolve(
                request.getMethod(),
                request.getRequestURI()
        );
        adminGovernanceService.recordAudit(
                user,
                sensitiveRevealTarget == null ? request.getMethod() : OrderSensitiveRevealAudit.ACTION,
                sensitiveRevealTarget == null ? objectType(request.getRequestURI()) : "orders",
                sensitiveRevealTarget == null ? objectId(request.getRequestURI()) : sensitiveRevealTarget.orderId(),
                request.getMethod(),
                request.getRequestURI(),
                sensitiveRevealTarget == null ? request.getQueryString() : null,
                status,
                exception == null && status < 400,
                errorCode,
                sensitiveRevealTarget == null ? errorMessage : null,
                clientIp(request),
                request.getHeader("User-Agent"),
                response.getHeader(TraceIdConstants.TRACE_ID_HEADER),
                System.currentTimeMillis() - start
        );
    }

    private boolean shouldAudit(HttpServletRequest request) {
        String method = request.getMethod();
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return false;
        }
        String path = request.getRequestURI();
        return path != null
                && path.startsWith("/api/admin-config/")
                && !path.equals("/api/admin-config/auth/login")
                && !path.equals("/api/admin-config/auth/refresh")
                && !path.equals("/api/admin-config/auth/captcha");
    }

    private AdminConsoleUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AdminConsoleUser user)) {
            return null;
        }
        return user;
    }

    private String objectType(String path) {
        String[] segments = pathSegments(path);
        if (segments.length <= 2) {
            return "admin-config";
        }
        if (segments.length >= 4 && "access".equals(segments[2])) {
            return "access/" + segments[3];
        }
        return segments[2];
    }

    private String objectId(String path) {
        String[] segments = pathSegments(path);
        if (segments.length == 0) {
            return null;
        }
        String last = segments[segments.length - 1];
        if (!StringUtils.hasText(last) || isCollectionSegment(last)) {
            return null;
        }
        return last;
    }

    private boolean isCollectionSegment(String segment) {
        String normalized = segment.toLowerCase(Locale.ROOT);
        return normalized.equals("auth")
                || normalized.equals("access")
                || normalized.equals("accounts")
                || normalized.equals("roles")
                || normalized.equals("permissions")
                || normalized.equals("governance")
                || normalized.equals("operation-audits")
                || normalized.equals("login-logs");
    }

    private String[] pathSegments(String path) {
        if (!StringUtils.hasText(path)) {
            return new String[0];
        }
        return path.substring(1).split("/");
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
}
