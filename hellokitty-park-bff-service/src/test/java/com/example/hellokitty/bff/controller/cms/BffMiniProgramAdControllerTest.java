package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.AdminConfigClient;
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
        AdminConfigClient adminConfigClient = mock(AdminConfigClient.class);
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
                                        "夏日乐园活动",
                                        "PAGE_INDEX",
                                        "index",
                                        "首页",
                                        "SLOT_BANNER",
                                        "index_top_banner",
                                        "顶部 Banner",
                                        "夏日乐园活动",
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
}
