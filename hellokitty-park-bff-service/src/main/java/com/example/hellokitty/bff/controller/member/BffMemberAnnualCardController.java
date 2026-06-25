package com.example.hellokitty.bff.controller.member;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 面向小程序的会员年卡资产接口。
 */
@Tag(name = "BFF 会员年卡接口", description = "我的卡包年卡列表和年卡详情")
@RestController
@RequestMapping("/api/bff/members/annual-cards")
public class BffMemberAnnualCardController {

    private static final Logger log = LoggerFactory.getLogger(BffMemberAnnualCardController.class);

    private final AdminConfigClient adminConfigClient;

    public BffMemberAnnualCardController(AdminConfigClient adminConfigClient) {
        this.adminConfigClient = adminConfigClient;
    }

    @GetMapping
    @RateLimited(resource = "bff-member-annual-card-list")
    @Operation(summary = "查询我的年卡列表", description = "小程序我的卡包使用，由 JWT 登录态推导当前会员。")
    public ApiResponse<Map<String, Object>> annualCards(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("bff.members.annual-cards platform={} appId={} externalUserId={} status={} page={} size={}",
                user.platform(), user.appId(), user.externalUserId(), status, page, size);
        return adminConfigClient.miniProgramAnnualCards(null, user.externalUserId(), status, page, size);
    }

    @GetMapping("/{cardId}")
    @RateLimited(resource = "bff-member-annual-card-detail")
    @Operation(summary = "查询我的年卡详情", description = "小程序年卡详情页使用。")
    public ApiResponse<Map<String, Object>> annualCard(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String cardId
    ) {
        log.info("bff.members.annual-card.detail platform={} appId={} externalUserId={} cardId={}",
                user.platform(), user.appId(), user.externalUserId(), cardId);
        return adminConfigClient.miniProgramAnnualCard(cardId, user.externalUserId());
    }
}
