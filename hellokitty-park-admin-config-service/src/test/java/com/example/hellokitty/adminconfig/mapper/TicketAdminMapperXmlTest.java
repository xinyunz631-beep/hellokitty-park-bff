package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TicketAdminMapperXmlTest {

    @Test
    void activateAnnualCardShouldTypeNullableJsonLogParameters() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<update id=\"activateAnnualCard\">");
            assertThat(xml).contains("NULLIF(a.member_no, '')");
            assertThat(xml).contains("activation_store_name = #{activationStoreName,jdbcType=VARCHAR}");
            assertThat(xml).contains("'activationStoreName', CAST(#{activationStoreName,jdbcType=VARCHAR} AS text)");
            assertThat(xml).contains("'remark', CAST(#{remark,jdbcType=VARCHAR} AS text)");
            assertThat(xml).contains("<update id=\"updateAnnualCardFulfillmentActivated\">");
        }
    }

    @Test
    void productQueriesShouldOrderBySortOrderAndExposeSortUpdate() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("COALESCE(p.sort_order, 0) AS sort_order");
            assertThat(xml).contains("p.classify_name");
            assertThat(xml).contains("ORDER BY p.sort_order ASC, p.updated_at DESC, p.id ASC");
            assertThat(xml).contains("<select id=\"findAllActiveProductIds\"");
            assertThat(xml).contains("<update id=\"updateProductSortOrder\">");
            assertThat(xml).doesNotContain("ORDER BY p.updated_at DESC, p.id DESC");
        }
    }

    @Test
    void displayedInventorySelectorsShouldAggregateOnlyExactTicketLockKeys() throws IOException {
        Configuration configuration = inventoryMapperConfiguration();
        Map<String, Object> parameters = Map.of(
                "inventoryNo", "HKP-TKT~adult~2026-10-05~default",
                "productCode", "HKP-TKT", "productCodes", List.of("HKP-TKT"),
                "skuId", "adult", "startDate", LocalDate.parse("2026-10-05"), "endDate", LocalDate.parse("2026-10-05")
        );
        for (String method : List.of("findInventoryDisplayRows", "findInventoryDisplayRowsByProductCodes", "findInventoryDisplayRowByNo")) {
            String sql = inventorySql(configuration, method, parameters);
            assertThat(sql).contains("(i.sold_stock + inventory_usage.confirmed_quantity)::int AS sold_stock");
            assertThat(sql).contains("(i.locked_stock + inventory_usage.locked_quantity)::int AS locked_stock");
            assertThat(sql).contains("SUM(l.quantity) FILTER (WHERE l.lock_status = 'CONFIRMED')");
            assertThat(sql).contains("SUM(l.quantity) FILTER (WHERE l.lock_status = 'LOCKED')");
            assertThat(sql).contains("l.inventory_key = i.inventory_no", "l.scene_type = 'TICKET'", "l.lock_status IN ('LOCKED', 'CONFIRMED')");
            assertThat(sql).doesNotContain("l.created_at", "o.created_at", "FROM park_order o");
        }
        assertThat(inventorySql(configuration, "findInventoryDisplayRows", parameters))
                .contains("i.inventory_date >= ?", "i.inventory_date <= ?", "i.sku_id = ?");
    }

    @Test
    void originalInventorySelectorsAndWritesShouldKeepStaticCounts() throws IOException {
        Configuration configuration = inventoryMapperConfiguration();
        Map<String, Object> parameters = Map.of("inventoryNo", "HKP-TKT~adult~2026-10-05~default", "productCodes", List.of("HKP-TKT"));
        for (String method : List.of("findInventoryRows", "findInventoryRowsByProductCodes", "findInventoryRowByNo")) {
            String sql = inventorySql(configuration, method, parameters);
            assertThat(sql).contains("i.sold_stock,", "i.locked_stock,");
            assertThat(sql).doesNotContain("inventory_usage", "park_order_inventory_lock");
        }
        assertThat(inventorySql(configuration, "upsertInventoryDay", parameters))
                .contains("sold_stock = EXCLUDED.sold_stock", "locked_stock = EXCLUDED.locked_stock")
                .doesNotContain("inventory_usage", "park_order_inventory_lock");
        assertThat(inventorySql(configuration, "updateExistingInventoryDay", parameters))
                .doesNotContain("sold_stock =", "locked_stock =", "inventory_usage", "park_order_inventory_lock");
    }

    private Configuration inventoryMapperConfiguration() throws IOException {
        Configuration configuration = new Configuration();
        try (InputStream stream = getClass().getResourceAsStream("/mapper/TicketAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            new XMLMapperBuilder(stream, configuration, "mapper/TicketAdminMapper.xml", configuration.getSqlFragments()).parse();
        }
        return configuration;
    }

    private String inventorySql(Configuration configuration, String method, Map<String, Object> parameters) {
        return configuration.getMappedStatement(TicketAdminMapper.class.getName() + "." + method)
                .getBoundSql(parameters).getSql().replaceAll("\\s+", " ").trim();
    }
}
