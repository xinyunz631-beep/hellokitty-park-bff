package com.example.hellokitty.common.ticket;

import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketValidityGuardTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Test
    void shouldRejectVerificationBeforeVisitDayStart() {
        LocalDate visitDate = LocalDate.parse("2026-08-27");
        OffsetDateTime now = visitDate.minusDays(1).atTime(23, 59, 59).atZone(SHANGHAI).toOffsetDateTime();

        assertThatThrownBy(() -> TicketValidityGuard.ensureWithinValidityWindow(
                visitDate,
                visitDate.atStartOfDay(SHANGHAI).toOffsetDateTime(),
                visitDate.atTime(23, 59, 59).atZone(SHANGHAI).toOffsetDateTime(),
                now
        ))
                .isInstanceOf(BizException.class)
                .extracting("code", "message")
                .containsExactly(TicketValidityGuard.CODE_NOT_STARTED, "未到游玩日，暂不可核销");
    }

    @Test
    void shouldAllowVerificationOnVisitDayStart() {
        LocalDate visitDate = LocalDate.parse("2026-08-27");
        OffsetDateTime now = visitDate.atStartOfDay(SHANGHAI).toOffsetDateTime();

        assertThatCode(() -> TicketValidityGuard.ensureWithinValidityWindow(
                visitDate,
                now,
                visitDate.atTime(23, 59, 59).atZone(SHANGHAI).toOffsetDateTime(),
                now
        )).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectVerificationAfterVisitDayEnd() {
        LocalDate visitDate = LocalDate.parse("2026-08-27");
        OffsetDateTime end = visitDate.atTime(23, 59, 59).atZone(SHANGHAI).toOffsetDateTime();
        OffsetDateTime now = end.plusSeconds(1);

        assertThatThrownBy(() -> TicketValidityGuard.ensureWithinValidityWindow(
                visitDate,
                visitDate.atStartOfDay(SHANGHAI).toOffsetDateTime(),
                end,
                now
        ))
                .isInstanceOf(BizException.class)
                .extracting("code", "message")
                .containsExactly(TicketValidityGuard.CODE_EXPIRED, "票码已过有效期");
    }

    @Test
    void shouldFallbackToVisitDateWhenValidWindowMissing() {
        LocalDate visitDate = LocalDate.parse("2026-08-27");
        OffsetDateTime beforeStart = visitDate.minusDays(1).atTime(12, 0).atZone(SHANGHAI).toOffsetDateTime();

        assertThatThrownBy(() -> TicketValidityGuard.ensureWithinValidityWindow(
                visitDate,
                null,
                null,
                beforeStart
        ))
                .isInstanceOf(BizException.class)
                .extracting("code")
                .isEqualTo(TicketValidityGuard.CODE_NOT_STARTED);
    }
}
