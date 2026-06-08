package com.example.hellokitty.bff.controller;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.client.AdminConfigSnapshot;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.client.XxlJobClient;
import com.example.hellokitty.bff.crm.BffCrmLegacyMemberBindView;
import com.example.hellokitty.bff.crm.BffCrmMemberAddressView;
import com.example.hellokitty.bff.crm.BffCrmMemberCenterView;
import com.example.hellokitty.bff.crm.BffCrmMemberCodeView;
import com.example.hellokitty.bff.crm.BffCrmMemberProfileView;
import com.example.hellokitty.bff.crm.BffCrmViews;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.crm.CrmMemberAddressActionRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCodeView;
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
import jakarta.validation.constraints.NotBlank;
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
                "externalApiModule", "hellokitty-park-thirdparty-service"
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
    public ApiResponse<BffCrmMemberCenterView> crmCenter(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.center platform={} appId={}", user.platform(), user.appId());
        return mapCenterResponse(memberClient.center(identity(user)));
    }

    @GetMapping("/crm/profile")
    @RateLimited(resource = "bff-crm-profile")
    @Operation(summary = "查询会员资料", description = "小程序个人资料页使用。")
    public ApiResponse<BffCrmMemberProfileView> crmProfile(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.profile platform={} appId={}", user.platform(), user.appId());
        return mapProfileResponse(memberClient.profile(identity(user)));
    }

    @PostMapping("/crm/profile")
    @RateLimited(resource = "bff-crm-profile-save")
    @Operation(summary = "保存会员资料", description = "小程序个人资料编辑使用，POST 接口需要携带 BFF 签名头。")
    public ApiResponse<BffCrmMemberProfileView> crmUpdateProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmMemberProfileUpdateRequest request
    ) {
        log.info("bff.crm.profile.save platform={} appId={}", user.platform(), user.appId());
        return mapProfileResponse(memberClient.updateProfile(new CrmMemberProfileSaveRequest(identity(user), request)));
    }

    @GetMapping("/crm/addresses")
    @RateLimited(resource = "bff-crm-addresses")
    @Operation(summary = "查询会员地址列表", description = "小程序我的地址入口使用。")
    public ApiResponse<List<BffCrmMemberAddressView>> crmAddresses(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.addresses platform={} appId={}", user.platform(), user.appId());
        return mapAddressesResponse(memberClient.addresses(identity(user)));
    }

    @PostMapping("/crm/addresses")
    @RateLimited(resource = "bff-crm-address-save")
    @Operation(summary = "保存会员地址", description = "小程序我的地址新增/编辑使用，保存后清理地址缓存。")
    public ApiResponse<BffCrmMemberAddressView> crmSaveAddress(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmMemberAddressUpdateRequest request
    ) {
        log.info("bff.crm.addresses.save platform={} appId={} addressNo={}",
                user.platform(), user.appId(), request.addressNo());
        return mapAddressResponse(memberClient.saveAddress(new CrmMemberAddressSaveRequest(identity(user), request)));
    }

    @PostMapping("/crm/addresses/delete")
    @RateLimited(resource = "bff-crm-address-delete")
    @Operation(summary = "删除会员地址", description = "小程序我的地址删除使用，逻辑删除后清理地址缓存。")
    public ApiResponse<Void> crmDeleteAddress(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmAddressActionSubmitRequest request
    ) {
        log.info("bff.crm.addresses.delete platform={} appId={} addressNo={}",
                user.platform(), user.appId(), request.addressNo());
        return memberClient.deleteAddress(new CrmMemberAddressActionRequest(identity(user), request.addressNo()));
    }

    @PostMapping("/crm/addresses/default")
    @RateLimited(resource = "bff-crm-address-default")
    @Operation(summary = "设置默认地址", description = "小程序我的地址设置默认地址使用。")
    public ApiResponse<BffCrmMemberAddressView> crmSetDefaultAddress(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmAddressActionSubmitRequest request
    ) {
        log.info("bff.crm.addresses.default platform={} appId={} addressNo={}",
                user.platform(), user.appId(), request.addressNo());
        return mapAddressResponse(memberClient.setDefaultAddress(new CrmMemberAddressActionRequest(identity(user), request.addressNo())));
    }

    @GetMapping("/crm/member-code")
    @RateLimited(resource = "bff-crm-member-code")
    @Operation(summary = "查询会员码", description = "小程序中间会员码入口使用，未绑定老会员时仍返回当前会员码内容。")
    public ApiResponse<BffCrmMemberCodeView> crmMemberCode(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.member-code platform={} appId={}", user.platform(), user.appId());
        return mapMemberCodeResponse(memberClient.memberCode(identity(user)));
    }

    @PostMapping("/crm/legacy-bind")
    @RateLimited(resource = "bff-crm-legacy-bind")
    @Operation(summary = "绑定老会员", description = "小程序老会员绑定页使用，按手机号绑定老会员档案。")
    public ApiResponse<BffCrmLegacyMemberBindView> crmLegacyBind(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmLegacyBindSubmitRequest request
    ) {
        log.info("bff.crm.legacy-bind platform={} appId={}", user.platform(), user.appId());
        return mapLegacyBindResponse(memberClient.bindLegacyMember(new CrmLegacyMemberBindRequest(identity(user), request.phone())));
    }

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(
                user.platform().name(),
                user.appId(),
                user.externalUserId()
        );
    }

    private ApiResponse<BffCrmMemberProfileView> mapProfileResponse(ApiResponse<CrmMemberProfileView> response) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_PROFILE_UNAVAILABLE", "会员资料服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.profile(response.data())
        );
    }

    private ApiResponse<BffCrmMemberCenterView> mapCenterResponse(
            ApiResponse<com.example.hellokitty.common.crm.CrmMemberCenterView> response
    ) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_CENTER_UNAVAILABLE", "会员中心服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.center(response.data())
        );
    }

    private ApiResponse<List<BffCrmMemberAddressView>> mapAddressesResponse(
            ApiResponse<List<CrmMemberAddressView>> response
    ) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_ADDRESS_UNAVAILABLE", "会员地址服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.addresses(response.data())
        );
    }

    private ApiResponse<BffCrmMemberAddressView> mapAddressResponse(ApiResponse<CrmMemberAddressView> response) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_ADDRESS_UNAVAILABLE", "会员地址服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.address(response.data())
        );
    }

    private ApiResponse<BffCrmMemberCodeView> mapMemberCodeResponse(ApiResponse<CrmMemberCodeView> response) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_CODE_UNAVAILABLE", "会员码服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.memberCode(response.data())
        );
    }

    private ApiResponse<BffCrmLegacyMemberBindView> mapLegacyBindResponse(
            ApiResponse<CrmLegacyMemberBindView> response
    ) {
        if (response == null) {
            return ApiResponse.failure("CRM_LEGACY_BIND_UNAVAILABLE", "老会员绑定服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.legacyBind(response.data())
        );
    }

    public record CrmAddressActionSubmitRequest(
            @NotBlank(message = "addressNo 不能为空")
            String addressNo
    ) {
    }

    public record CrmLegacyBindSubmitRequest(
            @NotBlank(message = "手机号不能为空")
            String phone
    ) {
    }
}
