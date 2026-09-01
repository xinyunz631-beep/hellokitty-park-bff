package com.example.hellokitty.bff.controller.crm;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.crm.BffCrmLegacyMemberBindView;
import com.example.hellokitty.bff.crm.BffCrmMemberAddressView;
import com.example.hellokitty.bff.crm.BffCrmMemberCenterView;
import com.example.hellokitty.bff.crm.BffCrmMemberCodeView;
import com.example.hellokitty.bff.crm.BffCrmGrowthRecordView;
import com.example.hellokitty.bff.crm.BffCrmGrowthView;
import com.example.hellokitty.bff.crm.BffCrmMemberProfileView;
import com.example.hellokitty.bff.crm.BffCrmViews;
import com.example.hellokitty.bff.mall.BffMallFavoriteService;
import com.example.hellokitty.bff.miniprogram.MiniProgramIdentityClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneCredential;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneNumber;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.crm.CrmMemberAddressActionRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberCodeView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRecordView;
import com.example.hellokitty.common.crm.CrmMemberGrowthView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * 面向小程序的会员 CRM 聚合接口。
 */
@Tag(name = "BFF CRM 会员接口", description = "会员资料、地址、会员码和老会员绑定")
@RestController
@RequestMapping("/api/bff/crm")
public class BffCrmController {

    private static final Logger log = LoggerFactory.getLogger(BffCrmController.class);

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private final MemberClient memberClient;
    private final BffMallFavoriteService bffMallFavoriteService;
    private final MiniProgramIdentityClient miniProgramIdentityClient;
    private final ObjectMapper objectMapper;

    public BffCrmController(
            MemberClient memberClient,
            BffMallFavoriteService bffMallFavoriteService,
            MiniProgramIdentityClient miniProgramIdentityClient,
            ObjectMapper objectMapper
    ) {
        this.memberClient = memberClient;
        this.bffMallFavoriteService = bffMallFavoriteService;
        this.miniProgramIdentityClient = miniProgramIdentityClient;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/center")
    @RateLimited(resource = "bff-crm-center")
    @Operation(summary = "查询会员中心聚合数据", description = "小程序会员页顶部资料、等级规则和当前等级权益。")
    public ApiResponse<BffCrmMemberCenterView> center(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.center platform={} appId={}", user.platform(), user.appId());
        return mapCenterResponse(memberClient.center(identity(user)), mallFavoriteCount(user));
    }

    @GetMapping("/growth")
    @RateLimited(resource = "bff-crm-growth")
    @Operation(summary = "查询成长值聚合数据", description = "返回小程序成长值首页和明细页共用的会员摘要、等级说明和最近流水。")
    public ApiResponse<BffCrmGrowthView> growth(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.growth platform={} appId={}", user.platform(), user.appId());
        return mapGrowthResponse(memberClient.growth(identity(user)));
    }

    @GetMapping("/growth/records")
    @RateLimited(resource = "bff-crm-growth-records")
    @Operation(summary = "查询成长值流水", description = "返回当前会员的真实成长值流水，按发生时间倒序。")
    public ApiResponse<List<BffCrmGrowthRecordView>> growthRecords(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.growth.records platform={} appId={}", user.platform(), user.appId());
        return mapGrowthRecordsResponse(memberClient.growthRecords(identity(user)));
    }

    @GetMapping("/profile")
    @RateLimited(resource = "bff-crm-profile")
    @Operation(summary = "查询会员资料", description = "小程序个人资料页使用。")
    public ApiResponse<BffCrmMemberProfileView> profile(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.profile platform={} appId={}", user.platform(), user.appId());
        return mapProfileResponse(memberClient.profile(identity(user)), mallFavoriteCount(user));
    }

    @PostMapping("/profile")
    @RateLimited(resource = "bff-crm-profile-save")
    @Operation(summary = "保存会员资料", description = "小程序个人资料编辑使用，POST 接口需要携带 BFF 签名头。")
    public ApiResponse<BffCrmMemberProfileView> updateProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmMemberProfileUpdateRequest request
    ) {
        log.info("bff.crm.profile.save platform={} appId={}", user.platform(), user.appId());
        return mapProfileResponse(
                memberClient.updateProfile(new CrmMemberProfileSaveRequest(identity(user), request)),
                mallFavoriteCount(user)
        );
    }

    @GetMapping("/addresses")
    @RateLimited(resource = "bff-crm-addresses")
    @Operation(summary = "查询会员地址列表", description = "小程序我的地址入口使用。")
    public ApiResponse<List<BffCrmMemberAddressView>> addresses(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.addresses platform={} appId={}", user.platform(), user.appId());
        return mapAddressesResponse(memberClient.addresses(identity(user)));
    }

    @PostMapping("/addresses")
    @RateLimited(resource = "bff-crm-address-save")
    @Operation(summary = "保存会员地址", description = "小程序我的地址新增/编辑使用，保存后清理地址缓存。")
    public ApiResponse<BffCrmMemberAddressView> saveAddress(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmMemberAddressUpdateRequest request
    ) {
        log.info("bff.crm.addresses.save platform={} appId={} addressNo={}",
                user.platform(), user.appId(), request.addressNo());
        return mapAddressResponse(memberClient.saveAddress(new CrmMemberAddressSaveRequest(identity(user), request)));
    }

    @PostMapping("/addresses/delete")
    @RateLimited(resource = "bff-crm-address-delete")
    @Operation(summary = "删除会员地址", description = "小程序我的地址删除使用，逻辑删除后清理地址缓存。")
    public ApiResponse<Void> deleteAddress(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmAddressActionSubmitRequest request
    ) {
        log.info("bff.crm.addresses.delete platform={} appId={} addressNo={}",
                user.platform(), user.appId(), request.addressNo());
        return memberClient.deleteAddress(new CrmMemberAddressActionRequest(identity(user), request.addressNo()));
    }

    @PostMapping("/addresses/default")
    @RateLimited(resource = "bff-crm-address-default")
    @Operation(summary = "设置默认地址", description = "小程序我的地址设置默认地址使用。")
    public ApiResponse<BffCrmMemberAddressView> setDefaultAddress(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmAddressActionSubmitRequest request
    ) {
        log.info("bff.crm.addresses.default platform={} appId={} addressNo={}",
                user.platform(), user.appId(), request.addressNo());
        return mapAddressResponse(memberClient.setDefaultAddress(new CrmMemberAddressActionRequest(identity(user), request.addressNo())));
    }

    @GetMapping("/member-code")
    @RateLimited(resource = "bff-crm-member-code")
    @Operation(summary = "查询会员码", description = "小程序中间会员码入口使用，未绑定老会员时仍返回当前会员码内容。")
    public ApiResponse<BffCrmMemberCodeView> memberCode(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.crm.member-code platform={} appId={}", user.platform(), user.appId());
        return mapMemberCodeResponse(memberClient.memberCode(identity(user)));
    }

    @PostMapping("/legacy-bind")
    @RateLimited(resource = "bff-crm-legacy-bind")
    @Operation(summary = "绑定老会员", description = "小程序老会员绑定页使用，按微信手机号授权 code 服务端换取手机号并绑定老会员档案。")
    public ApiResponse<BffCrmLegacyMemberBindView> bindLegacyMember(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CrmLegacyBindSubmitRequest request
    ) {
        log.info("bff.crm.legacy-bind platform={} appId={}", user.platform(), user.appId());
        try {
            MiniProgramPhoneNumber phoneNumber = miniProgramIdentityClient.getPhoneNumber(
                    user.platform(),
                    user.appId(),
                    new MiniProgramPhoneCredential(request.code(), request.response(), request.encryptedData(), request.sign(), request.signType())
            );
            String profilePhone = phoneNumber == null ? null : phoneNumber.profilePhone();
            if (!StringUtils.hasText(profilePhone)) {
                throw new BizException("MINI_PROGRAM_PHONE_MISSING", "小程序手机号授权未返回可绑定手机号");
            }
            return mapLegacyBindResponse(memberClient.bindLegacyMember(new CrmLegacyMemberBindRequest(identity(user), profilePhone)));
        } catch (RuntimeException exception) {
            FeignException feignException = findFeignException(exception);
            if (feignException == null) {
                throw exception;
            }
            return upstreamFailure(feignException, "CRM_LEGACY_BIND_UNAVAILABLE", "老会员绑定服务暂不可用");
        }
    }

    private FeignException findFeignException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof FeignException feignException) {
                return feignException;
            }
            current = current.getCause();
        }
        return null;
    }

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(
                user.platform().name(),
                user.appId(),
                user.externalUserId()
        );
    }

    private Integer mallFavoriteCount(AuthenticatedUser user) {
        try {
            return bffMallFavoriteService.favoriteCount(user);
        } catch (RuntimeException exception) {
            log.warn("bff.crm.favorite-count.degraded platform={} appId={} message={}",
                    user.platform(), user.appId(), exception.getMessage());
            return null;
        }
    }

    private ApiResponse<BffCrmMemberProfileView> mapProfileResponse(
            ApiResponse<CrmMemberProfileView> response,
            Integer favoriteCountOverride
    ) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_PROFILE_UNAVAILABLE", "会员资料服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.profile(response.data(), favoriteCountOverride)
        );
    }

    private ApiResponse<BffCrmMemberCenterView> mapCenterResponse(
            ApiResponse<CrmMemberCenterView> response,
            Integer favoriteCountOverride
    ) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_CENTER_UNAVAILABLE", "会员中心服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.center(response.data(), favoriteCountOverride)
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

    private ApiResponse<BffCrmGrowthView> mapGrowthResponse(ApiResponse<CrmMemberGrowthView> response) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_GROWTH_UNAVAILABLE", "成长值服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.growth(response.data())
        );
    }

    private ApiResponse<List<BffCrmGrowthRecordView>> mapGrowthRecordsResponse(
            ApiResponse<List<CrmMemberGrowthRecordView>> response
    ) {
        if (response == null) {
            return ApiResponse.failure("CRM_MEMBER_GROWTH_RECORD_UNAVAILABLE", "成长值流水服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffCrmViews.growthRecords(response.data())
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

    private String firstText(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    public record CrmAddressActionSubmitRequest(
            @NotBlank(message = "addressNo 不能为空")
            String addressNo
    ) {
    }

    public record CrmLegacyBindSubmitRequest(
            @NotBlank(message = "手机号授权 code 不能为空")
            String code,

            String response,

            String encryptedData,

            String sign,

            String signType
    ) {
    }
}
