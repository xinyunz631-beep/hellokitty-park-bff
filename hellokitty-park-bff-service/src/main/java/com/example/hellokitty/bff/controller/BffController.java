package com.example.hellokitty.bff.controller;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.client.AdminConfigSnapshot;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.client.XxlJobClient;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * 面向前端的 BFF 聚合层。
 *
 * <p>BFF 不连接业务数据库，只通过内部 HTTP 接口聚合各业务服务。</p>
 */
@Tag(name = "BFF 聚合接口", description = "单 jar 启动入口，对前端暴露聚合后的业务能力")
@RestController
@RequestMapping("/api/bff")
public class BffController {

    private static final Logger log = LoggerFactory.getLogger(BffController.class);

    private final OrderClient orderClient;
    private final PromotionClient promotionClient;
    private final MemberClient memberClient;
    private final PayClient payClient;
    private final MenuClient menuClient;
    private final AdminConfigClient adminConfigClient;
    private final XxlJobClient xxlJobClient;

    public BffController(
            OrderClient orderClient,
            PromotionClient promotionClient,
            MemberClient memberClient,
            PayClient payClient,
            MenuClient menuClient,
            AdminConfigClient adminConfigClient,
            XxlJobClient xxlJobClient
    ) {
        this.orderClient = orderClient;
        this.promotionClient = promotionClient;
        this.memberClient = memberClient;
        this.payClient = payClient;
        this.menuClient = menuClient;
        this.adminConfigClient = adminConfigClient;
        this.xxlJobClient = xxlJobClient;
    }

    /**
     * 返回各业务模块状态，用于确认 BFF 可以转发到每个内部服务。
     */
    @GetMapping("/modules")
    @RateLimited(resource = "bff-modules")
    @Operation(summary = "查询模块状态", description = "BFF 通过内部 HTTP 接口聚合各服务模块状态。")
    public ApiResponse<Map<String, Object>> modules() {
        List<ModuleStatus> services = List.of(
                orderClient.status().data(),
                promotionClient.status().data(),
                memberClient.status().data(),
                payClient.status().data(),
                menuClient.status().data(),
                adminConfigClient.status().data(),
                xxlJobClient.status().data()
        );

        log.info("查询模块状态 count={}", services.size());
        return ApiResponse.ok(Map.of(
                "module", "hellokitty-park-bff-service",
                "packaging", "single-jar",
                "services", services,
                "externalApiModule", "hellokitty-park-thirdparty-api"
        ));
    }

    /**
     * 通过 BFF 边界代理后台配置服务的默认配置接口。
     */
    @GetMapping("/admin-config/defaults")
    @RateLimited(resource = "bff-admin-config-defaults")
    @Operation(summary = "查询后台默认配置", description = "BFF 通过 Feign 调用独立后台配置服务获取默认配置。")
    public ApiResponse<AdminConfigSnapshot> adminConfigDefaults() {
        log.info("查询后台默认配置");
        return adminConfigClient.defaults();
    }

    @GetMapping("/crm/center")
    @RateLimited(resource = "bff-crm-center")
    @Operation(summary = "查询会员中心聚合数据", description = "小程序会员页顶部资料、等级规则和当前等级权益。")
    public ApiResponse<CrmMemberCenterView> crmCenter(@AuthenticationPrincipal AuthenticatedUser user) {
        return memberClient.center(identity(user));
    }

    @GetMapping("/crm/profile")
    @RateLimited(resource = "bff-crm-profile")
    @Operation(summary = "查询会员资料", description = "小程序个人资料页使用。")
    public ApiResponse<CrmMemberProfileView> crmProfile(@AuthenticationPrincipal AuthenticatedUser user) {
        return memberClient.profile(identity(user));
    }

    @PostMapping("/crm/profile")
    @RateLimited(resource = "bff-crm-profile-save")
    @Operation(summary = "保存会员资料", description = "小程序个人资料编辑使用，POST 接口需要携带 BFF 签名头。")
    public ApiResponse<CrmMemberProfileView> crmUpdateProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmMemberProfileUpdateRequest request
    ) {
        return memberClient.updateProfile(new CrmMemberProfileSaveRequest(identity(user), request));
    }

    @GetMapping("/crm/addresses")
    @RateLimited(resource = "bff-crm-addresses")
    @Operation(summary = "查询会员地址列表", description = "小程序我的地址入口使用。")
    public ApiResponse<List<CrmMemberAddressView>> crmAddresses(@AuthenticationPrincipal AuthenticatedUser user) {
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
