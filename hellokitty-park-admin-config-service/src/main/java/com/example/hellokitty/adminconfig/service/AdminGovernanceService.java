package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAuditLogView;
import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceAuditLogView;
import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceLoginLogView;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.repository.AdminGovernanceRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.ratelimit.RateLimited;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 后台治理日志服务。
 */
@Service
public class AdminGovernanceService {

    private final AdminGovernanceRepository adminGovernanceRepository;

    private final AdminAccessRepository adminAccessRepository;

    public AdminGovernanceService(
            AdminGovernanceRepository adminGovernanceRepository,
            AdminAccessRepository adminAccessRepository
    ) {
        this.adminGovernanceRepository = adminGovernanceRepository;
        this.adminAccessRepository = adminAccessRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLogin(
            String username,
            String accountNo,
            String displayName,
            boolean success,
            String errorCode,
            String errorMessage,
            HttpServletRequest request
    ) {
        adminGovernanceRepository.insertLoginLog(
                username,
                accountNo,
                displayName,
                success,
                errorCode,
                errorMessage,
                clientIp(request),
                request == null ? null : request.getHeader("User-Agent")
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAudit(
            AdminConsoleUser user,
            String action,
            String objectType,
            String objectId,
            String requestMethod,
            String requestPath,
            String requestQuery,
            Integer httpStatus,
            boolean success,
            String errorCode,
            String errorMessage,
            String clientIp,
            String userAgent,
            String traceId,
            Long durationMs
    ) {
        if (user == null || !StringUtils.hasText(user.accountNo())) {
            return;
        }
        adminGovernanceRepository.insertAuditLog(
                user.accountNo(),
                user.username(),
                user.displayName(),
                action,
                objectType,
                objectId,
                requestMethod,
                requestPath,
                requestQuery,
                httpStatus,
                success,
                errorCode,
                errorMessage,
                clientIp,
                userAgent,
                traceId,
                durationMs
        );
    }

    @RateLimited(resource = "admin-config-governance-login-log-list")
    public AdminAccessPageResponse<AdminGovernanceLoginLogView> loginLogs(
            AdminConsoleUser user,
            String keyword,
            Boolean success,
            String accountNo,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            int page,
            int size
    ) {
        return adminGovernanceRepository.findLoginLogs(
                keyword,
                success,
                accountNo,
                adminAccessRepository.visibleAccountNoForDataScope(user),
                startAt,
                endAt,
                page,
                size
        );
    }

    @RateLimited(resource = "admin-config-governance-login-log-detail")
    public AdminGovernanceLoginLogView loginLog(AdminConsoleUser user, String loginId) {
        return adminGovernanceRepository.findLoginLog(
                loginId,
                adminAccessRepository.visibleAccountNoForDataScope(user)
        );
    }

    @RateLimited(resource = "admin-config-governance-audit-log-list")
    public AdminAccessPageResponse<AdminGovernanceAuditLogView> auditLogs(
            AdminConsoleUser user,
            String keyword,
            String operatorAccountNo,
            String objectType,
            String objectId,
            String action,
            Boolean success,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            int page,
            int size
    ) {
        return adminGovernanceRepository.findAuditLogs(
                keyword,
                operatorAccountNo,
                objectType,
                objectId,
                action,
                success,
                adminAccessRepository.visibleAccountNoForDataScope(user),
                startAt,
                endAt,
                page,
                size
        );
    }

    @RateLimited(resource = "admin-config-governance-audit-log-detail")
    public AdminGovernanceAuditLogView auditLog(AdminConsoleUser user, String auditId) {
        return adminGovernanceRepository.findAuditLog(
                auditId,
                adminAccessRepository.visibleAccountNoForDataScope(user)
        );
    }

    @RateLimited(resource = "admin-config-access-audit-log-list")
    public AdminAccessPageResponse<AdminAccessAuditLogView> accessAuditLogs(
            AdminConsoleUser user,
            String keyword,
            int page,
            int size
    ) {
        AdminAccessPageResponse<AdminGovernanceAuditLogView> pageResponse = adminGovernanceRepository.findAuditLogs(
                keyword,
                null,
                null,
                null,
                null,
                null,
                adminAccessRepository.visibleAccountNoForDataScope(user),
                null,
                null,
                page,
                size
        );
        return new AdminAccessPageResponse<>(
                pageResponse.items().stream().map(this::toAccessAuditLog).toList(),
                pageResponse.total(),
                pageResponse.page(),
                pageResponse.size()
        );
    }

    @RateLimited(resource = "admin-config-access-audit-log-detail")
    public AdminAccessAuditLogView accessAuditLog(AdminConsoleUser user, String auditId) {
        return toAccessAuditLog(auditLog(user, auditId));
    }

    private AdminAccessAuditLogView toAccessAuditLog(AdminGovernanceAuditLogView view) {
        String requestSource = view.requestMethod() + " " + view.requestPath();
        String resourceScope = StringUtils.hasText(view.objectId())
                ? view.objectType() + ":" + view.objectId()
                : view.objectType();
        return new AdminAccessAuditLogView(
                view.auditId(),
                view.objectType(),
                StringUtils.hasText(view.objectId()) ? view.objectId() : view.requestPath(),
                view.action(),
                auditResult(view),
                auditRiskLevel(view),
                operatorName(view),
                view.occurredAt(),
                auditSummary(view),
                Map.of(),
                Map.of(),
                view.errorMessage(),
                view.clientIp(),
                view.userAgent(),
                requestSource,
                resourceScope,
                view.traceId(),
                null
        );
    }

    private String auditResult(AdminGovernanceAuditLogView view) {
        if (view.success()) {
            return "success";
        }
        if (view.httpStatus() != null && view.httpStatus() == 403) {
            return "blocked";
        }
        return "failed";
    }

    private String auditRiskLevel(AdminGovernanceAuditLogView view) {
        if (view.success()) {
            return "low";
        }
        if (view.httpStatus() != null && view.httpStatus() >= 500) {
            return "high";
        }
        return "medium";
    }

    private String operatorName(AdminGovernanceAuditLogView view) {
        if (StringUtils.hasText(view.operatorDisplayName())) {
            return view.operatorDisplayName();
        }
        if (StringUtils.hasText(view.operatorUsername())) {
            return view.operatorUsername();
        }
        return view.operatorAccountNo();
    }

    private String auditSummary(AdminGovernanceAuditLogView view) {
        String summary = view.requestMethod() + " " + view.requestPath();
        if (!view.success() && StringUtils.hasText(view.errorCode())) {
            return summary + " - " + view.errorCode();
        }
        return summary;
    }

    private String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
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
