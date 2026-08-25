package com.example.hellokitty.bff.controller.purchase;

import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import com.example.hellokitty.common.purchase.PurchasePackageItemView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序购票页面聚合接口。
 */
@Tag(name = "BFF 购票接口", description = "小程序购票列表和页面资源位聚合入口")
@RestController
@RequestMapping("/api/bff/purchase")
public class BffPurchaseController {

    private static final Logger log = LoggerFactory.getLogger(BffPurchaseController.class);

    private static final String DEFAULT_SCENE_TYPE = "TICKET";
    private static final String DEFAULT_PAGE_CODE = "PURCHASE_HOME";

    private final MenuClient menuClient;
    private final OrderClient orderClient;

    public BffPurchaseController(MenuClient menuClient, OrderClient orderClient) {
        this.menuClient = menuClient;
        this.orderClient = orderClient;
    }

    @GetMapping("/menus")
    @Operation(summary = "查询购票列表", description = "BFF 通过 menu-service 获取购票列表，底层先查 Redis，未命中再查数据库。")
    @RateLimited(resource = "bff-purchase-menus")
    public ApiResponse<List<PurchaseMenuItemView>> menus(
            @RequestParam(defaultValue = DEFAULT_SCENE_TYPE) String sceneType
    ) {
        log.info("bff.purchase.menus sceneType={}", sceneType);
        if (DEFAULT_SCENE_TYPE.equalsIgnoreCase(sceneType)) {
            ApiResponse<List<PurchaseMenuItemView>> ticketMenus = ticketProductMenus();
            if (ticketMenus.success()) {
                return ticketMenus;
            }
            log.warn("bff.purchase.menus fallback to menu-service code={} message={}", ticketMenus.code(), ticketMenus.message());
        }
        return menuClient.purchaseMenus(sceneType);
    }

    @GetMapping("/menus/{menuNo}")
    @Operation(summary = "查询购票详情", description = "BFF 通过 menu-service 获取单个购票详情。")
    @RateLimited(resource = "bff-purchase-menu-detail")
    public ApiResponse<PurchaseMenuItemView> menuDetail(@PathVariable String menuNo) {
        log.info("bff.purchase.menu-detail menuNo={}", menuNo);
        ApiResponse<BffTicketRecords.ProductView> ticketProduct = orderClient.miniProgramTicketProduct(menuNo);
        if (ticketProduct != null && ticketProduct.success() && ticketProduct.data() != null) {
            return ApiResponse.ok(toPurchaseMenu(ticketProduct.data(), 100));
        }
        return menuClient.purchaseMenu(menuNo);
    }

    @GetMapping("/resources")
    @Operation(summary = "查询购票页资源位", description = "BFF 通过 menu-service 获取购票页资源位，底层先查 Redis，未命中再查数据库。")
    @RateLimited(resource = "bff-purchase-resources")
    public ApiResponse<List<CmsResourceSlotView>> resources(
            @RequestParam(defaultValue = DEFAULT_SCENE_TYPE) String sceneType,
            @RequestParam(defaultValue = DEFAULT_PAGE_CODE) String pageCode
    ) {
        log.info("bff.purchase.resources sceneType={} pageCode={}", sceneType, pageCode);
        return menuClient.activeCmsResources(sceneType, pageCode);
    }

    private ApiResponse<List<PurchaseMenuItemView>> ticketProductMenus() {
        ApiResponse<PageResult<BffTicketRecords.ProductView>> response =
                orderClient.miniProgramTicketProducts(null, null, null, null, 1, 200);
        if (response == null || !response.success() || response.data() == null) {
            return ApiResponse.failure(
                    response == null ? "BFF_TICKET_PRODUCT_UNAVAILABLE" : response.code(),
                    response == null ? "票务商品服务无响应" : response.message()
            );
        }
        List<BffTicketRecords.ProductView> products = response.data().list() == null
                ? List.of()
                : response.data().list();
        java.util.ArrayList<PurchaseMenuItemView> menus = new java.util.ArrayList<>(products.size());
        for (int i = 0; i < products.size(); i++) {
            menus.add(toPurchaseMenu(products.get(i), 1000 - i));
        }
        return ApiResponse.ok(menus);
    }

    private PurchaseMenuItemView toPurchaseMenu(BffTicketRecords.ProductView product, int sortOrder) {
        long maxPrice = product.maxPrice();
        return new PurchaseMenuItemView(
                product.productCode(),
                DEFAULT_SCENE_TYPE,
                product.title(),
                product.subtitle(),
                firstImageUrl(product.coverImages()),
                "PAGE",
                "/pages/ticket/detail?productCode=" + product.productCode(),
                product.minPrice(),
                maxPrice > product.minPrice() ? maxPrice : null,
                product.badgeText(),
                sortOrder,
                "ENABLED",
                true,
                null,
                null,
                firstText(product.notice(), product.refundRule(), product.publishStatus()),
                product.productType(),
                product.categorySection(),
                product.publishStatus(),
                toPurchasePackageItems(product)
        );
    }

    private List<PurchasePackageItemView> toPurchasePackageItems(BffTicketRecords.ProductView product) {
        if (product == null || product.packageItems() == null || product.packageItems().isEmpty()) {
            return List.of();
        }
        return product.packageItems().stream().map(this::toPurchasePackageItem).toList();
    }

    private PurchasePackageItemView toPurchasePackageItem(BffTicketRecords.PackageItem item) {
        boolean gift = Boolean.TRUE.equals(item.gift());
        Long settle = gift ? 0L : item.unitSettlePriceCent();
        return new PurchasePackageItemView(
                item.itemNo(),
                item.itemType(),
                item.itemTypeText(),
                item.itemName(),
                item.quantity(),
                item.unitOriginalPriceCent(),
                settle,
                gift,
                gift ? firstText(item.giftText(), "赠品") : "",
                item.includes() == null ? List.of() : item.includes(),
                item.itemDetails() == null ? List.of() : item.itemDetails()
        );
    }

    private String firstImageUrl(List<BffTicketRecords.ImageAsset> coverImages) {
        if (coverImages == null || coverImages.isEmpty()) {
            return null;
        }
        return coverImages.stream()
                .filter(image -> image != null && StringUtils.hasText(image.url()))
                .min(java.util.Comparator.comparingInt(BffTicketRecords.ImageAsset::sortOrder))
                .map(BffTicketRecords.ImageAsset::url)
                .orElse(null);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }
}
