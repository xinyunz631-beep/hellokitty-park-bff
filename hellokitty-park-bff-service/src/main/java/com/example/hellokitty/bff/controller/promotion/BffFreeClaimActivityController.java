package com.example.hellokitty.bff.controller.promotion;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 小程序活动中心免费领券 BFF。
 */
@Tag(name = "BFF 活动中心免费领券接口")
@RestController
@RequestMapping("/api/bff/activity-center/free-claim-activities")
public class BffFreeClaimActivityController {

    private static final Logger log = LoggerFactory.getLogger(BffFreeClaimActivityController.class);

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private static final Set<String> FRONTEND_IDENTITY_FIELDS = Set.of(
            "userId",
            "memberNo",
            "openId",
            "phone",
            "externalUserId"
    );

    private final PromotionClient promotionClient;

    private final ObjectMapper objectMapper;

    public BffFreeClaimActivityController(PromotionClient promotionClient, ObjectMapper objectMapper) {
        this.promotionClient = promotionClient;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    @Operation(summary = "查询免费领券活动列表", description = "按活动卡片返回当前会员领券中心可见活动。")
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false, defaultValue = "couponCenter") String placement,
            @RequestParam(required = false, defaultValue = "recommend") String displayTab,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return promotionResponse(
                () -> promotionClient.freeClaimActivities(user.externalUserId(), placement, displayTab, page, pageSize),
                "PROMOTION_CLAIM_ACTIVITY_UNAVAILABLE",
                "领券活动暂不可用"
        );
    }

    @GetMapping("/{activityId}")
    @Operation(summary = "查询免费领券活动详情", description = "返回活动详情和当前会员领取状态。")
    public ApiResponse<Map<String, Object>> detail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String activityId
    ) {
        return promotionResponse(
                () -> promotionClient.freeClaimActivity(activityId, user.externalUserId()),
                "PROMOTION_CLAIM_ACTIVITY_UNAVAILABLE",
                "领券活动暂不可用"
        );
    }

    @PostMapping("/{activityId}/claim")
    @Operation(summary = "领取免费领券活动礼品", description = "BFF 从登录态推导会员身份，不接受前端传会员标识。")
    public ApiResponse<Map<String, Object>> claim(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        Map<String, Object> body = request == null ? Map.of() : request;
        String idempotentKey = text(body.get("idempotentKey"));
        if (!StringUtils.hasText(idempotentKey)) {
            return ApiResponse.failure("PROMOTION_CLAIM_IDEMPOTENT_KEY_REQUIRED", "缺少领券幂等键");
        }
        ApiResponse<Map<String, Object>> activityResponse = promotionResponse(
                () -> promotionClient.freeClaimActivity(activityId, user.externalUserId()),
                "PROMOTION_CLAIM_ACTIVITY_UNAVAILABLE",
                "领券活动暂不可用"
        );
        if (activityResponse == null || !activityResponse.success() || activityResponse.data() == null) {
            return ApiResponse.failure(
                    activityResponse == null ? "PROMOTION_CLAIM_ACTIVITY_UNAVAILABLE" : activityResponse.code(),
                    activityResponse == null ? "领券活动暂不可用" : activityResponse.message()
            );
        }
        Map<String, Object> activity = activityResponse.data();
        if (!canClaim(activity)) {
            return ApiResponse.failure(
                    "PROMOTION_CLAIM_ACTIVITY_NOT_AVAILABLE",
                    firstText(text(activity.get("cannotClaimReason")), "领券活动当前不可领取")
            );
        }
        String claimMethod = text(activity.get("claimMethod"));
        if (StringUtils.hasText(claimMethod) && !"manualClaim".equals(claimMethod)) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_METHOD_UNSUPPORTED", "当前领券活动不支持手动领取");
        }
        List<Map<String, Object>> giftItems = claimGiftItems(activity.get("giftItems"), text(body.get("giftId")));
        if (giftItems.isEmpty()) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_EMPTY", "领券活动未配置可领取优惠券");
        }
        Map<String, Object> basePayload = withCurrentUser(body, user);
        List<Map<String, Object>> couponInstances = new java.util.ArrayList<>();
        List<String> couponNos = new java.util.ArrayList<>();
        for (Map<String, Object> giftItem : giftItems) {
            String templateNo = firstText(
                    text(giftItem.get("giftObjectId")),
                    text(giftItem.get("couponTemplateId")),
                    text(giftItem.get("templateNo"))
            );
            int sendNumber = Math.max(1, intValue(giftItem.get("sendNumber"), 1));
            String giftIdentity = firstText(text(giftItem.get("giftId")), templateNo);
            for (int index = 0; index < sendNumber; index++) {
                Map<String, Object> claimPayload = new LinkedHashMap<>(basePayload);
                claimPayload.put("templateNo", templateNo);
                claimPayload.put("activityId", activityId);
                claimPayload.put("activityName", activity.get("activityName"));
                claimPayload.put("idempotentKey", idempotentKey + ":" + giftIdentity + ":" + index);
                ApiResponse<Map<String, Object>> claimResponse = promotionResponse(
                        () -> promotionClient.claimCoupon(claimPayload),
                        "PROMOTION_COUPON_CLAIM_FAILED",
                        "优惠券领取服务暂不可用"
                );
                if (claimResponse == null || !claimResponse.success() || claimResponse.data() == null) {
                    return ApiResponse.failure(
                            claimResponse == null ? "PROMOTION_COUPON_CLAIM_FAILED" : claimResponse.code(),
                            claimResponse == null ? "优惠券领取服务暂不可用" : claimResponse.message()
                    );
                }
                Map<String, Object> coupon = objectMap(claimResponse.data().get("coupon"));
                couponInstances.add(coupon);
                String couponNo = text(coupon.get("couponNo"));
                if (StringUtils.hasText(couponNo)) {
                    couponNos.add(couponNo);
                }
            }
        }
        int claimedByCurrentMember = intValue(activity.get("claimedByCurrentMember"), 0) + couponInstances.size();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("claimRecordId", idempotentKey);
        result.put("activityId", activityId);
        result.put("activityName", activity.get("activityName"));
        result.put("couponNos", couponNos);
        result.put("couponInstances", couponInstances);
        result.put("claimedByCurrentMember", claimedByCurrentMember);
        result.put("canClaim", canClaimAfter(activity, claimedByCurrentMember));
        result.put("nextAction", Map.of("type", "myCoupons"));
        log.info("bff.activity-center.free-claim.claim activityId={} couponCount={}", activityId, couponInstances.size());
        return ApiResponse.ok(result);
    }

    @GetMapping("/{activityId}/my-records")
    @Operation(summary = "查询当前会员活动领取记录")
    public ApiResponse<PageResult<Map<String, Object>>> myRecords(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String activityId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        return promotionResponse(
                () -> promotionClient.freeClaimActivityMemberRecords(activityId, user.externalUserId(), page, pageSize),
                "PROMOTION_CLAIM_ACTIVITY_RECORDS_UNAVAILABLE",
                "领券记录暂不可用"
        );
    }

    private Map<String, Object> withCurrentUser(Map<String, Object> request, AuthenticatedUser user) {
        Map<String, Object> payload = new LinkedHashMap<>(request == null ? Map.of() : request);
        FRONTEND_IDENTITY_FIELDS.forEach(payload::remove);
        payload.put("userId", user.externalUserId());
        return payload;
    }

    private boolean canClaim(Map<String, Object> activity) {
        if (activity.containsKey("canClaim")) {
            return booleanValue(activity.get("canClaim"));
        }
        return booleanValue(activity.get("claimable"));
    }

    private boolean canClaimAfter(Map<String, Object> activity, int claimedByCurrentMember) {
        int limit = intValue(activity.get("claimLimitPerMember"), 0);
        return canClaim(activity) && (limit <= 0 || claimedByCurrentMember < limit);
    }

    private List<Map<String, Object>> claimGiftItems(Object value, String requestedGiftId) {
        if (!(value instanceof List<?> items)) {
            return List.of();
        }
        return items.stream()
                .filter(Map.class::isInstance)
                .map(this::objectMap)
                .filter(item -> "coupon".equals(text(item.get("giftType"))))
                .filter(item -> !StringUtils.hasText(requestedGiftId) || requestedGiftId.equals(text(item.get("giftId"))))
                .filter(item -> StringUtils.hasText(firstText(
                        text(item.get("giftObjectId")),
                        text(item.get("couponTemplateId")),
                        text(item.get("templateNo"))
                )))
                .toList();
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

    private <T> ApiResponse<T> promotionResponse(
            Supplier<ApiResponse<T>> supplier,
            String fallbackCode,
            String fallbackMessage
    ) {
        try {
            return supplier.get();
        } catch (FeignException exception) {
            return upstreamFailure(exception, fallbackCode, fallbackMessage);
        }
    }

    private <T> ApiResponse<T> upstreamFailure(FeignException exception, String fallbackCode, String fallbackMessage) {
        String body = exception.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(text(response.get("code")), fallbackCode);
            String message = firstText(text(response.get("message")), fallbackMessage);
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
    }
}
