package com.example.hellokitty.xxljob.mapper;

import org.junit.jupiter.api.Test;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryReplenishmentMapperSqlTest {

    @Test
    void insertMissingTicketInventoryDaysShouldUseJdbcSafeBlackoutDateCheck() throws Exception {
        String mapperXml = readMapperXml();

        assertThat(mapperXml)
                .contains("jsonb_exists(COALESCE(p.blackout_dates, '[]'::jsonb), d.inventory_date::date::text)");
        assertThat(mapperXml)
                .doesNotContain("COALESCE(p.blackout_dates, '[]'::jsonb) ? d.inventory_date::date::text");
    }

    private String readMapperXml() throws Exception {
        URL resource = Thread.currentThread()
                .getContextClassLoader()
                .getResource("mapper/InventoryReplenishmentMapper.xml");
        assertThat(resource).isNotNull();
        return Files.readString(Path.of(resource.toURI()), StandardCharsets.UTF_8);
    }
}
