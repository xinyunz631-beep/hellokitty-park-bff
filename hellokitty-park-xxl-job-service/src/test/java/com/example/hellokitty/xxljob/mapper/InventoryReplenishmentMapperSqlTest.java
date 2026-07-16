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

    @Test
    void hotelInventoryShouldUseDatabaseMarketPrice() throws Exception {
        String mapperXml = readMapperXml();
        int insertStart = mapperXml.indexOf("<select id=\"insertMissingHotelInventoryDays\"");
        String insertSql = mapperXml.substring(insertStart, mapperXml.indexOf("</select>", insertStart));

        assertThat(mapperXml).contains("i.market_price AS after_price");
        assertThat(mapperXml).contains("SET price = c.after_price");
        assertThat(mapperXml).contains("i.price &lt;&gt; i.market_price");
        assertThat(insertSql).contains("rp.market_price,\n                   rp.market_price,");
        assertThat(insertSql).doesNotContain("rp.base_price,");
    }

    private String readMapperXml() throws Exception {
        URL resource = Thread.currentThread()
                .getContextClassLoader()
                .getResource("mapper/InventoryReplenishmentMapper.xml");
        assertThat(resource).isNotNull();
        return Files.readString(Path.of(resource.toURI()), StandardCharsets.UTF_8);
    }
}
