package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.marketing.GrantAndNotifyMemberCouponRequest;
import com.example.hellokitty.adminconfig.dto.marketing.GrantAndNotifyMemberCouponResponse;
import com.example.hellokitty.adminconfig.service.MemberCouponGrantAndNotifyService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端会员单券发放和微信订阅消息通知接口。
 */
@Tag(name = "后台会员券通知")
@RestController
@RequestMapping("/api/admin-config/marketing/member-coupon-assets")
public class MemberCouponGrantAndNotifyController {

    private final MemberCouponGrantAndNotifyService service;

    public MemberCouponGrantAndNotifyController(MemberCouponGrantAndNotifyService service) {
        this.service = service;
    }

    @PostMapping("/{memberNo}/grant-and-notify")
    @Operation(
            summary = "给会员发券并发送小程序订阅消息",
            description = "仅接受 memberNo，不接受前端 openId/phone。首次请求先预检 thirdparty 模板配置，再在数据库事务内幂等发放一张券，最后发送 coupon-issued 订阅消息。"
    )
    @RateLimited(resource = "admin-config-http-marketing-member-coupon-grant-and-notify")
    public ApiResponse<GrantAndNotifyMemberCouponResponse> grantAndNotify(
            @PathVariable String memberNo,
            @RequestBody GrantAndNotifyMemberCouponRequest request
    ) {
        return ApiResponse.ok(service.grantAndNotify(memberNo, request));
    }
}
