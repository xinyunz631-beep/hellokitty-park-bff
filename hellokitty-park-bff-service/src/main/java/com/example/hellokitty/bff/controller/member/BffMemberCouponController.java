package com.example.hellokitty.bff.controller.member;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 面向小程序的会员券资产接口。
 */
@Tag(name = "BFF 会员券资产接口", description = "当前登录用户优惠券资产和可领取券包")
@RestController
@RequestMapping("/api/bff/member")
public class BffMemberCouponController {

    private static final Logger log = LoggerFactory.getLogger(BffMemberCouponController.class);

    private final PromotionClient promotionClient;

    private final MiniProgramAuthService miniProgramAuthService;

    public BffMemberCouponController(PromotionClient promotionClient, MiniProgramAuthService miniProgramAuthService) {
        this.promotionClient = promotionClient;
        this.miniProgramAuthService = miniProgramAuthService;
    }

    /**
     * 查询当前用户券资产。
     */
    @GetMapping("/coupons")
    @RateLimited(resource = "bff-member-coupons")
    @Operation(summary = "查询会员券资产", description = "BFF 由 JWT 登录态推导当前用户，不接受前端传 memberNo/openId/phone/externalUserId。")
    public ApiResponse<Map<String, Object>> coupons(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String sceneType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("bff.member.coupons platform={} appId={} sceneType={} status={} page={} size={}",
                user.platform(), user.appId(), sceneType, status, page, size);
        String effectiveStatus = StringUtils.hasText(status) ? status.trim() : "AVAILABLE";
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return ApiResponse.ok(emptyCoupons(sceneType, effectiveStatus, page, size));
        }
        return hideCurrentUser(promotionClient.memberCoupons(user.externalUserId(), sceneType, effectiveStatus, page, size));
    }

    /**
     * 查询当前用户单张券资产。
     */
    @GetMapping("/coupons/{couponNo}")
    @RateLimited(resource = "bff-member-coupon-detail")
    @Operation(summary = "查询会员单张券资产", description = "BFF 由 JWT 登录态推导当前用户，不接受前端传 memberNo/openId/phone/externalUserId。")
    public ApiResponse<Map<String, Object>> coupon(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String couponNo
    ) {
        log.info("bff.member.coupon platform={} appId={} couponNo={}", user.platform(), user.appId(), couponNo);
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return ApiResponse.failure("BFF_MEMBER_LOGGED_OUT", "当前用户已退出会员，请重新授权手机号后继续");
        }
        return hideCurrentUser(promotionClient.memberCoupon(user.externalUserId(), couponNo));
    }

    /**
     * 查询当前用户可领取券包。
     */
    @GetMapping("/coupon-packages")
    @RateLimited(resource = "bff-member-coupon-packages")
    @Operation(summary = "查询可领取券包", description = "BFF 由 JWT 登录态推导当前用户，返回 promotion 同源券模板生成的券包。")
    public ApiResponse<Map<String, Object>> couponPackages(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String sceneType
    ) {
        log.info("bff.member.coupon-packages platform={} appId={} sceneType={}",
                user.platform(), user.appId(), sceneType);
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return ApiResponse.ok(emptyCouponPackages(sceneType));
        }
        return hideCurrentUser(promotionClient.couponPackages(user.externalUserId(), sceneType));
    }

    /**
     * 查询当前会员待展示新人礼。
     */
    @GetMapping("/new-user-gift")
    @RateLimited(resource = "bff-member-new-user-gift")
    @Operation(summary = "查询当前会员新人礼", description = "BFF 由当前 token 推导会员身份，不接受前端传 memberNo。")
    public ApiResponse<Map<String, Object>> newUserGift(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        log.info("bff.member.new-user-gift platform={} appId={}", user.platform(), user.appId());
        return ApiResponse.ok(miniProgramAuthService.currentNewUserGift(user));
    }

    /**
     * 回写新人礼弹窗状态。
     */
    @PostMapping("/new-user-gift/{activityId}/confirm")
    @RateLimited(resource = "bff-member-new-user-gift-confirm")
    @Operation(summary = "确认新人礼弹窗", description = "当前登录用户回写新人礼弹窗 shown/confirmed/closed 状态。")
    public ApiResponse<Map<String, Object>> confirmNewUserGift(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String activityId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        log.info("bff.member.new-user-gift.confirm platform={} appId={} activityId={}",
                user.platform(), user.appId(), activityId);
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return ApiResponse.failure("BFF_MEMBER_LOGGED_OUT", "当前用户已退出会员，请重新授权手机号后继续");
        }
        return ApiResponse.ok(miniProgramAuthService.confirmNewUserGift(user, activityId, payload));
    }

    private Map<String, Object> emptyCoupons(String sceneType, String status, int page, int size) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sceneType", sceneType);
        data.put("status", status);
        data.put("coupons", java.util.List.of());
        data.put("list", java.util.List.of());
        data.put("total", 0);
        data.put("page", page);
        data.put("size", size);
        data.put("hasMore", false);
        data.put("statusCounts", Map.of());
        return data;
    }

    private Map<String, Object> emptyCouponPackages(String sceneType) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sceneType", sceneType);
        data.put("packages", java.util.List.of());
        data.put("list", java.util.List.of());
        data.put("claimablePackages", java.util.List.of());
        data.put("total", 0);
        data.put("hasMore", false);
        return data;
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
}
