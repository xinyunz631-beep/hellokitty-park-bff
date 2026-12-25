package com.example.hellokitty.order.mapper;

import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TicketRuntimeMapperXmlTest {

    @Test
    void inventoryDisplayQueriesShouldExpandUsageJoinAndKeepStoredCountsSeparate() throws IOException {
        Configuration configuration = new Configuration();
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketRuntimeMapper.xml")) {
            assertThat(stream).isNotNull();
            new XMLMapperBuilder(stream, configuration, "mapper/TicketRuntimeMapper.xml", configuration.getSqlFragments()).parse();
        }
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("productCode", "HKP-INVENTORY-USAGE");
        parameters.put("productCodes", List.of("HKP-INVENTORY-USAGE"));
        parameters.put("inventoryNo", "HKP-INVENTORY-USAGE~HKP-SKU~2026-10-05~default");
        parameters.put("visitDate", LocalDate.parse("2026-10-05"));
        String namespace = TicketRuntimeMapper.class.getName() + ".";
        for (String method : List.of("findInventoryRows", "findInventoryRowsByProductCodes", "findInventoryRowByNo")) {
            String sql = configuration.getMappedStatement(namespace + method).getBoundSql(parameters).getSql();
            assertThat(sql).contains("inventory_usage.confirmed_quantity", "inventory_usage.locked_quantity");
            assertThat(sql).contains("l.inventory_key = i.inventory_no", "l.scene_type = 'TICKET'");
        }
        String storedSql = configuration.getMappedStatement(namespace + "findStoredInventoryRowByNo").getBoundSql(parameters).getSql();
        assertThat(storedSql).contains("i.sold_stock", "i.locked_stock").doesNotContain("park_order_inventory_lock");
        String productsSql = configuration.getMappedStatement(namespace + "countProducts").getBoundSql(parameters).getSql();
        assertThat(productsSql).contains("- inventory_usage.confirmed_quantity", "- inventory_usage.locked_quantity");

        parameters.put("channel", "miniProgram");
        parameters.put("today", LocalDate.parse("2026-12-25"));
        parameters.put("maxEndDate", LocalDate.parse("2027-12-24"));
        String bookingWindowSql = configuration.getMappedStatement(namespace + "findMaxSaleableVisitDate").getBoundSql(parameters).getSql();
        assertThat(bookingWindowSql).contains(
                "MAX(i.inventory_date)",
                "inventory_usage.confirmed_quantity",
                "inventory_usage.locked_quantity",
                "p.visit_end_at",
                "p.sale_end_at",
                "p.blackout_dates"
        );
    }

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
            assertThat(xml).contains("p.product_type NOT IN ('doubleDay', 'night')");
            assertThat(xml).doesNotContain("p.product_type NOT IN ('doubleDay')");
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
