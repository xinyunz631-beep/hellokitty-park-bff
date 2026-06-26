package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class AdminExportCenterMapperXmlTest {

    @Test
    void adminExportCenterMapperXmlShouldBeWellFormed() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/AdminExportCenterMapper.xml")) {
            assertThat(stream).isNotNull();
            byte[] content = stream.readAllBytes();

            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new java.io.ByteArrayInputStream(content));

            String xml = new String(content, StandardCharsets.UTF_8);
            assertThat(xml).contains("t.biz_domain != 'order'");
        }
    }
}
