package com.example.hellokitty.order.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class OrderCatalogMapperXmlTest {

    @Test
    void ticketOrderCatalogShouldAllowSingleDayAndSameDayProductsForCurrentDate() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderCatalogMapper.xml")) {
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
}
