package com.example.hellokitty.order.runtime.ticket;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TicketProductDisplaySectionTest {

    @Test
    void shouldResolveKnownSectionsWithStableTitlesAndOrder() {
        assertThat(TicketProductView.resolveDisplaySection("singleDay", "ticket"))
                .isEqualTo(new TicketProductView.DisplaySection("ticket", "门票", 10, null));
        assertThat(TicketProductView.resolveDisplaySection("combo", "combo"))
                .isEqualTo(new TicketProductView.DisplaySection("combo", "套餐", 20, null));
        assertThat(TicketProductView.resolveDisplaySection("annualPass", "annualCard"))
                .isEqualTo(new TicketProductView.DisplaySection("annualPass", "年卡", 30, null));
        assertThat(TicketProductView.resolveDisplaySection("fastPass", "fastPass"))
                .isEqualTo(new TicketProductView.DisplaySection("fastPass", "快速通", 40, null));
    }

    @Test
    void shouldPreferBusinessTypeOverTicketLikeSection() {
        assertThat(TicketProductView.normalizeDisplaySectionKey("combo", "ticket")).isEqualTo("combo");
        assertThat(TicketProductView.normalizeDisplaySectionKey("fastPass", "ticket")).isEqualTo("fastPass");
        assertThat(TicketProductView.normalizeDisplaySectionKey("sameDay", "parentChild")).isEqualTo("ticket");
    }

    @Test
    void shouldPreserveUnknownSectionKeyWithoutGuessingTicketTitle() {
        TicketProductView.DisplaySection section = TicketProductView.resolveDisplaySection("singleDay", "summerSpecial");
        assertThat(section.key()).isEqualTo("summerSpecial");
        assertThat(section.title()).isEqualTo("summerSpecial");
        assertThat(section.sortOrder()).isEqualTo(900);
        assertThat(section.badge()).isNull();
    }
}
