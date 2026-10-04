package com.example.hellokitty.order.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class OrderLifecycleMapperXmlTest {

    @Test
    void returnedTicketMoneyCompensationShouldRequireCompleteTicketsAndNoMoneyRefund() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderLifecycleMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            int start = xml.indexOf("<select id=\"isFullyReturnedZhiyoubaoOrderAwaitingMoney\"");
            int end = xml.indexOf("</select>", start);
            assertThat(start).isGreaterThanOrEqualTo(0);
            String query = xml.substring(start, end);

            assertThat(query).contains("o.scene_type = 'TICKET'", "o.paid_at IS NOT NULL", "o.payable_amount_cent &gt; 0");
            assertThat(query).contains("UPPER(COALESCE(o.refund_status, 'NONE')) IN ('NONE', 'FAILED', 'REJECTED', '')");
            assertThat(query).contains("FROM park_order_refund r", "FROM pay_payment_refund_record pr");
            assertThat(query).contains("NOT IN ('FAILED', 'REJECTED')");
            assertThat(query).contains("NOT IN ('FAILED', 'FAIL', 'REJECTED', 'CLOSED', 'CANCELED', 'CANCELLED')");
            assertThat(query).doesNotContain("'ABNORMAL'");
            assertThat(query).contains("FROM park_package_fulfillment pf", "FROM member_annual_card ac");
            assertThat(query).contains("UPPER(COALESCE(f.vendor, '')) &lt;&gt; 'ZHIYOUBAO'");
            assertThat(query).contains("UPPER(COALESCE(f.fulfillment_status, '')) &lt;&gt; 'REFUNDED'");
            assertThat(query).contains("'ANNUAL_CARD_ASSET'", "'LOCAL_FAST_PASS_VOUCHER'", "'annual_pass'", "'annual-pass'");
            assertThat(query).contains("SELECT COUNT(1)", "f.line_no = oi.line_no", ") &lt; oi.quantity");
        }
    }

    @Test
    void orderListQueriesShouldIncludeCountAndOffsetMappings() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderLifecycleMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(xml).contains("<select id=\"countUserOrders\"");
            assertThat(xml).contains("<sql id=\"ScopedOrderVisibilityPredicate\">");
            assertThat(xml).contains("AND parent_order_no IS NULL");
            assertThat(xml).contains("<update id=\"updatePackageFulfillmentPayload\">");
            assertThat(xml).contains("<select id=\"countScopedUserOrders\"");
            assertThat(xml).contains("<select id=\"findScopedUserOrderNos\"");
            assertThat(xml).contains("<select id=\"findScopedOrder\" resultMap=\"OrderRowMap\">");
            assertThat(xml).contains("app_id = 'LEGACY_IMPORT'");
            assertThat(xml).contains("context_payload -&gt;&gt; 'legacyImported' = 'true'");
            assertThat(xml).contains("context_payload -&gt;&gt; 'memberPhone' = #{phone,jdbcType=VARCHAR}");
            assertThat(xml).contains("#{memberNo,jdbcType=VARCHAR} IS NOT NULL");
            assertThat(xml).contains("OFFSET #{offset}");
            assertThat(xml).contains("AND created_at &gt;= #{startAt}");
            assertThat(xml).contains("AND created_at &lt; #{endExclusive}");
            assertThat(xml).contains("selected_coupon_nos::text AS selected_coupon_nos");
            assertThat(xml).contains("<arg column=\"selected_coupon_nos\" javaType=\"java.lang.String\"/>");
            assertThat(xml).contains("paid_at,");
            assertThat(xml).contains("<arg column=\"paid_at\" javaType=\"java.time.OffsetDateTime\"/>");
            assertThat(xml).contains("<select id=\"countUserOrderStatusSummary\" resultMap=\"OrderStatusCountsRowMap\">");
            assertThat(xml).contains("AS pending_pay_count");
            assertThat(xml).contains("AS pending_receive_count");
            assertThat(xml).contains("AS pending_review_count");
            assertThat(xml).contains("AS aftersale_count");
            assertThat(xml).contains("<sql id=\"OrderCenterBaseVisibilityPredicate\">");
            assertThat(xml).contains("<sql id=\"FreshPendingPaymentPredicate\">");
            assertThat(xml).contains("order_status IN ('CANCELED', 'CANCELLED', 'CLOSED')");
            assertThat(xml).contains("AND paid_at IS NULL");
            assertThat(xml).contains("NULLIF(payment_channel, '') IS NULL");
            assertThat(xml).contains("NULLIF(pay_no, '') IS NULL");
            assertThat(xml).contains("pay_no LIKE 'BYPASS_%'");
            assertThat(xml).contains("AND canceled_at IS NULL");
            assertThat(xml).contains("COALESCE(fulfillment_status, '') NOT IN ('CANCELED', 'CANCELLED')");
            assertThat(xml).contains("<select id=\"aggregateScopedOrderCounts\" resultMap=\"OrderAggregateCountRowMap\">");
            assertThat(xml).contains("<sql id=\"OrderListStatusPredicate\">");
            assertThat(xml).contains("<sql id=\"PendingMallReviewPredicate\">");
            assertThat(xml).contains("admin_order_review");
            assertThat(xml).contains("payload -&gt;&gt; 'memberNo' = #{memberNo,jdbcType=VARCHAR}");
            assertThat(xml).contains("AND NOT EXISTS (");
            assertThat(xml).doesNotContain("pending_review_record.item_id = COALESCE(NULLIF(pending_review_item.item_id, ''), pending_review_item.line_no)\n                              AND #{memberNo,jdbcType=VARCHAR} IS NOT NULL");
            assertThat(xml).contains("<select id=\"findPackageFulfillmentsByCouponNos\" resultMap=\"PackageFulfillmentRowMap\">");
            assertThat(xml).contains("<select id=\"findCouponStatuses\" resultMap=\"CouponStatusRowMap\">");
            assertThat(xml).contains("FROM promotion_member_coupon");
            assertThat(xml).doesNotContain("FROM promotion_member_coupon\n         WHERE deleted = FALSE");
            assertThat(xml).contains("<select id=\"findTicketInstanceByTicketNo\"");
            assertThat(xml).contains("<update id=\"updateTicketInstanceState\">");
            assertThat(xml).contains("<update id=\"updateTicketInstanceVoided\">");
            assertThat(xml).contains("<update id=\"restoreTicketInstanceAfterRefundReject\">");
            assertThat(xml).contains("last_verified_at = COALESCE(#{lastVerifiedAt}, last_verified_at)");
            assertThat(xml).contains("extra_payload = CAST(#{extraPayload} AS jsonb)");
            assertThat(xml).doesNotContain("status == 'aftersale'\">\n                    AND order_status IN ('REFUND_REQUESTED', 'REFUNDING', 'PART_REFUNDED', 'REFUNDED', 'AFTER_SALE', 'CANCELED', 'CANCELLED', 'CLOSED')");
            assertThat(xml).contains("<sql id=\"InProgressAftersalePredicate\">");
            assertThat(xml).contains("AND order_status &lt;&gt; 'REFUNDED'");
            assertThat(xml).contains("<when test=\"status == 'aftersale'\">");
            assertThat(xml).contains("order_status IN ('REFUND_REQUESTED', 'REFUNDING', 'PART_REFUNDED', 'AFTER_SALE')");
            assertThat(xml).contains("refund_status IN ('REQUESTED', 'PROCESSING', 'PART_REFUNDED')");
            assertThat(xml).doesNotContain("order_status IN ('REFUND_REQUESTED', 'REFUNDING', 'PART_REFUNDED', 'REFUNDED', 'AFTER_SALE')");
            assertThat(xml).doesNotContain("refund_status IN ('REQUESTED', 'PROCESSING', 'PART_REFUNDED', 'REFUNDED')");
        }
    }

    @Test
    void statusSnapshotAuxiliaryQueriesShouldBeMapped() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderLifecycleMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<resultMap id=\"AuxiliaryStatusRowMap\"");
            assertThat(xml).contains("<arg column=\"status\" javaType=\"java.lang.String\"/>");
            assertThat(xml).contains("<select id=\"findLatestAftersaleStatus\" resultMap=\"AuxiliaryStatusRowMap\">");
            assertThat(xml).contains("<select id=\"findLatestLogisticsStatus\" resultMap=\"AuxiliaryStatusRowMap\">");
            assertThat(xml).contains("<select id=\"findLatestReviewStatus\" resultMap=\"AuxiliaryStatusRowMap\">");
        }
    }

    @Test
    void zhiyoubaoCallbackLookupShouldPreferChildIdentifiersOverMainOrderNumber() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderLifecycleMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            int queryStart = xml.indexOf("<select id=\"findTicketFulfillmentForCallback\"");
            int queryEnd = xml.indexOf("</select>", queryStart);

            assertThat(queryStart).isGreaterThanOrEqualTo(0);
            assertThat(queryEnd).isGreaterThan(queryStart);
            String callbackQuery = xml.substring(queryStart, queryEnd);
            assertThat(callbackQuery).contains("WHEN voucher_code = #{ticketCode}");
            assertThat(callbackQuery).contains("THEN 0");
            assertThat(callbackQuery).contains("WHEN order_no = #{orderCode} THEN 3");
            assertThat(callbackQuery.indexOf("WHEN voucher_code = #{ticketCode}"))
                    .isLessThan(callbackQuery.indexOf("WHEN order_no = #{orderCode} THEN 3"));
        }
    }

    @Test
    void zhiyoubaoStatusSyncCandidatesShouldUseRequestedVisitDateRange() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderLifecycleMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            int queryStart = xml.indexOf("<select id=\"findZhiyoubaoStatusSyncCandidateOrderNos\"");
            int queryEnd = xml.indexOf("</select>", queryStart);

            assertThat(queryStart).isGreaterThanOrEqualTo(0);
            assertThat(queryEnd).isGreaterThan(queryStart);
            String statusSyncQuery = xml.substring(queryStart, queryEnd);
            assertThat(statusSyncQuery).contains("END BETWEEN #{startDate} AND #{endDate}");
            assertThat(statusSyncQuery).doesNotContain("CURRENT_DATE");
        }
    }

    @Test
    void scopedOrderVisibilityShouldKeepSameOpenIdNonMemberOrdersWhenMemberLogsIn() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderLifecycleMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("AND contact_phone = #{phone,jdbcType=VARCHAR}");
            assertThat(xml).contains("NULLIF(context_payload -&gt;&gt; 'memberPhone', '') IS NULL");
            assertThat(xml).contains("OR context_payload -&gt;&gt; 'memberPhone' = #{phone,jdbcType=VARCHAR}");
            assertThat(xml).contains("user_id = #{userId}\n                AND #{includeNonMemberOrders} = TRUE");
            assertThat(xml).doesNotContain("AND (\n                    #{phone,jdbcType=VARCHAR} IS NULL\n                    OR #{phone,jdbcType=VARCHAR} = ''\n                    OR contact_phone = #{phone,jdbcType=VARCHAR}\n                )");
            assertThat(xml).doesNotContain("OR NULLIF(contact_phone, '') IS NULL");
        }
    }
}
