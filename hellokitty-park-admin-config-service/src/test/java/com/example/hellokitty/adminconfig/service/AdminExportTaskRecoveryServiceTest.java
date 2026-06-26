package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.mapper.AdminExportTaskRecoveryMapper;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminExportTaskRecoveryServiceTest {

    @Test
    void recoverStaleProcessingTasksFailsAllExportTaskFamilies() {
        AdminExportTaskRecoveryMapper mapper = mock(AdminExportTaskRecoveryMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-06-27T00:40:00Z"), ZoneId.of("Asia/Shanghai"));
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime expiresAt = now.plusDays(1);
        OffsetDateTime staleBefore = now.minusMinutes(10);
        String reason = "生产服务重启中断，任务已自动标记失败，请重新导出";

        when(mapper.failStaleMemberExportTasks(now, expiresAt, staleBefore, reason)).thenReturn(1);
        when(mapper.failStaleOrderExportTasks(now, expiresAt, staleBefore, reason)).thenReturn(2);
        when(mapper.failStaleMarketingCouponExportTasks(now, expiresAt, staleBefore, reason)).thenReturn(3);
        when(mapper.failStaleThirdPartyCouponExportTasks(now, staleBefore, reason)).thenReturn(4);
        when(mapper.failStaleGenericExportCenterTasks(now, expiresAt, staleBefore, reason)).thenReturn(5);

        AdminExportTaskRecoveryService service = new AdminExportTaskRecoveryService(mapper, 10, clock);

        assertThat(service.recoverStaleProcessingTasks()).isEqualTo(15);
        verify(mapper).failStaleMemberExportTasks(now, expiresAt, staleBefore, reason);
        verify(mapper).failStaleOrderExportTasks(now, expiresAt, staleBefore, reason);
        verify(mapper).failStaleMarketingCouponExportTasks(now, expiresAt, staleBefore, reason);
        verify(mapper).failStaleThirdPartyCouponExportTasks(now, staleBefore, reason);
        verify(mapper).failStaleGenericExportCenterTasks(now, expiresAt, staleBefore, reason);
    }
}
