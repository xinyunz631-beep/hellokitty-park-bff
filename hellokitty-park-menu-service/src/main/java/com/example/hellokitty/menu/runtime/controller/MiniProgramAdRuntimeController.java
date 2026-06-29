package com.example.hellokitty.menu.runtime.controller;

import com.example.hellokitty.menu.runtime.content.MiniProgramAdRuntimeService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeRequest;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeStateView;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * BFF 调用的 menu runtime 小程序广告只读接口。
 */
@Tag(name = "后台小程序广告内部只读接口")
@RestController
@RequestMapping("/api/menu/runtime/content/mini-program")
public class MiniProgramAdRuntimeController {

    private static final Logger log = LoggerFactory.getLogger(MiniProgramAdRuntimeController.class);

    private final MiniProgramAdRuntimeService miniProgramAdRuntimeService;

    public MiniProgramAdRuntimeController(MiniProgramAdRuntimeService miniProgramAdRuntimeService) {
        this.miniProgramAdRuntimeService = miniProgramAdRuntimeService;
    }

    @GetMapping("/ads")
    @Operation(summary = "查询小程序可见广告聚合", description = "BFF 使用，只返回启用且在有效期内的数据。")
    @RateLimited(resource = "menu-runtime-http-mini-program-visible-ad-list")
    public ApiResponse<MiniProgramAdPageAdsResponse> visibleAds(
            @RequestParam(required = false) String pagecode,
            @RequestParam(required = false) String pageCode
    ) {
        String resolvedPageCode = StringUtils.hasText(pagecode) ? pagecode : pageCode;
        log.info("内部查询小程序可见广告 pageCode={}", resolvedPageCode);
        return ApiResponse.ok(miniProgramAdRuntimeService.visiblePageAds(resolvedPageCode));
    }

    @GetMapping("/slots/{slotCode}/ads")
    @Operation(summary = "按资源位查询小程序可见广告", description = "BFF 使用，只返回启用页面、启用资源位、启用且在有效期内的广告。")
    @RateLimited(resource = "menu-runtime-http-mini-program-visible-slot-ad-list")
    public ApiResponse<List<MiniProgramAdView>> visibleSlotAds(@PathVariable String slotCode) {
        log.info("内部按资源位查询小程序可见广告 slotCode={}", slotCode);
        return ApiResponse.ok(miniProgramAdRuntimeService.visibleSlotAds(slotCode));
    }

    @GetMapping("/ads/{id}")
    @Operation(summary = "查询单个小程序可见广告", description = "BFF 使用，不可见广告返回业务错误。")
    @RateLimited(resource = "menu-runtime-http-mini-program-visible-ad-detail")
    public ApiResponse<MiniProgramAdView> visibleAd(@PathVariable String id) {
        log.info("内部查询单个小程序可见广告 adNo={}", id);
        return ApiResponse.ok(miniProgramAdRuntimeService.visibleAd(id));
    }

    @GetMapping("/ads/{id}/like")
    @Operation(summary = "查询单个小程序可见广告喜欢状态", description = "BFF 使用，返回当前用户喜欢状态和实时喜欢总数。")
    @RateLimited(resource = "menu-runtime-http-mini-program-ad-like-state")
    public ApiResponse<MiniProgramAdLikeStateView> adLike(
            @PathVariable String id,
            @RequestParam(required = false) String userKey
    ) {
        log.info("内部查询单个小程序可见广告喜欢状态 adNo={}", id);
        return ApiResponse.ok(miniProgramAdRuntimeService.adLike(id, userKey));
    }

    @PostMapping("/ads/{id}/like")
    @Operation(summary = "更新单个小程序可见广告喜欢状态", description = "BFF 使用，按服务端用户键写入喜欢/取消喜欢。")
    @RateLimited(resource = "menu-runtime-http-mini-program-ad-like-update")
    public ApiResponse<MiniProgramAdLikeStateView> updateAdLike(
            @PathVariable String id,
            @RequestBody MiniProgramAdLikeRequest request
    ) {
        log.info("内部更新单个小程序可见广告喜欢状态 adNo={} liked={}", id, request == null ? null : request.liked());
        return ApiResponse.ok(miniProgramAdRuntimeService.updateAdLike(id, request));
    }
}
