package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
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
 * 小程序 CMS 资源位聚合接口。
 */
@Tag(name = "BFF CMS 接口", description = "小程序页面资源位聚合入口")
@RestController
@RequestMapping("/api/bff/cms")
public class BffCmsController {

    private static final Logger log = LoggerFactory.getLogger(BffCmsController.class);

    private static final String DEFAULT_SCENE_TYPE = "TICKET";
    private static final String DEFAULT_PAGE_CODE = "PURCHASE_HOME";

    private final AdminConfigClient adminConfigClient;

    public BffCmsController(AdminConfigClient adminConfigClient) {
        this.adminConfigClient = adminConfigClient;
    }

    @GetMapping("/resources")
    @Operation(summary = "查询 CMS 资源位", description = "小程序前端使用，BFF 通过 admin-config-service 获取可见资源位。")
    @RateLimited(resource = "bff-cms-resources")
    public ApiResponse<List<CmsResourceSlotView>> resources(
            @RequestParam(defaultValue = DEFAULT_SCENE_TYPE) String sceneType,
            @RequestParam(defaultValue = DEFAULT_PAGE_CODE) String pageCode
    ) {
        log.info("bff.cms.resources sceneType={} pageCode={}", sceneType, pageCode);
        return adminConfigClient.activeCmsResources(sceneType, pageCode);
    }

    @GetMapping("/resources/{slotCode}")
    @Operation(summary = "查询单个 CMS 资源位", description = "小程序前端按资源位编码读取单个资源位。")
    @RateLimited(resource = "bff-cms-resource-detail")
    public ApiResponse<CmsResourceSlotView> resourceDetail(@PathVariable String slotCode) {
        log.info("bff.cms.resource-detail slotCode={}", slotCode);
        return adminConfigClient.cmsResource(slotCode);
    }
}
