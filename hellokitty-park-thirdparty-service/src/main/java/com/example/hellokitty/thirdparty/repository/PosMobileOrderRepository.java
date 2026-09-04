package com.example.hellokitty.thirdparty.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * POS legacy mobileapi 订单和退货幂等记录仓库。
 */
@Repository
public class PosMobileOrderRepository {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    public PosMobileOrderRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public Optional<PosMobileOrderRecord> findOrder(String orderId) {
        return jdbcTemplate.query(
                """
                        SELECT order_id, member_no, user_id, party_id, product_store_id, store_type,
                               quote_snapshot_no, promotion_snapshot_no, product_info,
                               quote_response::text AS quote_response,
                               confirm_response::text AS confirm_response
                          FROM thirdparty_pos_mobile_order
                         WHERE order_id = ?
                        """,
                rs -> {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(readOrder(rs));
                },
                orderId
        );
    }

    /**
     * 查询同一会员、门店和业务场景最近尚未整单退货的 POS 原单，供旧 POS 负数量退款匹配。
     */
    public List<PosMobileOrderRecord> findRecentUnreturnedOrders(String userId,
                                                                 String productStoreId,
                                                                 String storeType) {
        return findRecentUnreturnedOrders(userId, productStoreId, storeType, Duration.ofDays(30));
    }

    /**
     * 在指定窗口内查询尚未整单退货的 POS 原单。
     */
    public List<PosMobileOrderRecord> findRecentUnreturnedOrders(String userId,
                                                                 String productStoreId,
                                                                 String storeType,
                                                                 Duration lookback) {
        long lookbackSeconds = Math.max(
                1L,
                lookback == null ? Duration.ofMinutes(5).toSeconds() : lookback.toSeconds()
        );
        return jdbcTemplate.query(
                """
                        SELECT o.order_id, o.member_no, o.user_id, o.party_id,
                               o.product_store_id, o.store_type,
                               o.quote_snapshot_no, o.promotion_snapshot_no, o.product_info,
                               o.quote_response::text AS quote_response,
                               o.confirm_response::text AS confirm_response
                          FROM thirdparty_pos_mobile_order o
                         WHERE o.user_id = ?
                           AND o.product_store_id = ?
                           AND o.store_type = ?
                           AND o.created_at >= CURRENT_TIMESTAMP - CAST(? AS BIGINT) * INTERVAL '1 second'
                           AND NOT EXISTS (
                               SELECT 1
                                 FROM thirdparty_pos_mobile_return r
                                WHERE r.order_id = o.order_id
                                  AND COALESCE(r.response_payload ->> 'isFull', 'N') = 'Y'
                           )
                         ORDER BY o.created_at DESC
                         LIMIT 20
                        """,
                (rs, rowNum) -> readOrder(rs),
                userId,
                productStoreId,
                storeType,
                lookbackSeconds
        );
    }

    public void saveOrder(PosMobileOrderRecord record) {
        jdbcTemplate.update(
                """
                        INSERT INTO thirdparty_pos_mobile_order (
                            order_id, member_no, user_id, party_id, product_store_id, store_type,
                            quote_snapshot_no, promotion_snapshot_no, product_info,
                            quote_response, confirm_response, created_at, updated_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        ON CONFLICT (order_id) DO UPDATE SET
                            member_no = EXCLUDED.member_no,
                            user_id = EXCLUDED.user_id,
                            party_id = EXCLUDED.party_id,
                            product_store_id = EXCLUDED.product_store_id,
                            store_type = EXCLUDED.store_type,
                            quote_snapshot_no = EXCLUDED.quote_snapshot_no,
                            promotion_snapshot_no = EXCLUDED.promotion_snapshot_no,
                            product_info = EXCLUDED.product_info,
                            quote_response = EXCLUDED.quote_response,
                            confirm_response = EXCLUDED.confirm_response,
                            updated_at = CURRENT_TIMESTAMP
                        """,
                record.orderId(),
                record.memberNo(),
                record.userId(),
                record.partyId(),
                record.productStoreId(),
                record.storeType(),
                record.quoteSnapshotNo(),
                record.promotionSnapshotNo(),
                record.productInfo(),
                writeMap(record.quoteResponse()),
                writeMap(record.confirmResponse())
        );
    }

    /**
     * 跨旧 confirmOrder 与 confirmReturnGoods 两个入口复用已完成的整单退货结果。
     */
    public Optional<Map<String, Object>> findFullReturnResponse(String orderId) {
        return jdbcTemplate.query(
                """
                        SELECT response_payload::text AS response_payload
                          FROM thirdparty_pos_mobile_return
                         WHERE order_id = ?
                           AND COALESCE(response_payload ->> 'isFull', 'N') = 'Y'
                         ORDER BY created_at DESC
                         LIMIT 1
                        """,
                rs -> {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(readMap(rs.getString("response_payload")));
                },
                orderId
        );
    }

    public Optional<Map<String, Object>> findReturnResponse(String requestHash) {
        return jdbcTemplate.query(
                """
                        SELECT response_payload::text AS response_payload
                          FROM thirdparty_pos_mobile_return
                         WHERE request_hash = ?
                        """,
                rs -> {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(readMap(rs.getString("response_payload")));
                },
                requestHash
        );
    }

    /**
     * 通过 POS 退单流水号复用已完成结果，避免 confirmOrder 重试被识别为新销售。
     */
    public Optional<Map<String, Object>> findReturnResponseBySourceReturnBillNo(String sourceReturnBillNo) {
        return jdbcTemplate.query(
                """
                        SELECT response_payload::text AS response_payload
                          FROM thirdparty_pos_mobile_return
                         WHERE response_payload ->> 'sourceReturnBillNo' = ?
                         ORDER BY created_at DESC
                         LIMIT 1
                        """,
                rs -> {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(readMap(rs.getString("response_payload")));
                },
                sourceReturnBillNo
        );
    }

    public void saveReturn(String returnId, String orderId, String requestHash, String productInfo,
                           Map<String, Object> responsePayload) {
        jdbcTemplate.update(
                """
                        INSERT INTO thirdparty_pos_mobile_return (
                            return_id, order_id, request_hash, product_info, response_payload, created_at, updated_at
                        )
                        VALUES (?, ?, ?, ?, ?::jsonb, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        ON CONFLICT (request_hash) DO UPDATE SET
                            response_payload = EXCLUDED.response_payload,
                            updated_at = CURRENT_TIMESTAMP
                        """,
                returnId,
                orderId,
                requestHash,
                productInfo,
                writeMap(responsePayload)
        );
    }

    /**
     * 记录一次正数量退单被识别为某原单退货的尝试；同一退单号对同一原单重复调用只刷新状态。
     */
    public void recordReturnAttempt(String returnBillNo,
                                    String originalOrderId,
                                    String userId,
                                    String productStoreId,
                                    String storeType,
                                    String productInfo,
                                    String matchMode) {
        jdbcTemplate.update(
                """
                        INSERT INTO thirdparty_pos_mobile_return_attempt (
                            return_bill_no, original_order_id, user_id, product_store_id, store_type,
                            product_info, match_mode, attempt_status, error_code, error_message,
                            created_at, updated_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, 'MATCHED', NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                        ON CONFLICT (return_bill_no, original_order_id) DO UPDATE SET
                            attempt_status = 'MATCHED',
                            match_mode = EXCLUDED.match_mode,
                            error_code = NULL,
                            error_message = NULL,
                            updated_at = CURRENT_TIMESTAMP
                        """,
                returnBillNo,
                originalOrderId,
                userId,
                productStoreId,
                storeType,
                productInfo,
                matchMode
        );
    }

    public void completeReturnAttempt(String returnBillNo, String originalOrderId) {
        jdbcTemplate.update(
                """
                        UPDATE thirdparty_pos_mobile_return_attempt
                           SET attempt_status = 'COMPLETED',
                               error_code = NULL,
                               error_message = NULL,
                               updated_at = CURRENT_TIMESTAMP
                         WHERE return_bill_no = ?
                           AND original_order_id = ?
                        """,
                returnBillNo,
                originalOrderId
        );
    }

    public void failReturnAttempt(String returnBillNo, String originalOrderId, String errorCode, String errorMessage) {
        jdbcTemplate.update(
                """
                        UPDATE thirdparty_pos_mobile_return_attempt
                           SET attempt_status = 'FAILED',
                               error_code = ?,
                               error_message = ?,
                               updated_at = CURRENT_TIMESTAMP
                         WHERE return_bill_no = ?
                           AND original_order_id = ?
                        """,
                truncate(errorCode, 128),
                truncate(errorMessage, 512),
                returnBillNo,
                originalOrderId
        );
    }

    /**
     * 原单是否存在尚未退成的正数量退单尝试；用于收银员换单号重试时跨窗口续退。
     */
    public boolean hasUncompletedReturnAttempt(String originalOrderId) {
        Boolean exists = jdbcTemplate.queryForObject(
                """
                        SELECT EXISTS (
                            SELECT 1
                              FROM thirdparty_pos_mobile_return_attempt
                             WHERE original_order_id = ?
                               AND attempt_status <> 'COMPLETED'
                        )
                        """,
                Boolean.class,
                originalOrderId
        );
        return Boolean.TRUE.equals(exists);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private PosMobileOrderRecord readOrder(ResultSet rs) throws SQLException {
        return new PosMobileOrderRecord(
                rs.getString("order_id"),
                rs.getString("member_no"),
                rs.getString("user_id"),
                rs.getString("party_id"),
                rs.getString("product_store_id"),
                rs.getString("store_type"),
                rs.getString("quote_snapshot_no"),
                rs.getString("promotion_snapshot_no"),
                rs.getString("product_info"),
                readMap(rs.getString("quote_response")),
                readMap(rs.getString("confirm_response"))
        );
    }

    private Map<String, Object> readMap(String value) {
        try {
            return objectMapper.readValue(value, MAP_TYPE);
        } catch (Exception exception) {
            throw new IllegalStateException("POS mobileapi JSON 读取失败", exception);
        }
    }

    private String writeMap(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (Exception exception) {
            throw new IllegalStateException("POS mobileapi JSON 写入失败", exception);
        }
    }

}
