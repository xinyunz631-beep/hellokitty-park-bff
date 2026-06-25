package com.example.hellokitty.adminconfig.mapper;

import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceAuditLogView;
import com.example.hellokitty.adminconfig.dto.governance.AdminGovernanceLoginLogView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 后台治理日志 MyBatis Mapper。
 */
@Mapper
public interface AdminGovernanceMapper {

    int insertLoginLog(
            @Param("loginId") String loginId,
            @Param("username") String username,
            @Param("accountNo") String accountNo,
            @Param("displayName") String displayName,
            @Param("success") boolean success,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("clientIp") String clientIp,
            @Param("userAgent") String userAgent,
            @Param("loginAt") OffsetDateTime loginAt
    );

    long countLoginLogs(
            @Param("keywordLike") String keywordLike,
            @Param("success") Boolean success,
            @Param("accountNo") String accountNo,
            @Param("visibleAccountNo") String visibleAccountNo,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt
    );

    List<AdminGovernanceLoginLogView> findLoginLogs(
            @Param("keywordLike") String keywordLike,
            @Param("success") Boolean success,
            @Param("accountNo") String accountNo,
            @Param("visibleAccountNo") String visibleAccountNo,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    AdminGovernanceLoginLogView findLoginLog(
            @Param("loginId") String loginId,
            @Param("visibleAccountNo") String visibleAccountNo
    );

    int insertAuditLog(
            @Param("auditId") String auditId,
            @Param("operatorAccountNo") String operatorAccountNo,
            @Param("operatorUsername") String operatorUsername,
            @Param("operatorDisplayName") String operatorDisplayName,
            @Param("action") String action,
            @Param("objectType") String objectType,
            @Param("objectId") String objectId,
            @Param("requestMethod") String requestMethod,
            @Param("requestPath") String requestPath,
            @Param("requestQuery") String requestQuery,
            @Param("httpStatus") Integer httpStatus,
            @Param("success") boolean success,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("clientIp") String clientIp,
            @Param("userAgent") String userAgent,
            @Param("traceId") String traceId,
            @Param("occurredAt") OffsetDateTime occurredAt,
            @Param("durationMs") Long durationMs
    );

    long countAuditLogs(
            @Param("keywordLike") String keywordLike,
            @Param("operatorAccountNo") String operatorAccountNo,
            @Param("objectType") String objectType,
            @Param("objectId") String objectId,
            @Param("action") String action,
            @Param("success") Boolean success,
            @Param("visibleAccountNo") String visibleAccountNo,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt
    );

    List<AdminGovernanceAuditLogView> findAuditLogs(
            @Param("keywordLike") String keywordLike,
            @Param("operatorAccountNo") String operatorAccountNo,
            @Param("objectType") String objectType,
            @Param("objectId") String objectId,
            @Param("action") String action,
            @Param("success") Boolean success,
            @Param("visibleAccountNo") String visibleAccountNo,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    AdminGovernanceAuditLogView findAuditLog(
            @Param("auditId") String auditId,
            @Param("visibleAccountNo") String visibleAccountNo
    );
}
