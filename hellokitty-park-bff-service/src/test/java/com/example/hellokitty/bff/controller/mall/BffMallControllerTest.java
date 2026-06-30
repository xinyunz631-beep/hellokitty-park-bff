package com.example.hellokitty.bff.controller.mall;

import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.miniapp.MiniProgramPageSlotAdsView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BffMallControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void homeShouldExposeLegacyMallBannerSlots() {
        OrderClient orderClient = mock(OrderClient.class);
        MenuClient menuClient = mock(MenuClient.class);
        when(orderClient.miniProgramMallCategoryTree(null, 1, 500)).thenReturn(emptyPage());
        when(orderClient.miniProgramMallRecommendations(null, null, 1, 500)).thenReturn(emptyPage());
        when(orderClient.miniProgramMallProducts(null, null, null, 1, 500)).thenReturn(emptyPage());
        when(orderClient.miniProgramMallGifts(null, 1, 500)).thenReturn(emptyPage());
        when(menuClient.miniProgramAds("index")).thenReturn(ApiResponse.ok(new MiniProgramAdPageAdsResponse(
                null,
                List.of(
                        slot("legacy_shop_home_banner", List.of(ad(
                                "legacy_shop_home_banner",
                                "MP_LEGACY_ADV_10070",
                                "https://image.example.com/top.jpeg",
                                "#/productList?productCategoryId=10114",
                                1
                        ))),
                        slot("legacy_shop_home_secondary_ad", List.of(
                                ad("legacy_shop_home_secondary_ad", "MP_LEGACY_ADV_10030", "https://image.example.com/left.jpeg", "#/productList?productCategoryId=10000", 1),
                                ad("legacy_shop_home_secondary_ad", "MP_LEGACY_ADV_10004", "https://image.example.com/right-top.jpeg", "#/productList?productCategoryId=10002", 2),
                                ad("legacy_shop_home_secondary_ad", "MP_LEGACY_ADV_10020", "https://image.example.com/right-bottom.jpeg", "#/productList?productCategoryId=10110", 3)
                        ))
                )
        )));

        BffMallController controller = new BffMallController(orderClient, menuClient);

        ApiResponse<Map<String, Object>> response = controller.home();

        assertThat(response.success()).isTrue();
        List<Map<String, Object>> banners = (List<Map<String, Object>>) response.data().get("banners");
        List<Map<String, Object>> secondaryBanners = (List<Map<String, Object>>) response.data().get("secondaryBanners");
        assertThat(banners).singleElement().satisfies(banner -> {
            assertThat(banner).containsEntry("id", "MP_LEGACY_ADV_10070");
            assertThat(banner).containsEntry("imageUrl", "https://image.example.com/top.jpeg");
            assertThat(banner).containsEntry("jumpTarget", "#/productList?productCategoryId=10114");
        });
        assertThat(secondaryBanners).extracting(item -> item.get("id"))
                .containsExactly("MP_LEGACY_ADV_10030", "MP_LEGACY_ADV_10004", "MP_LEGACY_ADV_10020");
    }

    private ApiResponse<PageResult<Map<String, Object>>> emptyPage() {
        return ApiResponse.ok(new PageResult<>(0, List.of(), 1, 500));
    }

    private MiniProgramPageSlotAdsView slot(String slotCode, List<MiniProgramAdView> ads) {
        return new MiniProgramPageSlotAdsView(
                "SLOT_" + slotCode,
                slotCode,
                slotCode,
                slotCode,
                null,
                "index",
                "首页",
                "enabled",
                1,
                null,
                null,
                null,
                ads
        );
    }

    private MiniProgramAdView ad(String slotCode, String adNo, String imageUrl, String jumpTarget, int sortOrder) {
        return new MiniProgramAdView(
                adNo,
                adNo,
                adNo,
                adNo,
                null,
                "index",
                "首页",
                "SLOT_" + slotCode,
                slotCode,
                slotCode,
                "",
                "",
                "",
                "",
                null,
                null,
                imageUrl,
                null,
                null,
                imageUrl,
                null,
                "h5",
                jumpTarget,
                null,
                null,
                null,
                null,
                null,
                "enabled",
                sortOrder,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }
}
