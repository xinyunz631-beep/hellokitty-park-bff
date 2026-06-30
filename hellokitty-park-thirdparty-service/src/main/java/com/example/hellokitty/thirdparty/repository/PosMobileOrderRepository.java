package com.example.hellokitty.thirdparty.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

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
                    return Optional.of(new PosMobileOrderRecord(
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
                    ));
                },
                orderId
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
