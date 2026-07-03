package com.example.hellokitty.bff.controller.promotion;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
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
 * BFF 促销接口，只做安全校验后的内部转发。
 */
@Tag(name = "BFF 促销接口", description = "小程序门票、商城、餐饮统一促销入口")
@RestController
@RequestMapping("/api/bff/promotion")
public class BffPromotionController {

    private static final Logger log = LoggerFactory.getLogger(BffPromotionController.class);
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

    public BffPromotionController(
            PromotionClient promotionClient,
            MiniProgramAuthService miniProgramAuthService,
            ObjectMapper objectMapper
    ) {
        this.promotionClient = promotionClient;
        this.miniProgramAuthService = miniProgramAuthService;
        this.objectMapper = objectMapper;
    }

    /**
     * 转发促销试算请求。
     */
    @PostMapping("/quote")
    @Operation(summary = "促销试算", description = "BFF 校验 JWT 和请求签名后，转发到 promotion 服务计算最优优惠。")
    public ApiResponse<Map<String, Object>> quote(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody Map<String, Object> request
    ) {
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.quote sceneType={} itemCount={}",
                payload.get("sceneType"), collectionSize(payload.get("items")));
        return promotionResponse(() -> promotionClient.quote(payload), "PROMOTION_QUOTE_FAILED", "促销试算服务暂不可用");
    }

    /**
     * 转发优惠锁定请求。
     */
    @PostMapping("/lock")
    @Operation(summary = "锁定优惠", description = "BFF 转发到 promotion 服务锁定试算快照和优惠券。")
    public ApiResponse<Map<String, Object>> lock(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody Map<String, Object> request
    ) {
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.lock quoteSnapshotNo={} orderNo={}",
                payload.get("quoteSnapshotNo"), payload.get("orderNo"));
        return promotionResponse(() -> promotionClient.lock(payload), "PROMOTION_LOCK_FAILED", "促销锁定服务暂不可用");
    }

    /**
     * 转发支付成功后的优惠核销请求。
     */
    @PostMapping("/confirm")
    @Operation(summary = "核销优惠", description = "BFF 转发到 promotion 服务核销已锁定优惠。")
    public ApiResponse<Map<String, Object>> confirm(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody Map<String, Object> request
    ) {
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.confirm promotionSnapshotNo={} orderNo={} payNo={}",
                payload.get("promotionSnapshotNo"), payload.get("orderNo"), payload.get("payNo"));
        return promotionResponse(() -> promotionClient.confirm(payload), "PROMOTION_CONFIRM_FAILED", "促销核销服务暂不可用");
    }

    /**
     * 转发订单取消或支付超时释放优惠请求。
     */
    @PostMapping("/release")
    @Operation(summary = "释放优惠", description = "BFF 转发到 promotion 服务释放已锁定优惠。")
    public ApiResponse<Map<String, Object>> release(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody Map<String, Object> request
    ) {
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.release promotionSnapshotNo={} orderNo={} reason={}",
                payload.get("promotionSnapshotNo"), payload.get("orderNo"), payload.get("reason"));
        return promotionResponse(() -> promotionClient.release(payload), "PROMOTION_RELEASE_FAILED", "促销释放服务暂不可用");
    }

    /**
     * 转发当前用户领券请求。
     */
    @PostMapping("/coupons/claim")
    @Operation(summary = "领取优惠券", description = "BFF 由 JWT 登录态推导当前用户后，转发到 promotion 服务按券模板发券。")
    public ApiResponse<Map<String, Object>> claimCoupon(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody Map<String, Object> request
    ) {
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return memberLoggedOutFailure();
        }
        Map<String, Object> payload = withCurrentUser(request, user);
        if (StringUtils.hasText(text(payload.get("activityId"))) && !StringUtils.hasText(text(payload.get("templateNo")))) {
            return hideCurrentUser(claimActivityCoupons(payload));
        }
        log.info("bff.promotion.coupons.claim templateNo={} activityId={}", payload.get("templateNo"), payload.get("activityId"));
        return hideCurrentUser(promotionResponse(
                () -> promotionClient.claimCoupon(payload),
                "PROMOTION_COUPON_CLAIM_FAILED",
                "优惠券领取服务暂不可用"
        ));
    }

    /**
     * 转发当前用户兑换券请求。
     */
    @PostMapping("/coupons/exchange")
    @Operation(summary = "兑换优惠券", description = "BFF 由 JWT 登录态推导当前用户后，转发到 promotion 服务占用真实兑换码。")
    public ApiResponse<Map<String, Object>> exchangeCoupon(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody Map<String, Object> request
    ) {
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return memberLoggedOutFailure();
        }
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.coupons.exchange");
        return hideCurrentUser(promotionResponse(
                () -> promotionClient.exchangeCoupon(payload),
                "PROMOTION_COUPON_EXCHANGE_FAILED",
                "优惠券兑换服务暂不可用"
        ));
    }

    /**
     * 转发当前用户退款退券请求。
     */
    @PostMapping("/coupons/refund-return")
    @Operation(summary = "退款退券", description = "BFF 由 JWT 登录态推导当前用户后，按订单号退回已核销券。")
    public ApiResponse<Map<String, Object>> refundReturnCoupons(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody Map<String, Object> request
    ) {
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.coupons.refund-return orderNo={} refundNo={}",
                payload.get("orderNo"), payload.get("refundNo"));
        return hideCurrentUser(promotionResponse(
                () -> promotionClient.refundReturnCoupons(payload),
                "PROMOTION_COUPON_REFUND_RETURN_FAILED",
                "退款退券服务暂不可用"
        ));
    }

    /**
     * 查询当前场景可用券。
     */
    @GetMapping("/coupons/available")
    @Operation(summary = "查询可用优惠券", description = "BFF 转发到 promotion 服务查询用户可用券。")
    public ApiResponse<Map<String, Object>> availableCoupons(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam String sceneType,
            @RequestParam(defaultValue = "0") long orderAmountCent,
            @RequestParam(required = false) List<String> itemIds,
            @RequestParam(required = false) List<String> skuIds,
            @RequestParam(required = false) String visitDate,
            @RequestParam(required = false) String checkInDate,
            @RequestParam(required = false) String checkOutDate
    ) {
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return ApiResponse.ok(emptyAvailableCoupons(sceneType));
        }
        log.info("bff.promotion.coupons.available sceneType={} orderAmountCent={} itemIds={} skuIds={} visitDate={} checkInDate={} checkOutDate={}",
                sceneType, orderAmountCent, itemIds, skuIds, visitDate, checkInDate, checkOutDate);
        return hideCurrentUser(promotionClient.availableCoupons(
                sceneType,
                user.externalUserId(),
                orderAmountCent,
                itemIds,
                skuIds,
                visitDate,
                checkInDate,
                checkOutDate
        ));
    }

    private Map<String, Object> withCurrentUser(Map<String, Object> request, AuthenticatedUser user) {
        Map<String, Object> payload = request == null ? new LinkedHashMap<>() : new LinkedHashMap<>(request);
        FRONTEND_IDENTITY_FIELDS.forEach(payload::remove);
        payload.put("userId", user.externalUserId());
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            stripMemberBenefits(payload);
        }
        return payload;
    }

    private void stripMemberBenefits(Map<String, Object> payload) {
        payload.remove("memberLevel");
        payload.remove("selectedCouponNos");
        payload.remove("selectedCoupons");
        payload.remove("couponNo");
        payload.remove("couponNos");
        Map<String, Object> context = new LinkedHashMap<>(objectMap(payload.get("context")));
        context.put("memberCheckout", "false");
        context.put("memberIdentitySource", "MEMBER_LOGGED_OUT");
        payload.put("context", context);
    }

    private ApiResponse<Map<String, Object>> memberLoggedOutFailure() {
        return ApiResponse.failure("BFF_MEMBER_LOGGED_OUT", "当前用户已退出会员，请重新授权手机号后继续");
    }

    private Map<String, Object> emptyAvailableCoupons(String sceneType) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sceneType", sceneType);
        data.put("coupons", List.of());
        data.put("list", List.of());
        return data;
    }

    private ApiResponse<Map<String, Object>> claimActivityCoupons(Map<String, Object> payload) {
        String activityId = text(payload.get("activityId"));
        log.info("bff.promotion.coupons.claim activityId={}", activityId);
        ApiResponse<Map<String, Object>> activityResponse = promotionResponse(
                () -> promotionClient.miniProgramClaimActivity(activityId),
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
        if (!booleanValue(activity.get("claimable"))) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_NOT_AVAILABLE", "领券活动当前不可领取");
        }
        String claimMethod = text(activity.get("claimMethod"));
        if (StringUtils.hasText(claimMethod) && !"manualClaim".equals(claimMethod)) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_METHOD_UNSUPPORTED", "当前领券活动不支持手动领取");
        }
        List<Map<String, Object>> giftItems = claimGiftItems(activity.get("giftItems"));
        if (giftItems.isEmpty()) {
            return ApiResponse.failure("PROMOTION_CLAIM_ACTIVITY_EMPTY", "领券活动未配置可领取优惠券");
        }
        List<Map<String, Object>> coupons = new java.util.ArrayList<>();
        List<String> couponNos = new java.util.ArrayList<>();
        for (Map<String, Object> giftItem : giftItems) {
            String templateNo = giftTemplateNo(giftItem);
            int sendNumber = Math.max(1, intValue(giftItem.get("sendNumber"), 1));
            for (int index = 0; index < sendNumber; index++) {
                Map<String, Object> claimPayload = new LinkedHashMap<>(payload);
                claimPayload.put("templateNo", templateNo);
                claimPayload.put("activityId", activityId);
                claimPayload.put("activityName", activity.get("activityName"));
                copyIfPresent(claimPayload, giftItem, "giftId");
                copyIfPresent(claimPayload, giftItem, "giftObjectId");
                copyIfPresent(claimPayload, giftItem, "issueBatchId");
                copyIfPresent(claimPayload, giftItem, "batchId");
                copyIfPresent(claimPayload, giftItem, "couponTemplateId");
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
                coupons.add(coupon);
                String couponNo = text(coupon.get("couponNo"));
                if (StringUtils.hasText(couponNo)) {
                    couponNos.add(couponNo);
                }
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activityId", activityId);
        result.put("activityName", activity.get("activityName"));
        result.put("couponNos", couponNos);
        result.put("coupons", coupons);
        result.put("successCount", coupons.size());
        result.put("failCount", 0);
        return ApiResponse.ok(result);
    }

    private List<Map<String, Object>> claimGiftItems(Object value) {
        if (!(value instanceof List<?> items)) {
            return List.of();
        }
        return items.stream()
                .filter(Map.class::isInstance)
                .map(item -> objectMap(item))
                .filter(item -> "coupon".equals(text(item.get("giftType"))))
                .filter(item -> StringUtils.hasText(giftTemplateNo(item)))
                .toList();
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

    private boolean looksLikeBatchId(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        return normalized.startsWith("batch_") || normalized.startsWith("coupon_batch_");
    }

    private void copyIfPresent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    @SuppressWarnings("unchecked")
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

    private ApiResponse<Map<String, Object>> hideCurrentUser(ApiResponse<Map<String, Object>> response) {
        if (response == null) {
            return ApiResponse.failure("PROMOTION_COUPON_UNAVAILABLE", "优惠券服务暂不可用");
        }
        Map<String, Object> data = response.data();
        Map<String, Object> sanitized = data == null ? null : new LinkedHashMap<>(data);
        if (sanitized != null) {
            sanitized.remove("userId");
        }
        return new ApiResponse<>(response.success(), response.code(), response.message(), sanitized);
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
            String code = firstText(asString(response.get("code")), fallbackCode);
            String message = firstText(asString(response.get("message")), fallbackMessage);
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return fallbackEmpty();
    }

    private String fallbackEmpty() {
        return "";
    }

    private int collectionSize(Object value) {
        if (value instanceof java.util.Collection<?> collection) {
            return collection.size();
        }
        return 0;
    }
}
