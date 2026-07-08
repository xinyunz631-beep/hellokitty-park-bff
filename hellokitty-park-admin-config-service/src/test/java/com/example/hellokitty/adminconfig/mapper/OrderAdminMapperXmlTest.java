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
            assertThat(xml).contains("FROM park_order_refund r");
            assertThat(xml).contains("CONCAT('REFUND_', r.refund_no)");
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
    void orderListShouldReturnWholeFilterSummaryOutsidePagination() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<select id=\"orderListSummary\" resultMap=\"OrderListSummaryRowMap\">");
            assertThat(xml).contains("summary_rows.payment_status IN ('paid', 'refunding', 'refunded')");
            assertThat(xml).contains("summary_rows.frontend_order_status = 'refunding'");
            assertThat(xml).contains("summary_rows.frontend_order_status = 'fulfilled'");
        }
    }
}
