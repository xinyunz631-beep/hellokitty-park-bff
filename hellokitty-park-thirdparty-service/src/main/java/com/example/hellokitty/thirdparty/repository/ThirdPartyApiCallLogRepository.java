package com.example.hellokitty.thirdparty.repository;

import com.example.hellokitty.common.tracing.TraceIdConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Optional;

/**
 * 三方接口请求响应日志仓库。
 */
@Repository
public class ThirdPartyApiCallLogRepository {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyApiCallLogRepository.class);

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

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
            log.warn("thirdparty.api.call.log.persist.failed vendor={} operation={} error={}",
                    record.vendor(), record.operation(), exception.getMessage(), exception);
        }
    }

    /**
     * 查询深大明确返回成功的单据上报请求快照，供 POS 兑换单退货判断和幂等校验。
     */
    public Optional<Map<String, Object>> findSuccessfulShendaBillPayload(String billNo) {
        return jdbcTemplate.query(
                """
                        SELECT request_payload::text AS request_payload
                          FROM thirdparty_api_call_log
                         WHERE vendor = 'SHENDA'
                           AND operation = 'uploadBill'
                           AND business_order_no = ?
                           AND call_status = 'SUCCESS'
                           AND UPPER(COALESCE(vendor_code, '')) IN ('0', '0000', 'SUCCESS')
                           AND LOWER(COALESCE(response_payload ->> 'success', 'true')) <> 'false'
                           AND COALESCE(response_payload ->> '_ERROR_MESSAGE_', '') = ''
                         ORDER BY created_at DESC
                         LIMIT 1
                        """,
                rs -> {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    try {
                        return Optional.of(objectMapper.readValue(rs.getString("request_payload"), MAP_TYPE));
                    } catch (JacksonException exception) {
                        throw new IllegalStateException("深大单据调用日志 JSON 读取失败", exception);
                    }
                },
                billNo
        );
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
