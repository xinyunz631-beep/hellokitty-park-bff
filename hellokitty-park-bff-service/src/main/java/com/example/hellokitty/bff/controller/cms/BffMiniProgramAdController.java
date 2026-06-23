package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.cms.BffMiniProgramAdConfigView;
import com.example.hellokitty.bff.cms.BffMiniProgramAdViews;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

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

    private final AdminConfigClient adminConfigClient;
    private final ObjectMapper objectMapper;

    public BffMiniProgramAdController(AdminConfigClient adminConfigClient, ObjectMapper objectMapper) {
        this.adminConfigClient = adminConfigClient;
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
            ApiResponse<com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse> upstream = adminConfigClient.miniProgramAds(resolvedPageCode);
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
    @Operation(summary = "按资源位查询小程序广告", description = "小程序登录后按资源位读取可见广告，适用于查看更多列表页。")
    @RateLimited(resource = "bff-mini-program-slot-ads")
    public ApiResponse<List<MiniProgramAdView>> slotAds(@PathVariable String slotCode) {
        log.info("bff.content.mini-program.slot-ads slotCode={}", slotCode);
        return adminConfigClient.miniProgramSlotAds(slotCode);
    }

    @GetMapping("/ads/{id}")
    @Operation(summary = "查询单个小程序广告", description = "小程序登录后读取，不可见广告返回业务错误。")
    @RateLimited(resource = "bff-mini-program-ad-detail")
    public ApiResponse<MiniProgramAdView> ad(@PathVariable String id) {
        log.info("bff.content.mini-program.ad-detail adNo={}", id);
        return adminConfigClient.miniProgramAd(id);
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

    private Map<String, List<BffMiniProgramAdConfigView>> emptySlotMap() {
        return new LinkedHashMap<>();
    }

    private boolean isPageNotFound(String code) {
        return "ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND".equalsIgnoreCase(code);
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
}
