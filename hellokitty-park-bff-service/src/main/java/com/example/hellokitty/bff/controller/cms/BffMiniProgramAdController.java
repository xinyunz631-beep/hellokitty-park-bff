package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序广告登录后读取接口。
 */
@Tag(name = "BFF 小程序广告接口", description = "小程序页面广告登录后读取入口")
@RestController
@RequestMapping("/api/bff/content/mini-program")
public class BffMiniProgramAdController {

    private static final Logger log = LoggerFactory.getLogger(BffMiniProgramAdController.class);

    private final AdminConfigClient adminConfigClient;

    public BffMiniProgramAdController(AdminConfigClient adminConfigClient) {
        this.adminConfigClient = adminConfigClient;
    }

    @GetMapping("/ads")
    @Operation(summary = "查询小程序广告", description = "小程序登录后读取，只返回启用页面、启用资源位、启用且在有效期内的广告。")
    @RateLimited(resource = "bff-mini-program-ads")
    public ApiResponse<MiniProgramAdPageAdsResponse> ads(@RequestParam String pagecode) {
        log.info("bff.content.mini-program.ads pagecode={}", pagecode);
        return adminConfigClient.miniProgramAds(pagecode);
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
}
