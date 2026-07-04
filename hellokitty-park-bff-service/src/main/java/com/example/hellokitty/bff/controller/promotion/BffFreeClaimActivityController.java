package com.example.hellokitty.bff.controller.promotion;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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

    private final MiniProgramAuthService miniProgramAuthService;

    private final ObjectMapper objectMapper;

    public BffFreeClaimActivityController(
            PromotionClient promotionClient,
            MiniProgramAuthService miniProgramAuthService,
            ObjectMapper objectMapper
    ) {
        this.promotionClient = promotionClient;
        this.miniProgramAuthService = miniProgramAuthService;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    @Operation(summary = "查询免费领券活动列表", description = "按活动卡片返回当前会员领券中心可见活动。")
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false, defaultValue = "couponCenter") String placement,
            @RequestParam(required = false, defaultValue = "memberOnly") String displayTab,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize
    ) {
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return ApiResponse.ok(emptyPage(page, pageSize));
        }
        ApiResponse<PageResult<Map<String, Object>>> response = promotionResponse(
                () -> promotionClient.freeClaimActivities(user.externalUserId(), placement, displayTab, page, pageSize),
                "PROMOTION_CLAIM_ACTIVITY_UNAVAILABLE",
                "领券活动暂不可用"
        );
        if (response == null || !response.success() || response.data() == null) {
            return response;
        }
        PageResult<Map<String, Object>> pageResult = response.data();
        List<Map<String, Object>> list = pageResult.list()
                .stream()
                .map(this::decorateActivity)
                .toList();
        return ApiResponse.ok(new PageResult<>(
                pageResult.total(),
                list,
                pageResult.page(),
                pageResult.current(),
                pageResult.pageSize()
        ));
    }

    @GetMapping("/{activityId}")
    @Operation(summary = "查询免费领券活动详情", description = "返回活动详情和当前会员领取状态。")
    public ApiResponse<Map<String, Object>> detail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String activityId
    ) {
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return memberLoggedOutFailure();
        }
        ApiResponse<Map<String, Object>> response = promotionResponse(
                () -> promotionClient.freeClaimActivity(activityId, user.externalUserId()),
                "PROMOTION_CLAIM_ACTIVITY_UNAVAILABLE",
                "领券活动暂不可用"
        );
        if (response == null || !response.success() || response.data() == null) {
            return response;
        }
        return ApiResponse.ok(decorateActivity(response.data()));
    }

    @PostMapping("/{activityId}/claim")
    @Operation(summary = "领取免费领券活动礼品", description = "BFF 从登录态推导会员身份，不接受前端传会员标识。")
    public ApiResponse<Map<String, Object>> claim(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return memberLoggedOutFailure();
        }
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
        Map<String, Object> activity = decorateActivity(activityResponse.data());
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
        String requestedGiftId = text(body.get("giftId"));
        String claimMode = normalizeClaimMode(text(body.get("claimMode")), requestedGiftId);
        if (claimMode == null) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_MODE_INVALID", "领取方式不支持");
        }
        if ("singleGift".equals(claimMode) && !StringUtils.hasText(requestedGiftId)) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_GIFT_ID_REQUIRED", "单券直领缺少 giftId");
        }
        List<Map<String, Object>> giftItems = claimGiftItems(activity.get("giftItems"), "singleGift".equals(claimMode) ? requestedGiftId : null);
        if (giftItems.isEmpty() && "singleGift".equals(claimMode)) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_GIFT_NOT_FOUND", "未找到指定可领取礼品");
        }
        if (giftItems.isEmpty()) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_EMPTY", "领券活动未配置可领取优惠券");
        }
        List<Map<String, Object>> selectedGiftItems = giftItems.stream()
                .filter(this::giftCanClaim)
                .toList();
        if (selectedGiftItems.isEmpty()) {
            return ApiResponse.ok(claimResult(
                    activity,
                    idempotentKey,
                    claimMode,
                    "singleGift".equals(claimMode) ? requestedGiftId : null,
                    List.of(),
                    giftItems.stream().map(item -> failedGiftItem(item, "PROMOTION_CLAIM_ACTIVITY_GIFT_NOT_CLAIMABLE", firstText(text(item.get("cannotClaimReason")), "当前礼品不可领取"))).toList()
            ));
        }
        Map<String, Object> basePayload = withCurrentUser(body, user);
        List<Map<String, Object>> claimedGiftItems = new ArrayList<>();
        List<Map<String, Object>> failedGiftItems = new ArrayList<>();
        for (Map<String, Object> giftItem : selectedGiftItems) {
            String templateNo = giftTemplateNo(giftItem);
            String giftIdentity = firstText(text(giftItem.get("giftId")), templateNo);
            Map<String, Object> claimPayload = new LinkedHashMap<>(basePayload);
            claimPayload.put("templateNo", templateNo);
            claimPayload.put("activityId", activityId);
            claimPayload.put("activityName", activity.get("activityName"));
            copyIfPresent(claimPayload, giftItem, "giftId");
            copyIfPresent(claimPayload, giftItem, "giftObjectId");
            copyIfPresent(claimPayload, giftItem, "issueBatchId");
            copyIfPresent(claimPayload, giftItem, "batchId");
            copyIfPresent(claimPayload, giftItem, "couponTemplateId");
            claimPayload.put("idempotentKey", idempotentKey + ":" + giftIdentity);
            ApiResponse<Map<String, Object>> claimResponse = promotionResponse(
                    () -> promotionClient.claimCoupon(claimPayload),
                    "PROMOTION_COUPON_CLAIM_FAILED",
                    "优惠券领取服务暂不可用"
            );
            if (claimResponse == null || !claimResponse.success() || claimResponse.data() == null) {
                failedGiftItems.add(failedGiftItem(
                        giftItem,
                        claimResponse == null ? "PROMOTION_COUPON_CLAIM_FAILED" : claimResponse.code(),
                        claimResponse == null ? "优惠券领取服务暂不可用" : claimResponse.message()
                ));
                continue;
            }
            Map<String, Object> coupon = objectMap(claimResponse.data().get("coupon"));
            claimedGiftItems.add(claimedGiftItem(giftItem, coupon));
        }
        Map<String, Object> result = claimResult(
                activity,
                idempotentKey,
                claimMode,
                "singleGift".equals(claimMode) ? requestedGiftId : null,
                claimedGiftItems,
                failedGiftItems
        );
        log.info("bff.activity-center.free-claim.claim activityId={} couponCount={}", activityId, claimedGiftItems.size());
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
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return ApiResponse.ok(emptyPage(page, pageSize));
        }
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

    private ApiResponse<Map<String, Object>> memberLoggedOutFailure() {
        return ApiResponse.failure("BFF_MEMBER_LOGGED_OUT", "当前用户已退出会员，请重新授权手机号后继续");
    }

    private PageResult<Map<String, Object>> emptyPage(int page, int pageSize) {
        return new PageResult<>(0, List.of(), page, page, pageSize);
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

    private Map<String, Object> decorateActivity(Map<String, Object> activity) {
        Map<String, Object> view = new LinkedHashMap<>(activity == null ? Map.of() : activity);
        boolean activityCanClaim = canClaim(view);
        String activityReason = text(view.get("cannotClaimReason"));
        List<Map<String, Object>> giftItems = giftItemViews(view.get("giftItems"), activityCanClaim, activityReason);
        long claimableGiftCount = giftItems.stream().filter(this::giftCanClaim).count();
        view.put("giftItems", giftItems);
        view.put("claimableGiftCount", claimableGiftCount);
        view.put("totalCouponCount", giftItems.size());
        view.put("canClaimAll", activityCanClaim && claimableGiftCount > 0);
        return view;
    }

    private List<Map<String, Object>> giftItemViews(Object value, boolean activityCanClaim, String activityReason) {
        if (!(value instanceof List<?> items)) {
            return List.of();
        }
        return items.stream()
                .filter(Map.class::isInstance)
                .map(this::objectMap)
                .map(item -> decorateGiftItem(item, activityCanClaim, activityReason))
                .toList();
    }

    private Map<String, Object> decorateGiftItem(Map<String, Object> item, boolean activityCanClaim, String activityReason) {
        Map<String, Object> view = new LinkedHashMap<>(item);
        String templateNo = giftTemplateNo(view);
        if (StringUtils.hasText(templateNo)) {
            view.putIfAbsent("templateNo", templateNo);
            view.putIfAbsent("couponTemplateId", templateNo);
        }
        String batchId = giftBatchId(view);
        if (StringUtils.hasText(batchId)) {
            view.putIfAbsent("batchId", batchId);
            view.putIfAbsent("issueBatchId", batchId);
        }
        view.putIfAbsent("giftId", firstText(text(view.get("giftId")), batchId, templateNo));
        String displayName = firstText(
                text(view.get("displayName")),
                text(view.get("couponName")),
                text(view.get("templateName")),
                text(view.get("giftObjectName")),
                text(view.get("giftName")),
                templateNo
        );
        if (StringUtils.hasText(displayName)) {
            view.put("displayName", displayName);
        }
        view.put("claimUnitCount", 1);
        Integer remainingStock = remainingStock(view);
        if (remainingStock != null) {
            view.put("remainingStock", remainingStock);
        }
        int claimedByCurrentMember = giftClaimedByCurrentMember(view);
        view.put("claimedByCurrentMember", claimedByCurrentMember);
        String cannotClaimReason = firstText(text(view.get("cannotClaimReason")), text(view.get("unavailableReason")));
        boolean canClaim = activityCanClaim
                && booleanValue(view.getOrDefault("canClaim", true))
                && StringUtils.hasText(templateNo)
                && claimedByCurrentMember <= 0
                && (remainingStock == null || remainingStock > 0)
                && couponTemplateClaimable(view);
        if (!canClaim) {
            cannotClaimReason = firstText(
                    cannotClaimReason,
                    !activityCanClaim ? activityReason : null,
                    !StringUtils.hasText(templateNo) ? "优惠券模板缺失" : null,
                    claimedByCurrentMember > 0 ? "当前会员已领取" : null,
                    remainingStock != null && remainingStock <= 0 ? "礼品库存不足" : null,
                    !couponTemplateClaimable(view) ? "优惠券模板当前不可领取" : null,
                    "当前礼品不可领取"
            );
            view.put("cannotClaimReason", cannotClaimReason);
        } else {
            view.remove("cannotClaimReason");
        }
        view.put("canClaim", canClaim);
        return view;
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
                .filter(item -> StringUtils.hasText(giftTemplateNo(item)))
                .toList();
    }

    private boolean giftCanClaim(Map<String, Object> giftItem) {
        return booleanValue(giftItem.get("canClaim"));
    }

    private String normalizeClaimMode(String value, String requestedGiftId) {
        if (!StringUtils.hasText(value)) {
            return StringUtils.hasText(requestedGiftId) ? "singleGift" : "activityAll";
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return switch (normalized) {
            case "activityall", "all", "activity" -> "activityAll";
            case "singlegift", "gift", "single" -> "singleGift";
            default -> null;
        };
    }

    private Map<String, Object> claimResult(
            Map<String, Object> activity,
            String idempotentKey,
            String claimMode,
            String claimedGiftId,
            List<Map<String, Object>> claimedGiftItems,
            List<Map<String, Object>> failedGiftItems
    ) {
        List<Map<String, Object>> couponInstances = claimedGiftItems.stream()
                .map(item -> objectMap(item.get("coupon")))
                .filter(item -> !item.isEmpty())
                .toList();
        List<String> couponNos = couponInstances.stream()
                .map(item -> text(item.get("couponNo")))
                .filter(StringUtils::hasText)
                .toList();
        int issuedCount = couponInstances.size();
        int claimedByCurrentMember = intValue(activity.get("claimedByCurrentMember"), 0) + issuedCount;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("claimRecordId", idempotentKey);
        result.put("activityId", activity.get("activityId"));
        result.put("activityName", activity.get("activityName"));
        result.put("claimMode", claimMode);
        result.put("claimedGiftId", claimedGiftId);
        result.put("claimedGiftItems", claimedGiftItems);
        result.put("failedGiftItems", failedGiftItems);
        result.put("issuedCount", issuedCount);
        result.put("couponNos", couponNos);
        result.put("couponInstances", couponInstances);
        result.put("claimedByCurrentMember", claimedByCurrentMember);
        result.put("canClaim", canClaimAfter(activity, claimedByCurrentMember));
        result.put("canClaimAll", booleanValue(activity.get("canClaimAll")) && result.get("canClaim").equals(Boolean.TRUE));
        result.put("nextAction", Map.of("type", "myCoupons"));
        return result;
    }

    private Map<String, Object> claimedGiftItem(Map<String, Object> giftItem, Map<String, Object> coupon) {
        Map<String, Object> item = new LinkedHashMap<>();
        String templateNo = giftTemplateNo(giftItem);
        List<Map<String, Object>> couponInstances = coupon.isEmpty() ? List.of() : List.of(coupon);
        item.put("giftId", giftItem.get("giftId"));
        item.put("templateNo", templateNo);
        item.put("giftObjectId", firstText(text(giftItem.get("giftObjectId")), templateNo));
        item.put("couponTemplateId", firstText(text(giftItem.get("couponTemplateId")), templateNo));
        copyIfPresent(item, giftItem, "issueBatchId");
        copyIfPresent(item, giftItem, "batchId");
        item.put("couponNo", coupon.get("couponNo"));
        item.put("coupon", coupon);
        item.put("couponInstances", couponInstances);
        item.put("issuedCount", couponInstances.size());
        return item;
    }

    private Map<String, Object> failedGiftItem(Map<String, Object> giftItem, String code, String message) {
        Map<String, Object> item = new LinkedHashMap<>();
        String templateNo = giftTemplateNo(giftItem);
        item.put("giftId", giftItem.get("giftId"));
        item.put("templateNo", templateNo);
        item.put("giftObjectId", firstText(text(giftItem.get("giftObjectId")), templateNo));
        item.put("couponTemplateId", firstText(text(giftItem.get("couponTemplateId")), templateNo));
        copyIfPresent(item, giftItem, "issueBatchId");
        copyIfPresent(item, giftItem, "batchId");
        item.put("issuedCount", 0);
        item.put("errorCode", code);
        item.put("errorMessage", message);
        item.put("code", code);
        item.put("message", message);
        return item;
    }

    private void copyIfPresent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    private String giftTemplateNo(Map<String, Object> giftItem) {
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

    private boolean looksLikeBatchId(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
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

    private int giftClaimedByCurrentMember(Map<String, Object> item) {
        if (item.containsKey("claimedByCurrentMember")) {
            Object value = item.get("claimedByCurrentMember");
            if (value instanceof Number number) {
                return Math.max(0, number.intValue());
            }
            return booleanValue(value) ? 1 : 0;
        }
        return Math.max(0, intValue(item.get("currentMemberClaimedCount"), 0));
    }

    private boolean couponTemplateClaimable(Map<String, Object> item) {
        String status = firstText(
                text(item.get("couponTemplateStatus")),
                text(item.get("templateStatus"))
        );
        if (!StringUtils.hasText(status)) {
            return true;
        }
        String normalized = status.trim().toLowerCase(Locale.ROOT);
        return Set.of("published", "enabled", "enable", "active", "normal", "正常", "启用", "上架").contains(normalized);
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
