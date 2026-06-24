package com.example.hellokitty.bff.controller.mall;

import com.example.hellokitty.bff.mall.BffMallCartRecords.AddCartItemRequest;
import com.example.hellokitty.bff.mall.BffMallCartRecords.CartCountData;
import com.example.hellokitty.bff.mall.BffMallCartRecords.CartData;
import com.example.hellokitty.bff.mall.BffMallCartRecords.UpdateCartItemRequest;
import com.example.hellokitty.bff.mall.BffMallCartService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序商城购物车 BFF。
 */
@Tag(name = "BFF 商城购物车接口", description = "小程序商城真实购物车读取和维护入口")
@RestController
@RequestMapping("/api/bff/mall/cart")
public class BffMallCartController {

    private static final Logger log = LoggerFactory.getLogger(BffMallCartController.class);

    private final BffMallCartService bffMallCartService;

    public BffMallCartController(BffMallCartService bffMallCartService) {
        this.bffMallCartService = bffMallCartService;
    }

    @GetMapping
    @Operation(summary = "查询商城购物车", description = "按当前登录用户返回 Redis 中真实购物车，并用后台商城商品重新水合价格、库存、上下架和配送字段。")
    @RateLimited(resource = "bff-mall-cart-detail")
    public ApiResponse<CartData> cart(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.mall.cart.detail");
        return ApiResponse.ok(bffMallCartService.cart(user));
    }

    @GetMapping("/count")
    @Operation(summary = "查询商城购物车数量", description = "按当前登录用户返回购物车商品总件数。")
    @RateLimited(resource = "bff-mall-cart-count")
    public ApiResponse<CartCountData> count(@AuthenticationPrincipal AuthenticatedUser user) {
        log.info("bff.mall.cart.count");
        return ApiResponse.ok(bffMallCartService.count(user));
    }

    @PostMapping("/items")
    @Operation(summary = "加入商城购物车", description = "按当前登录用户加入商品 SKU，后端校验商品发布状态、小程序渠道、在售状态和库存。")
    @RateLimited(resource = "bff-mall-cart-add")
    public ApiResponse<CartData> add(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody AddCartItemRequest request
    ) {
        log.info("bff.mall.cart.add productId={} spuId={} skuId={}",
                request == null ? null : request.productId(),
                request == null ? null : request.spuId(),
                request == null ? null : request.skuId());
        return ApiResponse.ok(bffMallCartService.add(user, request));
    }

    @PatchMapping("/items/{itemId}")
    @Operation(summary = "更新商城购物车项", description = "更新当前登录用户购物车项的数量或勾选状态；数量为 0 时移除该项。")
    @RateLimited(resource = "bff-mall-cart-update")
    public ApiResponse<CartData> update(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String itemId,
            @RequestBody UpdateCartItemRequest request
    ) {
        log.info("bff.mall.cart.update itemId={} quantity={} checked={}",
                itemId,
                request == null ? null : request.quantity(),
                request == null ? null : request.checked());
        return ApiResponse.ok(bffMallCartService.update(user, itemId, request));
    }

    @DeleteMapping("/items/{itemId}")
    @Operation(summary = "删除商城购物车项", description = "删除当前登录用户的指定购物车项。")
    @RateLimited(resource = "bff-mall-cart-delete")
    public ApiResponse<CartData> delete(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String itemId
    ) {
        log.info("bff.mall.cart.delete itemId={}", itemId);
        return ApiResponse.ok(bffMallCartService.delete(user, itemId));
    }
}
