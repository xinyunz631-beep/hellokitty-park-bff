package com.example.hellokitty.order.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class OrderLifecycleMapperXmlTest {

    @Test
    void orderListQueriesShouldIncludeCountAndOffsetMappings() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/OrderLifecycleMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(xml).contains("<select id=\"countUserOrders\"");
            assertThat(xml).contains("OFFSET #{offset}");
        }
    }
}
