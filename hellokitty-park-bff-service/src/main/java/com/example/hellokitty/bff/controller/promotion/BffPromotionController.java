package com.example.hellokitty.bff.controller.promotion;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * BFF 促销接口，只做安全校验后的内部转发。
 */
@Tag(name = "BFF 促销接口", description = "小程序门票、商城、餐饮统一促销入口")
@RestController
@RequestMapping("/api/bff/promotion")
public class BffPromotionController {

    private static final Logger log = LoggerFactory.getLogger(BffPromotionController.class);

    private static final Set<String> FRONTEND_IDENTITY_FIELDS = Set.of(
            "userId",
            "memberNo",
            "openId",
            "phone",
            "externalUserId"
    );

    private final PromotionClient promotionClient;

    public BffPromotionController(PromotionClient promotionClient) {
        this.promotionClient = promotionClient;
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
        return promotionClient.quote(payload);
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
        return promotionClient.lock(payload);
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
        return promotionClient.confirm(payload);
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
        return promotionClient.release(payload);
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
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.coupons.claim templateNo={}", payload.get("templateNo"));
        return hideCurrentUser(promotionClient.claimCoupon(payload));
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
        Map<String, Object> payload = withCurrentUser(request, user);
        log.info("bff.promotion.coupons.exchange");
        return hideCurrentUser(promotionClient.exchangeCoupon(payload));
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
        return hideCurrentUser(promotionClient.refundReturnCoupons(payload));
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
        return payload;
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

    private int collectionSize(Object value) {
        if (value instanceof java.util.Collection<?> collection) {
            return collection.size();
        }
        return 0;
    }
}
