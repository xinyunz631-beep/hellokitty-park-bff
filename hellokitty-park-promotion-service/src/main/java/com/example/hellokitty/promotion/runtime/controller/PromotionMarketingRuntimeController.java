package com.example.hellokitty.promotion.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeRecords;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeRepository.RecordType;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小程序营销运行态接口。
 */
@Tag(name = "Promotion 小程序营销运行态接口")
@RestController
@RequestMapping("/api/promotion/runtime/mini-program/marketing")
public class PromotionMarketingRuntimeController {

    private final MarketingRuntimeService marketingRuntimeService;

    public PromotionMarketingRuntimeController(MarketingRuntimeService marketingRuntimeService) {
        this.marketingRuntimeService = marketingRuntimeService;
    }

    @GetMapping("/claim-activities")
    @Operation(summary = "查询小程序可领取活动列表", description = "按活动维度返回领券中心活动卡。")
    @RateLimited(resource = "promotion-runtime-http-mini-program-claim-activity-list")
    public ApiResponse<PageResult<Map<String, Object>>> claimActivities(@RequestParam Map<String, String> query) {
        Map<String, String> safeQuery = new LinkedHashMap<>(query == null ? Map.of() : query);
        safeQuery.putIfAbsent("publishStatus", "published");
        String userId = text(safeQuery.get("userId"));
        String placement = firstText(text(safeQuery.get("placement")), "couponCenter");
        String displayTab = firstText(text(safeQuery.get("displayTab")), "recommend");
        PageResult<MarketingRuntimeRecords.MarketingRecord> records = marketingRuntimeService.list(RecordType.CLAIM_ACTIVITY, safeQuery);
        List<Map<String, Object>> list = records.list()
                .stream()
                .map(record -> miniProgramActivityView(record, userId))
                .filter(view -> placement.equals(firstText(text(view.get("placement")), "couponCenter")))
                .filter(view -> displayTab.equals(firstText(text(view.get("displayTab")), "recommend")))
                .toList();
        return ApiResponse.ok(new PageResult<>(list.size(), list, records.page(), records.pageSize()));
    }

    @GetMapping("/claim-activities/{activityId}")
    @Operation(summary = "查询小程序可领取活动", description = "返回活动礼品、活动状态和是否处于可领取时间窗。")
    @RateLimited(resource = "promotion-runtime-http-mini-program-claim-activity")
    public ApiResponse<Map<String, Object>> claimActivity(
            @PathVariable String activityId,
            @RequestParam(required = false) String userId
    ) {
        MarketingRuntimeRecords.MarketingRecord record = marketingRuntimeService.detail(RecordType.CLAIM_ACTIVITY, activityId);
        Map<String, Object> view = miniProgramActivityView(record, userId);
        return ApiResponse.ok(view);
    }

    @GetMapping("/claim-activities/{activityId}/member-records")
    @Operation(summary = "查询当前会员活动领取记录", description = "BFF 内部按登录态会员查询指定活动下的券实例。")
    @RateLimited(resource = "promotion-runtime-http-mini-program-claim-activity-member-records")
    public ApiResponse<PageResult<MarketingRuntimeRecords.MarketingRecord>> claimActivityMemberRecords(
            @PathVariable String activityId,
            @RequestParam String userId,
            @RequestParam Map<String, String> query
    ) {
        return ApiResponse.ok(marketingRuntimeService.claimActivityMemberRecords(activityId, userId, query));
    }

    @GetMapping("/new-user-gift")
    @Operation(summary = "查询当前会员待展示新人礼", description = "BFF 内部按会员编号读取当前待展示弹窗，只返回运行态字段。")
    @RateLimited(resource = "promotion-runtime-http-mini-program-new-user-gift-current")
    public ApiResponse<Map<String, Object>> currentNewUserGift(@RequestParam String memberNo) {
        return ApiResponse.ok(marketingRuntimeService.currentNewUserGift(memberNo));
    }

    @PostMapping("/new-user-gift/trigger")
    @Operation(summary = "触发新人注册礼发放", description = "BFF 在手机号授权成功后按会员编号触发新人礼；命中已发放待展示记录时直接回当前记录。")
    @RateLimited(resource = "promotion-runtime-http-mini-program-new-user-gift-trigger")
    public ApiResponse<Map<String, Object>> triggerNewUserGift(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingRuntimeService.triggerNewUserGift(payload == null ? Map.of() : payload));
    }

    @PostMapping("/new-user-gift/{activityId}/confirm")
    @Operation(summary = "确认或关闭新人礼弹窗", description = "BFF 内部回写弹窗 shown/confirmed/closed 状态。")
    @RateLimited(resource = "promotion-runtime-http-mini-program-new-user-gift-confirm")
    public ApiResponse<Map<String, Object>> confirmNewUserGift(
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingRuntimeService.confirmNewUserGift(activityId, payload == null ? Map.of() : payload));
    }

    private Map<String, Object> miniProgramActivityView(Map<String, Object> record) {
        Map<String, Object> view = new LinkedHashMap<>();
        copyIfPresent(view, record, "activityId");
        copyIfPresent(view, record, "activityCode");
        copyIfPresent(view, record, "activityName");
        copyIfPresent(view, record, "activityType");
        copyIfPresent(view, record, "placement");
        copyIfPresent(view, record, "displayTab");
        copyIfPresent(view, record, "claimMethod");
        copyIfPresent(view, record, "publishStatus");
        copyIfPresent(view, record, "activityStatus");
        copyIfPresent(view, record, "startAt");
        copyIfPresent(view, record, "endAt");
        copyIfPresent(view, record, "claimLimitPerMember");
        copyIfPresent(view, record, "claimedCount");
        copyIfPresent(view, record, "sortOrder");
        copyIfPresent(view, record, "entryStatus");
        copyIfPresent(view, record, "pagePath");
        copyIfPresent(view, record, "sharePath");
        copyIfPresent(view, record, "scene");
        copyIfPresent(view, record, "envVersion");
        copyIfPresent(view, record, "giftItems");
        return view;
    }

    private Map<String, Object> miniProgramActivityView(Map<String, Object> record, String userId) {
        Map<String, Object> view = miniProgramActivityView(record);
        boolean claimable = claimable(view);
        view.put("giftItems", giftItemViews(view, userId, claimable));
        int claimedByCurrentMember = StringUtils.hasText(text(userId))
                ? marketingRuntimeService.claimActivityMemberClaimedCount(text(view.get("activityId")), userId)
                : 0;
        int claimLimitPerMember = intValue(view.get("claimLimitPerMember"), 0);
        boolean withinLimit = claimLimitPerMember <= 0 || claimedByCurrentMember < claimLimitPerMember;
        view.put("claimable", claimable);
        view.put("claimedByCurrentMember", claimedByCurrentMember);
        view.put("canClaim", claimable && withinLimit);
        if (!claimable) {
            view.put("cannotClaimReason", "活动当前不可领取");
        } else if (!withinLimit) {
            view.put("cannotClaimReason", "已达到领取上限");
        } else {
            view.remove("cannotClaimReason");
        }
        return view;
    }

    private List<Map<String, Object>> giftItemViews(Map<String, Object> activity, String userId, boolean activityClaimable) {
        Object rawGiftItems = activity.get("giftItems");
        if (!(rawGiftItems instanceof List<?> items)) {
            return List.of();
        }
        return items.stream()
                .filter(Map.class::isInstance)
                .map(this::objectMap)
                .map(item -> decorateGiftItem(activity, item, userId, activityClaimable))
                .toList();
    }

    private Map<String, Object> decorateGiftItem(
            Map<String, Object> activity,
            Map<String, Object> item,
            String userId,
            boolean activityClaimable
    ) {
        Map<String, Object> view = new LinkedHashMap<>(item);
        String batchId = giftBatchId(view);
        Map<String, Object> batch = couponBatch(batchId);
        String templateNo = giftTemplateNo(view, batch);
        if (StringUtils.hasText(batchId)) {
            view.putIfAbsent("batchId", batchId);
            view.putIfAbsent("issueBatchId", batchId);
        }
        if (StringUtils.hasText(templateNo)) {
            view.put("templateNo", templateNo);
            view.put("couponTemplateId", templateNo);
        }
        view.putIfAbsent("giftId", firstText(text(view.get("giftId")), batchId, templateNo));
        String displayName = firstText(
                text(view.get("displayName")),
                text(view.get("couponName")),
                text(view.get("templateName")),
                text(view.get("giftObjectName")),
                text(view.get("giftName")),
                text(batch.get("couponName")),
                text(batch.get("templateName")),
                text(batch.get("batchName")),
                templateNo
        );
        if (StringUtils.hasText(displayName)) {
            view.put("displayName", displayName);
        }
        Integer remainingStock = remainingStock(view);
        if (remainingStock != null) {
            view.put("remainingStock", remainingStock);
        }
        int claimedByCurrentMember = giftClaimedByCurrentMember(
                text(activity.get("activityId")),
                userId,
                templateNo,
                view
        );
        view.put("claimedByCurrentMember", claimedByCurrentMember);
        boolean canClaim = activityClaimable
                && StringUtils.hasText(templateNo)
                && booleanValue(view.getOrDefault("canClaim", true))
                && claimedByCurrentMember <= 0
                && (remainingStock == null || remainingStock > 0);
        if (canClaim) {
            view.remove("cannotClaimReason");
        } else {
            view.put("cannotClaimReason", firstText(
                    text(view.get("cannotClaimReason")),
                    !activityClaimable ? text(activity.get("cannotClaimReason")) : null,
                    !StringUtils.hasText(templateNo) ? "优惠券模板缺失" : null,
                    claimedByCurrentMember > 0 ? "当前会员已领取" : null,
                    remainingStock != null && remainingStock <= 0 ? "礼品库存不足" : null,
                    "当前礼品不可领取"
            ));
        }
        view.put("canClaim", canClaim);
        return view;
    }

    private int giftClaimedByCurrentMember(String activityId, String userId, String templateNo, Map<String, Object> giftItem) {
        if (!StringUtils.hasText(text(userId)) || !StringUtils.hasText(activityId) || !StringUtils.hasText(templateNo)) {
            return intValue(giftItem.get("claimedByCurrentMember"), intValue(giftItem.get("currentMemberClaimedCount"), 0));
        }
        Map<String, String> query = new LinkedHashMap<>();
        query.put("couponTemplateId", templateNo);
        query.put("page", "1");
        query.put("pageSize", "1");
        return Math.toIntExact(Math.min(
                Integer.MAX_VALUE,
                marketingRuntimeService.claimActivityMemberRecords(activityId, userId, query).total()
        ));
    }

    private String giftTemplateNo(Map<String, Object> giftItem, Map<String, Object> batch) {
        String batchTemplateNo = firstText(
                text(batch.get("templateId")),
                text(batch.get("couponTemplateId")),
                text(batch.get("templateNo"))
        );
        if (StringUtils.hasText(batchTemplateNo)) {
            return batchTemplateNo;
        }
        String explicitTemplateNo = firstText(
                text(giftItem.get("templateNo")),
                text(giftItem.get("couponTemplateId")),
                text(giftItem.get("templateId"))
        );
        if (StringUtils.hasText(explicitTemplateNo)) {
            return explicitTemplateNo;
        }
        String giftObjectId = text(giftItem.get("giftObjectId"));
        if (StringUtils.hasText(text(giftItem.get("issueBatchId")))
                || StringUtils.hasText(text(giftItem.get("batchId")))
                || looksLikeBatchId(giftObjectId)) {
            return null;
        }
        return giftObjectId;
    }

    private String giftBatchId(Map<String, Object> giftItem) {
        String explicitBatchId = firstText(
                text(giftItem.get("issueBatchId")),
                text(giftItem.get("batchId"))
        );
        if (StringUtils.hasText(explicitBatchId)) {
            return explicitBatchId;
        }
        String giftObjectId = text(giftItem.get("giftObjectId"));
        return looksLikeBatchId(giftObjectId) ? giftObjectId : null;
    }

    private Map<String, Object> couponBatch(String batchId) {
        if (!StringUtils.hasText(batchId)) {
            return Map.of();
        }
        try {
            return objectMap(marketingRuntimeService.detail(RecordType.COUPON_BATCH, batchId));
        } catch (BizException exception) {
            return Map.of();
        }
    }

    private boolean looksLikeBatchId(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        return normalized.startsWith("batch_") || normalized.startsWith("coupon_batch_");
    }

    private Integer remainingStock(Map<String, Object> item) {
        String explicit = firstText(
                text(item.get("remainingStock")),
                text(item.get("availableStock"))
        );
        if (StringUtils.hasText(explicit)) {
            return intValue(explicit, 0);
        }
        int total = intValue(item.get("giftTotalCount"), -1);
        if (total < 0) {
            return null;
        }
        int used = Math.max(
                intValue(item.get("stockOccupyCount"), 0),
                Math.max(intValue(item.get("issuedCount"), 0), intValue(item.get("claimedCount"), 0))
        );
        return Math.max(0, total - used);
    }

    private Map<String, Object> objectMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, itemValue) -> result.put(String.valueOf(key), itemValue));
            return result;
        }
        return Map.of();
    }

    private boolean booleanValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return Boolean.parseBoolean(text(value));
    }

    private void copyIfPresent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    private boolean claimable(Map<String, Object> view) {
        String activityStatus = text(view.get("activityStatus"));
        String publishStatus = text(view.get("publishStatus"));
        if (!"running".equals(activityStatus) && !"published".equals(publishStatus)) {
            return false;
        }
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime startAt = parseTime(text(view.get("startAt")));
        OffsetDateTime endAt = parseTime(text(view.get("endAt")));
        return (startAt == null || !now.isBefore(startAt))
                && (endAt == null || now.isBefore(endAt));
    }

    private OffsetDateTime parseTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private int intValue(Object value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }
}
