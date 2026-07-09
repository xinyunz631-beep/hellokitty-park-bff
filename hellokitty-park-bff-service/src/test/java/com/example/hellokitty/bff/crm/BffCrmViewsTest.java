package com.example.hellokitty.bff.crm;

import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberGrowthLevelView;
import com.example.hellokitty.common.crm.CrmMemberGrowthMemberView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRecordView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRuleSectionView;
import com.example.hellokitty.common.crm.CrmMemberGrowthView;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BffCrmViewsTest {

    @Test
    void profileShouldPreferFavoriteCountOverride() {
        CrmMemberProfileView profile = profile(2);

        BffCrmMemberProfileView view = BffCrmViews.profile(profile, 5);

        assertThat(view.favoriteCount()).isEqualTo(5);
        assertThat(view.couponCount()).isEqualTo(3);
    }

    @Test
    void centerShouldPreferFavoriteCountOverride() {
        CrmMemberCenterView center = new CrmMemberCenterView(profile(1), null, null);

        BffCrmMemberCenterView view = BffCrmViews.center(center, 7);

        assertThat(view.profile()).isNotNull();
        assertThat(view.profile().favoriteCount()).isEqualTo(7);
    }

    @Test
    void growthShouldMapFrontendFields() {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-22T10:20:00+08:00");

        BffCrmGrowthView view = BffCrmViews.growth(new CrmMemberGrowthView(
                "",
                "https://example.com/avatar.png",
                new CrmMemberGrowthMemberView("L2", 680),
                List.of(new CrmMemberGrowthLevelView("L2", 2, "中级会员", 6000, "#20c7d8")),
                List.of("intro-1"),
                List.of(new CrmMemberGrowthRuleSectionView("L2", "中级会员", "成长值达到 6000 可升级为中级会员。")),
                List.of(new CrmMemberGrowthRecordView("GR-1", "官方商城消费", 680, now))
        ));

        assertThat(view.member().levelId()).isEqualTo("L2");
        assertThat(view.levels()).singleElement().satisfies(level -> assertThat(level.themeColor()).isEqualTo("#20c7d8"));
        assertThat(view.growthRuleSections()).singleElement().satisfies(section -> assertThat(section.title()).isEqualTo("中级会员"));
        assertThat(view.growthRecords()).singleElement().satisfies(record -> {
            assertThat(record.value()).isEqualTo(680);
            assertThat(record.time()).isEqualTo("2026-06-22 10:20");
        });
    }

    private CrmMemberProfileView profile(int favoriteCount) {
        OffsetDateTime now = OffsetDateTime.now();
        return new CrmMemberProfileView(
                "member_1",
                "WECHAT",
                "wx-app",
                "external-user",
                "测试用户",
                "https://example.com/avatar.png",
                "13800000000",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "scheme_family",
                "亲子成长方案",
                "L1",
                "初级会员",
                1,
                "#FFC23D",
                null,
                10,
                "L2",
                "中级会员",
                100L,
                88L,
                3,
                favoriteCount,
                0L,
                "ENABLED",
                now,
                now
        );
    }
}
