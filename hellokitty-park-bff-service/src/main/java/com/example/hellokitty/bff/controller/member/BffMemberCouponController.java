package com.example.hellokitty.bff.controller.member;

import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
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

    public BffMemberCouponController(PromotionClient promotionClient) {
        this.promotionClient = promotionClient;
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
        return hideCurrentUser(promotionClient.memberCoupons(user.externalUserId(), sceneType, status, page, size));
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
        return hideCurrentUser(promotionClient.couponPackages(user.externalUserId(), sceneType));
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
