package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.bff.cms.BffMiniProgramAdConfigDetailView;
import com.example.hellokitty.bff.cms.BffMiniProgramAdConfigView;
import com.example.hellokitty.bff.cms.BffMiniProgramAdViews;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeRequest;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeStateView;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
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
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小程序广告登录后读取接口。
 */
@Tag(name = "BFF 小程序广告接口", description = "小程序页面广告登录后读取入口")
@RestController
@RequestMapping("/api/bff/content/mini-program")
public class BffMiniProgramAdController {

    private static final Logger log = LoggerFactory.getLogger(BffMiniProgramAdController.class);
    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private final MenuClient menuClient;
    private final ObjectMapper objectMapper;

    public BffMiniProgramAdController(MenuClient menuClient, ObjectMapper objectMapper) {
        this.menuClient = menuClient;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/ads")
    @Operation(summary = "查询小程序广告", description = "小程序登录后读取，只返回启用页面、启用资源位、启用且在有效期内的广告；data 直接返回 slotCode -> ads[] 的资源位 map。")
    @RateLimited(resource = "bff-mini-program-ads")
    public ApiResponse<Map<String, List<BffMiniProgramAdConfigView>>> ads(
            @RequestParam(required = false) String pagecode,
            @RequestParam(required = false) String pageCode
    ) {
        String resolvedPageCode = firstText(pagecode, pageCode);
        log.info("bff.content.mini-program.ads pagecode={}", resolvedPageCode);
        try {
            ApiResponse<com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse> upstream = menuClient.miniProgramAds(resolvedPageCode);
            if (upstream == null) {
                return ApiResponse.failure("BFF_MINI_PROGRAM_ADS_UNAVAILABLE", "小程序广告服务暂不可用");
            }
            if (!upstream.success()) {
                if (isPageNotFound(upstream.code())) {
                    return ApiResponse.ok(emptySlotMap());
                }
                return ApiResponse.failure(
                        firstText(upstream.code(), "BFF_MINI_PROGRAM_ADS_UNAVAILABLE"),
                        firstText(upstream.message(), "小程序广告服务暂不可用")
                );
            }
            return ApiResponse.ok(BffMiniProgramAdViews.toSlotMap(upstream.data(), objectMapper));
        } catch (FeignException exception) {
            return upstreamMiniProgramAdsFailure(exception);
        }
    }

    @GetMapping("/slots/{slotCode}/ads")
    @Operation(summary = "按资源位查询小程序广告", description = "小程序登录后按资源位读取可见广告；data 直接返回 {slotCode: ads[]}，资源位不存在或暂无可见广告时返回空数组。")
    @RateLimited(resource = "bff-mini-program-slot-ads")
    public ApiResponse<Map<String, List<BffMiniProgramAdConfigView>>> slotAds(@PathVariable String slotCode) {
        log.info("bff.content.mini-program.slot-ads slotCode={}", slotCode);
        try {
            ApiResponse<List<MiniProgramAdView>> upstream = menuClient.miniProgramSlotAds(slotCode);
            if (upstream == null) {
                return ApiResponse.failure("BFF_MINI_PROGRAM_SLOT_ADS_UNAVAILABLE", "小程序广告资源位服务暂不可用");
            }
            if (!upstream.success()) {
                if (isSlotInvisible(upstream.code())) {
                    return ApiResponse.ok(emptySlotMap(slotCode));
                }
                return ApiResponse.failure(
                        firstText(upstream.code(), "BFF_MINI_PROGRAM_SLOT_ADS_UNAVAILABLE"),
                        firstText(upstream.message(), "小程序广告资源位服务暂不可用")
                );
            }
            return ApiResponse.ok(BffMiniProgramAdViews.toSlotMap(slotCode, upstream.data(), objectMapper));
        } catch (FeignException exception) {
            return upstreamSlotAdsFailure(slotCode, exception);
        }
    }

    @GetMapping("/ads/{id}")
    @Operation(summary = "查询单个小程序广告", description = "小程序登录后读取广告详情，返回统一 C 端 DTO；不可见广告返回稳定业务码。")
    @RateLimited(resource = "bff-mini-program-ad-detail")
    public ApiResponse<BffMiniProgramAdConfigDetailView> ad(@PathVariable String id) {
        log.info("bff.content.mini-program.ad-detail adNo={}", id);
        try {
            ApiResponse<MiniProgramAdView> upstream = menuClient.miniProgramAd(id);
            if (upstream == null) {
                return ApiResponse.failure("BFF_MINI_PROGRAM_AD_UNAVAILABLE", "小程序广告详情服务暂不可用");
            }
            if (!upstream.success()) {
                if (isAdInvisible(upstream.code())) {
                    return ApiResponse.failure("BFF_MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见");
                }
                return ApiResponse.failure(
                        firstText(upstream.code(), "BFF_MINI_PROGRAM_AD_UNAVAILABLE"),
                        firstText(upstream.message(), "小程序广告详情服务暂不可用")
                );
            }
            return ApiResponse.ok(BffMiniProgramAdViews.toDetailView(upstream.data(), objectMapper));
        } catch (FeignException exception) {
            return upstreamMiniProgramAdFailure(exception);
        }
    }

    @GetMapping("/ads/{id}/like")
    @Operation(summary = "查询单个小程序广告喜欢状态", description = "按当前登录用户和可见广告返回喜欢状态与实时总数。")
    @RateLimited(resource = "bff-mini-program-ad-like-state")
    public ApiResponse<MiniProgramAdLikeStateView> adLike(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String id
    ) {
        log.info("bff.content.mini-program.ad-like-state adNo={}", id);
        try {
            ApiResponse<MiniProgramAdLikeStateView> upstream = menuClient.miniProgramAdLike(id, userKey(user));
            return mapAdLikeResponse(upstream);
        } catch (FeignException exception) {
            return upstreamMiniProgramAdLikeFailure(exception);
        }
    }

    @PostMapping("/ads/{id}/like")
    @Operation(summary = "更新单个小程序广告喜欢状态", description = "按当前登录用户写入喜欢/取消喜欢，并返回最新状态与总数。")
    @RateLimited(resource = "bff-mini-program-ad-like-update")
    public ApiResponse<MiniProgramAdLikeStateView> updateAdLike(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String id,
            @RequestBody MiniProgramAdLikeRequest request
    ) {
        boolean liked = request == null || request.liked() == null || request.liked();
        log.info("bff.content.mini-program.ad-like-update adNo={} liked={}", id, liked);
        try {
            ApiResponse<MiniProgramAdLikeStateView> upstream = menuClient.updateMiniProgramAdLike(
                    id,
                    new MiniProgramAdLikeRequest(userKey(user), liked)
            );
            return mapAdLikeResponse(upstream);
        } catch (FeignException exception) {
            return upstreamMiniProgramAdLikeFailure(exception);
        }
    }

    private ApiResponse<Map<String, List<BffMiniProgramAdConfigView>>> upstreamMiniProgramAdsFailure(FeignException exception) {
        String body = exception.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_ADS_UNAVAILABLE", "小程序广告服务暂不可用");
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(asString(response.get("code")), "BFF_MINI_PROGRAM_ADS_UNAVAILABLE");
            if (isPageNotFound(code)) {
                return ApiResponse.ok(emptySlotMap());
            }
            String message = firstText(asString(response.get("message")), "小程序广告服务暂不可用");
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_ADS_UNAVAILABLE", "小程序广告服务暂不可用");
        }
    }

    private ApiResponse<Map<String, List<BffMiniProgramAdConfigView>>> upstreamSlotAdsFailure(String slotCode, FeignException exception) {
        String body = exception.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_SLOT_ADS_UNAVAILABLE", "小程序广告资源位服务暂不可用");
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(asString(response.get("code")), "BFF_MINI_PROGRAM_SLOT_ADS_UNAVAILABLE");
            if (isSlotInvisible(code)) {
                return ApiResponse.ok(emptySlotMap(slotCode));
            }
            String message = firstText(asString(response.get("message")), "小程序广告资源位服务暂不可用");
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_SLOT_ADS_UNAVAILABLE", "小程序广告资源位服务暂不可用");
        }
    }

    private ApiResponse<BffMiniProgramAdConfigDetailView> upstreamMiniProgramAdFailure(FeignException exception) {
        String body = exception.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_AD_UNAVAILABLE", "小程序广告详情服务暂不可用");
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(asString(response.get("code")), "BFF_MINI_PROGRAM_AD_UNAVAILABLE");
            if (isAdInvisible(code)) {
                return ApiResponse.failure("BFF_MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见");
            }
            String message = firstText(asString(response.get("message")), "小程序广告详情服务暂不可用");
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_AD_UNAVAILABLE", "小程序广告详情服务暂不可用");
        }
    }

    private ApiResponse<MiniProgramAdLikeStateView> mapAdLikeResponse(ApiResponse<MiniProgramAdLikeStateView> upstream) {
        if (upstream == null) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_AD_LIKE_UNAVAILABLE", "小程序广告喜欢服务暂不可用");
        }
        if (!upstream.success()) {
            if (isAdInvisible(upstream.code())) {
                return ApiResponse.failure("BFF_MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见");
            }
            return ApiResponse.failure(
                    firstText(upstream.code(), "BFF_MINI_PROGRAM_AD_LIKE_UNAVAILABLE"),
                    firstText(upstream.message(), "小程序广告喜欢服务暂不可用")
            );
        }
        return ApiResponse.ok(upstream.data());
    }

    private ApiResponse<MiniProgramAdLikeStateView> upstreamMiniProgramAdLikeFailure(FeignException exception) {
        String body = exception.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_AD_LIKE_UNAVAILABLE", "小程序广告喜欢服务暂不可用");
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(asString(response.get("code")), "BFF_MINI_PROGRAM_AD_LIKE_UNAVAILABLE");
            if (isAdInvisible(code)) {
                return ApiResponse.failure("BFF_MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见");
            }
            String message = firstText(asString(response.get("message")), "小程序广告喜欢服务暂不可用");
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure("BFF_MINI_PROGRAM_AD_LIKE_UNAVAILABLE", "小程序广告喜欢服务暂不可用");
        }
    }

    private Map<String, List<BffMiniProgramAdConfigView>> emptySlotMap() {
        return new LinkedHashMap<>();
    }

    private Map<String, List<BffMiniProgramAdConfigView>> emptySlotMap(String slotCode) {
        LinkedHashMap<String, List<BffMiniProgramAdConfigView>> result = new LinkedHashMap<>();
        if (StringUtils.hasText(slotCode)) {
            result.put(slotCode, List.of());
        }
        return result;
    }

    private boolean isPageNotFound(String code) {
        return "ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND".equalsIgnoreCase(code);
    }

    private boolean isSlotInvisible(String code) {
        return "MINI_PROGRAM_AD_SLOT_NOT_VISIBLE".equalsIgnoreCase(code)
                || "ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND".equalsIgnoreCase(code)
                || "ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND".equalsIgnoreCase(code);
    }

    private boolean isAdInvisible(String code) {
        return "MINI_PROGRAM_AD_NOT_VISIBLE".equalsIgnoreCase(code)
                || "ADMIN_MINI_PROGRAM_AD_NOT_FOUND".equalsIgnoreCase(code);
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
        return null;
    }

    private String userKey(AuthenticatedUser user) {
        if (user == null || !StringUtils.hasText(user.externalUserId())) {
            throw new BizException("BFF_MINI_PROGRAM_AD_LIKE_LOGIN_REQUIRED", "请先登录后再喜欢项目");
        }
        String platform = user.platform() == null ? "UNKNOWN" : user.platform().name();
        String value = platform + ":" + firstText(user.appId(), "unknown") + ":" + user.externalUserId();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return "MP_USER_" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 算法不可用", exception);
        }
    }
}
