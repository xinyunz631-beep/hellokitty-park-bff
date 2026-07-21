package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.order.BffOrderReviewRecords.ReviewDraftData;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderView;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffOrderReviewServiceTest {

    @Test
    void draftShouldReturnSubmittedReviewDetailForCurrentMember() throws Exception {
        OrderClient orderClient = mock(OrderClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderReviewService service = new BffOrderReviewService(orderClient, memberClient);
        AuthenticatedUser user = authenticatedUser();
        String orderNo = "MAL2026070122593867685222H";
        String itemId = "H5MALL_PRODUCT_9080050350";

        when(memberClient.findProfile(eq(memberIdentity()))).thenReturn(ApiResponse.ok(memberProfile()));
        when(orderClient.detailForScope(
                eq(orderNo),
                eq("HKP-OPENID-001"),
                eq("MBR-HKP-001"),
                eq("13400000000"),
                isNull(),
                eq(true)
        )).thenReturn(ApiResponse.ok(mallOrder(orderNo, itemId)));
        when(orderClient.miniProgramOrderReviews(
                eq("MBR-HKP-001"),
                eq(orderNo),
                eq(itemId),
                eq("mall"),
                eq(null),
                eq(1),
                eq(1)
        )).thenReturn(ApiResponse.ok(new PageResult<>(
                1,
                List.of(Map.ofEntries(
                        Map.entry("reviewId", "RV-HKP-202607030001"),
                        Map.entry("orderNo", orderNo),
                        Map.entry("itemId", itemId),
                        Map.entry("reviewStatus", "pendingReview"),
                        Map.entry("rating", 5),
                        Map.entry("tags", List.of("好评")),
                        Map.entry("content", "111"),
                        Map.entry("imageUrls", List.of("https://hellokitty-uat.yoursite.xin/review/1.jpg")),
                        Map.entry("anonymous", false),
                        Map.entry("createdAt", "2026-07-03 21:37")
                )),
                1,
                1
        )));

        ReviewDraftData draft = service.draft(user, orderNo, itemId);

        assertThat(draft.alreadySubmitted()).isTrue();
        assertThat(recordComponentNames(draft)).contains(
                "reviewId",
                "reviewStatus",
                "rating",
                "tags",
                "content",
                "imageUrls",
                "anonymous",
                "createdAt"
        );
        assertThat(recordValue(draft, "reviewId")).isEqualTo("RV-HKP-202607030001");
        assertThat(recordValue(draft, "reviewStatus")).isEqualTo("pendingReview");
        assertThat(recordValue(draft, "rating")).isEqualTo(5);
        assertThat(recordValue(draft, "tags")).isEqualTo(List.of("好评"));
        assertThat(recordValue(draft, "content")).isEqualTo("111");
        assertThat(recordValue(draft, "imageUrls")).isEqualTo(List.of("https://hellokitty-uat.yoursite.xin/review/1.jpg"));
        assertThat(recordValue(draft, "anonymous")).isEqualTo(false);
        assertThat(recordValue(draft, "createdAt")).isEqualTo("2026-07-03 21:37");
        verify(orderClient).miniProgramOrderReviews("MBR-HKP-001", orderNo, itemId, "mall", null, 1, 1);
    }

    @Test
    void draftShouldLoadLegacyImportedMallOrderByCurrentMemberPhone() {
        OrderClient orderClient = mock(OrderClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        BffOrderReviewService service = new BffOrderReviewService(orderClient, memberClient);
        AuthenticatedUser user = authenticatedUser();
        String orderNo = "KT15366055126M0703";
        String itemId = "KT15366055126M0703_ITEM_1";

        when(memberClient.findProfile(eq(memberIdentity())))
                .thenReturn(ApiResponse.ok(memberProfile("MBRYA5XT3NEGJZ2PTRHY", "15366055126")));
        when(orderClient.detailForScope(
                eq(orderNo),
                eq("HKP-OPENID-001"),
                eq("MBRYA5XT3NEGJZ2PTRHY"),
                eq("15366055126"),
                isNull(),
                eq(true)
        )).thenReturn(ApiResponse.ok(legacyMallOrder(orderNo, itemId)));

        ReviewDraftData draft = service.draft(user, orderNo, null);

        assertThat(draft.orderNo()).isEqualTo(orderNo);
        assertThat(draft.itemId()).isEqualTo(itemId);
        assertThat(draft.productTitle()).isEqualTo("版权-城堡廊桥店");
        assertThat(draft.alreadySubmitted()).isFalse();
        verify(orderClient).detailForScope(orderNo, "HKP-OPENID-001", "MBRYA5XT3NEGJZ2PTRHY", "15366055126", null, true);
    }

    private List<String> recordComponentNames(Record record) {
        return Arrays.stream(record.getClass().getRecordComponents())
                .map(component -> component.getName())
                .toList();
    }

    private Object recordValue(Record record, String componentName) throws Exception {
        Method method = record.getClass().getMethod(componentName);
        return method.invoke(record);
    }

    private AuthenticatedUser authenticatedUser() {
        return new AuthenticatedUser(
                "HKP-SESSION-001",
                MiniProgramPlatform.WECHAT,
                "HKP-OPENID-001",
                "wx72b9e08ce45d3e79",
                "HKP-TOKEN-001",
                Instant.parse("2026-07-03T13:37:00Z")
        );
    }

    private com.example.hellokitty.common.crm.CrmMemberIdentity memberIdentity() {
        return new com.example.hellokitty.common.crm.CrmMemberIdentity(
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "HKP-OPENID-001"
        );
    }

    private CrmMemberProfileView memberProfile() {
        return memberProfile("MBR-HKP-001", "13400000000");
    }

    private CrmMemberProfileView memberProfile(String memberNo, String phone) {
        return new CrmMemberProfileView(
                memberNo,
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "HKP-OPENID-001",
                "微信用户",
                null,
                phone,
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
                OffsetDateTime.parse("2026-07-03T21:30:00+08:00"),
                OffsetDateTime.parse("2026-07-03T21:30:00+08:00")
        );
    }

    private OrderView mallOrder(String orderNo, String itemId) {
        return new OrderView(
                orderNo,
                "HKP-OPENID-001",
                "MALL",
                "COMPLETED",
                "WECHAT",
                "MINI_PROGRAM",
                10800L,
                0L,
                0L,
                0L,
                10800L,
                null,
                null,
                null,
                "paid",
                List.of(),
                "微信用户",
                "13400000000",
                null,
                Map.of("merchantName", "Hello Kitty Park"),
                List.of(new OrderItemView(
                        "1",
                        itemId,
                        "MALL_PRODUCT",
                        "熊本熊太阳能摆件 默认规格",
                        "HKP-MALL",
                        "HKP",
                        10800L,
                        1,
                        10800L,
                        Map.of("imageUrl", "https://hellokitty-uat.yoursite.xin/mall/product.jpg")
                )),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-07-01T22:59:38+08:00"),
                null,
                OffsetDateTime.parse("2026-07-01T22:59:38+08:00"),
                OffsetDateTime.parse("2026-07-01T22:59:38+08:00")
        );
    }

    private OrderView legacyMallOrder(String orderNo, String itemId) {
        return new OrderView(
                orderNo,
                "LP15366055126",
                "MALL",
                "FULFILLED",
                "OFFLINE",
                "OFFLINE_LEGACY_IMPORT",
                16500L,
                0L,
                0L,
                0L,
                16500L,
                null,
                null,
                null,
                "paid",
                List.of(),
                "微信用户",
                "15366055126",
                "老系统消费记录导入-手机号切换验证",
                Map.of("legacyImported", "true"),
                List.of(new OrderItemView(
                        "1",
                        itemId,
                        "SKU",
                        "版权-城堡廊桥店",
                        "版权_城堡廊桥店",
                        "LEGACY_IMPORT",
                        16500L,
                        1,
                        16500L,
                        Map.of("imageUrl", "")
                )),
                List.of(),
                List.of(),
                OffsetDateTime.parse("2026-07-03T18:38:00+08:00"),
                null,
                OffsetDateTime.parse("2026-07-03T18:38:00+08:00"),
                OffsetDateTime.parse("2026-07-03T18:38:00+08:00")
        );
    }
}
