package com.example.hellokitty.bff.controller.crm;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * 小程序 CRM 会员中心聚合接口。
 */
@Tag(name = "BFF CRM 接口", description = "小程序会员中心、会员权益和个人资料聚合入口")
@ResponseBody
@RequestMapping("/api/bff/crm")
public class BffCrmController {

    private final MemberClient memberClient;

    public BffCrmController(MemberClient memberClient) {
        this.memberClient = memberClient;
    }

    @GetMapping("/center")
    @Operation(summary = "查询会员中心聚合数据", description = "小程序会员页顶部资料、等级规则和当前等级权益。")
    @RateLimited(resource = "bff-crm-center")
    public ApiResponse<CrmMemberCenterView> center(@AuthenticationPrincipal AuthenticatedUser user) {
        return memberClient.center(identity(user));
    }

    @GetMapping("/profile")
    @Operation(summary = "查询会员资料", description = "小程序个人资料页使用。")
    @RateLimited(resource = "bff-crm-profile")
    public ApiResponse<CrmMemberProfileView> profile(@AuthenticationPrincipal AuthenticatedUser user) {
        return memberClient.profile(identity(user));
    }

    @PostMapping("/profile")
    @Operation(summary = "保存会员资料", description = "小程序个人资料编辑使用，POST 接口需要携带 BFF 签名头。")
    @RateLimited(resource = "bff-crm-profile-save")
    public ApiResponse<CrmMemberProfileView> updateProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmMemberProfileUpdateRequest request
    ) {
        return memberClient.updateProfile(new CrmMemberProfileSaveRequest(identity(user), request));
    }

    @GetMapping("/addresses")
    @Operation(summary = "查询会员地址列表", description = "小程序我的地址入口使用。")
    @RateLimited(resource = "bff-crm-addresses")
    public ApiResponse<List<CrmMemberAddressView>> addresses(@AuthenticationPrincipal AuthenticatedUser user) {
        return memberClient.addresses(identity(user));
    }

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(
                user.platform().name(),
                user.appId(),
                user.externalUserId()
        );
    }
}
