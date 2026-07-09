package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.content.ParkGuidePageView;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeRequest;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeStateView;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 菜单服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-menu-service", path = "/api/menu")
public interface MenuClient extends ModuleStatusClient {

    /**
     * 查询购票列表。
     */
    @GetMapping("/purchase/list")
    ApiResponse<List<PurchaseMenuItemView>> purchaseMenus(@RequestParam("sceneType") String sceneType);

    /**
     * 查询购票详情。
     */
    @GetMapping("/purchase/{menuNo}")
    ApiResponse<PurchaseMenuItemView> purchaseMenu(@PathVariable("menuNo") String menuNo);

    @GetMapping("/runtime/cms/resources/active")
    ApiResponse<List<CmsResourceSlotView>> activeCmsResources(
            @RequestParam("sceneType") String sceneType,
            @RequestParam("pageCode") String pageCode
    );

    @GetMapping("/runtime/cms/resources/{slotCode}")
    ApiResponse<CmsResourceSlotView> cmsResource(@PathVariable("slotCode") String slotCode);

    @GetMapping("/runtime/content/park-guide")
    ApiResponse<ParkGuidePageView> parkGuide();

    @GetMapping("/runtime/content/mini-program/ads")
    ApiResponse<MiniProgramAdPageAdsResponse> miniProgramAds(@RequestParam("pagecode") String pagecode);

    @GetMapping("/runtime/content/mini-program/slots/{slotCode}/ads")
    ApiResponse<List<MiniProgramAdView>> miniProgramSlotAds(@PathVariable("slotCode") String slotCode);

    @GetMapping("/runtime/content/mini-program/ads/{adNo}")
    ApiResponse<MiniProgramAdView> miniProgramAd(@PathVariable("adNo") String adNo);

    @GetMapping("/runtime/content/mini-program/ads/{adNo}/like")
    ApiResponse<MiniProgramAdLikeStateView> miniProgramAdLike(
            @PathVariable("adNo") String adNo,
            @RequestParam("userKey") String userKey
    );

    @PostMapping("/runtime/content/mini-program/ads/{adNo}/like")
    ApiResponse<MiniProgramAdLikeStateView> updateMiniProgramAdLike(
            @PathVariable("adNo") String adNo,
            @RequestBody MiniProgramAdLikeRequest request
    );
}
