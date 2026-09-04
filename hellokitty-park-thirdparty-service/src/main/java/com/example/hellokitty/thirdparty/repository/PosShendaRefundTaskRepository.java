package com.example.hellokitty.thirdparty.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * POS 礼品券深大退单补偿任务仓库。
 *
 * <p>所有领取操作均通过 PostgreSQL 条件更新完成；HTTP 请求和定时任务必须共用本仓库的
 * claim API，不能在未持有 leaseToken 时调用深大、退券或落退货结果。</p>
 */
@Repository
public class PosShendaRefundTaskRepository {

    private static final Logger log = LoggerFactory.getLogger(PosShendaRefundTaskRepository.class);

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private static final int DEFAULT_MAX_RETRY_COUNT = 8;

    private static final String PREPARE_SQL = """
            WITH inserted AS (
                INSERT INTO thirdparty_pos_shenda_refund_task (
                    order_id, original_bill_no, refund_bill_no, canonical_request_hash,
                    return_id, payload_hash, context_payload, request_payload,
                    stage, task_status, retry_count, max_retry_count, next_retry_at,
                    created_at, updated_at, version
                ) VALUES (
                    ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb,
                    'PENDING', 'READY', 0, ?, CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
                )
                ON CONFLICT (order_id) DO NOTHING
                RETURNING *
            )
            -- PostgreSQL 数据修改 CTE 写入的行对同一语句的外层 SELECT 不可见，
            -- 首次创建必须直接读 inserted，否则会误报"创建后无法读取"。
            SELECT inserted.*, TRUE AS created
              FROM inserted
            UNION ALL
            SELECT task.*, FALSE AS created
              FROM thirdparty_pos_shenda_refund_task task
             WHERE task.order_id = ?
               AND NOT EXISTS (SELECT 1 FROM inserted)
            """;

    private static final String FIND_BY_ORDER_SQL = """
            SELECT *
              FROM thirdparty_pos_shenda_refund_task
             WHERE order_id = ?
            """;

    private static final String CLAIM_BY_ORDER_SQL = """
            UPDATE thirdparty_pos_shenda_refund_task
               SET lease_owner = ?,
                   lease_token = ?,
                   lease_until = CURRENT_TIMESTAMP + CAST(? AS BIGINT) * INTERVAL '1 second',
                   updated_at = CURRENT_TIMESTAMP,
                   version = version + 1
             WHERE order_id = ?
               AND task_status = 'READY'
               AND stage <> 'COMPLETED'
               AND retry_count < max_retry_count
               AND COALESCE(next_retry_at, CURRENT_TIMESTAMP) <= CURRENT_TIMESTAMP
               AND (lease_until IS NULL OR lease_until <= CURRENT_TIMESTAMP)
            RETURNING *
            """;

    private static final String CLAIM_DUE_SQL = """
            WITH candidates AS (
                SELECT order_id
                  FROM thirdparty_pos_shenda_refund_task
                 WHERE task_status = 'READY'
                   AND stage <> 'COMPLETED'
                   AND retry_count < max_retry_count
                   AND COALESCE(next_retry_at, CURRENT_TIMESTAMP) <= CURRENT_TIMESTAMP
                   AND (lease_until IS NULL OR lease_until <= CURRENT_TIMESTAMP)
                 ORDER BY next_retry_at NULLS FIRST, created_at, order_id
                 FOR UPDATE SKIP LOCKED
                 LIMIT ?
            )
            UPDATE thirdparty_pos_shenda_refund_task task
               SET lease_owner = ?,
                   lease_token = CONCAT(?, ':', task.order_id, ':', task.version + 1),
                   lease_until = CURRENT_TIMESTAMP + CAST(? AS BIGINT) * INTERVAL '1 second',
                   updated_at = CURRENT_TIMESTAMP,
                   version = task.version + 1
              FROM candidates
             WHERE task.order_id = candidates.order_id
            RETURNING task.*
            """;

    private static final String RENEW_LEASE_SQL = """
            UPDATE thirdparty_pos_shenda_refund_task
               SET lease_until = CURRENT_TIMESTAMP + CAST(? AS BIGINT) * INTERVAL '1 second',
                   updated_at = CURRENT_TIMESTAMP,
                   version = version + 1
             WHERE order_id = ?
               AND lease_token = ?
               AND lease_until > CURRENT_TIMESTAMP
               AND task_status = 'READY'
               AND stage <> 'COMPLETED'
            RETURNING *
            """;

    private static final String ADVANCE_STAGE_SQL = """
            UPDATE thirdparty_pos_shenda_refund_task
               SET stage = ?,
                   updated_at = CURRENT_TIMESTAMP,
                   version = version + 1
             WHERE order_id = ?
               AND lease_token = ?
               AND lease_until > CURRENT_TIMESTAMP
               AND task_status = 'READY'
               AND stage <> 'COMPLETED'
               AND CASE stage
                       WHEN 'PENDING' THEN 0
                       WHEN 'PENDING_COMPENSATION' THEN 1
                       WHEN 'SHENDA_CONFIRMED' THEN 2
                       WHEN 'COUPON_RETURNED' THEN 3
                       WHEN 'COMPLETED' THEN 4
                       ELSE 99
                   END <= ?
            RETURNING *
            """;

    private static final String RECORD_FAILURE_SQL = """
            UPDATE thirdparty_pos_shenda_refund_task
               SET stage = CASE WHEN stage = 'PENDING' THEN 'PENDING_COMPENSATION' ELSE stage END,
                   retry_count = retry_count + 1,
                   task_status = CASE
                       WHEN retry_count + 1 >= max_retry_count THEN 'FAILED'
                       ELSE 'READY'
                   END,
                   next_retry_at = CASE
                       WHEN retry_count + 1 >= max_retry_count THEN NULL
                       ELSE CURRENT_TIMESTAMP + make_interval(
                           secs => CAST(
                               LEAST(
                                   CAST(? AS DOUBLE PRECISION),
                                   CAST(? AS DOUBLE PRECISION)
                                       * POWER(2.0, LEAST(retry_count, 20))
                               ) AS INTEGER
                           )
                       )
                   END,
                   last_error_code = ?,
                   last_error_message = ?,
                   lease_owner = NULL,
                   lease_token = NULL,
                   lease_until = NULL,
                   updated_at = CURRENT_TIMESTAMP,
                   version = version + 1
             WHERE order_id = ?
               AND lease_token = ?
               AND lease_until > CURRENT_TIMESTAMP
               AND task_status = 'READY'
               AND stage <> 'COMPLETED'
            RETURNING *
            """;

    private static final String REOPEN_FAILED_SQL = """
            UPDATE thirdparty_pos_shenda_refund_task
               SET task_status = 'READY',
                   retry_count = 0,
                   next_retry_at = ?,
                   lease_owner = NULL,
                   lease_token = NULL,
                   lease_until = NULL,
                   manual_retry_count = manual_retry_count + 1,
                   last_reopened_by = ?,
                   last_reopened_reason = ?,
                   last_reopened_at = CURRENT_TIMESTAMP,
                   updated_at = CURRENT_TIMESTAMP,
                   version = version + 1
             WHERE order_id = ?
               AND payload_hash = ?
               AND task_status = 'FAILED'
               AND stage <> 'COMPLETED'
               AND lease_token IS NULL
            RETURNING *
            """;

    private static final String COMPLETE_WITH_RETURN_SQL = """
            WITH claimed AS (
                SELECT order_id, return_id, canonical_request_hash,
                       COALESCE(context_payload #>> '{productInfo}', '') AS product_info
                  FROM thirdparty_pos_shenda_refund_task
                 WHERE order_id = ?
                   AND lease_token = ?
                   AND lease_until > CURRENT_TIMESTAMP
                   AND task_status = 'READY'
                   AND stage = 'COUPON_RETURNED'
                 FOR UPDATE
            ), saved AS (
                INSERT INTO thirdparty_pos_mobile_return (
                    return_id, order_id, request_hash, product_info,
                    response_payload, created_at, updated_at
                )
                SELECT return_id, order_id, canonical_request_hash, product_info,
                       ?::jsonb, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                  FROM claimed
                ON CONFLICT (request_hash) DO UPDATE SET
                    response_payload = EXCLUDED.response_payload,
                    updated_at = CURRENT_TIMESTAMP
                WHERE thirdparty_pos_mobile_return.order_id = EXCLUDED.order_id
                  AND thirdparty_pos_mobile_return.return_id = EXCLUDED.return_id
                RETURNING request_hash
            )
            UPDATE thirdparty_pos_shenda_refund_task task
               SET stage = 'COMPLETED',
                   task_status = 'COMPLETED',
                   context_payload = jsonb_set(
                       context_payload,
                       '{returnResponse}',
                       ?::jsonb,
                       true
                   ),
                   next_retry_at = NULL,
                   lease_owner = NULL,
                   lease_token = NULL,
                   lease_until = NULL,
                   completed_at = CURRENT_TIMESTAMP,
                   updated_at = CURRENT_TIMESTAMP,
                   version = version + 1
              FROM claimed
             WHERE task.order_id = claimed.order_id
               AND EXISTS (
                   SELECT 1
                     FROM saved
                    WHERE saved.request_hash = task.canonical_request_hash
               )
            RETURNING task.*
            """;

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    public PosShendaRefundTaskRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 以 orderId 为第一写入者主键创建任务。重复调用不会覆盖原任务。
     */
    public PosShendaRefundTask.PrepareResult prepare(PosShendaRefundTask.Draft draft) {
        validateDraft(draft);
        int maxRetryCount = draft.maxRetryCount() > 0
                ? draft.maxRetryCount()
                : DEFAULT_MAX_RETRY_COUNT;
        PosShendaRefundTask.PrepareResult result = jdbcTemplate.query(
                PREPARE_SQL,
                rs -> rs.next()
                        ? new PosShendaRefundTask.PrepareResult(readTask(rs), rs.getBoolean("created"))
                        : null,
                draft.orderId(),
                draft.originalBillNo(),
                draft.refundBillNo(),
                draft.canonicalRequestHash(),
                draft.returnId(),
                draft.payloadHash(),
                writeMap(draft.contextPayload()),
                writeMap(draft.requestPayload()),
                maxRetryCount,
                draft.orderId()
        );
        if (result == null) {
            throw new IllegalStateException("POS 深大退单补偿任务创建后无法读取");
        }
        verifyImmutableIdentity(draft, result.task());
        return result;
    }

    public Optional<PosShendaRefundTask> findByOrderId(String orderId) {
        String normalizedOrderId = requireText(orderId, "orderId 不能为空");
        return queryOptional(FIND_BY_ORDER_SQL, normalizedOrderId);
    }

    /**
     * POS 同步请求按原单领取任务。FAILED 状态不会被此方法自动重开。
     */
    public Optional<PosShendaRefundTask> claimByOrderId(String orderId,
                                                        String leaseOwner,
                                                        Duration leaseDuration) {
        String normalizedOrderId = requireText(orderId, "orderId 不能为空");
        String normalizedLeaseOwner = requireText(leaseOwner, "leaseOwner 不能为空");
        String leaseToken = UUID.randomUUID().toString();
        return queryOptional(
                CLAIM_BY_ORDER_SQL,
                normalizedLeaseOwner,
                leaseToken,
                leaseSeconds(leaseDuration),
                normalizedOrderId
        );
    }

    /**
     * 多实例定时任务批量领取到期任务。单条 CTE 使用 FOR UPDATE SKIP LOCKED，
     * 同一任务在同一租约窗口只会返回给一个实例。
     */
    public List<PosShendaRefundTask> claimDue(String leaseOwner,
                                              int batchSize,
                                              Duration leaseDuration) {
        String normalizedLeaseOwner = requireText(leaseOwner, "leaseOwner 不能为空");
        int normalizedBatchSize = Math.max(1, Math.min(batchSize, 200));
        String tokenPrefix = UUID.randomUUID().toString();
        return jdbcTemplate.query(
                CLAIM_DUE_SQL,
                (rs, rowNum) -> readTask(rs),
                normalizedBatchSize,
                normalizedLeaseOwner,
                tokenPrefix,
                leaseSeconds(leaseDuration)
        );
    }

    public Optional<PosShendaRefundTask> renewLease(String orderId,
                                                    String leaseToken,
                                                    Duration leaseDuration) {
        return queryOptional(
                RENEW_LEASE_SQL,
                leaseSeconds(leaseDuration),
                requireText(orderId, "orderId 不能为空"),
                requireText(leaseToken, "leaseToken 不能为空")
        );
    }

    /**
     * 持租约单调推进业务阶段。COMPLETED 必须使用 saveReturnAndComplete，确保退货结果与任务完成原子提交。
     */
    public Optional<PosShendaRefundTask> advanceStage(String orderId,
                                                      String leaseToken,
                                                      PosShendaRefundStage targetStage) {
        Objects.requireNonNull(targetStage, "targetStage 不能为空");
        if (targetStage == PosShendaRefundStage.COMPLETED) {
            throw new IllegalArgumentException("COMPLETED 必须通过 saveReturnAndComplete 推进");
        }
        return queryOptional(
                ADVANCE_STAGE_SQL,
                targetStage.name(),
                requireText(orderId, "orderId 不能为空"),
                requireText(leaseToken, "leaseToken 不能为空"),
                targetStage.rank()
        );
    }

    /**
     * 记录一次明确失败并释放租约。达到最大次数后进入 FAILED，不再被自动 claim。
     */
    public Optional<PosShendaRefundTask> recordFailureAndRelease(String orderId,
                                                                 String leaseToken,
                                                                 String errorCode,
                                                                 String errorMessage,
                                                                 Duration initialBackoff,
                                                                 Duration maxBackoff) {
        long initialBackoffSeconds = positiveSeconds(initialBackoff, 60L);
        long maxBackoffSeconds = Math.max(
                initialBackoffSeconds,
                positiveSeconds(maxBackoff, 3600L)
        );
        Optional<PosShendaRefundTask> updated = queryOptional(
                RECORD_FAILURE_SQL,
                maxBackoffSeconds,
                initialBackoffSeconds,
                truncate(errorCode, 64),
                truncate(errorMessage, 512),
                requireText(orderId, "orderId 不能为空"),
                requireText(leaseToken, "leaseToken 不能为空")
        );
        updated.filter(task -> task.taskStatus() == PosShendaRefundTaskStatus.FAILED)
                .ifPresent(task -> log.error(
                        "thirdparty.pos.shenda.refund.compensation.exhausted orderId={} refundBillNo={} "
                                + "stage={} retryCount={} errorCode={} error={}",
                        task.orderId(),
                        task.refundBillNo(),
                        task.stage(),
                        task.retryCount(),
                        task.lastErrorCode(),
                        task.lastErrorMessage()
                ));
        return updated;
    }

    /**
     * 显式重开达到上限的任务。普通 claim 和 prepare 不会隐式重开 FAILED；
     * 人工或新 POS 请求必须校验 payloadHash，并提供可审计的 actor/reason 后再调用本方法。
     */
    public Optional<PosShendaRefundTask> reopenFailed(String orderId,
                                                      String expectedPayloadHash,
                                                      String actor,
                                                      String reason,
                                                      OffsetDateTime nextRetryAt) {
        OffsetDateTime normalizedNextRetryAt = nextRetryAt == null
                ? OffsetDateTime.now()
                : nextRetryAt;
        return queryOptional(
                REOPEN_FAILED_SQL,
                normalizedNextRetryAt,
                requireText(actor, "actor 不能为空"),
                truncate(requireText(reason, "reason 不能为空"), 512),
                requireText(orderId, "orderId 不能为空"),
                requireText(expectedPayloadHash, "expectedPayloadHash 不能为空")
        );
    }

    /**
     * 在一个数据库事务和一条 SQL 中保存 POS 退货结果并将任务置为 COMPLETED。
     */
    @Transactional
    public PosShendaRefundTask saveReturnAndComplete(String orderId,
                                                     String leaseToken,
                                                     Map<String, Object> returnResponse) {
        String responseJson = writeMap(returnResponse);
        PosShendaRefundTask completed = jdbcTemplate.query(
                COMPLETE_WITH_RETURN_SQL,
                rs -> rs.next() ? readTask(rs) : null,
                requireText(orderId, "orderId 不能为空"),
                requireText(leaseToken, "leaseToken 不能为空"),
                responseJson,
                responseJson
        );
        if (completed == null) {
            throw new IllegalStateException("POS 退货结果与深大补偿任务未能原子完成");
        }
        return completed;
    }

    private Optional<PosShendaRefundTask> queryOptional(String sql, Object... args) {
        PosShendaRefundTask task = jdbcTemplate.query(
                sql,
                rs -> rs.next() ? readTask(rs) : null,
                args
        );
        return Optional.ofNullable(task);
    }

    private PosShendaRefundTask readTask(ResultSet rs) throws SQLException {
        return new PosShendaRefundTask(
                rs.getString("order_id"),
                rs.getString("original_bill_no"),
                rs.getString("refund_bill_no"),
                rs.getString("canonical_request_hash"),
                rs.getString("return_id"),
                rs.getString("payload_hash"),
                readMap(rs.getString("context_payload")),
                readMap(rs.getString("request_payload")),
                PosShendaRefundStage.valueOf(rs.getString("stage")),
                PosShendaRefundTaskStatus.valueOf(rs.getString("task_status")),
                rs.getInt("retry_count"),
                rs.getInt("max_retry_count"),
                offsetDateTime(rs, "next_retry_at"),
                rs.getString("lease_owner"),
                rs.getString("lease_token"),
                offsetDateTime(rs, "lease_until"),
                rs.getString("last_error_code"),
                rs.getString("last_error_message"),
                rs.getInt("manual_retry_count"),
                rs.getString("last_reopened_by"),
                rs.getString("last_reopened_reason"),
                offsetDateTime(rs, "last_reopened_at"),
                offsetDateTime(rs, "created_at"),
                offsetDateTime(rs, "updated_at"),
                offsetDateTime(rs, "completed_at"),
                rs.getLong("version")
        );
    }

    private void validateDraft(PosShendaRefundTask.Draft draft) {
        Objects.requireNonNull(draft, "draft 不能为空");
        requireText(draft.orderId(), "orderId 不能为空");
        requireText(draft.originalBillNo(), "originalBillNo 不能为空");
        requireText(draft.refundBillNo(), "refundBillNo 不能为空");
        requireText(draft.canonicalRequestHash(), "canonicalRequestHash 不能为空");
        requireText(draft.returnId(), "returnId 不能为空");
        requireText(draft.payloadHash(), "payloadHash 不能为空");
        if (draft.requestPayload().isEmpty()) {
            throw new IllegalArgumentException("requestPayload 不能为空");
        }
        Map<String, Object> context = draft.contextPayload();
        requireText(text(context.get(PosShendaRefundTask.CONTEXT_PRODUCT_INFO)), "context.productInfo 不能为空");
        if (!(context.get(PosShendaRefundTask.CONTEXT_RETURN_RESPONSE) instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("context.returnResponse 必须是对象");
        }
        if (!(context.get(PosShendaRefundTask.CONTEXT_COUPON_NOS) instanceof Collection<?> couponNos)
                || couponNos.isEmpty()) {
            throw new IllegalArgumentException("context.couponNos 不能为空");
        }
        if (!context.containsKey(PosShendaRefundTask.CONTEXT_SOURCE_RETURN_BILL_NO)) {
            throw new IllegalArgumentException("context.sourceReturnBillNo 必须存在");
        }
    }

    private void verifyImmutableIdentity(PosShendaRefundTask.Draft draft, PosShendaRefundTask task) {
        boolean matches = Objects.equals(draft.orderId(), task.orderId())
                && Objects.equals(draft.originalBillNo(), task.originalBillNo())
                && Objects.equals(draft.refundBillNo(), task.refundBillNo())
                && Objects.equals(draft.canonicalRequestHash(), task.canonicalRequestHash())
                && Objects.equals(draft.returnId(), task.returnId())
                && Objects.equals(draft.payloadHash(), task.payloadHash());
        if (!matches) {
            throw new IllegalStateException("POS 深大退单补偿任务与第一写入者不一致");
        }
    }

    private Map<String, Object> readMap(String value) {
        if (!StringUtils.hasText(value)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(value, MAP_TYPE);
        } catch (Exception exception) {
            throw new IllegalStateException("POS 深大退单补偿任务 JSON 读取失败", exception);
        }
    }

    private String writeMap(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (Exception exception) {
            throw new IllegalStateException("POS 深大退单补偿任务 JSON 写入失败", exception);
        }
    }

    private OffsetDateTime offsetDateTime(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class);
    }

    private long leaseSeconds(Duration duration) {
        return positiveSeconds(duration, 120L);
    }

    private long positiveSeconds(Duration duration, long defaultSeconds) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            return defaultSeconds;
        }
        return Math.max(1L, duration.toSeconds());
    }

    private String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String truncate(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
    }
}
