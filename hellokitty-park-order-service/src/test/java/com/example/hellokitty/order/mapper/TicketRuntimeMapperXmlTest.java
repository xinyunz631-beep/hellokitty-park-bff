package com.example.hellokitty.order.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class TicketRuntimeMapperXmlTest {

    @Test
    void miniProgramProductListShouldFilterBySelectedVisitDateInventory() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketRuntimeMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<if test=\"visitDate != null\">");
            assertThat(xml).contains("i.inventory_date = #{visitDate}");
            assertThat(xml).contains("i.publish_status = 'published'");
            assertThat(xml).contains("i.sale_status = 'onSale'");
            assertThat(xml).contains("COALESCE(i.total_stock, 0)");
            assertThat(xml).contains("- COALESCE(i.sold_stock, 0)");
            assertThat(xml).contains("- COALESCE(i.locked_stock, 0)");
            assertThat(xml).contains("- COALESCE(i.safety_stock, 0)");
            assertThat(xml).contains("#{visitDate} &gt;= p.visit_start_at");
            assertThat(xml).contains("#{visitDate} &lt;= p.visit_end_at");
            assertThat(xml).contains("NOT jsonb_exists(COALESCE(p.blackout_dates, '[]'::jsonb),");
        }
    }

    @Test
    void miniProgramProductListShouldAllowSingleDayAndSameDayProductsForCurrentDate() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketRuntimeMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("p.product_type = 'sameDay'");
            assertThat(xml).contains("COALESCE(p.badge_text, '') = '当日票'");
            assertThat(xml).contains("#{visitDate} = CURRENT_DATE");
            assertThat(xml).contains("#{visitDate} &lt;&gt; CURRENT_DATE");
            assertThat(xml).contains("p.product_type NOT IN ('doubleDay')");
            assertThat(xml).doesNotContain("p.product_type NOT IN ('doubleDay', 'night')");
            assertThat(xml).contains("p.product_type = 'combo'");
            assertThat(xml).contains("jsonb_array_elements(COALESCE(p.sku_rules, '[]'::jsonb))");
            assertThat(xml).contains("COALESCE(rule -&gt;&gt; 'dayMode', '') = 'sameDay'");
            assertThat(xml).contains("COALESCE(rule -&gt;&gt; 'dayMode', '') = 'doubleDay'");
        }
    }

    @Test
    void miniProgramProductListShouldOrderByAdminSortOrder() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketRuntimeMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("ORDER BY p.sort_order ASC, p.updated_at DESC, p.id ASC");
            assertThat(xml).doesNotContain("ORDER BY p.updated_at DESC, p.id DESC");
        }
    }

    @Test
    void deviceVerificationRecordsShouldUseSingleDayRangeAndCurrentRefundFacts() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketRuntimeMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("l.operated_at &gt;= #{verifiedAtStart}");
            assertThat(xml).contains("l.operated_at &lt; #{verifiedAtEnd}");
            assertThat(xml).contains("LEFT JOIN park_order o ON o.order_no = l.order_no");
            assertThat(xml).contains("pf.voucher_code = l.ticket_no OR pf.vendor_order_no = l.ticket_no");
            assertThat(xml).contains("o.refund_status AS order_refund_status");
        }
    }
}
