package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.PromotionPublishRequest;
import com.example.hellokitty.adminconfig.dto.PromotionPublishResponse;
import com.example.hellokitty.adminconfig.service.PromotionPublishService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 控制台促销发布接口。
 */
@Tag(name = "后台促销配置发布")
@RestController
@RequestMapping("/api/admin-config/promotion")
public class PromotionPublishController {

    private static final Logger log = LoggerFactory.getLogger(PromotionPublishController.class);

    private final PromotionPublishService promotionPublishService;

    public PromotionPublishController(PromotionPublishService promotionPublishService) {
        this.promotionPublishService = promotionPublishService;
    }

    /**
     * 增量发布促销活动、优惠券模板或节假日配置到 Redis。
     */
    @Operation(summary = "增量发布促销配置", description = "控制台保存促销配置后调用该接口，写入发布流水并同步 Redis 增量事件。")
    @PostMapping("/publish/incremental")
    @RateLimited(resource = "admin-config-http-promotion-publish-incremental")
    public ApiResponse<PromotionPublishResponse> publishIncremental(@Valid @RequestBody PromotionPublishRequest request) {
        log.info("控制台请求增量发布促销配置 publishType={} sceneType={} targetNo={}",
                request.publishType(), request.sceneType(), request.targetNo());
        return ApiResponse.ok(promotionPublishService.publishIncremental(request));
    }
}
