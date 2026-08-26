package com.example.hellokitty.common.ticket;

import com.example.hellokitty.common.error.BizException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 快速通/本地票码核销前的有效期校验。
 * 优先使用 validStartAt/validEndAt；缺失时回退到 visitDate 当天 00:00~23:59:59（东八区）。
 */
public final class TicketValidityGuard {

    public static final String CODE_NOT_STARTED = "ADMIN_TICKET_INSTANCE_VERIFY_NOT_STARTED";

    public static final String CODE_EXPIRED = "ADMIN_TICKET_INSTANCE_VERIFY_EXPIRED";

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private TicketValidityGuard() {
    }

    public static void ensureWithinValidityWindow(
            LocalDate visitDate,
            OffsetDateTime validStartAt,
            OffsetDateTime validEndAt,
            OffsetDateTime now
    ) {
        OffsetDateTime start = resolveValidStart(visitDate, validStartAt);
        OffsetDateTime end = resolveValidEnd(visitDate, validEndAt);
        if (start != null && now.isBefore(start)) {
            throw new BizException(CODE_NOT_STARTED, "未到游玩日，暂不可核销");
        }
        if (end != null && now.isAfter(end)) {
            throw new BizException(CODE_EXPIRED, "票码已过有效期");
        }
    }

    static OffsetDateTime resolveValidStart(LocalDate visitDate, OffsetDateTime validStartAt) {
        if (validStartAt != null) {
            return validStartAt;
        }
        if (visitDate != null) {
            return visitDate.atStartOfDay(SHANGHAI).toOffsetDateTime();
        }
        return null;
    }

    static OffsetDateTime resolveValidEnd(LocalDate visitDate, OffsetDateTime validEndAt) {
        if (validEndAt != null) {
            return validEndAt;
        }
        if (visitDate != null) {
            return visitDate.atTime(23, 59, 59).atZone(SHANGHAI).toOffsetDateTime();
        }
        return null;
    }
}
