package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class MarketingAdminMapperXmlTest {

    @Test
    void couponInstanceOperationShouldTypeNullableNewExpiredAtParameter() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/MarketingAdminMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            String typedNewExpiredAt = "CAST(#{newExpiredAt} AS TIMESTAMP WITH TIME ZONE)";

            assertThat(xml).contains("<update id=\"updateCouponInstanceOperation\">");
            assertThat(xml).contains("<update id=\"updatePromotionMemberCouponOperation\">");
            assertThat(xml).doesNotContain("#{newExpiredAt} IS NOT NULL");
            assertThat(countOccurrences(xml, typedNewExpiredAt)).isEqualTo(2);
        }
    }

    private int countOccurrences(String text, String target) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(target, index)) >= 0) {
            count++;
            index += target.length();
        }
        return count;
    }
}
