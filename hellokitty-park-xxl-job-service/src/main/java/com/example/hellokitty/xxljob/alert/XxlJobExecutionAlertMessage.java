package com.example.hellokitty.xxljob.alert;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * XXL-JOB 执行结果旁路告警消息。
 */
public record XxlJobExecutionAlertMessage(
        String eventId,
        String environment,
        String jobHandler,
        String jobName,
        String jobParam,
        XxlJobExecutionStatus status,
        OffsetDateTime startedAt,
        OffsetDateTime finishedAt,
        long durationMillis,
        Map<String, Object> summary,
        String errorType,
        String errorMessage
) {
}
