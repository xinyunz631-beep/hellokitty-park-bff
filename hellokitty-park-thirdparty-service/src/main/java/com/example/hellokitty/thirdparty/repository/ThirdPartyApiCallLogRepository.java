package com.example.hellokitty.thirdparty.repository;

import com.example.hellokitty.common.tracing.TraceIdConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * 三方接口请求响应日志仓库。
 */
@Repository
public class ThirdPartyApiCallLogRepository {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyApiCallLogRepository.class);

    private static final String INSERT_SQL = """
            INSERT INTO thirdparty_api_call_log (
                trace_id, vendor, operation, endpoint, http_method, business_order_no,
                request_payload, response_payload, response_body, call_status, vendor_code,
                error_code, error_message, duration_ms, created_at
            )
            VALUES (
                ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    public ThirdPartyApiCallLogRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public void save(ThirdPartyApiCallLogRecord record) {
        try {
            jdbcTemplate.update(
                    INSERT_SQL,
                    MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY),
                    record.vendor(),
                    record.operation(),
                    record.endpoint(),
                    record.httpMethod(),
                    blankToNull(record.businessOrderNo()),
                    toJson(record.requestPayload()),
                    toNullableJson(record.responsePayload()),
                    blankToNull(record.responseBody()),
                    record.callStatus(),
                    blankToNull(record.vendorCode()),
                    blankToNull(record.errorCode()),
                    truncate(record.errorMessage(), 512),
                    Math.max(record.durationMs(), 0)
            );
        } catch (DataAccessException | JacksonException exception) {
            log.error("thirdparty.api.call.log.persist.failed vendor={} operation={} error={}",
                    record.vendor(), record.operation(), exception.getMessage(), exception);
        }
    }

    private String toJson(Map<String, Object> payload) throws JacksonException {
        return objectMapper.writeValueAsString(payload == null ? Map.of() : payload);
    }

    private String toNullableJson(Map<String, Object> payload) throws JacksonException {
        return payload == null ? null : objectMapper.writeValueAsString(payload);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
