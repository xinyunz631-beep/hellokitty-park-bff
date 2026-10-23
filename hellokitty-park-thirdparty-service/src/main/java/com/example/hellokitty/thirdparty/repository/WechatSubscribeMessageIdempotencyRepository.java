package com.example.hellokitty.thirdparty.repository;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessageResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

/**
 * 持久化微信订阅消息发送的幂等状态，避免超时重试重复触达用户。
 */
@Repository
public class WechatSubscribeMessageIdempotencyRepository {

    private static final String INSERT_SQL = """
            INSERT INTO thirdparty_wechat_subscribe_message_idempotency (
                idempotency_key, request_hash, request_status, created_at, updated_at
            ) VALUES (?, ?, 'PROCESSING', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (idempotency_key) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    public WechatSubscribeMessageIdempotencyRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 原子预留幂等键；相同键且请求一致时只回放成功回执，不重复发送。
     */
    public Reservation reserveOrReplay(String idempotencyKey, String requestHash) {
        int inserted = jdbcTemplate.update(INSERT_SQL, idempotencyKey, requestHash);
        if (inserted == 1) {
            return new Reservation(true, null);
        }

        StoredRequest stored = jdbcTemplate.query(
                """
                        SELECT request_hash, request_status, response_payload::text AS response_payload,
                               error_code, error_message
                          FROM thirdparty_wechat_subscribe_message_idempotency
                         WHERE idempotency_key = ?
                        """,
                resultSet -> resultSet.next()
                        ? new StoredRequest(
                                resultSet.getString("request_hash"),
                                resultSet.getString("request_status"),
                                resultSet.getString("response_payload"),
                                resultSet.getString("error_code"),
                                resultSet.getString("error_message")
                        )
                        : null,
                idempotencyKey
        );
        if (stored == null) {
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_STATE_MISSING",
                    "订阅消息幂等状态暂不可用，请稍后重试"
            );
        }
        if (!requestHash.equals(stored.requestHash())) {
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_CONFLICT",
                    "幂等键已用于不同的订阅消息请求"
            );
        }

        return switch (stored.status()) {
            case "SUCCESS" -> new Reservation(false, readResponse(stored.responsePayload()).asReplay());
            case "FAILED" -> throw new BizException(
                    firstText(stored.errorCode(), "WECHAT_SUBSCRIBE_MESSAGE_SEND_REJECTED"),
                    firstText(stored.errorMessage(), "微信订阅消息发送失败，未重复发送")
            );
            case "UNKNOWN" -> throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN",
                    "微信发送结果不确定；请先核查消息调用记录，不要重放相同消息"
            );
            default -> throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_IN_PROGRESS",
                    "相同幂等键的订阅消息正在发送，请稍后使用原请求查询结果"
            );
        };
    }

    public void markSuccess(String idempotencyKey, WechatSubscribeMessageResponse response) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(response);
        } catch (JacksonException exception) {
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_PERSIST_FAILED",
                    "微信消息已受理，但无法保存幂等回执"
            );
        }
        updateStatus(idempotencyKey, "SUCCESS", payload, null, null);
    }

    public void markFailed(String idempotencyKey, String errorCode, String errorMessage) {
        updateStatus(idempotencyKey, "FAILED", null, errorCode, truncate(errorMessage, 512));
    }

    public void markUnknown(String idempotencyKey, String errorCode, String errorMessage) {
        updateStatus(idempotencyKey, "UNKNOWN", null, errorCode, truncate(errorMessage, 512));
    }

    private void updateStatus(String idempotencyKey,
                              String status,
                              String responsePayload,
                              String errorCode,
                              String errorMessage) {
        int updated = jdbcTemplate.update(
                """
                        UPDATE thirdparty_wechat_subscribe_message_idempotency
                           SET request_status = ?,
                               response_payload = ?::jsonb,
                               error_code = ?,
                               error_message = ?,
                               updated_at = CURRENT_TIMESTAMP
                         WHERE idempotency_key = ?
                           AND request_status = 'PROCESSING'
                        """,
                status,
                responsePayload,
                errorCode,
                errorMessage,
                idempotencyKey
        );
        if (updated != 1) {
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_PERSIST_FAILED",
                    "微信消息发送状态无法保存；请核查消息调用记录后再处理"
            );
        }
    }

    private WechatSubscribeMessageResponse readResponse(String responsePayload) {
        if (responsePayload == null || responsePayload.isBlank()) {
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_RESPONSE_MISSING",
                    "订阅消息幂等回执缺失，请核查消息调用记录"
            );
        }
        try {
            return objectMapper.readValue(responsePayload, WechatSubscribeMessageResponse.class);
        } catch (JacksonException exception) {
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_IDEMPOTENCY_RESPONSE_INVALID",
                    "订阅消息幂等回执格式异常，请核查消息调用记录"
            );
        }
    }

    private static String firstText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    public record Reservation(boolean isNew, WechatSubscribeMessageResponse replayResponse) {
    }

    private record StoredRequest(
            String requestHash,
            String status,
            String responsePayload,
            String errorCode,
            String errorMessage
    ) {
    }
}
