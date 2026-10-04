package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class OrderAdminMapperXmlTest {

    @Test
    void orderFulfillmentWorkspaceShouldReadRealLifecycleSources() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<sql id=\"AftersaleRowsCte\">");
            assertThat(xml).contains("<sql id=\"AftersaleLatestRefundJoin\">");
            assertThat(xml).contains("latest_refund.refund_no AS latest_refund_no");
            assertThat(xml).contains("OR latest_refund_no ILIKE CONCAT('%', #{keyword}, '%')");
            assertThat(xml).contains("FROM park_order_refund r");
            assertThat(xml).contains("CONCAT('REFUND_', r.refund_no)");
            assertThat(xml).contains("'aftersaleNo', r.refund_no");
            assertThat(xml).contains("同单已有售后申请时，不再用退款流水合成第二行");
            assertThat(xml).contains("order_created_at");
            assertThat(xml).contains("<sql id=\"LogisticsRowsCte\">");
            assertThat(xml).contains("f.fulfillment_type = 'MALL_DELIVERY'");
            assertThat(xml).contains("<insert id=\"insertLogistics\">");
            assertThat(xml).contains("ON CONFLICT (logistics_id) DO NOTHING");
            assertThat(xml).contains("check_out_date::date &gt;= #{checkInDate}::date");
            assertThat(xml).contains("check_in_date::date &lt;= #{checkOutDate}::date");
        }
    }

    @Test
    void orderDetailShouldReadMemberSnapshotOnlyForMemberCheckoutOrders() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("member_profile.member_no AS member_no");
            assertThat(xml).contains("member_profile.nick_name AS member_name");
            assertThat(xml).contains("member_profile.phone AS member_phone");
            assertThat(xml).contains("FROM crm_member_profile p");
            assertThat(xml).contains("p.platform = o.platform");
            assertThat(xml).contains("p.app_id = o.app_id");
            assertThat(xml).contains("COALESCE(o.context_payload -&gt;&gt; 'memberCheckout', 'false') = 'true'");
            assertThat(xml).contains(") member_profile ON TRUE");
        }
    }

    @Test
    void orderDetailShouldJoinPayPaymentRecordChannelTradeNo() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<sql id=\"OrderPaymentTradeJoin\">");
            assertThat(xml).contains("FROM pay_payment_record p");
            assertThat(xml).contains("payment_trade.channel_trade_no AS channel_trade_no");
            assertThat(xml).contains("<arg column=\"channel_trade_no\" javaType=\"java.lang.String\"/>");
            assertThat(xml).contains("<include refid=\"OrderPaymentTradeJoin\"/>");
        }
    }

    @Test
    void orderListShouldReturnWholeFilterSummaryOutsidePagination() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<select id=\"orderListSummary\" resultMap=\"OrderListSummaryRowMap\">");
            assertThat(xml).contains("<sql id=\"FrontendOrderStatusExpression\">");
            assertThat(xml).contains("<sql id=\"ActiveRefundAftersaleExistsExpression\">");
            assertThat(xml).contains("<sql id=\"ActiveOrderRiskExistsExpression\">");
            assertThat(xml).contains("active_refund_aftersale.aftersale_status IN ('pendingReview', 'processing', 'approved')");
            assertThat(xml.split("ActiveRefundAftersaleExistsExpression").length - 1).isGreaterThanOrEqualTo(3);
            assertThat(xml).contains("WHEN o.order_status = 'REFUNDED' OR COALESCE(o.refund_status, 'NONE') = 'REFUNDED' THEN 'refunded'");
            assertThat(xml).contains("THEN 'partRefunded'");
            assertThat(xml).contains("summary_rows.payment_status IN ('paid', 'refunding', 'refunded')");
            assertThat(xml).contains("summary_rows.frontend_order_status = 'refunding'");
            assertThat(xml).contains("summary_rows.has_active_risk");
            assertThat(xml).contains("summary_rows.frontend_order_status = 'fulfilled'");
            assertThat(xml).contains("<if test=\"orderStatuses != null and orderStatuses.size() &gt; 0\">");
            assertThat(xml).contains("collection=\"orderStatuses\"");
            assertThat(xml).contains("<select id=\"findActiveOrderRiskByOrderNo\" resultMap=\"OrderRiskRowMap\">");
            assertThat(xml).contains("<select id=\"findActiveOrderRisksByOrderNos\" resultMap=\"OrderRiskRowMap\">");
        }
    }

    @Test
    void orderDetailShouldReadPackagePseudoSubOrdersFromFulfillmentTable() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(xml).contains("<select id=\"findPackageFulfillments\" resultMap=\"PackageFulfillmentRowMap\">");
            assertThat(xml).contains("FROM park_package_fulfillment");
            assertThat(xml).contains("WHERE parent_order_no = #{orderNo}");
            assertThat(xml).contains("<select id=\"findTicketFulfillmentHint\" resultMap=\"TicketFulfillmentHintMap\">");
            assertThat(xml).contains("<select id=\"findTicketFulfillmentUsage\" resultMap=\"TicketFulfillmentUsageMap\">");
            assertThat(xml).contains("AND scene_type = 'TICKET'");
        }
    }

    @Test
    void orderListProductTypeFilterShouldUseTicketItemSnapshotsAndFastPassMirrors() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            int productTypeFilterStart = xml.indexOf("<if test=\"productType != null\">");
            int productTypeFilterEnd = xml.indexOf("<if test=\"businessTypes != null\">", productTypeFilterStart);

            assertThat(productTypeFilterStart).isGreaterThanOrEqualTo(0);
            assertThat(productTypeFilterEnd).isGreaterThan(productTypeFilterStart);
            String productTypeFilter = xml.substring(productTypeFilterStart, productTypeFilterEnd);

            assertThat(productTypeFilter).contains("o.scene_type = 'TICKET'");
            assertThat(productTypeFilter).contains("FROM park_order_item oi");
            assertThat(productTypeFilter).contains("LOWER(BTRIM(COALESCE(oi.attributes -&gt;&gt; 'productType', ''))) = LOWER(#{productType})");
            assertThat(productTypeFilter).contains("<if test=\"productType == 'fastPass'\">");
            assertThat(productTypeFilter).contains("oi.attributes -&gt;&gt; 'productType', ''))) IN ('fastpass', 'fast_pass', 'fast-pass')");
            assertThat(productTypeFilter).contains("LOWER(BTRIM(COALESCE(oi.category_id, ''))) IN ('fastpass', 'fast_pass', 'fast-pass')");
            assertThat(productTypeFilter).contains("oi.attributes -&gt;&gt; 'categorySection'");
            assertThat(productTypeFilter).contains("oi.attributes -&gt;&gt; 'fulfillmentType'");
            assertThat(productTypeFilter).contains("FROM park_order_fulfillment f");
            assertThat(productTypeFilter).contains("f.fulfillment_type = 'LOCAL_FAST_PASS_VOUCHER'");
            assertThat(productTypeFilter).doesNotContain("f.line_no", "item_name", "ILIKE");
        }
    }

    @Test
    void reconciliationQueryShouldAvoidCoalescePaidAtScanAndReuseAftersaleJoin() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            int start = xml.indexOf("<sql id=\"ReconciliationBaseCte\">");
            int end = xml.indexOf("</sql>", start);
            assertThat(start).isGreaterThanOrEqualTo(0);
            assertThat(end).isGreaterThan(start);
            String cte = xml.substring(start, end);
            assertThat(cte).contains("WITH active_refund_aftersale AS");
            assertThat(cte).contains("LEFT JOIN active_refund_aftersale aa ON aa.order_no = o.order_no");
            assertThat(cte).contains("o.paid_at IS NOT NULL");
            assertThat(cte).contains("o.paid_at IS NULL");
            assertThat(cte).doesNotContain("COALESCE(o.paid_at, o.created_at)");
            assertThat(cte).contains("\"refunding\".equals(paymentStatus)");
            assertThat(cte).contains("OR payment_status IN ('refunding', 'refunded')");
            assertThat(cte).contains("ledger AS");
            assertThat(cte).contains("'payment' AS entry_type");
            assertThat(cte).contains("'refund' AS entry_type");
            assertThat(cte).contains("-refund_amount_cent AS net_amount_cent");
        }
    }

    @Test
    void returnedTicketMoneyCompensationShouldCheckBothRefundLedgersAndExcludeOtherAssets() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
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
            assertThat(query).contains("'ANNUAL_CARD_ASSET'", "'LOCAL_FAST_PASS_VOUCHER'", "oi.attributes -&gt;&gt; 'productType'");
            assertThat(query).contains("'annual_pass'", "'annual-pass'", "COALESCE(oi.quantity, 0) &lt;= 0");
            assertThat(query).contains("AND f.line_no = oi.line_no", ") &lt; oi.quantity");
        }
    }
}
