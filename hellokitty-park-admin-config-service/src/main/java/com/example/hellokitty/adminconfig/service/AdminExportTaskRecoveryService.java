package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.mapper.AdminExportTaskRecoveryMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 恢复被服务重启中断的导出任务，避免前端长期展示生成中。
 */
@Component
public class AdminExportTaskRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(AdminExportTaskRecoveryService.class);
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String FAILURE_REASON = "生产服务重启中断，任务已自动标记失败，请重新导出";

    private final AdminExportTaskRecoveryMapper mapper;
    private final long processingTimeoutMinutes;
    private final Clock clock;

    @Autowired
    public AdminExportTaskRecoveryService(
            AdminExportTaskRecoveryMapper mapper,
            @Value("${hellokitty.admin.export-task.processing-timeout-minutes:10}") long processingTimeoutMinutes
    ) {
        this(mapper, processingTimeoutMinutes, Clock.system(DEFAULT_ZONE));
    }

    AdminExportTaskRecoveryService(AdminExportTaskRecoveryMapper mapper, long processingTimeoutMinutes, Clock clock) {
        this.mapper = mapper;
        this.processingTimeoutMinutes = processingTimeoutMinutes;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverStaleProcessingTasksOnStartup() {
        recoverSafely("startup");
    }

    @Scheduled(
            initialDelayString = "${hellokitty.admin.export-task.recovery-initial-delay-ms:300000}",
            fixedDelayString = "${hellokitty.admin.export-task.recovery-fixed-delay-ms:300000}"
    )
    public void recoverStaleProcessingTasksScheduled() {
        recoverSafely("scheduled");
    }

    int recoverStaleProcessingTasks() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime expiresAt = now.plusDays(1);
        OffsetDateTime staleBefore = now.minusMinutes(normalizedTimeoutMinutes());
        int recovered = 0;
        recovered += mapper.failStaleMemberExportTasks(now, expiresAt, staleBefore, FAILURE_REASON);
        recovered += mapper.failStaleOrderExportTasks(now, expiresAt, staleBefore, FAILURE_REASON);
        recovered += mapper.failStaleMarketingCouponExportTasks(now, expiresAt, staleBefore, FAILURE_REASON);
        recovered += mapper.failStaleThirdPartyCouponExportTasks(now, staleBefore, FAILURE_REASON);
        recovered += mapper.failStaleGenericExportCenterTasks(now, expiresAt, staleBefore, FAILURE_REASON);
        return recovered;
    }

    private void recoverSafely(String trigger) {
        try {
            int recovered = recoverStaleProcessingTasks();
            if (recovered > 0) {
                log.warn(
                        "Recovered {} stale admin export tasks as failed, trigger={}, timeoutMinutes={}",
                        recovered,
                        trigger,
                        normalizedTimeoutMinutes()
                );
            }
        } catch (RuntimeException exception) {
            log.error("Failed to recover stale admin export tasks, trigger={}", trigger, exception);
        }
    }

    private long normalizedTimeoutMinutes() {
        return Math.max(processingTimeoutMinutes, 1L);
    }
}
