package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.content.ParkGuidePageView;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ParkGuideRuntimeViewsTest {

    @Test
    void toPageShouldUseMapSnapshotAsPageImageAndExcludeItFromSections() {
        ParkGuidePageView page = ParkGuideRuntimeViews.toPage(List.of(
                new ParkGuideRuntimeViews.ConfigRow(
                        "CONTENT_parkGuide_family",
                        "亲子服务区",
                        "母婴室、童车租赁和亲子餐厅",
                        20,
                        """
                                {
                                  "id": "area_family",
                                  "title": "亲子服务区",
                                  "summary": "母婴室、童车租赁和亲子餐厅",
                                  "mobileImageUrl": "https://cdn.example.com/family-mobile.jpg",
                                  "imageUrl": "https://cdn.example.com/family.jpg",
                                  "targetType": "parkGuideArea",
                                  "targetValue": "area_family",
                                  "sortOrder": 2
                                }
                                """
                ),
                new ParkGuideRuntimeViews.ConfigRow(
                        "CONTENT_parkGuide_map",
                        "导览地图",
                        "园区总览",
                        10,
                        """
                                {
                                  "title": "导览地图",
                                  "summary": "园区总览",
                                  "coverImages": [{"url": "https://cdn.example.com/map.jpg"}],
                                  "targetType": "miniProgramRoute",
                                  "targetValue": "/pkg-ticket/pages/park-guide/index",
                                  "priority": 1
                                }
                                """
                ),
                new ParkGuideRuntimeViews.ConfigRow(
                        "CONTENT_parkGuide_rainy",
                        "雨天室内游玩路线",
                        "雨天由客服运营按天气状态发布",
                        30,
                        """
                                {
                                  "title": "雨天室内游玩路线",
                                  "summary": "雨天由客服运营按天气状态发布",
                                  "imageUrl": "https://cdn.example.com/rainy.jpg",
                                  "targetType": "miniProgramRoute",
                                  "targetValue": "/pkg-ticket/pages/park-guide/index?route=rainy",
                                  "priority": 3
                                }
                                """
                )
        ), JsonMapper.builder().findAndAddModules().build());

        assertThat(page.title()).isEqualTo("乐园导览");
        assertThat(page.imageSrc()).isEqualTo("https://cdn.example.com/map.jpg");
        assertThat(page.description()).isEqualTo("园区总览");
        assertThat(page.sections()).extracting("title").containsExactly("亲子服务区", "雨天室内游玩路线");
        assertThat(page.sections().get(0)).satisfies(section -> {
            assertThat(section.id()).isEqualTo("area_family");
            assertThat(section.imageSrc()).isEqualTo("https://cdn.example.com/family-mobile.jpg");
            assertThat(section.targetType()).isEqualTo("parkGuideArea");
            assertThat(section.targetValue()).isEqualTo("area_family");
            assertThat(section.sortOrder()).isEqualTo(2);
        });
        assertThat(page.sections().get(1)).satisfies(section -> {
            assertThat(section.imageSrc()).isEqualTo("https://cdn.example.com/rainy.jpg");
            assertThat(section.targetType()).isEqualTo("miniProgramRoute");
            assertThat(section.targetValue()).isEqualTo("/pkg-ticket/pages/park-guide/index?route=rainy");
        });
    }

    @Test
    void fromAdShouldMapParkGuideSlotAdsIntoPageModel() {
        var objectMapper = JsonMapper.builder().findAndAddModules().build();
        ParkGuidePageView page = ParkGuideRuntimeViews.toPage(List.of(
                ParkGuideRuntimeViews.fromAd(
                        "200",
                        "MP_AD_park_guide_map",
                        "导览地图",
                        "乐园导览",
                        "查看园区地图和服务分区",
                        "{\"placement\":\"导览地图\",\"targetType\":\"parkGuideArea\",\"targetValue\":\"area_full_map\"}",
                        null,
                        1,
                        "https://cdn.example.com/map.jpg",
                        "custom",
                        null,
                        objectMapper
                ),
                ParkGuideRuntimeViews.fromAd(
                        "201",
                        "MP_AD_park_guide_family",
                        "亲子服务区",
                        "亲子服务区",
                        "母婴室、童车租赁",
                        "{\"placement\":\"服务分区\",\"targetType\":\"parkGuideArea\",\"targetValue\":\"area_family\"}",
                        null,
                        2,
                        "https://cdn.example.com/family.jpg",
                        "custom",
                        null,
                        objectMapper
                )
        ), objectMapper);

        assertThat(page.title()).isEqualTo("乐园导览");
        assertThat(page.imageSrc()).isEqualTo("https://cdn.example.com/map.jpg");
        assertThat(page.description()).isEqualTo("查看园区地图和服务分区");
        assertThat(page.sections()).extracting("title").containsExactly("亲子服务区");
        assertThat(page.sections().get(0).targetValue()).isEqualTo("area_family");
    }
}
