package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository.RecordType;
import com.example.hellokitty.adminconfig.service.MarketingAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 活动中心促销折扣管理接口。
 */
@Tag(name = "后台活动中心促销折扣")
@RestController
@RequestMapping("/api/admin-config/activity-center/promotion-discount-activities")
public class PromotionDiscountActivityCenterController {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter API_SECOND_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Set<String> SUPPORTED_SCENES = Set.of("TICKET", "HOTEL", "MALL", "DINING");

    private final MarketingAdminService marketingAdminService;

    public PromotionDiscountActivityCenterController(MarketingAdminService marketingAdminService) {
        this.marketingAdminService = marketingAdminService;
    }

    @GetMapping
    @Operation(summary = "分页查询促销折扣活动")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> list(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.PROMOTION_DISCOUNT_ACTIVITY, query == null ? Map.of() : query));
    }

    @GetMapping("/{activityId}")
    @Operation(summary = "查询促销折扣活动详情")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> detail(@PathVariable String activityId) {
        return ApiResponse.ok(marketingAdminService.detail(RecordType.PROMOTION_DISCOUNT_ACTIVITY, activityId));
    }

    @PostMapping
    @Operation(summary = "新增促销折扣活动草稿")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> create(@RequestBody(required = false) Map<String, Object> payload) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.PROMOTION_DISCOUNT_ACTIVITY, payload == null ? Map.of() : payload));
    }

    @PutMapping("/{activityId}")
    @Operation(summary = "编辑促销折扣活动")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> update(
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        MarketingAdminRecords.MarketingRecord current = marketingAdminService.detail(RecordType.PROMOTION_DISCOUNT_ACTIVITY, activityId);
        assertEditable(current);
        return ApiResponse.ok(marketingAdminService.update(
                RecordType.PROMOTION_DISCOUNT_ACTIVITY,
                activityId,
                payload == null ? Map.of() : payload
        ));
    }

    @PatchMapping("/{activityId}/operation")
    @Operation(summary = "操作促销折扣活动")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operate(
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        String operationType = normalizedOperation(payload);
        if ("publish".equals(operationType) || "resume".equals(operationType)) {
            Map<String, Object> check = publishCheck(activityId).data();
            if (!Boolean.TRUE.equals(check.get("passed"))) {
                throw new BizException(
                        "ADMIN_PROMOTION_DISCOUNT_PUBLISH_CHECK_FAILED",
                        "活动暂不能发布：" + String.join("；", blockers(check.get("blockers")))
                );
            }
        }
        Map<String, Object> request = new LinkedHashMap<>(payload == null ? Map.of() : payload);
        if (StringUtils.hasText(operationType)) {
            request.put("operationType", operationType);
        }
        return ApiResponse.ok(marketingAdminService.patchStatus(RecordType.PROMOTION_DISCOUNT_ACTIVITY, activityId, request));
    }

    @PostMapping("/{activityId}/publish-check")
    @Operation(summary = "促销折扣活动发布检查")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-publish-check")
    public ApiResponse<Map<String, Object>> publishCheck(@PathVariable String activityId) {
        MarketingAdminRecords.MarketingRecord activity = marketingAdminService.detail(RecordType.PROMOTION_DISCOUNT_ACTIVITY, activityId);
        List<String> blockers = new ArrayList<>();
        if (!StringUtils.hasText(text(activity.get("activityName")))) {
            blockers.add("activityName 不能为空");
        }
        String promotionType = promotionType(activity);
        if (!Set.of("ORDER_THRESHOLD_REDUCTION", "ORDER_DISCOUNT", "MEMBER_LEVEL_DISCOUNT").contains(promotionType)) {
            blockers.add("promotionType 不合法");
        }
        if (scenes(activity).isEmpty()) {
            blockers.add("scenes 不能为空");
        }
        OffsetDateTime startAt = parseTime(firstText(text(activity.get("startAt")), text(activity.get("effectiveAt"))));
        OffsetDateTime endAt = parseTime(firstText(text(activity.get("endAt")), text(activity.get("expiredAt"))));
        if (startAt == null || endAt == null) {
            blockers.add("活动时间不能为空");
        } else if (!endAt.isAfter(startAt)) {
            blockers.add("活动结束时间必须晚于开始时间");
        }
        if ("MEMBER_LEVEL_DISCOUNT".equals(promotionType)) {
            appendMemberLevelRuleBlockers(activity, blockers);
        } else {
            appendOrderRuleBlockers(activity, promotionType, blockers);
        }
        if ("targeted".equals(text(activity.get("targetMode"))) && stringList(activity.get("targetIds")).isEmpty()) {
            blockers.add("定向活动 targetIds 不能为空");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activityId", activityId);
        result.put("passed", blockers.isEmpty());
        result.put("blockers", blockers);
        result.put("warnings", List.of());
        return ApiResponse.ok(result);
    }

    @PostMapping("/{activityId}/quote-preview")
    @Operation(summary = "促销折扣活动试算预览")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-quote-preview")
    public ApiResponse<Map<String, Object>> quotePreview(
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        MarketingAdminRecords.MarketingRecord activity = marketingAdminService.detail(RecordType.PROMOTION_DISCOUNT_ACTIVITY, activityId);
        Map<String, Object> request = payload == null ? Map.of() : payload;
        long orderAmountCent = orderAmountCent(request);
        long discountAmountCent = previewDiscountAmount(activity, request, orderAmountCent);
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("activityId", activityId);
        line.put("activityName", activity.get("activityName"));
        line.put("promotionType", promotionType(activity));
        line.put("discountAmountCent", discountAmountCent);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("quoteId", "preview_" + UUID.randomUUID().toString().replace("-", ""));
        result.put("activityId", activityId);
        result.put("sceneType", firstText(text(request.get("sceneType")), firstText(scenes(activity).toArray(new String[0]))));
        result.put("orderAmountCent", orderAmountCent);
        result.put("discountAmountCent", discountAmountCent);
        result.put("payableAmountCent", Math.max(0L, orderAmountCent - discountAmountCent));
        result.put("discountLines", discountAmountCent > 0 ? List.of(line) : List.of());
        result.put("warnings", discountAmountCent > 0 ? List.of() : List.of("当前试算金额或会员等级未命中活动规则"));
        return ApiResponse.ok(result);
    }

    @GetMapping("/{activityId}/effects")
    @Operation(summary = "查询促销折扣活动效果统计")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-effects")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> effects(@PathVariable String activityId) {
        MarketingAdminRecords.MarketingRecord activity = marketingAdminService.detail(RecordType.PROMOTION_DISCOUNT_ACTIVITY, activityId);
        Map<String, Object> view = new LinkedHashMap<>(stringMap(activity.get("effectSummary")));
        view.put("activityId", activityId);
        view.putIfAbsent("quoteCount", 0);
        view.putIfAbsent("usedCount", 0);
        view.putIfAbsent("discountAmountCent", 0);
        view.putIfAbsent("orderAmountCent", 0);
        view.putIfAbsent("conversionOrderCount", view.get("usedCount"));
        return ApiResponse.ok(new MarketingAdminRecords.MarketingRecord(view));
    }

    @GetMapping("/{activityId}/operation-logs")
    @Operation(summary = "查询促销折扣活动操作日志")
    @RateLimited(resource = "admin-config-http-activity-center-promotion-discount-operation-logs")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> operationLogs(
            @PathVariable String activityId,
            @RequestParam Map<String, String> query
    ) {
        MarketingAdminRecords.MarketingRecord activity = marketingAdminService.detail(RecordType.PROMOTION_DISCOUNT_ACTIVITY, activityId);
        List<Object> rawLogs = objectList(firstNonNull(activity.get("operationRecords"), activity.get("auditRecords")));
        int page = Math.max(1, intValue(query == null ? null : query.get("page"), intValue(query == null ? null : query.get("current"), 1)));
        int pageSize = Math.min(200, Math.max(1, intValue(query == null ? null : query.get("pageSize"), intValue(query == null ? null : query.get("size"), 20))));
        int from = Math.min(rawLogs.size(), (page - 1) * pageSize);
        int to = Math.min(rawLogs.size(), from + pageSize);
        List<MarketingAdminRecords.MarketingRecord> records = rawLogs.subList(from, to)
                .stream()
                .map(item -> new MarketingAdminRecords.MarketingRecord(stringMap(item)))
                .toList();
        return ApiResponse.ok(new PageResult<>(rawLogs.size(), records));
    }

    private void assertEditable(Map<String, Object> activity) {
        String status = firstText(text(activity.get("activityStatus")), text(activity.get("publishStatus")), "draft");
        if (!Set.of("draft", "paused").contains(status)) {
            throw new BizException("ADMIN_PROMOTION_DISCOUNT_UPDATE_NOT_ALLOWED", "仅草稿或已暂停活动允许编辑");
        }
    }

    private void appendOrderRuleBlockers(Map<String, Object> activity, String promotionType, List<String> blockers) {
        List<Map<String, Object>> rules = rules(activity);
        if (rules.isEmpty()) {
            blockers.add("rules 不能为空");
            return;
        }
        for (Map<String, Object> rule : rules) {
            long threshold = Math.max(0L, longValue(firstNonNull(rule.get("thresholdAmountCent"), activity.get("thresholdAmountCent")), 0L));
            if ("ORDER_THRESHOLD_REDUCTION".equals(promotionType)) {
                long discount = longValue(firstNonNull(rule.get("discountAmountCent"), activity.get("discountAmountCent")), 0L);
                if (threshold <= 0 || discount <= 0 || discount >= threshold) {
                    blockers.add("满减规则必须满足 thresholdAmountCent > discountAmountCent > 0");
                }
            } else {
                BigDecimal percent = discountPercent(firstNonNull(rule.get("discountPercent"), activity.get("discountPercent")));
                if (percent == null || percent.compareTo(BigDecimal.ZERO) <= 0 || percent.compareTo(BigDecimal.valueOf(100)) >= 0) {
                    blockers.add("折扣规则 discountPercent 必须大于 0 且小于 100");
                }
            }
        }
    }

    private void appendMemberLevelRuleBlockers(Map<String, Object> activity, List<String> blockers) {
        List<Map<String, Object>> rules = memberLevelRules(activity);
        if (rules.isEmpty()) {
            blockers.add("memberLevelRules 不能为空");
            return;
        }
        Set<String> levelCodes = new LinkedHashSet<>();
        for (Map<String, Object> rule : rules) {
            String levelCode = firstText(text(rule.get("memberLevel")), text(rule.get("levelCode")), text(rule.get("memberLevelCode")));
            if (!StringUtils.hasText(levelCode)) {
                blockers.add("memberLevelRules[].memberLevel 不能为空");
            } else if (!levelCodes.add(levelCode.trim().toUpperCase(Locale.ROOT))) {
                blockers.add("memberLevelRules 会员等级不能重复");
            }
            BigDecimal percent = discountPercent(rule.get("discountPercent"));
            if (percent == null || percent.compareTo(BigDecimal.ZERO) <= 0 || percent.compareTo(BigDecimal.valueOf(100)) >= 0) {
                blockers.add("memberLevelRules[].discountPercent 必须大于 0 且小于 100");
            }
        }
    }

    private long previewDiscountAmount(Map<String, Object> activity, Map<String, Object> request, long orderAmountCent) {
        String type = promotionType(activity);
        if ("MEMBER_LEVEL_DISCOUNT".equals(type)) {
            String memberLevel = firstText(text(request.get("memberLevel")), text(request.get("levelCode")));
            for (Map<String, Object> rule : memberLevelRules(activity)) {
                String ruleLevel = firstText(text(rule.get("memberLevel")), text(rule.get("levelCode")), text(rule.get("memberLevelCode")));
                if (StringUtils.hasText(memberLevel) && memberLevel.equalsIgnoreCase(ruleLevel)) {
                    return percentDiscount(orderAmountCent, discountPercent(rule.get("discountPercent")), longValue(rule.get("maxDiscountCent"), 0L));
                }
            }
            return 0L;
        }
        for (Map<String, Object> rule : rules(activity)) {
            long threshold = Math.max(0L, longValue(firstNonNull(rule.get("thresholdAmountCent"), activity.get("thresholdAmountCent")), 0L));
            if (orderAmountCent < threshold) {
                continue;
            }
            if ("ORDER_THRESHOLD_REDUCTION".equals(type)) {
                return Math.min(orderAmountCent, longValue(firstNonNull(rule.get("discountAmountCent"), activity.get("discountAmountCent")), 0L));
            }
            return percentDiscount(orderAmountCent, discountPercent(firstNonNull(rule.get("discountPercent"), activity.get("discountPercent"))), longValue(firstNonNull(rule.get("maxDiscountCent"), activity.get("maxDiscountCent")), 0L));
        }
        return 0L;
    }

    private long percentDiscount(long amountCent, BigDecimal percent, long maxDiscountCent) {
        if (percent == null || percent.compareTo(BigDecimal.ZERO) <= 0 || percent.compareTo(BigDecimal.valueOf(100)) >= 0) {
            return 0L;
        }
        long discount = BigDecimal.valueOf(amountCent)
                .multiply(BigDecimal.valueOf(100).subtract(percent))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .longValue();
        return maxDiscountCent > 0 ? Math.min(discount, maxDiscountCent) : discount;
    }

    private String normalizedOperation(Map<String, Object> payload) {
        String operation = firstText(
                text(payload == null ? null : payload.get("operationType")),
                text(payload == null ? null : payload.get("operation")),
                text(payload == null ? null : payload.get("action"))
        );
        if (!StringUtils.hasText(operation)) {
            return null;
        }
        return switch (operation.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "")) {
            case "publish" -> "publish";
            case "pause" -> "pause";
            case "resume" -> "resume";
            case "end" -> "end";
            case "copy" -> "copy";
            default -> operation;
        };
    }

    private String promotionType(Map<String, Object> activity) {
        String type = firstText(text(activity.get("promotionType")), "ORDER_THRESHOLD_REDUCTION").trim().toUpperCase(Locale.ROOT);
        return switch (type) {
            case "ORDER_THRESHOLD", "THRESHOLD_REDUCTION", "FULL_REDUCTION", "FULL_MINUS" -> "ORDER_THRESHOLD_REDUCTION";
            case "ORDER_PERCENT", "ORDER_PERCENT_DISCOUNT", "DISCOUNT" -> "ORDER_DISCOUNT";
            case "MEMBER_DISCOUNT", "MEMBER_LEVEL", "MEMBER_LEVEL_PERCENT" -> "MEMBER_LEVEL_DISCOUNT";
            default -> type;
        };
    }

    private List<String> scenes(Map<String, Object> activity) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String scene : stringList(firstNonNull(activity.get("scenes"), activity.get("sceneTypes"), activity.get("applicableScenes")))) {
            String normalized = scene.trim().toUpperCase(Locale.ROOT);
            if ("HOTEL_ROOM".equals(normalized)) {
                normalized = "HOTEL";
            }
            if (SUPPORTED_SCENES.contains(normalized)) {
                values.add(normalized);
            }
        }
        String sceneType = text(activity.get("sceneType"));
        if (StringUtils.hasText(sceneType) && SUPPORTED_SCENES.contains(sceneType.trim().toUpperCase(Locale.ROOT))) {
            values.add(sceneType.trim().toUpperCase(Locale.ROOT));
        }
        return new ArrayList<>(values);
    }

    private List<Map<String, Object>> rules(Map<String, Object> activity) {
        List<Map<String, Object>> values = mapList(activity.get("rules"));
        if (!values.isEmpty()) {
            return values;
        }
        Map<String, Object> singleRule = new LinkedHashMap<>();
        copyIfPresent(singleRule, activity, "thresholdAmountCent", "discountAmountCent", "discountPercent", "maxDiscountCent");
        return singleRule.isEmpty() ? List.of() : List.of(singleRule);
    }

    private List<Map<String, Object>> memberLevelRules(Map<String, Object> activity) {
        return mapList(activity.get("memberLevelRules"));
    }

    private List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> values = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                values.add(stringMap(map));
            }
        }
        return values;
    }

    private void copyIfPresent(Map<String, Object> target, Map<String, Object> source, String... keys) {
        for (String key : keys) {
            Object value = source.get(key);
            if (value != null) {
                target.put(key, value);
            }
        }
    }

    private long orderAmountCent(Map<String, Object> payload) {
        long amount = longValue(firstNonNull(payload.get("orderAmountCent"), payload.get("itemAmountCent"), payload.get("amountCent")), -1L);
        if (amount >= 0) {
            return amount;
        }
        long total = 0L;
        for (Object item : objectList(payload.get("items"))) {
            Map<String, Object> map = stringMap(item);
            long lineAmount = longValue(map.get("amountCent"), -1L);
            if (lineAmount >= 0) {
                total += lineAmount;
            } else {
                total += Math.max(0L, longValue(map.get("priceCent"), 0L)) * Math.max(1, intValue(map.get("quantity"), 1));
            }
        }
        return total;
    }

    private BigDecimal discountPercent(Object value) {
        BigDecimal parsed = decimalValue(value);
        if (parsed == null) {
            return null;
        }
        if (parsed.compareTo(BigDecimal.ONE) <= 0) {
            parsed = parsed.multiply(BigDecimal.valueOf(100));
        } else if (parsed.compareTo(BigDecimal.TEN) <= 0) {
            parsed = parsed.multiply(BigDecimal.TEN);
        }
        return parsed.setScale(2, RoundingMode.HALF_UP);
    }

    private OffsetDateTime parseTime(String value) {
        String text = trimToNull(value);
        if (text == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(text, API_SECOND_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(text, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private List<String> blockers(Object value) {
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(String::valueOf).toList();
        }
        return List.of(String.valueOf(value));
    }

    private List<String> stringList(Object value) {
        if (value instanceof Collection<?> collection) {
            return collection.stream()
                    .map(item -> item == null ? null : String.valueOf(item).trim())
                    .filter(StringUtils::hasText)
                    .toList();
        }
        String text = trimToNull(value == null ? null : String.valueOf(value));
        return text == null ? List.of() : List.of(text);
    }

    private List<Object> objectList(Object value) {
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        return List.of();
    }

    private Map<String, Object> stringMap(Object value) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (!(value instanceof Map<?, ?> map)) {
            return result;
        }
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() != null) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return result;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private long longValue(Object value, long defaultValue) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private int intValue(Object value, int defaultValue) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private BigDecimal decimalValue(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return new BigDecimal(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
