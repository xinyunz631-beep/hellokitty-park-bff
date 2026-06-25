package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.AdminExportCenterMapper;
import com.example.hellokitty.adminconfig.mapper.AdminExportCenterMapper.ExportTaskRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/**
 * 管理后台导出下载中心仓库。
 */
@Repository
public class AdminExportCenterRepository {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter API_TIME_MINUTE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {
    };

    private final AdminExportCenterMapper adminExportCenterMapper;

    private final ObjectMapper objectMapper;

    public AdminExportCenterRepository(AdminExportCenterMapper adminExportCenterMapper, ObjectMapper objectMapper) {
        this.adminExportCenterMapper = adminExportCenterMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<Map<String, Object>> tasks(
            String keyword,
            String bizDomain,
            String exportObject,
            String status,
            String createdStartAt,
            String createdEndAt,
            int page,
            int size
    ) {
        PageWindow window = window(page, size);
        String normalizedStatus = lower(trimToNull(status));
        OffsetDateTime startAt = parseTime(createdStartAt, false);
        OffsetDateTime endAt = parseTime(createdEndAt, true);
        String normalizedBizDomain = normalizeBizDomain(bizDomain);
        long total = adminExportCenterMapper.countTasks(
                trimToNull(keyword),
                normalizedBizDomain,
                trimToNull(exportObject),
                normalizedStatus,
                startAt,
                endAt
        );
        return new PageResult<>(
                total,
                adminExportCenterMapper.findTasks(
                        trimToNull(keyword),
                        normalizedBizDomain,
                        trimToNull(exportObject),
                        normalizedStatus,
                        startAt,
                        endAt,
                        window.limit(),
                        window.offset()
                ).stream().map(this::taskMap).toList(),
                window.page(),
                window.limit()
        );
    }

    public Map<String, Object> download(String taskId) {
        ExportTaskRow row = requireTask(taskId);
        if ("queued".equals(row.status()) || "processing".equals(row.status())) {
            throw new BizException("ADMIN_EXPORT_TASK_FILE_NOT_READY", "导出文件尚未生成");
        }
        if ("failed".equals(row.status())) {
            throw new BizException("ADMIN_EXPORT_TASK_FAILED", "导出任务失败：" + valueOrDefault(row.failureReason(), "-"));
        }
        if (row.expiresAt() != null && row.expiresAt().isBefore(now())) {
            throw new BizException("ADMIN_EXPORT_TASK_EXPIRED", "导出文件已过期");
        }
        if (!StringUtils.hasText(row.downloadUrl())) {
            throw new BizException("ADMIN_EXPORT_TASK_FILE_NOT_READY", "导出文件尚未生成");
        }
        Map<String, Object> data = taskMap(row);
        data.put("downloadUrl", row.downloadUrl());
        return data;
    }

    public Map<String, Object> retry(String taskId, String operator) {
        ExportTaskRow row = requireTask(taskId);
        if (!"failed".equals(row.status())) {
            throw new BizException("ADMIN_EXPORT_TASK_RETRY_STATUS_INVALID", "只有失败的导出任务可以重试");
        }
        int updated = switch (row.sourceModule()) {
            case "member-center" -> adminExportCenterMapper.retryMemberTask(taskId, operator, now());
            case "marketing-coupon" -> adminExportCenterMapper.retryMarketingTask(taskId, operator, now());
            case "third-party-coupon" -> adminExportCenterMapper.retryThirdPartyTask(taskId, operator, now());
            default -> 0;
        };
        if (updated <= 0) {
            throw new BizException("ADMIN_EXPORT_TASK_RETRY_STATUS_INVALID", "导出任务状态已变化，请刷新后重试");
        }
        return taskMap(requireTask(taskId));
    }

    private ExportTaskRow requireTask(String taskId) {
        String normalizedTaskId = trimToNull(taskId);
        if (normalizedTaskId == null) {
            throw new BizException("ADMIN_EXPORT_TASK_NOT_FOUND", "导出任务不存在");
        }
        ExportTaskRow row = adminExportCenterMapper.findTaskByIdentity(normalizedTaskId);
        if (row == null) {
            throw new BizException("ADMIN_EXPORT_TASK_NOT_FOUND", "导出任务不存在");
        }
        return row;
    }

    private Map<String, Object> taskMap(ExportTaskRow row) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", row.taskId());
        data.put("taskName", row.taskName());
        data.put("bizDomain", row.bizDomain());
        data.put("sourceModule", row.sourceModule());
        data.put("exportObject", row.exportObject());
        data.put("exportFormat", row.exportFormat());
        data.put("status", derivedStatus(row));
        data.put("totalCount", row.totalCount());
        data.put("fileName", row.fileName());
        data.put("operatorName", row.operatorName());
        data.put("downloadUrl", row.downloadUrl());
        data.put("failureReason", row.failureReason());
        data.put("filtersSummary", filtersSummary(row.filtersSnapshot()));
        data.put("startedAt", formatTime(row.startedAt()));
        data.put("finishedAt", formatTime(row.finishedAt()));
        data.put("expiresAt", formatTime(row.expiresAt()));
        data.put("createdAt", formatTime(row.createdAt()));
        data.put("updatedAt", formatTime(row.updatedAt()));
        return data;
    }

    private String filtersSummary(String json) {
        if (!StringUtils.hasText(json)) {
            return "全部";
        }
        try {
            Map<String, Object> filters = objectMapper.readValue(json, OBJECT_MAP_TYPE);
            if (filters.isEmpty()) {
                return "全部";
            }
            StringJoiner joiner = new StringJoiner("; ");
            filters.forEach((key, value) -> joiner.add(key + "=" + value));
            return joiner.toString();
        } catch (JacksonException ex) {
            return json;
        }
    }

    private OffsetDateTime parseTime(String value, boolean endExclusive) {
        String text = trimToNull(value);
        if (text == null) {
            return null;
        }
        try {
            if (text.length() <= 10) {
                LocalDate date = LocalDate.parse(text);
                return (endExclusive ? date.plusDays(1) : date)
                        .atStartOfDay(DEFAULT_ZONE)
                        .toOffsetDateTime();
            }
            try {
                return OffsetDateTime.parse(text);
            } catch (DateTimeParseException ignored) {
                return parseLocalDateTime(text);
            }
        } catch (DateTimeParseException ex) {
            throw new BizException("ADMIN_EXPORT_TASK_QUERY_TIME_INVALID", "导出任务时间筛选不合法");
        }
    }

    private OffsetDateTime parseLocalDateTime(String text) {
        try {
            return LocalDateTime.parse(text, API_TIME_FORMATTER)
                    .atZone(DEFAULT_ZONE)
                    .toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            return LocalDateTime.parse(text, API_TIME_MINUTE_FORMATTER)
                    .atZone(DEFAULT_ZONE)
                    .toOffsetDateTime();
        }
    }

    private PageWindow window(int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(safePage, safeSize, (safePage - 1) * safeSize);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(DEFAULT_ZONE);
    }

    private String formatTime(OffsetDateTime time) {
        if (time == null) {
            return null;
        }
        return API_TIME_FORMATTER.format(time.atZoneSameInstant(DEFAULT_ZONE));
    }

    private String lower(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    private String normalizeBizDomain(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        String key = normalized.replace("-", "").replace("_", "").toLowerCase(Locale.ROOT);
        return switch (key) {
            case "member", "membercenter" -> "member";
            case "marketing" -> "marketing";
            case "coupon", "marketingcoupon" -> "coupon";
            case "thirdpartycoupon" -> "thirdPartyCoupon";
            default -> normalized;
        };
    }

    private String derivedStatus(ExportTaskRow row) {
        if ("finished".equals(row.status()) && row.expiresAt() != null && row.expiresAt().isBefore(now())) {
            return "expired";
        }
        return row.status();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String valueOrDefault(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private record PageWindow(int page, int limit, int offset) {
    }
}
