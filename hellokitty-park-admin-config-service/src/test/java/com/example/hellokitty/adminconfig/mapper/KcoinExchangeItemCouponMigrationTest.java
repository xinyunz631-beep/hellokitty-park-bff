package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class KcoinExchangeItemCouponMigrationTest {

    @Test
    void migrationShouldCreateItemScopedKcoinExchangeCouponTemplates() throws Exception {
        String sql = Files.readString(Path.of(
                "src/main/resources/db/migration/V76__seed_kcoin_exchange_item_coupons.sql"
        ));

        assertThat(sql)
                .contains("KCOIN_EXCHANGE_10201036917")
                .contains("KCOIN_EXCHANGE_10201036918")
                .contains("KCOIN_EXCHANGE_10201036921")
                .contains("KCOIN_EXCHANGE_10201036922")
                .contains("KCOIN_EXCHANGE_10301040080")
                .contains("KCOIN_EXCHANGE_10302040114")
                .contains("target_scope")
                .contains("'ITEM'")
                .contains("jsonb_build_array(item.item_no)")
                .contains("UPDATE crm_entry_config_item")
                .contains("UPDATE crm_member_coupon_instance")
                .contains("UPDATE promotion_member_coupon");
    }
}
