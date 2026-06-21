package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository.RecordType;
import com.example.hellokitty.adminconfig.service.MarketingAdminService;
import com.example.hellokitty.common.api.ApiResponse;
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
import java.util.Map;

/**
 * 小程序可读取的营销配置，只暴露运行态必要字段。
 */
@Tag(name = "小程序营销配置接口", description = "小程序领券活动等运行态配置")
@RestController
@RequestMapping("/api/admin-config/mini-program/marketing")
public class InternalMiniProgramMarketingController {

    private final MarketingAdminService marketingAdminService;

    public InternalMiniProgramMarketingController(MarketingAdminService marketingAdminService) {
        this.marketingAdminService = marketingAdminService;
    }

    @GetMapping("/claim-activities/{activityId}")
    @Operation(summary = "查询小程序可领取活动", description = "返回活动礼品、活动状态和是否处于可领取时间窗。")
    public ApiResponse<Map<String, Object>> claimActivity(@PathVariable String activityId) {
        MarketingAdminRecords.MarketingRecord record = marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, activityId);
        Map<String, Object> view = miniProgramActivityView(record);
        view.put("claimable", claimable(view));
        return ApiResponse.ok(view);
    }

    @GetMapping("/new-user-gift")
    @Operation(summary = "查询当前会员待展示新人礼", description = "BFF 内部按会员编号读取当前待展示弹窗，只返回运行态字段。")
    public ApiResponse<Map<String, Object>> currentNewUserGift(@RequestParam String memberNo) {
        return ApiResponse.ok(marketingAdminService.currentNewUserGift(memberNo));
    }

    @PostMapping("/new-user-gift/trigger")
    @Operation(summary = "触发新人注册礼发放", description = "BFF 在手机号授权成功后按会员编号触发新人礼；命中已发放待展示记录时直接回当前记录。")
    public ApiResponse<Map<String, Object>> triggerNewUserGift(
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.triggerNewUserGift(payload == null ? Map.of() : payload));
    }

    @PostMapping("/new-user-gift/{activityId}/confirm")
    @Operation(summary = "确认或关闭新人礼弹窗", description = "BFF 内部回写弹窗 shown/confirmed/closed 状态。")
    public ApiResponse<Map<String, Object>> confirmNewUserGift(
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        return ApiResponse.ok(marketingAdminService.confirmNewUserGift(activityId, payload == null ? Map.of() : payload));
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

    private String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }
}
