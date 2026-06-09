package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceAuditLogView;
import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceLoginLogView;
import com.example.hellokitty.adminconfig.mapper.AdminGovernanceMapper;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * 后台治理日志仓库。
 */
@Repository
public class AdminGovernanceRepository {

    private final AdminGovernanceMapper adminGovernanceMapper;

    public AdminGovernanceRepository(AdminGovernanceMapper adminGovernanceMapper) {
        this.adminGovernanceMapper = adminGovernanceMapper;
    }

    public void insertLoginLog(
            String username,
            String accountNo,
            String displayName,
            boolean success,
            String errorCode,
            String errorMessage,
            String clientIp,
            String userAgent
    ) {
        adminGovernanceMapper.insertLoginLog(
                generateId("LOGIN"),
                username == null ? "" : username.trim().toLowerCase(Locale.ROOT),
                trimToNull(accountNo),
                trimToNull(displayName),
                success,
                trimToNull(errorCode),
                trimToNull(errorMessage),
                trimToNull(clientIp),
                truncate(trimToNull(userAgent), 512),
                OffsetDateTime.now()
        );
    }

    public AdminAccessPageResponse<AdminGovernanceLoginLogView> findLoginLogs(
            String keyword,
            Boolean success,
            String accountNo,
            String visibleAccountNo,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            int page,
            int size
    ) {
        int normalizedPage = normalizePage(page);
        int normalizedSize = normalizeSize(size);
        String keywordLike = StringUtils.hasText(keyword) ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : null;
        String normalizedAccountNo = StringUtils.hasText(accountNo) ? normalizeCode(accountNo) : null;
        String normalizedVisibleAccountNo = StringUtils.hasText(visibleAccountNo) ? normalizeCode(visibleAccountNo) : null;
        long total = adminGovernanceMapper.countLoginLogs(
                keywordLike,
                success,
                normalizedAccountNo,
                normalizedVisibleAccountNo,
                startAt,
                endAt
        );
        return new AdminAccessPageResponse<>(
                adminGovernanceMapper.findLoginLogs(
                        keywordLike,
                        success,
                        normalizedAccountNo,
                        normalizedVisibleAccountNo,
                        startAt,
                        endAt,
                        normalizedSize,
                        (normalizedPage - 1) * normalizedSize
                ),
                total,
                normalizedPage,
                normalizedSize
        );
    }

    public AdminGovernanceLoginLogView findLoginLog(String loginId, String visibleAccountNo) {
        AdminGovernanceLoginLogView view = adminGovernanceMapper.findLoginLog(
                normalizeCode(loginId),
                StringUtils.hasText(visibleAccountNo) ? normalizeCode(visibleAccountNo) : null
        );
        if (view == null) {
            throw new BizException("ADMIN_GOVERNANCE_LOGIN_LOG_NOT_FOUND", "登录日志不存在");
        }
        return view;
    }

    public void insertAuditLog(
            String operatorAccountNo,
            String operatorUsername,
            String operatorDisplayName,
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
        adminGovernanceMapper.insertAuditLog(
                generateId("AUDIT"),
                normalizeCode(operatorAccountNo),
                operatorUsername == null ? "" : operatorUsername.trim().toLowerCase(Locale.ROOT),
                trimToNull(operatorDisplayName),
                normalizeCode(action),
                StringUtils.hasText(objectType) ? objectType.trim().toLowerCase(Locale.ROOT) : "unknown",
                trimToNull(objectId),
                normalizeCode(requestMethod),
                requestPath,
                truncate(trimToNull(requestQuery), 1024),
                httpStatus,
                success,
                trimToNull(errorCode),
                truncate(trimToNull(errorMessage), 512),
                trimToNull(clientIp),
                truncate(trimToNull(userAgent), 512),
                trimToNull(traceId),
                OffsetDateTime.now(),
                durationMs
        );
    }

    public AdminAccessPageResponse<AdminGovernanceAuditLogView> findAuditLogs(
            String keyword,
            String operatorAccountNo,
            String objectType,
            String objectId,
            String action,
            Boolean success,
            String visibleAccountNo,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            int page,
            int size
    ) {
        int normalizedPage = normalizePage(page);
        int normalizedSize = normalizeSize(size);
        String keywordLike = StringUtils.hasText(keyword) ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : null;
        String normalizedOperator = StringUtils.hasText(operatorAccountNo) ? normalizeCode(operatorAccountNo) : null;
        String normalizedObjectType = StringUtils.hasText(objectType)
                ? objectType.trim().toLowerCase(Locale.ROOT)
                : null;
        String normalizedAction = StringUtils.hasText(action) ? normalizeCode(action) : null;
        String normalizedVisibleAccountNo = StringUtils.hasText(visibleAccountNo) ? normalizeCode(visibleAccountNo) : null;
        long total = adminGovernanceMapper.countAuditLogs(
                keywordLike,
                normalizedOperator,
                normalizedObjectType,
                trimToNull(objectId),
                normalizedAction,
                success,
                normalizedVisibleAccountNo,
                startAt,
                endAt
        );
        return new AdminAccessPageResponse<>(
                adminGovernanceMapper.findAuditLogs(
                        keywordLike,
                        normalizedOperator,
                        normalizedObjectType,
                        trimToNull(objectId),
                        normalizedAction,
                        success,
                        normalizedVisibleAccountNo,
                        startAt,
                        endAt,
                        normalizedSize,
                        (normalizedPage - 1) * normalizedSize
                ),
                total,
                normalizedPage,
                normalizedSize
        );
    }

    public AdminGovernanceAuditLogView findAuditLog(String auditId, String visibleAccountNo) {
        AdminGovernanceAuditLogView view = adminGovernanceMapper.findAuditLog(
                normalizeCode(auditId),
                StringUtils.hasText(visibleAccountNo) ? normalizeCode(visibleAccountNo) : null
        );
        if (view == null) {
            throw new BizException("ADMIN_GOVERNANCE_AUDIT_LOG_NOT_FOUND", "操作审计日志不存在");
        }
        return view;
    }

    private int normalizePage(int page) {
        return Math.max(page, 1);
    }

    private int normalizeSize(int size) {
        return Math.max(1, Math.min(size, 200));
    }

    private String normalizeCode(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_GOVERNANCE_CODE_EMPTY", "编码不能为空");
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String truncate(String value, int limit) {
        if (value == null || value.length() <= limit) {
            return value;
        }
        return value.substring(0, limit);
    }

    private String generateId(String prefix) {
        String time = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        return prefix + "_" + time + "_" + random;
    }
}
