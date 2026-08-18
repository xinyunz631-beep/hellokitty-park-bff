package com.example.hellokitty.order.runtime.ticket;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketProductDisplaySectionTest {

    @Test
    void shouldCopyPersistedClassifyNameIntoDisplaySectionTitle() {
        assertThat(TicketProductView.resolveDisplaySection("singleDay", "ticket", "标准门票"))
                .isEqualTo(new TicketProductView.DisplaySection("ticket", "标准门票", 20, null));
        assertThat(TicketProductView.resolveDisplaySection("combo", "combo", "暑期套餐"))
                .isEqualTo(new TicketProductView.DisplaySection("combo", "暑期套餐", 10, null));
        assertThat(TicketProductView.resolveDisplaySection("package", "package", "套餐"))
                .isEqualTo(new TicketProductView.DisplaySection("package", "套餐", 15, null));
        assertThat(TicketProductView.resolveDisplaySection("annualPass", "annualCard", "年卡"))
                .isEqualTo(new TicketProductView.DisplaySection("annualPass", "年卡", 30, null));
        assertThat(TicketProductView.resolveDisplaySection("fastPass", "fastPass", "快速通"))
                .isEqualTo(new TicketProductView.DisplaySection("fastPass", "快速通", 40, null));
        assertThat(TicketProductView.resolveDisplaySection("mascot", "mascot", "见面会"))
                .isEqualTo(new TicketProductView.DisplaySection("mascot", "见面会", 50, null));
    }

    @Test
    void shouldPreferBusinessTypeOverTicketLikeSection() {
        assertThat(TicketProductView.normalizeDisplaySectionKey("combo", "ticket")).isEqualTo("combo");
        assertThat(TicketProductView.normalizeDisplaySectionKey("package", "ticket")).isEqualTo("package");
        assertThat(TicketProductView.normalizeDisplaySectionKey("fastPass", "ticket")).isEqualTo("fastPass");
        assertThat(TicketProductView.normalizeDisplaySectionKey("mascot", "ticket")).isEqualTo("mascot");
        assertThat(TicketProductView.normalizeDisplaySectionKey("sameDay", "parentChild")).isEqualTo("ticket");
    }

    @Test
    void shouldPreserveUnknownSectionKeyWithPersistedClassifyName() {
        TicketProductView.DisplaySection section = TicketProductView.resolveDisplaySection(
                "singleDay",
                "summerSpecial",
                "夏日特辑"
        );
        assertThat(section.key()).isEqualTo("summerSpecial");
        assertThat(section.title()).isEqualTo("夏日特辑");
        assertThat(section.sortOrder()).isEqualTo(900);
        assertThat(section.badge()).isNull();
    }

    @Test
    void shouldRejectBlankClassifyName() {
        assertThatThrownBy(() -> TicketProductView.resolveDisplaySection("combo", "combo", "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
