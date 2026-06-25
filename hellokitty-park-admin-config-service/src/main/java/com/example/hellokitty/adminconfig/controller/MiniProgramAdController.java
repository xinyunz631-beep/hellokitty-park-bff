package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdPageStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdPageUpsertRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdSlotStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdSlotUpsertRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdSortRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.mini.MiniProgramAdUpsertRequest;
import com.example.hellokitty.adminconfig.service.MiniProgramAdService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageView;
import com.example.hellokitty.common.miniapp.MiniProgramAdSlotView;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理平台小程序广告配置接口。
 */
@Tag(name = "后台小程序广告配置")
@RestController
@RequestMapping("/api/admin-config/content/mini-program")
public class MiniProgramAdController {

    private static final Logger log = LoggerFactory.getLogger(MiniProgramAdController.class);

    private final MiniProgramAdService miniProgramAdService;

    public MiniProgramAdController(MiniProgramAdService miniProgramAdService) {
        this.miniProgramAdService = miniProgramAdService;
    }

    @GetMapping("/ad-pages")
    @Operation(summary = "分页查询小程序广告页面", description = "管理平台页面配置列表。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-page-list")
    public ApiResponse<PageResult<MiniProgramAdPageView>> pages(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String pageCode,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询小程序广告页面 keyword={} pageCode={} status={} page={} size={}",
                keyword, pageCode, status, resolvedPage, resolvedSize);
        return ApiResponse.ok(miniProgramAdService.pages(keyword, pageCode, status, resolvedPage, resolvedSize));
    }

    @PostMapping("/ad-pages")
    @Operation(summary = "新增小程序广告页面", description = "新增页面配置。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-page-create")
    public ApiResponse<MiniProgramAdPageView> createPage(@Valid @RequestBody MiniProgramAdPageUpsertRequest request) {
        log.info("新增小程序广告页面 pageCode={}", request.pageCode());
        return ApiResponse.ok(miniProgramAdService.upsertPage(request));
    }

    @GetMapping("/ad-pages/{id}")
    @Operation(summary = "查询小程序广告页面详情", description = "id 使用 pageCode。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-page-detail")
    public ApiResponse<MiniProgramAdPageView> page(@PathVariable String id) {
        log.info("查询小程序广告页面详情 pageCode={}", id);
        return ApiResponse.ok(miniProgramAdService.page(id));
    }

    @PutMapping("/ad-pages/{id}")
    @Operation(summary = "编辑小程序广告页面", description = "id 使用 pageCode；请求体 pageCode 与 path 不一致时以请求体为准。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-page-update")
    public ApiResponse<MiniProgramAdPageView> updatePage(
            @PathVariable String id,
            @Valid @RequestBody MiniProgramAdPageUpsertRequest request
    ) {
        log.info("编辑小程序广告页面 pathPageCode={} requestPageCode={}", id, request.pageCode());
        return ApiResponse.ok(miniProgramAdService.upsertPage(request));
    }

    @PatchMapping("/ad-pages/{id}/status")
    @Operation(summary = "启停小程序广告页面", description = "status 支持 enabled/disabled。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-page-status")
    public ApiResponse<Void> updatePageStatus(
            @PathVariable String id,
            @Valid @RequestBody MiniProgramAdPageStatusUpdateRequest request
    ) {
        log.info("启停小程序广告页面 pageCode={} status={}", id, request.status());
        miniProgramAdService.updatePageStatus(id, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/ad-pages/{id}")
    @Operation(summary = "删除小程序广告页面", description = "逻辑删除广告页面，id 支持 page.id/pageCode/pageNo。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-page-delete")
    public ApiResponse<Void> deletePage(@PathVariable String id) {
        log.info("删除小程序广告页面 id={}", id);
        miniProgramAdService.deletePage(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/ad-slots")
    @Operation(summary = "分页查询小程序广告资源位", description = "可按 pageCode 过滤。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-slot-list")
    public ApiResponse<PageResult<MiniProgramAdSlotView>> slots(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String pageId,
            @RequestParam(required = false) String pageCode,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询小程序广告资源位 keyword={} pageId={} pageCode={} status={} page={} size={}",
                keyword, pageId, pageCode, status, resolvedPage, resolvedSize);
        return ApiResponse.ok(miniProgramAdService.slots(keyword, pageId, pageCode, status, resolvedPage, resolvedSize));
    }

    @PostMapping("/ad-slots")
    @Operation(summary = "新增小程序广告资源位", description = "新增页面下资源位。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-slot-create")
    public ApiResponse<MiniProgramAdSlotView> createSlot(@Valid @RequestBody MiniProgramAdSlotUpsertRequest request) {
        log.info("新增小程序广告资源位 pageId={} pageCode={} slotCode={}", request.pageId(), request.pageCode(), request.slotCode());
        return ApiResponse.ok(miniProgramAdService.upsertSlot(request));
    }

    @GetMapping("/ad-slots/{id}")
    @Operation(summary = "查询小程序广告资源位详情", description = "id 使用 slotCode。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-slot-detail")
    public ApiResponse<MiniProgramAdSlotView> slot(@PathVariable String id) {
        log.info("查询小程序广告资源位详情 slotCode={}", id);
        return ApiResponse.ok(miniProgramAdService.slot(id));
    }

    @PutMapping("/ad-slots/{id}")
    @Operation(summary = "编辑小程序广告资源位", description = "id 使用 slotCode；请求体 slotCode 与 path 不一致时以请求体为准。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-slot-update")
    public ApiResponse<MiniProgramAdSlotView> updateSlot(
            @PathVariable String id,
            @Valid @RequestBody MiniProgramAdSlotUpsertRequest request
    ) {
        log.info("编辑小程序广告资源位 pathSlotId={} requestSlotCode={}", id, request.slotCode());
        return ApiResponse.ok(miniProgramAdService.upsertSlot(request));
    }

    @PatchMapping("/ad-slots/{id}/status")
    @Operation(summary = "启停小程序广告资源位", description = "status 支持 enabled/disabled。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-slot-status")
    public ApiResponse<Void> updateSlotStatus(
            @PathVariable String id,
            @Valid @RequestBody MiniProgramAdSlotStatusUpdateRequest request
    ) {
        log.info("启停小程序广告资源位 slotCode={} status={}", id, request.status());
        miniProgramAdService.updateSlotStatus(id, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/ad-slots/{id}")
    @Operation(summary = "删除小程序广告资源位", description = "逻辑删除广告资源位，id 支持 slot.id/slotCode/slotNo。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-slot-delete")
    public ApiResponse<Void> deleteSlot(@PathVariable String id) {
        log.info("删除小程序广告资源位 id={}", id);
        miniProgramAdService.deleteSlot(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/ads")
    @Operation(summary = "查询小程序广告", description = "带 pagecode/pageCode 时返回页面聚合结构；不带时返回广告分页。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-list")
    public ApiResponse<Object> ads(
            @RequestParam(required = false) String pagecode,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String pageId,
            @RequestParam(required = false) String pageCode,
            @RequestParam(required = false) String slotId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        String resolvedPageCode = StringUtils.hasText(pagecode) ? pagecode : pageCode;
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询小程序广告 pageCode={} keyword={} slotId={} status={} page={} size={}",
                resolvedPageCode, keyword, slotId, status, resolvedPage, resolvedSize);
        if (StringUtils.hasText(pagecode)) {
            return ApiResponse.ok(miniProgramAdService.pageAds(pagecode));
        }
        return ApiResponse.ok(miniProgramAdService.ads(keyword, pageId, resolvedPageCode, slotId, status, resolvedPage, resolvedSize));
    }

    @PostMapping("/ads")
    @Operation(summary = "新增小程序广告", description = "新增广告内容。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-create")
    public ApiResponse<MiniProgramAdView> createAd(@Valid @RequestBody MiniProgramAdUpsertRequest request) {
        log.info("新增小程序广告 pageCode={} slotId={} slotCode={} adNo={} adCode={}",
                request.pageCode(), request.slotId(), request.slotCode(), request.adNo(), request.adCode());
        return ApiResponse.ok(miniProgramAdService.upsertAd(null, request));
    }

    @GetMapping("/ads/{id}")
    @Operation(summary = "查询小程序广告详情", description = "id 使用 adNo。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-detail")
    public ApiResponse<MiniProgramAdView> ad(@PathVariable String id) {
        log.info("查询小程序广告详情 adNo={}", id);
        return ApiResponse.ok(miniProgramAdService.ad(id));
    }

    @PutMapping("/ads/{id}")
    @Operation(summary = "编辑小程序广告", description = "id 使用 adNo。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-update")
    public ApiResponse<MiniProgramAdView> updateAd(
            @PathVariable String id,
            @Valid @RequestBody MiniProgramAdUpsertRequest request
    ) {
        log.info("编辑小程序广告 adId={} pageCode={} slotId={} slotCode={}", id, request.pageCode(), request.slotId(), request.slotCode());
        return ApiResponse.ok(miniProgramAdService.upsertAd(id, request));
    }

    @PatchMapping("/ads/{id}/status")
    @Operation(summary = "启停小程序广告", description = "status 支持 enabled/disabled。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-status")
    public ApiResponse<Void> updateAdStatus(
            @PathVariable String id,
            @Valid @RequestBody MiniProgramAdStatusUpdateRequest request
    ) {
        log.info("启停小程序广告 adNo={} status={}", id, request.status());
        miniProgramAdService.updateAdStatus(id, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/ads/{id}")
    @Operation(summary = "删除小程序广告", description = "逻辑删除广告，id 支持 ad.id/adNo。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-delete")
    public ApiResponse<Void> deleteAd(@PathVariable String id) {
        log.info("删除小程序广告 id={}", id);
        miniProgramAdService.deleteAd(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/ads/sort")
    @Operation(summary = "调整小程序广告排序", description = "按同一页面和资源位内的广告编号顺序更新排序值。")
    @RateLimited(resource = "admin-config-http-mini-program-ad-sort")
    public ApiResponse<java.util.List<MiniProgramAdView>> sortAds(@Valid @RequestBody MiniProgramAdSortRequest request) {
        int count = request.orderedIds() == null ? (request.adNos() == null ? 0 : request.adNos().size()) : request.orderedIds().size();
        log.info("调整小程序广告排序 pageId={} pageCode={} slotId={} slotCode={} count={}",
                request.pageId(), request.pageCode(), request.slotId(), request.slotCode(), count);
        return ApiResponse.ok(miniProgramAdService.sortAds(request));
    }
}
