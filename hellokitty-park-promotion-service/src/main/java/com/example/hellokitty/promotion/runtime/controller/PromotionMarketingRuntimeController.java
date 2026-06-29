package com.example.hellokitty.promotion.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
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
