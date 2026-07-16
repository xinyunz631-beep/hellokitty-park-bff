package com.example.hellokitty.order.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class VerifierAuthMapperXmlTest {

    @Test
    void verifierAuthQueriesShouldStayInOrderRuntimeMapper() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/mapper/VerifierAuthMapper.xml")) {
            assertThat(stream).isNotNull();
            String xml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(xml).contains("<select id=\"findLoginAccountByUsername\"");
            assertThat(xml).contains("FROM admin_access_account");
            assertThat(xml).contains("<select id=\"findEnabledRolesByAccount\"");
            assertThat(xml).contains("role_code = ar.role_code");
            assertThat(xml).contains("r.status = 'ENABLED'");
            assertThat(xml).contains("<select id=\"findEnabledPermissionsByAccount\"");
            assertThat(xml).contains("p.status = 'ENABLED'");
            assertThat(xml).contains("<update id=\"touchLastLogin\"");
        }
    }

    @Test
    void verifierAuthMapperXmlShouldParse() throws IOException {
        Configuration configuration = new Configuration();
        try (InputStream stream = getClass().getResourceAsStream("/mapper/VerifierAuthMapper.xml")) {
            assertThat(stream).isNotNull();
            new XMLMapperBuilder(
                    stream,
                    configuration,
                    "mapper/VerifierAuthMapper.xml",
                    configuration.getSqlFragments()
            ).parse();
        }

        assertThat(configuration.hasStatement(
                "com.example.hellokitty.order.mapper.VerifierAuthMapper.findLoginAccountByUsername"
        )).isTrue();
    }
}
