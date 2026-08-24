package com.example.hellokitty.order.runtime.ticket;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TicketRuntimeFamilyPackageDisplayTest {

    @Test
    void familyPackageSkuNameShouldCollapseToStandardWhenItRepeatsTitle() {
        TicketRuntimeRepository repository = new TicketRuntimeRepository(null, null);
        TicketProductView.SkuRule sku = new TicketProductView.SkuRule(
                "HKP-PKG-FAMILY-1088_standard",
                "HKP-PKG-FAMILY-1088",
                "HKP-PKG-FAMILY-1088_standard",
                "家庭套餐",
                "成人",
                1L,
                205600L,
                1,
                1,
                "singleTraveler",
                List.of("adult"),
                List.of("travelerName"),
                true,
                true,
                "需提前1天购买",
                "idCard",
                "PFT202605201166740",
                true,
                "入园后不可部分退款",
                1,
                "成人×1",
                null
        );

        List<TicketProductView.SkuRule> rewritten = repository.displayFamilyPackageSkuRules(
                "HKP-PKG-FAMILY-1088",
                "家庭套餐",
                List.of(sku)
        );

        assertThat(rewritten).hasSize(1);
        assertThat(rewritten.get(0).name()).isEqualTo("标准票");
        assertThat(rewritten.get(0).audience()).isEqualTo("成人");
    }
}
