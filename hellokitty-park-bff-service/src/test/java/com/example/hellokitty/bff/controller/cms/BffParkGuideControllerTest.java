package com.example.hellokitty.bff.controller.cms;

import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.content.ParkGuidePageView;
import com.example.hellokitty.common.content.ParkGuideSectionView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BffParkGuideControllerTest {

    @Test
    void parkGuideShouldReturnMenuRuntimePageModel() {
        MenuClient menuClient = mock(MenuClient.class);
        BffParkGuideController controller = new BffParkGuideController(menuClient);
        ParkGuidePageView payload = new ParkGuidePageView(
                "乐园导览",
                "https://cdn.example.com/map.jpg",
                "园区服务分区",
                List.of(new ParkGuideSectionView(
                        "area_family",
                        "亲子服务区",
                        "母婴室、童车租赁和亲子餐厅",
                        "https://cdn.example.com/family.jpg",
                        "parkGuideArea",
                        "area_family",
                        10
                ))
        );
        when(menuClient.parkGuide()).thenReturn(ApiResponse.ok(payload));

        ApiResponse<ParkGuidePageView> response = controller.parkGuide();

        assertThat(response.success()).isTrue();
        assertThat(response.data().title()).isEqualTo("乐园导览");
        assertThat(response.data().imageSrc()).isEqualTo("https://cdn.example.com/map.jpg");
        assertThat(response.data().sections()).singleElement().satisfies(section -> {
            assertThat(section.title()).isEqualTo("亲子服务区");
            assertThat(section.targetType()).isEqualTo("parkGuideArea");
            assertThat(section.targetValue()).isEqualTo("area_family");
        });
    }
}
