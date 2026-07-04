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

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 活动中心免费领券管理接口。
 */
@Tag(name = "后台活动中心免费领券")
@RestController
@RequestMapping("/api/admin-config/activity-center/free-claim-activities")
public class FreeClaimActivityCenterController {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter API_SECOND_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MarketingAdminService marketingAdminService;

    public FreeClaimActivityCenterController(MarketingAdminService marketingAdminService) {
        this.marketingAdminService = marketingAdminService;
    }

    @GetMapping
    @Operation(summary = "分页查询免费领券活动")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-list")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> list(@RequestParam Map<String, String> query) {
        return ApiResponse.ok(marketingAdminService.list(RecordType.CLAIM_ACTIVITY, normalizeListQuery(query)));
    }

    @GetMapping("/{activityId}")
    @Operation(summary = "查询免费领券活动详情")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-detail")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> detail(@PathVariable String activityId) {
        return ApiResponse.ok(marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, activityId));
    }

    @PostMapping
    @Operation(summary = "新增免费领券活动草稿")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-create")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> create(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.create(RecordType.CLAIM_ACTIVITY, normalizeFreeClaimPayload(payload)));
    }

    @PutMapping("/{activityId}")
    @Operation(summary = "编辑免费领券活动")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-update")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> update(
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        MarketingAdminRecords.MarketingRecord current = marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, activityId);
        assertEditable(current);
        return ApiResponse.ok(marketingAdminService.update(RecordType.CLAIM_ACTIVITY, activityId, normalizeFreeClaimPayload(payload)));
    }

    @PatchMapping("/{activityId}/operation")
    @Operation(summary = "操作免费领券活动")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-operation")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> operate(
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        String operationType = text(payload == null ? null : payload.get("operationType"));
        if ("publish".equals(operationType) || "resume".equals(operationType)) {
            Map<String, Object> check = publishCheck(activityId).data();
            if (!Boolean.TRUE.equals(check.get("passed"))) {
                throw new BizException(
                        "ADMIN_ACTIVITY_CENTER_FREE_CLAIM_PUBLISH_CHECK_FAILED",
                        "活动暂不能发布：" + String.join("；", blockers(check.get("blockers")))
                );
            }
        }
        return ApiResponse.ok(marketingAdminService.patchStatus(RecordType.CLAIM_ACTIVITY, activityId, payload == null ? Map.of() : payload));
    }

    @GetMapping("/{activityId}/records")
    @Operation(summary = "查询免费领券活动领取记录")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-records")
    public ApiResponse<PageResult<MarketingAdminRecords.MarketingRecord>> records(
            @PathVariable String activityId,
            @RequestParam Map<String, String> query
    ) {
        marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, activityId);
        Map<String, String> next = new LinkedHashMap<>(query == null ? Map.of() : query);
        next.put("activityId", activityId);
        return ApiResponse.ok(marketingAdminService.couponInstances(next));
    }

    @GetMapping("/{activityId}/effects")
    @Operation(summary = "查询免费领券活动效果统计")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-effects")
    public ApiResponse<MarketingAdminRecords.MarketingRecord> effects(@PathVariable String activityId) {
        marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, activityId);
        MarketingAdminRecords.MarketingRecord statistics = marketingAdminService.couponInstanceStatistics(Map.of("activityId", activityId));
        Map<String, Object> view = new LinkedHashMap<>(statistics);
        view.put("activityId", activityId);
        view.putIfAbsent("claimedCount", view.getOrDefault("totalCount", 0));
        view.putIfAbsent("usedCount", view.getOrDefault("usedCount", 0));
        view.putIfAbsent("conversionOrderCount", 0);
        view.putIfAbsent("conversionAmount", 0);
        return ApiResponse.ok(new MarketingAdminRecords.MarketingRecord(view));
    }

    @PostMapping("/{activityId}/publish-check")
    @Operation(summary = "免费领券活动发布检查")
    @RateLimited(resource = "admin-config-http-activity-center-free-claim-publish-check")
    public ApiResponse<Map<String, Object>> publishCheck(@PathVariable String activityId) {
        MarketingAdminRecords.MarketingRecord activity = marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, activityId);
        List<String> blockers = new ArrayList<>();
        if (!StringUtils.hasText(text(activity.get("activityName")))) {
            blockers.add("activityName 不能为空");
        }
        String activityStartAtText = text(activity.get("startAt"));
        String activityEndAtText = text(activity.get("endAt"));
        OffsetDateTime activityStartAt = parseTime(activityStartAtText);
        OffsetDateTime activityEndAt = parseTime(activityEndAtText);
        if (!StringUtils.hasText(activityStartAtText) || !StringUtils.hasText(activityEndAtText)) {
            blockers.add("活动时间不能为空");
        } else if (activityStartAt == null || activityEndAt == null) {
            blockers.add("活动时间格式不合法");
        } else if (activityEndAt.isBefore(activityStartAt)) {
            blockers.add("活动结束时间不能早于开始时间");
        }
        Object giftItems = activity.get("giftItems");
        if (!(giftItems instanceof List<?> items) || items.isEmpty()) {
            blockers.add("giftItems 不能为空");
        } else {
            appendGiftTemplateBlockers(items, blockers, activityStartAt, activityEndAt);
        }
        if (!StringUtils.hasText(text(activity.get("pagePath")))) {
            blockers.add("小程序活动入口未生成");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activityId", activityId);
        result.put("passed", blockers.isEmpty());
        result.put("blockers", blockers);
        result.put("warnings", List.of());
        return ApiResponse.ok(result);
    }

    private void appendGiftTemplateBlockers(
            List<?> items,
            List<String> blockers,
            OffsetDateTime activityStartAt,
            OffsetDateTime activityEndAt
    ) {
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> map)) {
                blockers.add("giftItems 不合法");
                continue;
            }
            Map<String, Object> giftItem = stringMap(map);
            if (!"coupon".equals(text(giftItem.get("giftType")))) {
                continue;
            }
            String batchId = firstText(
                    text(giftItem.get("issueBatchId")),
                    text(giftItem.get("batchId")),
                    text(giftItem.get("giftObjectId"))
            );
            if (!StringUtils.hasText(batchId)) {
                blockers.add("giftItems[].issueBatchId/batchId/giftObjectId 不能为空");
                continue;
            }
            MarketingAdminRecords.MarketingRecord batch;
            try {
                batch = marketingAdminService.detail(RecordType.COUPON_BATCH, batchId);
            } catch (BizException exception) {
                blockers.add("发券批次 " + batchId + " 不存在或不可用");
                continue;
            }
            if (!couponBatchEnabled(batch)) {
                blockers.add("发券批次 " + batchId + " 未启用或未上架");
            }
            Integer batchRemainingStock = remainingStock(batch);
            if (batchRemainingStock != null && batchRemainingStock <= 0) {
                blockers.add("发券批次 " + batchId + " 库存不足");
            }
            if (!couponBatchInIssueWindow(batch, activityStartAt, activityEndAt)) {
                blockers.add("发券批次 " + batchId + " 不在可发放时间窗");
            }
            if (!couponBatchSupportsMiniProgram(batch)) {
                blockers.add("发券批次 " + batchId + " 未开放小程序渠道");
            }
            String templateNo = firstText(
                    text(batch.get("templateId")),
                    text(batch.get("couponTemplateId")),
                    text(batch.get("templateNo"))
            );
            if (!StringUtils.hasText(templateNo)) {
                blockers.add("发券批次 " + batchId + " 未绑定券模板");
                continue;
            }
            String requestTemplateNo = firstText(text(giftItem.get("couponTemplateId")), text(giftItem.get("templateNo")));
            if (StringUtils.hasText(requestTemplateNo) && !requestTemplateNo.equals(templateNo)) {
                blockers.add("发券批次 " + batchId + " 绑定券模板 " + templateNo + " 与请求券模板 " + requestTemplateNo + " 不一致");
                continue;
            }
            MarketingAdminRecords.MarketingRecord template;
            try {
                template = marketingAdminService.detail(RecordType.COUPON_TEMPLATE, templateNo);
            } catch (BizException exception) {
                blockers.add("优惠券模板 " + templateNo + " 不存在或不可用");
                continue;
            }
            if (!couponTemplateEnabled(template)) {
                blockers.add("优惠券模板 " + templateNo + " 未启用或未上架");
            }
            Integer remainingStock = remainingTemplateStock(template);
            if (remainingStock != null && remainingStock <= 0) {
                blockers.add("优惠券模板 " + templateNo + " 库存不足");
            }
            if (!couponTemplateInIssueWindow(template, activityStartAt, activityEndAt)) {
                blockers.add("优惠券模板 " + templateNo + " 不在可领取时间窗");
            }
        }
    }

    private List<String> blockers(Object value) {
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(String::valueOf).toList();
        }
        return List.of(String.valueOf(value));
    }

    private boolean couponBatchEnabled(Map<String, Object> batch) {
        String status = firstText(
                text(batch.get("batchStatus")),
                text(batch.get("status")),
                text(batch.get("publishStatus")),
                text(batch.get("approveStatus"))
        );
        if (!StringUtils.hasText(status)) {
            return true;
        }
        String normalized = status.trim().toLowerCase(Locale.ROOT);
        return List.of(
                "enabled", "enable", "published", "active", "normal", "approved", "running", "pending",
                "scheduled", "on_sale", "onsale", "正常", "启用", "上架", "已审批", "运行中", "待开始", "待生效", "排期中"
        ).contains(normalized);
    }

    private Integer remainingStock(Map<String, Object> payload) {
        Integer remainingStock = intOrNull(firstText(
                text(payload.get("remainingStock")),
                text(payload.get("availableStock")),
                text(payload.get("stock"))
        ));
        if (remainingStock != null) {
            return remainingStock;
        }
        Integer totalStock = intOrNull(firstText(text(payload.get("totalStock")), text(payload.get("giftTotalCount"))));
        if (totalStock == null) {
            return null;
        }
        Integer issuedStock = intOrNull(firstText(
                text(payload.get("issuedStock")),
                text(payload.get("stockOccupyCount")),
                text(payload.get("claimedCount"))
        ));
        return Math.max(0, totalStock - (issuedStock == null ? 0 : issuedStock));
    }

    private boolean couponBatchInIssueWindow(
            Map<String, Object> batch,
            OffsetDateTime activityStartAt,
            OffsetDateTime activityEndAt
    ) {
        OffsetDateTime issueStartAt = parseTime(firstText(
                text(batch.get("issueStartAt")),
                text(batch.get("claimStartAt")),
                text(batch.get("receiveStartAt")),
                text(batch.get("startAt"))
        ));
        OffsetDateTime issueEndAt = parseTime(firstText(
                text(batch.get("issueEndAt")),
                text(batch.get("claimEndAt")),
                text(batch.get("receiveEndAt")),
                text(batch.get("endAt"))
        ));
        return issueWindowOverlapsActivity(issueStartAt, issueEndAt, activityStartAt, activityEndAt);
    }

    private boolean couponBatchSupportsMiniProgram(Map<String, Object> batch) {
        Object value = firstNonNull(batch.get("channels"), batch.get("channel"), batch.get("availableChannels"));
        if (value == null) {
            return true;
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(String::valueOf).anyMatch(this::miniProgramChannel);
        }
        return miniProgramChannel(String.valueOf(value));
    }

    private boolean miniProgramChannel(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return normalized.contains("miniprogram")
                || normalized.contains("wechat")
                || normalized.contains("mp")
                || value.contains("小程序");
    }

    private boolean couponTemplateEnabled(Map<String, Object> template) {
        String status = firstText(
                text(template.get("status")),
                text(template.get("templateStatus")),
                text(template.get("publishStatus"))
        );
        if (!StringUtils.hasText(status)) {
            return true;
        }
        String normalized = status.trim().toLowerCase(Locale.ROOT);
        return List.of("enabled", "enable", "published", "active", "normal", "正常", "启用", "上架").contains(normalized);
    }

    private Integer remainingTemplateStock(Map<String, Object> template) {
        return remainingStock(template);
    }

    private boolean couponTemplateInIssueWindow(
            Map<String, Object> template,
            OffsetDateTime activityStartAt,
            OffsetDateTime activityEndAt
    ) {
        OffsetDateTime issueStartAt = parseTime(firstText(
                text(template.get("issueStartAt")),
                text(template.get("claimStartAt")),
                text(template.get("receiveStartAt"))
        ));
        OffsetDateTime issueEndAt = parseTime(firstText(
                text(template.get("issueEndAt")),
                text(template.get("claimEndAt")),
                text(template.get("receiveEndAt"))
        ));
        return issueWindowOverlapsActivity(issueStartAt, issueEndAt, activityStartAt, activityEndAt);
    }

    private boolean issueWindowOverlapsActivity(
            OffsetDateTime issueStartAt,
            OffsetDateTime issueEndAt,
            OffsetDateTime activityStartAt,
            OffsetDateTime activityEndAt
    ) {
        if (activityStartAt == null || activityEndAt == null) {
            return true;
        }
        return (issueStartAt == null || !activityEndAt.isBefore(issueStartAt))
                && (issueEndAt == null || !issueEndAt.isBefore(activityStartAt));
    }

    private Map<String, Object> stringMap(Map<?, ?> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }

    private Integer intOrNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private OffsetDateTime parseTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        try {
            return OffsetDateTime.parse(normalized);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(normalized, API_SECOND_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
            } catch (DateTimeParseException ignoredSecond) {
                try {
                    return LocalDateTime.parse(normalized, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
                } catch (DateTimeParseException ignoredThird) {
                    return null;
                }
            }
        }
    }

    private Map<String, String> normalizeListQuery(Map<String, String> query) {
        Map<String, String> next = new LinkedHashMap<>(query == null ? Map.of() : query);
        String activityName = text(next.get("activityName"));
        if (StringUtils.hasText(activityName) && !StringUtils.hasText(next.get("keyword"))) {
            next.put("keyword", activityName);
        }
        return next;
    }

    private Map<String, Object> normalizeFreeClaimPayload(Map<String, Object> payload) {
        Map<String, Object> next = new LinkedHashMap<>(payload == null ? Map.of() : payload);
        next.putIfAbsent("activityType", "couponCenter");
        next.putIfAbsent("placement", "couponCenter");
        next.put("displayTab", normalizeCouponCenterDisplayTab(text(next.get("displayTab"))));
        next.putIfAbsent("claimMethod", "manualClaim");
        next.putIfAbsent("eligibilityType", "all");
        next.putIfAbsent("participateLimitType", "unlimited");
        next.putIfAbsent("giftJoinType", "wholeActivity");
        next.putIfAbsent("giftSendType", "all");
        next.putIfAbsent("memberScope", "all");
        next.putIfAbsent("sortOrder", 1);
        Object visibleStartAt = next.get("visibleStartAt");
        if (visibleStartAt == null && next.get("startAt") != null) {
            next.put("visibleStartAt", next.get("startAt"));
        }
        Object visibleEndAt = next.get("visibleEndAt");
        if (visibleEndAt == null && next.get("endAt") != null) {
            next.put("visibleEndAt", next.get("endAt"));
        }
        return next;
    }

    private String normalizeCouponCenterDisplayTab(String displayTab) {
        if ("recommend".equals(displayTab)) {
            return "memberOnly";
        }
        return firstText(displayTab, "memberOnly");
    }

    private void assertEditable(MarketingAdminRecords.MarketingRecord activity) {
        String status = text(activity.get("activityStatus"));
        if (!"draft".equals(status) && !"paused".equals(status)) {
            throw new BizException("ADMIN_ACTIVITY_CENTER_FREE_CLAIM_UPDATE_NOT_ALLOWED", "仅草稿或暂停状态允许编辑免费领券活动");
        }
    }

    private String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
