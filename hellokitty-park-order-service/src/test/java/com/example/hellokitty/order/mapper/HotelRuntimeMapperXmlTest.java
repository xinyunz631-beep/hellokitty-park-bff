package com.example.hellokitty.order.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class HotelRuntimeMapperXmlTest {

    @Test
    void miniProgramProfileShouldCapBookingWindowAtConfiguredExpiry() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/HotelRuntimeMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("WHEN p.expired_at &lt; CURRENT_TIMESTAMP THEN -1");
            assertThat(xml).contains("(p.expired_at AT TIME ZONE 'Asia/Shanghai')::date");
            assertThat(xml).contains("(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Shanghai')::date");
            assertThat(xml).contains("END AS booking_window_days");
            assertThat(xml).contains("p.effective_at IS NULL OR p.effective_at &lt;= CURRENT_TIMESTAMP");
            assertThat(xml).contains("p.expired_at IS NULL OR p.expired_at &gt;= CURRENT_TIMESTAMP");
        }
    }
}
