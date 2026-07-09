package com.example.hellokitty.bff.support;

import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderView;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * BFF 商城运行时脏值净化工具。
 */
public final class MallRuntimeSanitizer {

    private static final List<String> TEXT_PLACEHOLDERS = List.of("UAT商城联调商品");

    private static final Set<String> EXACT_TEXT_PLACEHOLDERS = Set.of("默认规格");

    private static final Pattern URL_PLACEHOLDER_PATTERN = Pattern.compile("/mock-\\d{8}(?:[/?#]|$)", Pattern.CASE_INSENSITIVE);

    private static final Pattern HTML_URL_PLACEHOLDER_PATTERN = Pattern.compile(
            "https?://[^\\s\"'<>]*/mock-\\d{8}[^\\s\"'<>]*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EDGE_PUNCTUATION_PATTERN = Pattern.compile("^[\\s:：,，;；|/、-]+|[\\s:：,，;；|/、-]+$");

    private static final Pattern EMPTY_HTML_BLOCK_PATTERN = Pattern.compile(
            "<(p|div|span)>\\s*(?:&nbsp;|\\s|<br\\s*/?>)*</\\1>",
            Pattern.CASE_INSENSITIVE
    );

    private MallRuntimeSanitizer() {
    }

    /**
     * 清洗商城文本中的联调占位词。
     */
    public static String sanitizeText(String value) {
        String normalized = trimText(value);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        if (EXACT_TEXT_PLACEHOLDERS.contains(normalized)) {
            return "";
        }
        String sanitized = normalized;
        for (String placeholder : TEXT_PLACEHOLDERS) {
            sanitized = sanitized.replace(placeholder, "");
        }
        String compacted = compactText(sanitized);
        return EXACT_TEXT_PLACEHOLDERS.contains(compacted) ? "" : compacted;
    }

    /**
     * 清洗商城图片 URL 中的联调 mock 地址。
     */
    public static String sanitizeUrl(String value) {
        String normalized = trimText(value);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        return URL_PLACEHOLDER_PATTERN.matcher(normalized).find() ? "" : normalized;
    }

    /**
     * 清洗商城富文本中的联调文案和 mock 图片地址。
     */
    public static String sanitizeHtml(String value) {
        String normalized = trimText(value);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        String sanitized = normalized;
        for (String placeholder : TEXT_PLACEHOLDERS) {
            sanitized = sanitized.replace(placeholder, "");
        }
        sanitized = HTML_URL_PLACEHOLDER_PATTERN.matcher(sanitized).replaceAll("");
        sanitized = sanitized.replaceAll("(^|>)(\\s*[：:，,、;；|/.-]+)", "$1");
        sanitized = EMPTY_HTML_BLOCK_PATTERN.matcher(sanitized).replaceAll("");
        String plainText = compactText(
                sanitized
                        .replaceAll("<[^>]+>", " ")
                        .replace("&nbsp;", " ")
                        .replace("&amp;", "&")
        );
        return StringUtils.hasText(plainText) ? sanitized.trim() : "";
    }

    /**
     * 按字段名递归清洗商城 Map 响应。
     */
    public static Map<String, Object> sanitizeMap(Map<String, ?> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        LinkedHashMap<String, Object> sanitized = new LinkedHashMap<>();
        source.forEach((key, value) -> sanitized.put(String.valueOf(key), sanitizeValue(String.valueOf(key), value)));
        return sanitized;
    }

    /**
     * 清洗字符串 Map。
     */
    public static Map<String, String> sanitizeStringMap(Map<String, String> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        LinkedHashMap<String, String> sanitized = new LinkedHashMap<>();
        source.forEach((key, value) -> {
            if (!StringUtils.hasText(key)) {
                return;
            }
            sanitized.put(key, sanitizeStringByKey(key, value));
        });
        return sanitized;
    }

    /**
     * 清洗字符串列表。
     */
    public static List<String> sanitizeTextList(List<String> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        List<String> sanitized = new ArrayList<>();
        for (String value : source) {
            String cleaned = sanitizeText(value);
            if (StringUtils.hasText(cleaned)) {
                sanitized.add(cleaned);
            }
        }
        return List.copyOf(sanitized);
    }

    /**
     * 清洗商城订单快照，避免列表/详情继续暴露联调脏值。
     */
    public static OrderView sanitizeMallOrder(OrderView view) {
        if (view == null || !"MALL".equalsIgnoreCase(trimText(view.sceneType()))) {
            return view;
        }
        return new OrderView(
                view.orderNo(),
                view.userId(),
                view.sceneType(),
                view.orderStatus(),
                view.paymentChannel(),
                view.channel(),
                view.originalAmountCent(),
                view.freightAmountCent(),
                view.discountAmountCent(),
                view.freightDiscountCent(),
                view.payableAmountCent(),
                view.quoteSnapshotNo(),
                view.promotionSnapshotNo(),
                view.payNo(),
                view.paymentStatus(),
                view.selectedCouponNos(),
                sanitizeText(view.contactName()),
                view.contactPhone(),
                sanitizeText(view.remark()),
                sanitizeStringMap(view.context()),
                sanitizeOrderItems(view.items()),
                view.ticketVouchers(),
                view.annualCards(),
                view.paidAt(),
                view.payExpireAt(),
                view.createdAt(),
                view.updatedAt()
        );
    }

    private static List<OrderItemView> sanitizeOrderItems(List<OrderItemView> items) {
        if (items == null || items.isEmpty()) {
            return items;
        }
        List<OrderItemView> sanitized = new ArrayList<>();
        for (OrderItemView item : items) {
            if (item == null) {
                continue;
            }
            sanitized.add(new OrderItemView(
                    item.lineNo(),
                    item.itemId(),
                    item.itemType(),
                    sanitizeText(item.itemName()),
                    item.categoryId(),
                    item.brandId(),
                    item.unitPriceCent(),
                    item.quantity(),
                    item.amountCent(),
                    sanitizeStringMap(item.attributes())
            ));
        }
        return List.copyOf(sanitized);
    }

    private static Object sanitizeValue(String key, Object value) {
        if (value instanceof Map<?, ?> map) {
            return sanitizeMap(stringKeyMap(map));
        }
        if (value instanceof List<?> list) {
            return sanitizeList(key, list);
        }
        if (value instanceof String text) {
            return sanitizeStringByKey(key, text);
        }
        return value;
    }

    private static List<Object> sanitizeList(String key, List<?> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Object> sanitized = new ArrayList<>();
        for (Object item : list) {
            Object cleaned = sanitizeValue(key, item);
            if (cleaned instanceof String text && !StringUtils.hasText(text)) {
                continue;
            }
            sanitized.add(cleaned);
        }
        return List.copyOf(sanitized);
    }

    private static Map<String, Object> stringKeyMap(Map<?, ?> source) {
        LinkedHashMap<String, Object> normalized = new LinkedHashMap<>();
        source.forEach((key, value) -> normalized.put(String.valueOf(key), value));
        return normalized;
    }

    private static String sanitizeStringByKey(String key, String value) {
        String normalizedKey = trimText(key).toLowerCase();
        if (normalizedKey.contains("html")) {
            return sanitizeHtml(value);
        }
        if (normalizedKey.contains("url") || normalizedKey.contains("image") || "src".equals(normalizedKey)) {
            return sanitizeUrl(value);
        }
        return sanitizeText(value);
    }

    private static String compactText(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return EDGE_PUNCTUATION_PATTERN.matcher(value.replaceAll("\\s+", " ").trim()).replaceAll("").trim();
    }

    private static String trimText(String value) {
        return value == null ? "" : value.trim();
    }
}
