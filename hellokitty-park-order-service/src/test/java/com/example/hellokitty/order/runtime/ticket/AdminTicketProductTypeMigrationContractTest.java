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

    @Test
    void adminTicketProductTypeMigrationShouldAllowAndSeedDoubleDayTicketType() throws Exception {
        String sql = Files.readString(Path.of(
                "../hellokitty-park-admin-config-service/src/main/resources/db/migration/V98__extend_admin_ticket_double_day_type.sql"
        ));

        assertThat(sql)
                .contains("ck_admin_ticket_product_type")
                .contains("'doubleDay'")
                .contains("'10940', 'PST202501171026761'")
                .contains("'10941', 'PST20241030992423'")
                .contains("'10942', 'PST20161110078616'")
                .contains("'10943', 'PST202607091174328'")
                .contains("'10944', 'PST202607091174329'")
                .contains("'10945', 'PST202607091174330'")
                .contains("rule ->> 'zhiyoubaoGoodsCode' = target.goods_code")
                .doesNotContain("PST20240911970231")
                .doesNotContain("PST20240911970234")
                .doesNotContain("park_order_item");
    }
}
