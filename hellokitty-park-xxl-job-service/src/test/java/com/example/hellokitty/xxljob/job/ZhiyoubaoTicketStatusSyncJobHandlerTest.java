package com.example.hellokitty.xxljob.job;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ZhiyoubaoTicketStatusSyncJobHandlerTest {

    @Test
    void shouldLeaveDatesEmptyWhenJobParamIsBlankSoOrderServiceDefaultsToYesterday() {
        ZhiyoubaoTicketStatusSyncJobHandler.JobParam param =
                ZhiyoubaoTicketStatusSyncJobHandler.parseJobParam(" ");

        assertThat(param.startDate()).isNull();
        assertThat(param.endDate()).isNull();
        assertThat(param.limit()).isNull();
    }

    @Test
    void shouldParseSingleDateAsOneDayRange() {
        ZhiyoubaoTicketStatusSyncJobHandler.JobParam param =
                ZhiyoubaoTicketStatusSyncJobHandler.parseJobParam("2026-07-15");

        assertThat(param.startDate()).isEqualTo(LocalDate.of(2026, 7, 15));
        assertThat(param.endDate()).isEqualTo(LocalDate.of(2026, 7, 15));
    }

    @Test
    void shouldParseInclusiveDateRangeAndLimit() {
        ZhiyoubaoTicketStatusSyncJobHandler.JobParam param =
                ZhiyoubaoTicketStatusSyncJobHandler.parseJobParam(
                        "startDate=2026-07-14;endDate=2026-07-15;limit=800"
                );

        assertThat(param.startDate()).isEqualTo(LocalDate.of(2026, 7, 14));
        assertThat(param.endDate()).isEqualTo(LocalDate.of(2026, 7, 15));
        assertThat(param.limit()).isEqualTo(800);
    }

    @Test
    void shouldRejectReversedDateRange() {
        assertThatThrownBy(() -> ZhiyoubaoTicketStatusSyncJobHandler.parseJobParam(
                "startDate=2026-07-15;endDate=2026-07-14"
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("endDate 不能早于 startDate");
    }
}
