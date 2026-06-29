package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.content.ParkGuidePageView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序园区导览页面接口。
 */
@Tag(name = "BFF 园区导览接口", description = "小程序园区导览页面模型")
@RestController
@RequestMapping("/api/bff/content/mini-program")
public class BffParkGuideController {

    private static final Logger log = LoggerFactory.getLogger(BffParkGuideController.class);

    private final MenuClient menuClient;

    public BffParkGuideController(MenuClient menuClient) {
        this.menuClient = menuClient;
    }

    @GetMapping("/park-guide")
    @Operation(summary = "查询园区导览页模型", description = "小程序乐园导览页使用，返回导览大图和服务分区。")
    @RateLimited(resource = "bff-content-park-guide")
    public ApiResponse<ParkGuidePageView> parkGuide() {
        log.info("bff.content.park-guide");
        return menuClient.parkGuide();
    }
}
