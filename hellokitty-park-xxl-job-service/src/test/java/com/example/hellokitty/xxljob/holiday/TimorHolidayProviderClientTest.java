package com.example.hellokitty.xxljob.holiday;

import com.example.hellokitty.xxljob.config.HolidaySyncProperties;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TimorHolidayProviderClientTest {

    @Test
    void parseShouldMapLegalHolidayAndMakeupWorkday() {
        HolidaySyncProperties properties = new HolidaySyncProperties();
        properties.setIncludeWeekend(false);
        TimorHolidayProviderClient client = new TimorHolidayProviderClient(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );

        String body = """
                {
                  "code": 0,
                  "holiday": {
                    "01-01": {
                      "holiday": true,
                      "name": "元旦",
                      "date": "2026-01-01"
                    },
                    "02-14": {
                      "holiday": false,
                      "name": "春节调休",
                      "date": "2026-02-14"
                    }
                  }
                }
                """;

        List<HolidaySyncItem> items = client.parse(2026, body);

        assertThat(items).hasSize(2);
        assertThat(items.get(0).holidayDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(items.get(0).holidayType()).isEqualTo("LEGAL_HOLIDAY");
        assertThat(items.get(1).holidayType()).isEqualTo("MAKEUP_WORKDAY");
    }
}
