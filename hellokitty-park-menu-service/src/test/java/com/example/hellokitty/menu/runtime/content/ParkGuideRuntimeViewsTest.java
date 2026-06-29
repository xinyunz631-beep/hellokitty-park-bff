package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.content.ParkGuidePageView;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ParkGuideRuntimeViewsTest {

    @Test
    void toPageShouldMapPublishedContentSnapshotsToParkGuideSections() {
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
                )
        ), JsonMapper.builder().findAndAddModules().build());

        assertThat(page.title()).isEqualTo("乐园导览");
        assertThat(page.imageSrc()).isEqualTo("https://cdn.example.com/map.jpg");
        assertThat(page.description()).isEqualTo("园区总览");
        assertThat(page.sections()).extracting("title").containsExactly("导览地图", "亲子服务区");
        assertThat(page.sections().get(1)).satisfies(section -> {
            assertThat(section.id()).isEqualTo("area_family");
            assertThat(section.imageSrc()).isEqualTo("https://cdn.example.com/family-mobile.jpg");
            assertThat(section.targetType()).isEqualTo("parkGuideArea");
            assertThat(section.targetValue()).isEqualTo("area_family");
            assertThat(section.sortOrder()).isEqualTo(2);
        });
    }
}
