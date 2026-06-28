package com.example.hellokitty.common.id;

import com.example.hellokitty.common.order.OrderSceneType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessNoGeneratorTest {

    private static final String HUMAN_BASE32_PATTERN = "[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]";

    @Test
    void nextOrderNoUsesScenePrefixAndCheckChar() {
        String orderNo = BusinessNoGenerator.nextOrderNo(OrderSceneType.TICKET);

        assertThat(orderNo)
                .startsWith("TKT")
                .matches("^TKT\\d{17}" + HUMAN_BASE32_PATTERN + "{6}$");
        assertThat(BusinessNoGenerator.hasValidCheckChar(orderNo)).isTrue();
    }

    @Test
    void nextCouponNoUsesUnifiedPublicFormat() {
        String couponNo = BusinessNoGenerator.nextCouponNo();

        assertThat(couponNo).matches("^CP" + HUMAN_BASE32_PATTERN + "{22}$");
        assertThat(BusinessNoGenerator.hasValidCheckChar(couponNo)).isTrue();
    }

    @Test
    void nextMemberNoUsesUnifiedPublicFormat() {
        String memberNo = BusinessNoGenerator.nextMemberNo();

        assertThat(memberNo).matches("^MBR" + HUMAN_BASE32_PATTERN + "{17}$");
        assertThat(BusinessNoGenerator.hasValidCheckChar(memberNo)).isTrue();
    }

    @Test
    void nextOrderNoIsUniqueInBurst() {
        Set<String> generated = new HashSet<>();

        for (int index = 0; index < 2_000; index++) {
            generated.add(BusinessNoGenerator.nextOrderNo("MALL"));
        }

        assertThat(generated).hasSize(2_000);
    }
}
