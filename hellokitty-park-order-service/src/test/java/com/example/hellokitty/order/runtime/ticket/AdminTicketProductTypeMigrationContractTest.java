package com.example.hellokitty.order.runtime.ticket;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class AdminTicketProductTypeMigrationContractTest {

    @Test
    void adminTicketProductTypeMigrationShouldAllowSameDayTicketType() throws Exception {
        String sql = Files.readString(Path.of(
                "../hellokitty-park-admin-config-service/src/main/resources/db/migration/V94__extend_admin_ticket_same_day_type.sql"
        ));

        assertThat(sql)
                .contains("ck_admin_ticket_product_type")
                .contains("'sameDay'");
    }
}
