package com.example.hellokitty.bff.crm;

import com.example.hellokitty.common.crm.CrmMemberCenterView;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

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
                "L1",
                "初级会员",
                1,
                "#FFC23D",
                null,
                10,
                "L2",
                "中级会员",
                100L,
                3,
                favoriteCount,
                0L,
                "ENABLED",
                now,
                now
        );
    }
}
