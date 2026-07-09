package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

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
}
