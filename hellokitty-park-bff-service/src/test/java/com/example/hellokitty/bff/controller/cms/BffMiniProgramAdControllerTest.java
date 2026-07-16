package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.bff.cms.BffMiniProgramAdConfigDetailView;
import com.example.hellokitty.bff.cms.BffMiniProgramAdConfigView;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdFieldConfigView;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageView;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.miniapp.MiniProgramPageSlotAdsView;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BffMiniProgramAdControllerTest {

    @Test
    void adsShouldReturnSlotMapResponse() {
        MenuClient adminConfigClient = mock(MenuClient.class);
        BffMiniProgramAdController controller = new BffMiniProgramAdController(
                adminConfigClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        MiniProgramAdPageAdsResponse payload = new MiniProgramAdPageAdsResponse(
                new MiniProgramAdPageView("PAGE_INDEX", "index", "首页", "enabled", 1, null, new MiniProgramAdFieldConfigView(List.of(), Map.of()), null, null, null, null, null),
                List.of(
                        new MiniProgramPageSlotAdsView(
                                "SLOT_BANNER",
                                "001",
                                "index_top_banner",
                                "顶部 Banner",
                                "PAGE_INDEX",
                                "index",
                                "首页",
                                "enabled",
                                1,
                                null,
                                null,
                                null,
                                List.of(new MiniProgramAdView(
                                        "AD001",
                                        "1780600100001",
                                        "1780600100001",
                                        "7月夜游运营投放",
                                        "PAGE_INDEX",
                                        "index",
                                        "首页",
                                        "SLOT_BANNER",
                                        "index_top_banner",
                                        "顶部 Banner",
                                        "烟花夜游",
                                        "限时福利",
                                        "乐园福利",
                                        "乐园福利",
                                        "<p>详情</p>",
                                        "<p>详情</p>",
                                        "https://cdn.example.com/banner.jpg",
                                        "https://cdn.example.com/material.jpg",
                                        "https://cdn.example.com/banner.jpg",
                                        "https://cdn.example.com/material.jpg",
                                        "https://cdn.example.com/icon.jpg",
                                        "currentMiniProgram",
                                        "/pkg-ticket/pages/ticket-booking/index?scene=index_banner",
                                        "/pkg-ticket/pages/ticket-booking/index?scene=index_banner",
                                        null,
                                        null,
                                        null,
                                        null,
                                        "enabled",
                                        1,
                                        "2026-06-23 12:00:00",
                                        "2026-06-30 12:00:00",
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null
                                ))
                        ),
                        new MiniProgramPageSlotAdsView(
                                "SLOT_NAV",
                                "002",
                                "index_nav_grid",
                                "导航区",
                                "PAGE_INDEX",
                                "index",
                                "首页",
                                "enabled",
                                2,
                                null,
                                null,
                                null,
                                List.of()
                        )
                )
        );
        when(adminConfigClient.miniProgramAds("index")).thenReturn(ApiResponse.ok(payload));

        ApiResponse<Map<String, List<BffMiniProgramAdConfigView>>> response = controller.ads("index", null);

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsKeys("index_top_banner", "index_nav_grid");
        assertThat(response.data().get("index_nav_grid")).isEmpty();
        assertThat(response.data().get("index_top_banner")).singleElement().satisfies(ad -> {
            assertThat(ad.adNo()).isEqualTo("1780600100001");
            assertThat(ad.adName()).isEqualTo("7月夜游运营投放");
            assertThat(ad.title()).isEqualTo("烟花夜游");
            assertThat(ad.subTitle()).isEqualTo("限时福利");
            assertThat(ad.subtitle()).isEqualTo("限时福利");
            assertThat(ad.detailAdNo()).isEqualTo("1780600100001");
            assertThat(ad.jumpPath()).isEqualTo("/pkg-ticket/pages/ticket-booking/index?scene=index_banner");
            assertThat(ad.jumpUrl()).isEqualTo("/pkg-ticket/pages/ticket-booking/index");
            assertThat(ad.jumpParams()).containsEntry("scene", "index_banner");
            assertThat(ad.imageUrls()).containsExactly(
                    "https://cdn.example.com/banner.jpg",
                    "https://cdn.example.com/material.jpg",
                    "https://cdn.example.com/icon.jpg"
            );
        });
    }

    @Test
    void slotAdsShouldReturnSlotMapResponse() {
        MenuClient adminConfigClient = mock(MenuClient.class);
        BffMiniProgramAdController controller = new BffMiniProgramAdController(
                adminConfigClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(adminConfigClient.miniProgramSlotAds("index_hot_project")).thenReturn(ApiResponse.ok(List.of(
                new MiniProgramAdView(
                        "AD002",
                        "1780600100002",
                        "1780600100002",
                        "7月夜游运营投放",
                        "PAGE_INDEX",
                        "index",
                        "首页",
                        "SLOT_HOT",
                        "index_hot_project",
                        "热门项目",
                        "烟花夜游",
                        "夜场限定",
                        "烟花夜游活动摘要",
                        "推荐",
                        "<p>详情</p>",
                        "<p>详情</p>",
                        "https://cdn.example.com/hot.jpg",
                        null,
                        null,
                        "https://cdn.example.com/hot.jpg",
                        null,
                        "AD_DETAIL",
                        null,
                        "/pkg-ticket/pages/park-detail/index?adNo=1780600100002",
                        null,
                        null,
                        null,
                        "{\"theme\":\"night\"}",
                        "enabled",
                        1,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null
                )
        )));

        ApiResponse<Map<String, List<BffMiniProgramAdConfigView>>> response = controller.slotAds("index_hot_project");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsOnlyKeys("index_hot_project");
        assertThat(response.data().get("index_hot_project")).singleElement().satisfies(ad -> {
            assertThat(ad.slotCode()).isEqualTo("index_hot_project");
            assertThat(ad.adName()).isEqualTo("7月夜游运营投放");
            assertThat(ad.title()).isEqualTo("烟花夜游");
            assertThat(ad.subTitle()).isEqualTo("夜场限定");
            assertThat(ad.subtitle()).isEqualTo("夜场限定");
            assertThat(ad.detailAdNo()).isEqualTo("1780600100002");
            assertThat(ad.jumpUrl()).isEqualTo("/pkg-ticket/pages/park-detail/index");
            assertThat(ad.jumpParams()).containsEntry("adNo", "1780600100002");
            assertThat(ad.extraPayload()).containsEntry("theme", "night");
        });
    }

    @Test
    void slotAdsShouldReturnEmptySlotMapWhenSlotInvisible() {
        MenuClient adminConfigClient = mock(MenuClient.class);
        BffMiniProgramAdController controller = new BffMiniProgramAdController(
                adminConfigClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(adminConfigClient.miniProgramSlotAds("index_hot_project")).thenReturn(
                ApiResponse.failure("MINI_PROGRAM_AD_SLOT_NOT_VISIBLE", "小程序广告资源位不存在或不可见")
        );

        ApiResponse<Map<String, List<BffMiniProgramAdConfigView>>> response = controller.slotAds("index_hot_project");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("index_hot_project", List.of());
    }

    @Test
    void adShouldReturnUnifiedDetailResponse() {
        MenuClient adminConfigClient = mock(MenuClient.class);
        BffMiniProgramAdController controller = new BffMiniProgramAdController(
                adminConfigClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(adminConfigClient.miniProgramAd("1780600100002")).thenReturn(ApiResponse.ok(
                new MiniProgramAdView(
                        "AD002",
                        "1780600100002",
                        "1780600100002",
                        "7月夜游运营投放",
                        "PAGE_INDEX",
                        "index",
                        "首页",
                        "SLOT_HOT",
                        "index_hot_project",
                        "热门项目",
                        "烟花夜游",
                        "夜场限定",
                        "烟花夜游活动摘要",
                        "推荐",
                        "<p>后端富文本原文</p>",
                        "<p>后端富文本原文</p>",
                        "https://cdn.example.com/hot.jpg",
                        null,
                        null,
                        "https://cdn.example.com/hot.jpg",
                        null,
                        "AD_DETAIL",
                        null,
                        "/pkg-ticket/pages/park-detail/index?adNo=1780600100002",
                        null,
                        null,
                        null,
                        "{\"theme\":\"night\"}",
                        "enabled",
                        1,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null
                )
        ));

        ApiResponse<BffMiniProgramAdConfigDetailView> response = controller.ad("1780600100002");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).satisfies(ad -> {
            assertThat(ad.adNo()).isEqualTo("1780600100002");
            assertThat(ad.adName()).isEqualTo("7月夜游运营投放");
            assertThat(ad.title()).isEqualTo("烟花夜游");
            assertThat(ad.subTitle()).isEqualTo("夜场限定");
            assertThat(ad.subtitle()).isEqualTo("夜场限定");
            assertThat(ad.slotCode()).isEqualTo("index_hot_project");
            assertThat(ad.jumpUrl()).isEqualTo("/pkg-ticket/pages/park-detail/index");
            assertThat(ad.jumpParams()).containsEntry("adNo", "1780600100002");
            assertThat(ad.richText()).isEqualTo("<p>后端富文本原文</p>");
            assertThat(ad.richTextHtml()).isEqualTo("<p>后端富文本原文</p>");
        });
    }

    @Test
    void adShouldReturnStableInvisibleCode() {
        MenuClient adminConfigClient = mock(MenuClient.class);
        BffMiniProgramAdController controller = new BffMiniProgramAdController(
                adminConfigClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(adminConfigClient.miniProgramAd("1780600100999")).thenReturn(
                ApiResponse.failure("MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见")
        );

        ApiResponse<BffMiniProgramAdConfigDetailView> response = controller.ad("1780600100999");

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("BFF_MINI_PROGRAM_AD_NOT_VISIBLE");
    }
}
