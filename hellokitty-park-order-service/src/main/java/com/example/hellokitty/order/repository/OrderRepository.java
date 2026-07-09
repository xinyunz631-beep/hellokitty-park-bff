package com.example.hellokitty.order.repository;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.redis.OrderRedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 订单仓库，查询顺序固定为 Redis -> PostgreSQL。
 */
@Repository
public class OrderRepository {

    private static final Logger log = LoggerFactory.getLogger(OrderRepository.class);

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private static final TypeReference<List<OrderView>> ORDER_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, String>> STRING_MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public OrderRepository(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public OrderView create(OrderCreateRequest request) {
        String orderNo = normalize(request.orderNo(), "orderNo");
        String userId = normalize(request.userId(), "userId");
        String sceneType = normalizeSceneType(request.sceneType());
        String paymentChannel = normalizeDefault(request.paymentChannel(), "WECHAT");
        String channel = normalizeDefault(request.channel(), "WECHAT");
        long itemAmount = request.items().stream().mapToLong(OrderSubmitItem::amountCent).sum();
        if (itemAmount != request.originalAmountCent()) {
            throw new BizException("ORDER_AMOUNT_NOT_MATCH", "订单明细金额与促销试算金额不一致");
        }
        try {
            jdbcTemplate.update(
                    """
                            INSERT INTO park_order (
                                order_no, user_id, platform, app_id, external_user_id, scene_type,
                                order_status, payment_channel, channel, member_level, original_amount_cent,
                                freight_amount_cent, discount_amount_cent, freight_discount_cent,
                                payable_amount_cent, quote_snapshot_no, promotion_snapshot_no,
                                selected_coupon_nos, context_payload, contact_name, contact_phone, remark,
                                created_at, updated_at, deleted, version
                            )
                            VALUES (
                                ?, ?, ?, ?, ?, ?, 'PENDING_PAYMENT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                                ?::jsonb, ?::jsonb, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, 0
                            )
                            """,
                    orderNo,
                    userId,
                    request.platform(),
                    request.appId(),
                    request.externalUserId(),
                    sceneType,
                    paymentChannel,
                    channel,
                    request.memberLevel(),
                    request.originalAmountCent(),
                    request.freightAmountCent(),
                    request.discountAmountCent(),
                    request.freightDiscountCent(),
                    request.payableAmountCent(),
                    request.quoteSnapshotNo(),
                    request.promotionSnapshotNo(),
                    toJson(request.selectedCouponNos() == null ? List.of() : request.selectedCouponNos()),
                    toJson(request.context() == null ? Map.of() : request.context()),
                    request.contactName(),
                    request.contactPhone(),
                    request.remark()
            );
            for (OrderSubmitItem item : request.items()) {
                insertItem(orderNo, item);
            }
        } catch (DuplicateKeyException ex) {
            throw new BizException("ORDER_DUPLICATED", "订单号已存在");
        }
        evict(userId, sceneType, orderNo);
        return loadOrder(userId, orderNo)
                .orElseThrow(() -> new IllegalStateException("订单创建后无法读取"));
    }

    public Optional<OrderView> findDetail(String userId, String orderNo) {
        String normalizedUserId = normalize(userId, "userId");
        String normalizedOrderNo = normalize(orderNo, "orderNo");
        String redisKey = OrderRedisKeys.detail(normalizedUserId, normalizedOrderNo);
        Optional<OrderView> cached = readOne(redisKey);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<OrderView> loaded = loadOrder(normalizedUserId, normalizedOrderNo);
        loaded.ifPresent(order -> writeOne(redisKey, order));
        return loaded;
    }

    public List<OrderView> findUserOrders(String userId, String sceneType) {
        String normalizedUserId = normalize(userId, "userId");
        String normalizedSceneType = normalizeSceneType(sceneType);
        String redisKey = OrderRedisKeys.userList(normalizedUserId, normalizedSceneType);
        Optional<List<OrderView>> cached = readList(redisKey);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<String> orderNos = jdbcTemplate.queryForList(
                """
                        SELECT order_no
                          FROM park_order
                         WHERE user_id = ?
                           AND scene_type = ?
                           AND deleted = FALSE
                         ORDER BY created_at DESC, id DESC
                         LIMIT 50
                        """,
                String.class,
                normalizedUserId,
                normalizedSceneType
        );
        List<OrderView> orders = orderNos.stream()
                .map(orderNo -> loadOrder(normalizedUserId, orderNo))
                .flatMap(Optional::stream)
                .toList();
        writeList(redisKey, orders);
        return orders;
    }

    private void insertItem(String orderNo, OrderSubmitItem item) {
        jdbcTemplate.update(
                """
                        INSERT INTO park_order_item (
                            order_no, line_no, item_id, item_type, item_name, category_id, brand_id,
                            unit_price_cent, quantity, amount_cent, attributes, created_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, CURRENT_TIMESTAMP)
                        """,
                orderNo,
                normalize(item.lineNo(), "lineNo"),
                normalize(item.itemId(), "itemId"),
                normalize(item.itemType(), "itemType"),
                item.itemName(),
                item.categoryId(),
                item.brandId(),
                item.unitPriceCent(),
                item.quantity(),
                item.amountCent(),
                toJson(item.attributes() == null ? Map.of() : item.attributes())
        );
    }

    private Optional<OrderView> loadOrder(String userId, String orderNo) {
        try {
            OrderRow row = jdbcTemplate.queryForObject(
                    """
                            SELECT order_no, user_id, scene_type, order_status, payment_channel, channel,
                                   original_amount_cent, freight_amount_cent, discount_amount_cent,
                                   freight_discount_cent, payable_amount_cent, quote_snapshot_no,
                                   promotion_snapshot_no, COALESCE(selected_coupon_nos, '[]'::jsonb)::text AS selected_coupon_nos,
                                   pay_no, contact_name, contact_phone, remark, context_payload,
                                   paid_at, created_at, updated_at
                              FROM park_order
                             WHERE user_id = ?
                               AND order_no = ?
                               AND deleted = FALSE
                            """,
                    this::mapOrderRow,
                    userId,
                    orderNo
            );
            if (row == null) {
                return Optional.empty();
            }
            List<OrderItemView> items = loadItems(orderNo);
            return Optional.of(new OrderView(
                    row.orderNo(),
                    row.userId(),
                    row.sceneType(),
                    row.orderStatus(),
                    row.paymentChannel(),
                    row.channel(),
                    row.originalAmountCent(),
                    row.freightAmountCent(),
                    row.discountAmountCent(),
                    row.freightDiscountCent(),
                    row.payableAmountCent(),
                    row.quoteSnapshotNo(),
                    row.promotionSnapshotNo(),
                    row.payNo(),
                    paymentStatus(row.orderStatus(), row.paidAt(), null),
                    readStringList(row.selectedCouponNos()),
                    row.contactName(),
                    row.contactPhone(),
                    row.remark(),
                    readMap(row.contextPayload()),
                    items,
                    List.of(),
                    List.of(),
                    row.paidAt(),
                    row.createdAt() == null ? null : row.createdAt().plusMinutes(30),
                    row.createdAt(),
                    row.updatedAt()
            ));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private List<OrderItemView> loadItems(String orderNo) {
        return jdbcTemplate.query(
                """
                        SELECT line_no, item_id, item_type, item_name, category_id, brand_id,
                               unit_price_cent, quantity, amount_cent, attributes
                          FROM park_order_item
                         WHERE order_no = ?
                         ORDER BY id ASC
                        """,
                this::mapItem,
                orderNo
        );
    }

    private OrderRow mapOrderRow(ResultSet rs, int rowNum) throws SQLException {
        return new OrderRow(
                rs.getString("order_no"),
                rs.getString("user_id"),
                rs.getString("scene_type"),
                rs.getString("order_status"),
                rs.getString("payment_channel"),
                rs.getString("channel"),
                rs.getLong("original_amount_cent"),
                rs.getLong("freight_amount_cent"),
                rs.getLong("discount_amount_cent"),
                rs.getLong("freight_discount_cent"),
                rs.getLong("payable_amount_cent"),
                rs.getString("quote_snapshot_no"),
                rs.getString("promotion_snapshot_no"),
                rs.getString("selected_coupon_nos"),
                rs.getString("pay_no"),
                rs.getString("contact_name"),
                rs.getString("contact_phone"),
                rs.getString("remark"),
                rs.getString("context_payload"),
                rs.getObject("paid_at", OffsetDateTime.class),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private OrderItemView mapItem(ResultSet rs, int rowNum) throws SQLException {
        return new OrderItemView(
                rs.getString("line_no"),
                rs.getString("item_id"),
                rs.getString("item_type"),
                rs.getString("item_name"),
                rs.getString("category_id"),
                rs.getString("brand_id"),
                rs.getLong("unit_price_cent"),
                rs.getInt("quantity"),
                rs.getLong("amount_cent"),
                readMap(rs.getString("attributes"))
        );
    }

    private Optional<OrderView> readOne(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, OrderView.class));
        } catch (Exception ex) {
            log.warn("读取订单详情缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<List<OrderView>> readList(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, ORDER_LIST_TYPE));
        } catch (Exception ex) {
            log.warn("读取订单列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private void writeOne(String redisKey, OrderView order) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(order), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入订单详情缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void writeList(String redisKey, List<OrderView> orders) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(orders), CACHE_TTL);
            for (OrderView order : orders) {
                writeOne(OrderRedisKeys.detail(order.userId(), order.orderNo()), order);
            }
        } catch (Exception ex) {
            log.warn("写入订单列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void evict(String userId, String sceneType, String orderNo) {
        redisTemplate.delete(OrderRedisKeys.detail(userId, orderNo));
        redisTemplate.delete(OrderRedisKeys.userList(userId, sceneType));
    }

    private Map<String, String> readMap(String value) {
        try {
            if (!StringUtils.hasText(value)) {
                return Map.of();
            }
            return objectMapper.readValue(value, STRING_MAP_TYPE);
        } catch (Exception ex) {
            log.warn("订单 JSON 字段解析失败 message={}", ex.getMessage());
            return Map.of();
        }
    }

    private List<String> readStringList(String value) {
        try {
            if (!StringUtils.hasText(value)) {
                return List.of();
            }
            return objectMapper.readValue(value, STRING_LIST_TYPE);
        } catch (Exception ex) {
            log.warn("订单 JSON 数组解析失败 message={}", ex.getMessage());
            return List.of();
        }
    }

    private String paymentStatus(String orderStatus, OffsetDateTime paidAt, String refundStatus) {
        String normalizedOrderStatus = StringUtils.hasText(orderStatus) ? orderStatus.trim().toUpperCase() : "";
        String normalizedRefundStatus = StringUtils.hasText(refundStatus) ? refundStatus.trim().toUpperCase() : "";
        if (List.of("REFUND_REQUESTED", "REFUNDING", "PART_REFUNDED", "AFTER_SALE").contains(normalizedOrderStatus)
                || List.of("REQUESTED", "PROCESSING", "PART_REFUNDED").contains(normalizedRefundStatus)) {
            return "refunding";
        }
        if ("REFUNDED".equals(normalizedOrderStatus) || "REFUNDED".equals(normalizedRefundStatus)) {
            return "refunded";
        }
        if (List.of("PAID", "FULFILLING", "WAIT_USE", "FULFILLED", "PART_USED", "USED", "COMPLETED").contains(normalizedOrderStatus)) {
            return "paid";
        }
        if ("CLOSED".equals(normalizedOrderStatus) && paidAt != null) {
            return "paid";
        }
        return "unpaid";
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new BizException("ORDER_JSON_FAILED", "订单报文序列化失败");
        }
    }

    private String normalizeSceneType(String value) {
        String normalized = normalizeDefault(value, "TICKET");
        if (!List.of("TICKET", "MALL", "DINING").contains(normalized)) {
            throw new BizException("ORDER_SCENE_INVALID", "订单场景不支持");
        }
        return normalized;
    }

    private String normalizeDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : defaultValue;
    }

    private String normalize(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ORDER_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private record OrderRow(
            String orderNo,
            String userId,
            String sceneType,
            String orderStatus,
            String paymentChannel,
            String channel,
            long originalAmountCent,
            long freightAmountCent,
            long discountAmountCent,
            long freightDiscountCent,
            long payableAmountCent,
            String quoteSnapshotNo,
            String promotionSnapshotNo,
            String selectedCouponNos,
            String payNo,
            String contactName,
            String contactPhone,
            String remark,
            String contextPayload,
            OffsetDateTime paidAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
