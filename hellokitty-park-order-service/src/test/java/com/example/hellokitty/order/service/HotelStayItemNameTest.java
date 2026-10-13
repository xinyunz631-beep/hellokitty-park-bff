package com.example.hellokitty.order.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HotelStayItemNameTest {

    @Test
    void hotelStayItemNameShouldKeepRatePlanTitleOnceWhenItEqualsRoomTitle() {
        String name = UnifiedOrderService.hotelStayItemName(
                Map.of(
                        "hotelName", "安吉银润锦江城堡酒店",
                        "roomTitle", "景观亲子房1晚+2大1小门票",
                        "ratePlanTitle", "景观亲子房1晚+2大1小门票"
                ),
                "安吉银润锦江城堡酒店 景观亲子房1晚+2大1小门票 景观亲子房1晚+2大1小门票"
        );

        assertThat(name).isEqualTo("安吉银润锦江城堡酒店 景观亲子房1晚+2大1小门票");
    }

    @Test
    void hotelStayItemNameShouldKeepDistinctRatePlanTitle() {
        String name = UnifiedOrderService.hotelStayItemName(
                Map.of(
                        "hotelName", "安吉银润锦江城堡酒店",
                        "roomTitle", "景观大床房",
                        "ratePlanTitle", "含早"
                ),
                "fallback"
        );

        assertThat(name).isEqualTo("安吉银润锦江城堡酒店 景观大床房 含早");
    }

    @Test
    void hotelStayItemNameShouldUseFallbackWhenTitlesAreBlank() {
        assertThat(UnifiedOrderService.hotelStayItemName(Map.of(), "酒店房型 2026-10-17"))
                .isEqualTo("酒店房型 2026-10-17");
    }
}
