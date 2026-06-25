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
}
