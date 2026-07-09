package com.example.hellokitty.bff.mall;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffMallReviewServiceTest {

    @Test
    void reviewsShouldQueryCurrentMemberReviewWhenIncludeMine() {
        OrderClient orderClient = mock(OrderClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffMallReviewService service = new BffMallReviewService(orderClient, memberClient);
        AuthenticatedUser user = new AuthenticatedUser(
                "HKP-SESSION-001",
                MiniProgramPlatform.WECHAT,
                "HKP-OPENID-001",
                "wx72b9e08ce45d3e79",
                "HKP-TOKEN-001",
                Instant.parse("2026-07-01T15:00:00Z")
        );

        when(memberClient.findProfile(any())).thenReturn(ApiResponse.ok(memberProfile()));
        when(orderClient.miniProgramOrderReviews(
                eq("MBR-HKP-001"),
                eq("MAL2026070122593867685222H"),
                eq("H5MALL_PRODUCT_9080050350"),
                eq("mall"),
                isNull(),
                eq(1),
                eq(20)
        )).thenReturn(ApiResponse.ok(new PageResult<>(
                1,
                List.of(Map.ofEntries(
                        Map.entry("reviewId", "RV-HKP-001"),
                        Map.entry("orderNo", "MAL2026070122593867685222H"),
                        Map.entry("itemId", "H5MALL_PRODUCT_9080050350"),
                        Map.entry("reviewStatus", "pendingReview"),
                        Map.entry("memberName", "微信用户"),
                        Map.entry("rating", 5),
                        Map.entry("tags", List.of("好评")),
                        Map.entry("content", "评价内容"),
                        Map.entry("imageUrls", List.of()),
                        Map.entry("anonymous", false),
                        Map.entry("createdAt", "2026-07-01 23:10")
                )),
                1,
                20
        )));

        BffMallReviewRecords.MallReviewsData data = service.reviews(
                user,
                "H5MALL_PRODUCT_9080050350",
                "MAL2026070122593867685222H",
                true,
                1,
                20
        );

        assertThat(data.totalCount()).isEqualTo(1);
        assertThat(data.items()).singleElement().satisfies(review -> {
            assertThat(review.reviewId()).isEqualTo("RV-HKP-001");
            assertThat(review.content()).isEqualTo("评价内容");
        });
        verify(orderClient).miniProgramOrderReviews(
                eq("MBR-HKP-001"),
                eq("MAL2026070122593867685222H"),
                eq("H5MALL_PRODUCT_9080050350"),
                eq("mall"),
                isNull(),
                eq(1),
                eq(20)
        );
    }

    private CrmMemberProfileView memberProfile() {
        return new CrmMemberProfileView(
                "MBR-HKP-001",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "HKP-OPENID-001",
                "微信用户",
                null,
                "13400000000",
                null,
                null,
                "UNKNOWN",
                null,
                null,
                null,
                null,
                null,
                null,
                "L1",
                "初级会员",
                1,
                "#F6A4BC",
                null,
                0L,
                null,
                null,
                null,
                0L,
                0,
                0,
                0L,
                "ENABLED",
                OffsetDateTime.parse("2026-07-01T23:00:00+08:00"),
                OffsetDateTime.parse("2026-07-01T23:00:00+08:00")
        );
    }
}
