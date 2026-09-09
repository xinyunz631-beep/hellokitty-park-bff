package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.AdminExportCenterMapper;
import com.example.hellokitty.adminconfig.mapper.AdminExportCenterMapper.ExportTaskRow;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage.StoredExport;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.UUID;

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

    private final AdminExportFileStorage exportFileStorage;

    private final ObjectMapper objectMapper;

    public AdminExportCenterRepository(
            AdminExportCenterMapper adminExportCenterMapper,
            AdminExportFileStorage exportFileStorage,
            ObjectMapper objectMapper
    ) {
        this.adminExportCenterMapper = adminExportCenterMapper;
        this.exportFileStorage = exportFileStorage;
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

    public Map<String, Object> detail(String taskId) {
        return taskMap(requireTask(taskId));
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

    public ExportFileDownload file(String taskId) {
        ExportTaskRow row = requireTask(taskId);
        if (!"admin-export-center".equals(row.sourceModule())) {
            throw new BizException("ADMIN_EXPORT_TASK_FILE_ENDPOINT_UNSUPPORTED", "该导出任务请使用业务域文件下载地址");
        }
        if (!StringUtils.hasText(row.filePath())) {
            throw new BizException("ADMIN_EXPORT_TASK_FILE_NOT_READY", "导出文件尚未生成");
        }
        Path path = Path.of(row.filePath());
        if (!Files.isRegularFile(path)) {
            throw new BizException("ADMIN_EXPORT_TASK_FILE_MISSING", "导出文件不存在，请重新导出");
        }
        try {
            String contentType = "xlsx".equalsIgnoreCase(row.exportFormat())
                    ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    : "text/csv;charset=UTF-8";
            return new ExportFileDownload(row.fileName(), contentType, Files.readAllBytes(path));
        } catch (IOException exception) {
            throw new BizException("ADMIN_EXPORT_TASK_FILE_READ_FAILED", "读取导出文件失败");
        }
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

    public Map<String, Object> createGenericTask(GenericExportTask task) {
        OffsetDateTime now = now();
        String taskId = "EXP-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        String exportFormat = normalizeExportFormat(task.exportFormat());
        String taskName = valueOrDefault(task.taskName(),
                exportObjectTitle(task.exportObject()) + "导出-" + now.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        String fileName = exportFilePrefix(taskName, taskId) + "." + exportFormat;
        adminExportCenterMapper.insertGenericTask(
                taskId,
                taskName,
                task.bizDomain(),
                "admin-export-center",
                task.exportObject(),
                exportFormat,
                "queued",
                task.totalCount(),
                fileName,
                task.operatorName(),
                null,
                null,
                null,
                writeJson(task.filtersSnapshot(), Map.of()),
                writeJson(task.columnsSnapshot(), List.of()),
                now
        );
        return taskMap(requireTask(taskId));
    }

    public void startGenericTask(String taskId, String operatorName) {
        adminExportCenterMapper.startGenericTask(taskId, operatorName, now());
    }

    public void finishGenericTask(
            String taskId,
            String taskName,
            String exportFormat,
            String exportObject,
            Object columnsSnapshot,
            long totalCount,
            List<Map<String, Object>> rows,
            String operatorName
    ) {
        OffsetDateTime finishedAt = now();
        StoredExport exportFile = writeExportFile(taskId, taskName, exportFormat, exportObject, columnsSnapshot, rows);
        adminExportCenterMapper.completeGenericTask(
                taskId,
                "finished",
                totalCount,
                exportFile.downloadUrl(),
                exportFile.filePath(),
                exportFile.fileSizeBytes(),
                null,
                operatorName,
                finishedAt,
                finishedAt.plusDays(7)
        );
    }

    public void failGenericTask(String taskId, String operatorName, RuntimeException exception) {
        OffsetDateTime failedAt = now();
        adminExportCenterMapper.completeGenericTask(
                taskId,
                "failed",
                null,
                null,
                null,
                null,
                valueOrDefault(exception.getMessage(), exception.getClass().getSimpleName()),
                operatorName,
                failedAt,
                failedAt.plusDays(1)
        );
    }

    public Map<String, Object> options(String bizDomain, String exportObject) {
        String domainFilter = trimToNull(bizDomain);
        String objectFilter = trimToNull(exportObject);
        List<Map<String, Object>> objects = exportObjects().stream()
                .filter(item -> domainFilter == null || domainFilter.equals(item.get("bizDomain")))
                .filter(item -> objectFilter == null || objectFilter.equals(item.get("exportObject")))
                .filter(item -> objectFilter != null || Boolean.TRUE.equals(item.get("downloadCenterVisible")))
                .toList();
        List<Map<String, Object>> columns = objects.stream()
                .findFirst()
                .map(item -> columns(String.valueOf(item.get("exportObject"))))
                .orElseGet(List::of);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("domains", visibleDomains(objects));
        data.put("objects", objects);
        data.put("columns", columns);
        data.put("presets", List.of(Map.of(
                "presetCode", "default",
                "presetName", "默认字段",
                "columns", columns.stream()
                        .filter(column -> Boolean.TRUE.equals(column.get("defaultSelected")))
                        .map(column -> column.get("key"))
                        .toList()
        )));
        data.put("formats", List.of("xlsx", "csv"));
        data.put("expiresInDays", 7);
        return data;
    }

    public Map<String, Object> estimate(ExportEstimate estimate) {
        String exportObject = trimToNull(estimate.exportObject());
        List<Map<String, Object>> columns = columns(exportObject);
        List<String> sensitiveColumns = columns.stream()
                .filter(column -> Boolean.TRUE.equals(column.get("sensitive")))
                .map(column -> String.valueOf(column.get("key")))
                .toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("estimatedCount", Math.max(0, estimate.estimatedCount()));
        data.put("largeTask", estimate.estimatedCount() > 10_000);
        List<String> warnings = new ArrayList<>();
        if (estimate.estimatedCount() > 50_000) {
            warnings.add("预计数据量超过 100000 行，本次只会导出前 100000 行");
        }
        if (!sensitiveColumns.isEmpty()) {
            warnings.add("包含敏感字段，请确认当前账号具备导出授权");
        }
        if (Set.of("orderDetail", "orderFinance", "ticketVerification", "operationAudit", "loginLog")
                .contains(exportObject) && !estimate.hasTimeRange()) {
            warnings.add("该导出对象建议选择时间范围");
        }
        data.put("warnings", warnings);
        data.put("sensitiveColumns", sensitiveColumns);
        data.put("allowedColumns", columns.stream().map(column -> column.get("key")).toList());
        return data;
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
        String status = derivedStatus(row);
        data.put("status", status);
        data.put("totalCount", row.totalCount());
        long processedCount = exportProcessedCount(status, row.processedCount(), row.totalCount());
        int progress = exportProgress(status, processedCount, row.totalCount());
        data.put("processedCount", processedCount);
        data.put("progress", progress);
        data.put("progressPercent", progress);
        data.put("fileName", row.fileName());
        data.put("operatorName", row.operatorName());
        data.put("downloadUrl", row.downloadUrl());
        data.put("fileSizeBytes", row.fileSizeBytes());
        data.put("fileSize", row.fileSizeBytes());
        data.put("failureReason", row.failureReason());
        data.put("filtersSummary", filtersSummary(row.filtersSnapshot()));
        data.put("filtersSnapshot", readSnapshot(row.filtersSnapshot(), Map.of()));
        data.put("columnsSnapshot", readSnapshot(row.columnsSnapshot(), List.of()));
        data.put("startedAt", formatTime(row.startedAt()));
        data.put("finishedAt", formatTime(row.finishedAt()));
        data.put("expiresAt", formatTime(row.expiresAt()));
        data.put("createdAt", formatTime(row.createdAt()));
        data.put("updatedAt", formatTime(row.updatedAt()));
        return data;
    }

    private StoredExport writeExportFile(
            String taskId,
            String taskName,
            String exportFormat,
            String exportObject,
            Object columnsSnapshot,
            List<Map<String, Object>> rows
    ) {
        try {
            List<ExportColumn> columns = exportColumns(exportObject, columnsSnapshot);
            byte[] content = "xlsx".equals(exportFormat) ? xlsxBytes(taskName, columns, rows) : csvBytes(columns, rows);
            return exportFileStorage.write("admin-export-center", exportFilePrefix(taskName, taskId), exportFormat, content);
        } catch (IOException exception) {
            throw new BizException("ADMIN_EXPORT_TASK_FILE_WRITE_FAILED", "生成导出文件失败");
        }
    }

    private String exportFilePrefix(String taskName, String taskId) {
        return valueOrDefault(taskName, "通用导出") + "-" + taskId;
    }

    private byte[] csvBytes(List<ExportColumn> columns, List<Map<String, Object>> rows) {
        StringBuilder builder = new StringBuilder();
        builder.append('\uFEFF');
        builder.append(String.join(",", columns.stream().map(column -> escapeCsv(column.title())).toList())).append('\n');
        for (Map<String, Object> row : rows) {
            builder.append(String.join(",", columns.stream()
                    .map(column -> escapeCsv(exportValue(row, column)))
                    .toList())).append('\n');
        }
        return builder.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] xlsxBytes(String taskName, List<ExportColumn> columns, List<Map<String, Object>> rows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(safeSheetName(taskName));
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < columns.size(); i++) {
                headerRow.createCell(i).setCellValue(columns.get(i).title());
            }
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Row sheetRow = sheet.createRow(rowIndex + 1);
                Map<String, Object> row = rows.get(rowIndex);
                for (int columnIndex = 0; columnIndex < columns.size(); columnIndex++) {
                    sheetRow.createCell(columnIndex).setCellValue(exportValue(row, columns.get(columnIndex)));
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private List<ExportColumn> exportColumns(String exportObject, Object columnsSnapshot) {
        List<Map<String, Object>> options = columns(exportObject);
        Map<String, String> titles = new LinkedHashMap<>();
        for (Map<String, Object> option : options) {
            String key = firstText(option.get("key"));
            if (StringUtils.hasText(key)) {
                titles.put(key.trim(), valueOrDefault(firstText(option.get("title"), option.get("label")), key.trim()));
            }
        }
        List<ExportColumn> selected = selectedColumns(columnsSnapshot, titles);
        if (!selected.isEmpty()) {
            return selected;
        }
        List<ExportColumn> defaults = options.stream()
                .map(column -> new ExportColumn(
                        String.valueOf(column.get("key")),
                        valueOrDefault(firstText(column.get("title"), column.get("label")), String.valueOf(column.get("key")))
                ))
                .toList();
        return defaults.isEmpty() ? List.of(new ExportColumn("empty", "空数据")) : defaults;
    }

    private List<ExportColumn> selectedColumns(Object columnsSnapshot, Map<String, String> titleMap) {
        if (!(columnsSnapshot instanceof List<?> values)) {
            return List.of();
        }
        List<ExportColumn> columns = new ArrayList<>();
        for (Object value : values) {
            if (value instanceof Map<?, ?> map) {
                String key = firstText(map.get("key"), map.get("dataIndex"), map.get("value"));
                if (StringUtils.hasText(key)) {
                    String normalizedKey = key.trim();
                    columns.add(new ExportColumn(
                            normalizedKey,
                            valueOrDefault(firstText(map.get("title"), map.get("label"), map.get("text"), titleMap.get(normalizedKey)), normalizedKey)
                    ));
                }
                continue;
            }
            if (value != null && StringUtils.hasText(String.valueOf(value))) {
                String key = String.valueOf(value).trim();
                columns.add(new ExportColumn(key, valueOrDefault(titleMap.get(key), key)));
            }
        }
        return columns;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value != null && StringUtils.hasText(String.valueOf(value))) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    private String exportValue(Map<String, Object> row, ExportColumn column) {
        Object displayValue = row.get(column.key() + "Display");
        if (displayValue != null) {
            return exportValue(displayValue);
        }
        Object rawValue = row.get(column.key());
        if (rawValue instanceof String textValue) {
            return AdminDisplayLabels.displayForField(column.key(), textValue);
        }
        return exportValue(rawValue);
    }

    private String exportValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Boolean bool) {
            return bool ? "是" : "否";
        }
        if (value instanceof List<?> || value instanceof Map<?, ?>) {
            return writeJson(value, value instanceof List<?> ? List.of() : Map.of());
        }
        return String.valueOf(value);
    }

    private String escapeCsv(String value) {
        String normalized = value == null ? "" : value;
        if (normalized.contains(",") || normalized.contains("\"") || normalized.contains("\n") || normalized.contains("\r")) {
            return "\"" + normalized.replace("\"", "\"\"") + "\"";
        }
        return normalized;
    }

    private String writeJson(Object value, Object fallback) {
        try {
            return objectMapper.writeValueAsString(value == null ? fallback : value);
        } catch (JacksonException exception) {
            return fallback instanceof List<?> ? "[]" : "{}";
        }
    }

    private Object readSnapshot(String json, Object fallback) {
        if (!StringUtils.hasText(json)) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (JacksonException exception) {
            return fallback;
        }
    }

    private String safeSheetName(String value) {
        String normalized = valueOrDefault(value, "export").replaceAll("[\\\\/?*\\[\\]:]", "-");
        if (normalized.length() > 31) {
            return normalized.substring(0, 31);
        }
        return normalized;
    }

    private String normalizeExportFormat(String value) {
        String normalized = lower(valueOrDefault(trimToNull(value), "xlsx"));
        if (!Set.of("xlsx", "csv").contains(normalized)) {
            throw new BizException("ADMIN_EXPORT_TASK_FORMAT_INVALID", "导出格式不合法");
        }
        return normalized;
    }

    private List<Map<String, Object>> exportDomains() {
        return List.of(
                option("member", "会员"),
                option("coupon", "营销券"),
                option("thirdPartyCoupon", "三方券"),
                option("order", "订单"),
                option("ticket", "票务"),
                option("mall", "商城"),
                option("hotel", "酒店"),
                option("audit", "审计")
        );
    }

    private List<Map<String, Object>> exportObjects() {
        return List.of(
                exportObject("member", "memberProfile", "会员档案", true),
                exportObject("member", "memberAddress", "会员地址", true),
                exportObject("member", "memberCode", "会员码", true),
                exportObject("member", "memberChange", "会员变更记录", true),
                exportObject("member", "memberBlacklist", "会员黑名单", true),
                exportObject("member", "memberAsset", "会员资产", true),
                exportObject("coupon", "couponInstance", "优惠券实例", true),
                exportObject("coupon", "couponCode", "券码清单", true),
                exportObject("coupon", "issueFailure", "发券失败行", true),
                exportObject("thirdPartyCoupon", "thirdPartyUploadFailure", "三方券上传失败", true),
                exportObject("thirdPartyCoupon", "thirdPartyCouponCode", "三方券码清单", true),
                exportObject("order", "orderDetail", "订单明细", false),
                exportObject("order", "orderFinance", "订单对账", false),
                exportObject("ticket", "ticketProduct", "票务商品", true),
                exportObject("ticket", "ticketInventory", "票务库存", true),
                exportObject("ticket", "ticketInstance", "票码实例", true),
                exportObject("ticket", "ticketVerification", "票务核销", true),
                exportObject("ticket", "ticketAudit", "票务审核", true),
                exportObject("mall", "mallProduct", "商城商品", true),
                exportObject("mall", "mallInventory", "商城库存", true),
                exportObject("hotel", "hotelProfile", "酒店资料", true),
                exportObject("hotel", "hotelRoomInventory", "酒店房态库存", true),
                exportObject("audit", "operationAudit", "操作审计日志", true),
                exportObject("audit", "loginLog", "登录日志", true)
        );
    }

    private List<Map<String, Object>> columns(String exportObject) {
        return switch (valueOrDefault(exportObject, "")) {
            case "orderDetail" -> List.of(
                    column("orderNo", "订单号", false, true),
                    column("businessType", "业态", false, true),
                    column("frontendOrderStatus", "订单状态", false, true),
                    column("paymentStatus", "支付状态", false, true),
                    column("contactName", "联系人", true, true),
                    column("contactPhone", "联系电话", true, true),
                    column("payableAmountCent", "应付金额", false, true),
                    column("paidAt", "支付时间", false, true),
                    column("createdAt", "创建时间", false, true)
            );
            case "orderFinance" -> List.of(
                    column("orderNo", "订单号", false, true),
                    column("businessType", "业态", false, true),
                    column("paymentTradeNo", "支付流水号", true, true),
                    column("refundTradeNo", "退款流水号", true, true),
                    column("paidAmountCent", "支付金额", false, true),
                    column("refundAmountCent", "退款金额", false, true),
                    column("netAmountCent", "净收款", false, true),
                    column("reconciliationStatus", "对账状态", false, true)
            );
            case "couponCode" -> List.of(
                    column("exchangeCode", "小程序兑换码", false, true),
                    column("couponNo", "内部券码号", false, true),
                    column("legacyExchangeCode", "历史兑换码", false, true),
                    column("externalCouponNo", "三方券码", false, true),
                    column("couponPassword", "券密", true, false),
                    column("couponTemplateId", "券模板编号", false, true),
                    column("couponTemplateName", "券模板名称", false, true),
                    column("couponType", "券类型", false, true),
                    column("batchId", "批次编号", false, true),
                    column("batchTitle", "批次名称", false, true),
                    column("codeType", "券码类型", false, true),
                    column("codeStatus", "券码状态", false, true),
                    column("exchangeStatus", "小程序兑换状态", false, true),
                    column("memberNo", "分配会员编号", false, false),
                    column("memberName", "分配会员姓名", true, false),
                    column("memberPhone", "分配会员手机号", true, false),
                    column("exchangeMemberNo", "兑换会员编号", false, true),
                    column("exchangeMemberName", "兑换会员姓名", true, true),
                    column("exchangeMemberPhone", "兑换会员手机号", true, true),
                    column("exchangeUsedAt", "兑换时间", false, true),
                    column("issuedCouponNo", "发放券实例", false, true),
                    column("issuedCouponNos", "发放券实例列表", false, false),
                    column("issueSource", "来源", false, false),
                    column("issueSceneName", "来源场景", false, false),
                    column("activityId", "活动编号", false, false),
                    column("issueTaskId", "发券任务编号", false, false),
                    column("importBatchNo", "导入批次号", false, false),
                    column("providerName", "三方渠道", false, false),
                    column("externalBatchNo", "外部批次号", false, false),
                    column("expiredAt", "到期时间", false, false),
                    column("orderNo", "订单号", false, false),
                    column("storeName", "门店", false, false),
                    column("syncStatus", "同步状态", false, false),
                    column("riskTags", "风险标签", false, false)
            );
            case "memberProfile", "memberAddress", "memberCode", "memberAsset" -> List.of(
                    column("memberNo", "会员编号", false, true),
                    column("memberName", "会员名称", true, true),
                    column("phone", "手机号", true, true),
                    column("levelName", "等级", false, true),
                    column("status", "状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "ticketProduct" -> List.of(
                    column("productId", "商品 ID", false, true),
                    column("title", "商品名称", false, true),
                    column("productType", "商品类型", false, true),
                    column("publishStatus", "发布状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "ticketInventory" -> List.of(
                    column("productId", "商品 ID", false, true),
                    column("skuId", "SKU", false, true),
                    column("date", "库存日期", false, true),
                    column("totalStock", "总库存", false, true),
                    column("soldStock", "已售", false, true),
                    column("lockedStock", "锁定", false, true),
                    column("availableStock", "可售库存", false, true),
                    column("safetyStock", "安全库存", false, true),
                    column("publishStatus", "发布状态", false, true),
                    column("saleStatus", "售卖状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "ticketInstance" -> List.of(
                    column("ticketNo", "票码", true, true),
                    column("orderNo", "订单号", false, true),
                    column("productName", "门票商品", false, true),
                    column("skuName", "票种", false, true),
                    column("memberNo", "会员编号", false, true),
                    column("holderMobileMasked", "持票人手机号", true, true),
                    column("statusDisplay", "票码状态", false, true),
                    column("refundStatus", "退款状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "ticketVerification" -> List.of(
                    column("verificationNo", "核销流水号", false, true),
                    column("ticketNo", "票码", true, true),
                    column("productName", "门票商品", false, true),
                    column("verifyPoint", "核销点位", false, true),
                    column("statusDisplay", "核销状态", false, true),
                    column("operatedAt", "核销时间", false, true)
            );
            case "ticketAudit" -> List.of(
                    column("auditNo", "审核编号", false, true),
                    column("productId", "商品 ID", false, true),
                    column("productName", "商品名称", false, true),
                    column("auditStatus", "审核状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "mallProduct" -> List.of(
                    column("productCode", "商品编码", false, true),
                    column("title", "商品名称", false, true),
                    column("productType", "商品类型", false, true),
                    column("saleStatus", "售卖状态", false, true),
                    column("publishStatus", "发布状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "mallInventory" -> List.of(
                    column("spuId", "商品 ID", false, true),
                    column("productTitle", "商品名称", false, true),
                    column("skuId", "SKU ID", false, true),
                    column("skuText", "SKU 名称", false, true),
                    column("stock", "库存", false, true),
                    column("totalStock", "总库存", false, true),
                    column("soldStock", "已售", false, true),
                    column("lockedStock", "锁定", false, true),
                    column("saleStatus", "售卖状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "hotelProfile", "hotelRoomInventory" -> List.of(
                    column("hotelId", "酒店 ID", false, true),
                    column("hotelName", "酒店名称", false, true),
                    column("roomTypeId", "房型 ID", false, true),
                    column("saleStatus", "售卖状态", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
            case "operationAudit", "loginLog" -> List.of(
                    column("operatorAccountNo", "账号编号", false, true),
                    column("displayName", "操作人", true, true),
                    column("action", "操作", false, true),
                    column("success", "是否成功", false, true),
                    column("clientIp", "客户端 IP", true, true),
                    column("createdAt", "创建时间", false, true)
            );
            default -> List.of(
                    column("id", "ID", false, true),
                    column("name", "名称", false, true),
                    column("status", "状态", false, true),
                    column("createdAt", "创建时间", false, true),
                    column("updatedAt", "更新时间", false, true)
            );
        };
    }

    private Map<String, Object> option(String value, String label) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", value);
        item.put("label", label);
        return item;
    }

    private List<Map<String, Object>> visibleDomains(List<Map<String, Object>> objects) {
        Set<String> visibleDomainCodes = objects.stream()
                .map(item -> String.valueOf(item.get("bizDomain")))
                .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
        return exportDomains().stream()
                .filter(domain -> visibleDomainCodes.contains(String.valueOf(domain.get("value"))))
                .toList();
    }

    private Map<String, Object> exportObject(String bizDomain, String exportObject, String label, boolean downloadCenterVisible) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("bizDomain", bizDomain);
        item.put("exportObject", exportObject);
        item.put("label", label);
        item.put("supported", true);
        item.put("downloadCenterVisible", downloadCenterVisible);
        return item;
    }

    private Map<String, Object> column(String key, String title, boolean sensitive, boolean defaultSelected) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("title", title);
        item.put("sensitive", sensitive);
        item.put("defaultSelected", defaultSelected);
        return item;
    }

    private String exportObjectTitle(String exportObject) {
        return exportObjects().stream()
                .filter(item -> exportObject.equals(item.get("exportObject")))
                .map(item -> String.valueOf(item.get("label")))
                .findFirst()
                .orElse("通用");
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

    private long exportProcessedCount(String status, long processedCount, long totalCount) {
        if ("finished".equals(valueOrDefault(status, "queued"))) {
            return Math.max(totalCount, processedCount);
        }
        return Math.max(0L, Math.min(processedCount, Math.max(totalCount, processedCount)));
    }

    private int exportProgress(String status, long processedCount, long totalCount) {
        return switch (valueOrDefault(status, "queued")) {
            case "finished" -> 100;
            case "processing" -> processingProgress(processedCount, totalCount);
            case "failed", "expired" -> 0;
            default -> 0;
        };
    }

    private int processingProgress(long processedCount, long totalCount) {
        if (totalCount <= 0) {
            return processedCount > 0 ? 99 : 1;
        }
        long clampedProcessed = Math.max(0L, Math.min(processedCount, totalCount));
        if (clampedProcessed >= totalCount) {
            return 99;
        }
        return Math.max(1, (int) Math.floor((double) clampedProcessed * 100 / totalCount));
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String valueOrDefault(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private record PageWindow(int page, int limit, int offset) {
    }

    private record ExportColumn(String key, String title) {
    }

    public record GenericExportTask(
            String taskName,
            String bizDomain,
            String exportObject,
            String exportFormat,
            String operatorName,
            Map<String, Object> filtersSnapshot,
            Object columnsSnapshot,
            long totalCount
    ) {
    }

    public record ExportEstimate(
            String exportObject,
            long estimatedCount,
            boolean hasTimeRange
    ) {
    }

    public record ExportFileDownload(String fileName, String contentType, byte[] content) {
    }
}
