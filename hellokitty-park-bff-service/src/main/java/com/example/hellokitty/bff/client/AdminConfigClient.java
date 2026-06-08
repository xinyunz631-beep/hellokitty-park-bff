package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.crm.CrmP1ConfigItemView;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 后台配置服务的 Feign 客户端。
 *
 * <p>BFF 不再依赖 admin-config-service 的 jar，
 * 仅通过该客户端访问它暴露的 HTTP 接口。</p>
 */
@FeignClient(
        name = "hellokitty-park-admin-config-service",
        path = "/api/admin-config"
)
public interface AdminConfigClient extends ModuleStatusClient {

    /**
     * 查询后台默认配置。
     */
    @GetMapping("/defaults")
    ApiResponse<AdminConfigSnapshot> defaults();

    /**
     * 查询 CMS 资源位可见列表。
     */
    @GetMapping("/cms/resources/active")
    ApiResponse<List<CmsResourceSlotView>> activeCmsResources(
            @RequestParam("sceneType") String sceneType,
            @RequestParam("pageCode") String pageCode
    );

    /**
     * 查询单个 CMS 资源位。
     */
    @GetMapping("/cms/resources/{slotCode}")
    ApiResponse<CmsResourceSlotView> cmsResource(@PathVariable("slotCode") String slotCode);

    /**
     * 查询小程序广告公开聚合数据。
     */
    @GetMapping("/content/mini-program/ads")
    ApiResponse<MiniProgramAdPageAdsResponse> miniProgramAds(@RequestParam("pagecode") String pagecode);

    /**
     * 按资源位查询小程序可见广告。
     */
    @GetMapping("/content/mini-program/slots/{slotCode}/ads")
    ApiResponse<List<MiniProgramAdView>> miniProgramSlotAds(@PathVariable("slotCode") String slotCode);

    /**
     * 查询单个小程序可见广告。
     */
    @GetMapping("/content/mini-program/ads/{adNo}")
    ApiResponse<MiniProgramAdView> miniProgramAd(@PathVariable("adNo") String adNo);

    /**
     * 查询 CRM P1 启用配置。
     */
    @GetMapping("/crm/p1/items/active")
    ApiResponse<List<CrmP1ConfigItemView>> activeCrmP1Items(@RequestParam("itemType") String itemType);

    /**
     * 查询单个 CRM P1 配置。
     */
    @GetMapping("/crm/p1/items/{itemNo}")
    ApiResponse<CrmP1ConfigItemView> crmP1Item(@PathVariable("itemNo") String itemNo);
}
