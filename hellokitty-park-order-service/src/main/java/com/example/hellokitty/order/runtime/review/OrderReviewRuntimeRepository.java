package com.example.hellokitty.order.runtime.review;

import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.order.mapper.OrderReviewRuntimeMapper;
import com.example.hellokitty.order.mapper.OrderReviewRuntimeMapper.ReviewRow;
import com.example.hellokitty.order.runtime.mall.MallRuntimeSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 小程序订单评价运行态仓库。
 */
@Repository
public class OrderReviewRuntimeRepository {

    private static final Logger log = LoggerFactory.getLogger(OrderReviewRuntimeRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> BUSINESS_TYPES = Set.of("ticket", "mall", "hotel", "dining");

    private static final Set<String> REVIEW_STATUSES = Set.of("pendingReview", "visible", "blocked");

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final OrderReviewRuntimeMapper orderReviewRuntimeMapper;

    private final ObjectMapper objectMapper;

    public OrderReviewRuntimeRepository(OrderReviewRuntimeMapper orderReviewRuntimeMapper, ObjectMapper objectMapper) {
        this.orderReviewRuntimeMapper = orderReviewRuntimeMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<Map<String, Object>> reviews(
            String memberNo,
            String orderNo,
            String itemId,
            String businessType,
            String reviewStatus,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ORDER_REVIEW_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedStatus = normalizeOptional(reviewStatus, REVIEW_STATUSES, "ORDER_REVIEW_STATUS_INVALID", "评价状态不合法");
        long total = orderReviewRuntimeMapper.countMiniProgramReviews(
                trimToNull(memberNo),
                trimToNull(orderNo),
                trimToNull(itemId),
                normalizedBusinessType,
                normalizedStatus
        );
        List<Map<String, Object>> list = orderReviewRuntimeMapper.findMiniProgramReviews(
                        trimToNull(memberNo),
                        trimToNull(orderNo),
                        trimToNull(itemId),
                        normalizedBusinessType,
                        normalizedStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toReview)
                .toList();
        return new PageResult<>(total, list, page, size);
    }

    public Map<String, Object> createReview(Map<String, Object> request) {
        Map<String, Object> payload = new LinkedHashMap<>(request == null ? Map.of() : request);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String orderNo = requireText(payload.get("orderNo"), "ORDER_REVIEW_ORDER_REQUIRED", "订单号不能为空");
        String itemId = requireText(payload.get("itemId"), "ORDER_REVIEW_ITEM_REQUIRED", "商品编号不能为空");
        String businessType = normalizeRequired(firstText(text(payload.get("businessType")), "mall"), BUSINESS_TYPES,
                "ORDER_REVIEW_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String reviewStatus = normalizeRequired(firstText(text(payload.get("reviewStatus")), "pendingReview"), REVIEW_STATUSES,
                "ORDER_REVIEW_STATUS_INVALID", "评价状态不合法");
        String memberNo = requireText(payload.get("memberNo"), "ORDER_REVIEW_MEMBER_REQUIRED", "会员编号不能为空");
        String memberName = firstText(text(payload.get("memberName")), memberNo);
        String itemTitle = firstText(text(payload.get("itemTitle")), itemId);
        int rating = normalizeRating(payload.get("rating"));
        String content = requireText(payload.get("content"), "ORDER_REVIEW_CONTENT_REQUIRED", "评价内容不能为空");
        List<String> tags = stringList(payload.get("tags"));
        List<String> imageUrls = stringList(payload.get("imageUrls"));
        boolean anonymous = boolValue(payload.get("anonymous"));
        String operator = firstText(text(payload.get("operator")), memberName, memberNo, "小程序提交");
        ReviewRow existing = orderReviewRuntimeMapper.findReviewByOrderAndItem(orderNo, itemId, memberNo);
        if (existing != null) {
            throw new BizException("ORDER_REVIEW_ALREADY_EXISTS", "该商品已提交评价，请勿重复提交");
        }

        String reviewId = "RV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        payload.put("reviewId", reviewId);
        payload.put("orderNo", orderNo);
        payload.put("itemId", itemId);
        payload.put("businessType", businessType);
        payload.put("reviewStatus", reviewStatus);
        payload.put("memberNo", memberNo);
        payload.put("memberName", memberName);
        payload.put("avatarUrl", firstText(text(payload.get("avatarUrl")), ""));
        payload.put("itemTitle", itemTitle);
        payload.put("rating", rating);
        payload.put("tags", tags);
        payload.put("content", content);
        payload.put("imageUrls", imageUrls);
        payload.put("anonymous", anonymous);
        payload.put("operator", operator);
        payload.put("createdAt", formatTime(now));
        payload.put("updatedAt", formatTime(now));

        int affected = orderReviewRuntimeMapper.insertReview(
                reviewId,
                orderNo,
                itemId,
                businessType,
                reviewStatus,
                writeJson(payload),
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ORDER_REVIEW_CREATE_FAILED", "评价提交失败");
        }
        return toReview(orderReviewRuntimeMapper.findReviewByOrderAndItem(orderNo, itemId, memberNo));
    }

    private Map<String, Object> toReview(ReviewRow row) {
        Map<String, Object> view = payload(row.payload());
        view.put("reviewId", row.reviewId());
        view.put("orderNo", row.orderNo());
        view.put("itemId", row.itemId());
        view.put("businessType", row.businessType());
        view.put("reviewStatus", row.reviewStatus());
        view.putIfAbsent("memberName", "");
        view.putIfAbsent("tags", List.of());
        view.putIfAbsent("content", "");
        view.putIfAbsent("imageUrls", List.of());
        view.putIfAbsent("anonymous", false);
        view.putIfAbsent("createdAt", formatTime(row.updatedAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return "mall".equals(row.businessType()) ? MallRuntimeSanitizer.sanitizeObjectMap(view) : view;
    }

    private Map<String, Object> payload(String value) {
        if (!StringUtils.hasText(value)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(value, MAP_TYPE);
            return parsed == null ? new LinkedHashMap<>() : new LinkedHashMap<>(parsed);
        } catch (Exception exception) {
            log.warn("order.review.runtime.payload.parse-failed message={}", exception.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("ORDER_REVIEW_JSON_INVALID", "评价 JSON 字段不合法");
        }
    }

    private String normalizeOptional(String value, Set<String> allowed, String code, String message) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeRequired(value, allowed, code, message);
    }

    private String normalizeRequired(String value, Set<String> allowed, String code, String message) {
        String normalized = text(value);
        if (!allowed.contains(normalized)) {
            throw new BizException(code, message + "：" + value);
        }
        return normalized;
    }

    private int normalizeRating(Object value) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            throw new BizException("ORDER_REVIEW_RATING_INVALID", "请选择评价分数");
        }
        int rating;
        if (value instanceof Number number) {
            rating = number.intValue();
        } else {
            try {
                rating = Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException exception) {
                throw new BizException("ORDER_REVIEW_RATING_INVALID", "评价分数不合法");
            }
        }
        if (rating < 1 || rating > 5) {
            throw new BizException("ORDER_REVIEW_RATING_INVALID", "评价分数必须在 1 到 5 之间");
        }
        return rating;
    }

    private boolean boolValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value == null) {
            return false;
        }
        String text = String.valueOf(value).trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text) || "yes".equalsIgnoreCase(text);
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(this::text)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .toList();
    }

    private String requireText(Object value, String code, String message) {
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            throw new BizException(code, message);
        }
        return text;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String formatTime(OffsetDateTime value) {
        return value == null ? null : value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(API_TIME_FORMATTER);
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private record PageWindow(int limit, int offset) {
    }
}
