package com.example.hellokitty.order.config;

import org.junit.jupiter.api.Test;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class OrderLogbackConfigurationTest {

    @Test
    void rootShouldUseInfoAndOnlyOrderMapperShouldAllowConfigurableDebug() throws Exception {
        URL resource = Thread.currentThread().getContextClassLoader().getResource("logback-spring.xml");

        assertThat(resource).isNotNull();
        String logbackXml = Files.readString(Path.of(resource.toURI()), StandardCharsets.UTF_8);
        assertThat(logbackXml).contains("<root level=\"INFO\">");
        assertThat(logbackXml).doesNotContain("<root level=\"DEBUG\">");
        assertThat(logbackXml).contains(
                "<logger name=\"com.example.hellokitty.order.mapper\" level=\"${ORDER_SQL_LOG_LEVEL}\"/>"
        );
        assertThat(logbackXml).contains(
                "<property name=\"ORDER_SQL_LOG_LEVEL\" value=\"${ORDER_SQL_LOG_LEVEL:-INFO}\"/>"
        );
    }
}
