package com.example.hellokitty.bff.controller.mall;

import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.AddFavoriteRequest;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoriteMutationResult;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoritesData;
import com.example.hellokitty.bff.mall.BffMallFavoriteService;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序商城收藏 BFF。
 */
@Tag(name = "BFF 商城收藏接口", description = "小程序商城收藏列表、收藏和取消收藏入口")
@RestController
@RequestMapping("/api/bff/mall/favorites")
public class BffMallFavoriteController {

    private static final Logger log = LoggerFactory.getLogger(BffMallFavoriteController.class);

    private final BffMallFavoriteService bffMallFavoriteService;

    public BffMallFavoriteController(BffMallFavoriteService bffMallFavoriteService) {
        this.bffMallFavoriteService = bffMallFavoriteService;
    }

    @GetMapping
    @Operation(summary = "查询商城收藏列表", description = "按当前登录用户返回真实收藏记录，并实时水合商品可售状态。")
    @RateLimited(resource = "bff-mall-favorite-list")
    public ApiResponse<FavoritesData> favorites(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.mall.favorites.list");
        return ApiResponse.ok(bffMallFavoriteService.favorites(user));
    }

    @PostMapping
    @Operation(summary = "收藏商城商品", description = "按当前登录用户收藏已发布、在售且开放小程序渠道的商品。")
    @RateLimited(resource = "bff-mall-favorite-add")
    public ApiResponse<FavoriteMutationResult> add(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody AddFavoriteRequest request
    ) {
        log.info("bff.mall.favorites.add productId={} spuId={}",
                request == null ? null : request.productId(),
                request == null ? null : request.spuId());
        return ApiResponse.ok(bffMallFavoriteService.add(user, request));
    }

    @DeleteMapping("/{productId}")
    @Operation(summary = "取消收藏商城商品", description = "按当前登录用户取消指定商品收藏。")
    @RateLimited(resource = "bff-mall-favorite-delete")
    public ApiResponse<FavoriteMutationResult> delete(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String productId
    ) {
        log.info("bff.mall.favorites.delete productId={}", productId);
        return ApiResponse.ok(bffMallFavoriteService.delete(user, productId));
    }
}
