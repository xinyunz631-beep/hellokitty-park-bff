package com.example.hellokitty.xxljob.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * 包装 XXL-JOB 执行并发布旁路告警。
 */
public class XxlJobExecutionNotifier {

    private static final Logger log = LoggerFactory.getLogger(XxlJobExecutionNotifier.class);

    private static final DateTimeFormatter EVENT_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final XxlJobAlertPublisher publisher;

    private final Clock clock;

    private final String environment;

    public XxlJobExecutionNotifier(XxlJobAlertPublisher publisher, XxlJobAlertProperties properties) {
        this(publisher, Clock.systemDefaultZone(), properties.getEnvironment());
    }

    XxlJobExecutionNotifier(XxlJobAlertPublisher publisher, Clock clock) {
        this(publisher, clock, "PROD");
    }

    private XxlJobExecutionNotifier(XxlJobAlertPublisher publisher, Clock clock, String environment) {
        this.publisher = publisher;
        this.clock = clock;
        this.environment = hasText(environment) ? environment.trim() : "PROD";
    }

    public <T> T execute(
            String jobHandler,
            String jobName,
            String jobParam,
            ThrowingSupplier<T> action,
            Function<T, Map<String, Object>> summaryExtractor
    ) {
        OffsetDateTime startedAt = now();
        try {
            T result = action.get();
            OffsetDateTime finishedAt = now();
            publisher.publish(new XxlJobExecutionAlertMessage(
                    eventId(finishedAt),
                    environment,
                    jobHandler,
                    jobName,
                    normalized(jobParam),
                    XxlJobExecutionStatus.SUCCESS,
                    startedAt,
                    finishedAt,
                    durationMillis(startedAt, finishedAt),
                    safeSummary(result, summaryExtractor),
                    null,
                    null
            ));
            return result;
        } catch (RuntimeException exception) {
            OffsetDateTime finishedAt = now();
            publisher.publish(new XxlJobExecutionAlertMessage(
                    eventId(finishedAt),
                    environment,
                    jobHandler,
                    jobName,
                    normalized(jobParam),
                    XxlJobExecutionStatus.FAILED,
                    startedAt,
                    finishedAt,
                    durationMillis(startedAt, finishedAt),
                    Collections.emptyMap(),
                    exception.getClass().getSimpleName(),
                    normalized(exception.getMessage())
            ));
            throw exception;
        }
    }

    private <T> Map<String, Object> safeSummary(T result, Function<T, Map<String, Object>> extractor) {
        try {
            Map<String, Object> summary = extractor.apply(result);
            return summary == null ? Collections.emptyMap() : new LinkedHashMap<>(summary);
        } catch (RuntimeException exception) {
            log.warn("xxl.job.alert.summary.failed errorType={} error={}",
                    exception.getClass().getSimpleName(), exception.getMessage());
            return Map.of("summaryError", exception.getClass().getSimpleName());
        }
    }

    private OffsetDateTime now() {
        return OffsetDateTime.ofInstant(clock.instant(), clock.getZone());
    }

    private long durationMillis(OffsetDateTime startedAt, OffsetDateTime finishedAt) {
        return Math.max(0, Duration.between(startedAt, finishedAt).toMillis());
    }

    private String eventId(OffsetDateTime finishedAt) {
        String randomPart = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "HKP-XXL-" + EVENT_TIME_FORMATTER.format(finishedAt) + "-" + randomPart;
    }

    private String normalized(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @FunctionalInterface
    public interface ThrowingSupplier<T> {
        T get();
    }
}
