package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.AdminFileUploadResponse;
import com.example.hellokitty.adminconfig.dto.marketing.ThirdPartyCouponRecords;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.BatchRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.CodeRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.ExportTaskRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.StatisticsRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.TemplateRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.UploadRecordRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage.StoredExport;
import com.example.hellokitty.adminconfig.storage.AdminFileStorageService;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台三方券库存仓库。
 */
@Repository
public class ThirdPartyCouponAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyCouponAdminRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter API_MINUTE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final int DEFAULT_PAGE_SIZE = 20;

    private static final int MAX_PAGE_SIZE = 200;

    private static final int MAX_EXPORT_SIZE = 50_000;

    private static final Set<String> TEMPLATE_STATUSES = Set.of("draft", "enabled", "disabled", "archived");

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final Set<String> BATCH_STATUSES = Set.of("draft", "active", "paused", "closed", "voided", "archived");

    private static final Set<String> UPLOAD_STATUSES = Set.of("pending", "processing", "completed", "partialFailed", "failed");

    private static final Set<String> CODE_STATUSES = Set.of("available", "locked", "used", "voided", "expired", "failed");

    private static final DataFormatter EXCEL_DATA_FORMATTER = new DataFormatter(Locale.SIMPLIFIED_CHINESE);

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Object>> LIST_TYPE = new TypeReference<>() {
    };

    private final ThirdPartyCouponAdminMapper mapper;

    private final ObjectMapper objectMapper;

    private final AdminFileStorageService fileStorageService;

    private final AdminExportTaskDispatcher exportTaskDispatcher;

    private final AdminExportFileStorage exportStorage;

    public ThirdPartyCouponAdminRepository(
            ThirdPartyCouponAdminMapper mapper,
            ObjectMapper objectMapper,
            AdminFileStorageService fileStorageService,
            AdminExportTaskDispatcher exportTaskDispatcher,
            AdminExportFileStorage exportStorage
    ) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        this.fileStorageService = fileStorageService;
        this.exportTaskDispatcher = exportTaskDispatcher;
        this.exportStorage = exportStorage;
    }

    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> templates(Map<String, String> query) {
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String keyword = trimToNull(safeQuery.get("keyword"));
        String providerCode = trimToNull(safeQuery.get("providerCode"));
        String templateStatus = normalizeOptionalTemplateStatus(firstNonBlank(safeQuery.get("templateStatus"), safeQuery.get("status")));
        String publishStatus = normalizeOptionalPublishStatus(safeQuery.get("publishStatus"));
        try {
            long total = mapper.countTemplates(keyword, providerCode, templateStatus, publishStatus);
            List<ThirdPartyCouponRecords.ThirdPartyCouponRecord> list = mapper.findTemplates(
                            keyword,
                            providerCode,
                            templateStatus,
                            publishStatus,
                            window.limit(),
                            window.offset()
                    )
                    .stream()
                    .map(this::toTemplateRecord)
                    .toList();
            return new PageResult<>(total, list, window.page(), window.limit());
        } catch (DataAccessException exception) {
            log.warn("admin.third-party-coupon.templates.empty-fallback page={} pageSize={} message={}",
                    window.page(), window.limit(), exception.getMessage());
            return new PageResult<>(0, List.of(), window.page(), window.limit());
        }
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord template(String thirdPartyCouponId) {
        return toTemplateRecord(resolveTemplate(thirdPartyCouponId));
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord createTemplate(Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String requestedThirdPartyCouponId = firstNonBlank(
                text(payload.get("thirdPartyCouponId")),
                text(payload.get("couponId")),
                text(payload.get("templateId"))
        );
        String thirdPartyCouponId = normalizeBusinessNoOrGenerate(requestedThirdPartyCouponId, "thirdPartyCouponId");
        payload.put("thirdPartyCouponId", thirdPartyCouponId);
        payload.putIfAbsent("createdAt", formatTime(now));
        applyTemplateDefaults(payload, now);
        int affected = mapper.insertTemplate(
                thirdPartyCouponId,
                requiredText(firstNonBlank(text(payload.get("couponName")), text(payload.get("title")), text(payload.get("name"))), "couponName"),
                defaultText(text(payload.get("providerCode")), ""),
                defaultText(text(payload.get("providerName")), ""),
                defaultText(text(payload.get("couponType")), "exchange"),
                normalizeTemplateStatus(text(payload.get("templateStatus"))),
                normalizePublishStatus(text(payload.get("publishStatus"))),
                nonNegativeLong(payload.get("faceValueCent")),
                nonNegativeLong(payload.get("salePriceCent")),
                parseApiTime(text(payload.get("validStartAt"))),
                parseApiTime(firstNonBlank(text(payload.get("validEndAt")), text(payload.get("expiredAt")))),
                writeJson(payload),
                normalizeOperator(text(payload.get("operator"))),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_SAVE_FAILED", "保存三方券模板失败");
        }
        return template(thirdPartyCouponId);
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord updateTemplate(String thirdPartyCouponId, Map<String, Object> request) {
        TemplateRow row = resolveTemplate(thirdPartyCouponId);
        Map<String, Object> payload = readMap(row.payload());
        payload.putAll(mutable(request));
        payload.put("thirdPartyCouponId", row.thirdPartyCouponId());
        applyTemplateDefaults(payload, OffsetDateTime.now(DEFAULT_ZONE));
        return saveTemplate(row.thirdPartyCouponId(), payload);
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord operateTemplate(String thirdPartyCouponId, Map<String, Object> request) {
        TemplateRow row = resolveTemplate(thirdPartyCouponId);
        Map<String, Object> payload = readMap(row.payload());
        Map<String, Object> operationPayload = mutable(request);
        payload.putAll(operationPayload);
        String operation = normalizeOperation(operationPayload);
        String nextStatus = templateStatusForOperation(operation, text(operationPayload.get("templateStatus")));
        payload.put("templateStatus", nextStatus);
        payload.put("operation", operation);
        appendOperation(payload, operation, text(operationPayload.get("remark")));
        return saveTemplate(row.thirdPartyCouponId(), payload);
    }

    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> batches(String thirdPartyCouponId, Map<String, String> query) {
        resolveTemplate(thirdPartyCouponId);
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String keyword = trimToNull(safeQuery.get("keyword"));
        String batchStatus = normalizeOptionalBatchStatus(firstNonBlank(safeQuery.get("batchStatus"), safeQuery.get("status")));
        String uploadStatus = normalizeOptionalUploadStatus(safeQuery.get("uploadStatus"));
        long total = mapper.countBatches(thirdPartyCouponId, keyword, batchStatus, uploadStatus);
        List<ThirdPartyCouponRecords.ThirdPartyCouponRecord> list = mapper.findBatches(
                        thirdPartyCouponId,
                        keyword,
                        batchStatus,
                        uploadStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toBatchRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord createBatch(String thirdPartyCouponId, Map<String, Object> request) {
        TemplateRow template = resolveTemplate(thirdPartyCouponId);
        Map<String, Object> payload = sanitizeCreateBatchPayload(mutable(request));
        return createBatchInternal(
                template,
                payload,
                List.of(),
                defaultText(firstNonBlank(text(payload.get("batchName")), text(payload.get("title")), text(payload.get("importBatchName"))), ""),
                defaultText(firstNonBlank(text(payload.get("providerBatchNo")), text(payload.get("externalBatchNo"))), ""),
                null,
                null,
                null
        );
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord createBatchByUpload(
            String thirdPartyCouponId,
            Map<String, String> request,
            MultipartFile file
    ) {
        TemplateRow template = resolveTemplate(thirdPartyCouponId);
        Map<String, Object> payload = sanitizeCreateBatchPayload(stringObjectMap(request == null ? Map.of() : request));
        payload.put("createMode", "upload");
        AdminFileUploadResponse storedFile = fileStorageService.uploadImportFile(file);
        List<Object> uploadRows = parseWorkbookRows(file);
        payload.put("uploadRows", uploadRows);
        payload.put("fileId", storedFile.objectKey());
        payload.put("fileName", storedFile.originalName());
        payload.put("importFileName", storedFile.originalName());
        payload.put("storedFileName", storedFile.fileName());
        payload.put("fileUrl", storedFile.url());
        payload.put("fileHash", storedFile.sha256());
        payload.put("contentType", storedFile.contentType());
        payload.put("fileSize", storedFile.size());
        return createBatchInternal(
                template,
                payload,
                uploadRows,
                requiredText(firstNonBlank(text(payload.get("batchName")), text(payload.get("title")), text(payload.get("importBatchName"))), "batchName"),
                defaultText(firstNonBlank(text(payload.get("providerBatchNo")), text(payload.get("externalBatchNo"))), ""),
                storedFile.originalName(),
                storedFile.objectKey(),
                storedFile.url()
        );
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord createBatchInternal(
            TemplateRow template,
            Map<String, Object> payload,
            List<Object> rows,
            String batchName,
            String providerBatchNo,
            String importFileName,
            String fileId,
            String fileUrl
    ) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String normalizedBatchName = requiredText(batchName, "batchName");
        String batchId = "tpcb_" + UUID.randomUUID().toString().replace("-", "");
        String uploadRecordId = "tpcu_" + UUID.randomUUID().toString().replace("-", "");
        String operator = normalizeOperator(text(payload.get("operator")));
        payload.put("batchId", batchId);
        payload.put("id", batchId);
        payload.put("importBatchNo", batchId);
        payload.put("thirdPartyCouponId", template.thirdPartyCouponId());
        payload.put("uploadRecordId", uploadRecordId);
        payload.put("importTaskId", uploadRecordId);
        payload.put("traceId", batchId);
        payload.putIfAbsent("createdAt", formatTime(now));
        payload.put("batchStatus", "draft");
        payload.put("uploadStatus", "processing");
        payload.put("taskStatus", "processing");
        payload.put("parseStatus", "processing");
        payload.put("codeInventoryUrl", "/api/admin-config/marketing/third-party-coupon-batches/" + batchId + "/codes");
        payload.put("nextActions", List.of("查看批次台账", "查看券码库存", "导出失败明细"));
        payload.put("fileId", fileId);
        payload.put("fileUrl", fileUrl);
        payload.put("fileName", importFileName);
        payload.put("importFileName", importFileName);
        if (!rows.isEmpty()) {
            payload.put("uploadRows", rows);
        }

        int affected = mapper.insertBatch(
                batchId,
                template.thirdPartyCouponId(),
                normalizedBatchName,
                defaultText(providerBatchNo, ""),
                defaultText(importFileName, ""),
                "draft",
                "processing",
                writeJson(payload),
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_BATCH_SAVE_FAILED", "保存三方券批次失败");
        }

        ImportResult result = importCodes(batchId, template.thirdPartyCouponId(), payload, operator, now);
        String uploadStatus = uploadStatus(result);
        String batchStatus = result.successCount() > 0 ? "active" : "draft";
        StoredExport failedRowsExport = result.failures().isEmpty()
                ? null
                : exportStorage.writeCsv(
                "third-party-coupon-exports",
                "third-party-coupon-upload-failures-" + uploadRecordId,
                failureCsv(new ArrayList<>(result.failures()))
        );
        payload.put("batchStatus", batchStatus);
        payload.put("uploadStatus", uploadStatus);
        payload.put("taskStatus", uploadStatus);
        payload.put("parseStatus", uploadStatus);
        payload.put("totalCount", result.totalCount());
        payload.put("importTotal", result.totalCount());
        payload.put("successCount", result.successCount());
        payload.put("failCount", result.failCount());
        payload.put("failedCount", result.failCount());
        payload.put("duplicateCount", result.duplicateCount());
        payload.put("skippedCount", result.skippedCount());
        payload.put("failureRows", result.failures());
        payload.put("failedFileId", failedRowsExport == null ? null : failedRowsExport.objectKey());
        payload.put("failedDownloadUrl", failedRowsExport == null ? null : failedRowsExport.downloadUrl());
        payload.put("failedFileSizeBytes", failedRowsExport == null ? null : failedRowsExport.fileSizeBytes());
        payload.put("failedFileSize", failedRowsExport == null ? null : failedRowsExport.fileSizeBytes());
        payload.put("finishedAt", formatTime(now));
        payload.put("operationRecords", List.of(operationRecord("import", "三方券码导入完成", now, operator)));
        mapper.updateBatchImportResult(
                batchId,
                batchStatus,
                uploadStatus,
                result.totalCount(),
                result.successCount(),
                result.failCount(),
                writeJson(payload),
                operator,
                now
        );
        mapper.insertUploadRecord(
                uploadRecordId,
                batchId,
                defaultText(importFileName, ""),
                fileUrl,
                uploadStatus,
                result.totalCount(),
                result.successCount(),
                result.failCount(),
                writeJson(result.failures()),
                writeJson(payload),
                operator,
                now
        );
        return toBatchRecord(resolveBatch(batchId));
    }

    private List<Object> parseWorkbookRows(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(inputStream)) {
            if (workbook.getNumberOfSheets() <= 0) {
                throw new BizException("ADMIN_THIRD_PARTY_COUPON_UPLOAD_FILE_INVALID", "三方券上传文件缺少工作表");
            }
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new BizException("ADMIN_THIRD_PARTY_COUPON_UPLOAD_FILE_INVALID", "三方券上传文件缺少工作表");
            }
            List<Object> rows = new ArrayList<>();
            Map<Integer, String> headers = null;
            int expectedRowNo = 0;
            for (int rowIndex = sheet.getFirstRowNum(); rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    continue;
                }
                if (headers == null) {
                    headers = resolveHeaders(row);
                    if (headers.containsValue("couponCode")) {
                        continue;
                    }
                    headers = Map.of();
                }
                expectedRowNo++;
                rows.add(parseWorkbookRow(row, headers, rowIndex + 1, expectedRowNo));
            }
            return rows;
        } catch (IOException exception) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_UPLOAD_FILE_INVALID", "三方券上传文件读取失败");
        }
    }

    private Map<Integer, String> resolveHeaders(Row row) {
        Map<Integer, String> headers = new LinkedHashMap<>();
        short lastCellNum = row.getLastCellNum();
        if (lastCellNum < 0) {
            return headers;
        }
        for (int cellIndex = 0; cellIndex < lastCellNum; cellIndex++) {
            String rawHeader = trimToNull(cellText(row.getCell(cellIndex)));
            if (rawHeader == null) {
                continue;
            }
            headers.put(cellIndex, switch (normalizeHeader(rawHeader)) {
                case "couponcode", "code", "couponno", "券码", "码值", "兑换码" -> "couponCode";
                case "couponpassword", "password", "pass", "券密", "密码" -> "couponPassword";
                case "externalcouponno", "供应商券码", "外部券码" -> "externalCouponNo";
                case "validstartat", "startat", "生效时间", "开始时间" -> "validStartAt";
                case "validendat", "expiredat", "失效时间", "结束时间", "有效期至" -> "validEndAt";
                case "remark", "备注" -> "remark";
                default -> "column" + cellIndex;
            });
        }
        return headers;
    }

    private Map<String, Object> parseWorkbookRow(Row row, Map<Integer, String> headers, int excelRowNo, int expectedRowNo) {
        LinkedHashMap<String, Object> parsed = new LinkedHashMap<>();
        parsed.put("rowNo", expectedRowNo);
        parsed.put("excelRowNo", excelRowNo);
        short lastCellNum = row.getLastCellNum();
        if (lastCellNum < 0) {
            parsed.put("skipImport", true);
            return parsed;
        }
        boolean hasValue = false;
        for (int cellIndex = 0; cellIndex < lastCellNum; cellIndex++) {
            Cell cell = row.getCell(cellIndex);
            String value = trimToNull(cellText(cell));
            if (value == null) {
                continue;
            }
            hasValue = true;
            String key = headers.getOrDefault(cellIndex, positionalColumnKey(cellIndex));
            parsed.put(key, value);
        }
        if (!hasValue) {
            parsed.put("skipImport", true);
        }
        return parsed;
    }

    private String positionalColumnKey(int cellIndex) {
        return switch (cellIndex) {
            case 0 -> "couponCode";
            case 1 -> "couponPassword";
            case 2 -> "externalCouponNo";
            case 3 -> "validStartAt";
            case 4 -> "validEndAt";
            case 5 -> "remark";
            default -> "column" + cellIndex;
        };
    }

    private String normalizeHeader(String rawHeader) {
        return rawHeader.replaceAll("[\\s_\\-:：/()（）]", "").toLowerCase(Locale.ROOT);
    }

    private String cellText(Cell cell) {
        if (cell == null) {
            return null;
        }
        return EXCEL_DATA_FORMATTER.formatCellValue(cell);
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord operateBatch(String batchId, Map<String, Object> request) {
        BatchRow row = resolveBatch(batchId);
        Map<String, Object> payload = readMap(row.payload());
        Map<String, Object> operationPayload = mutable(request);
        payload.putAll(operationPayload);
        String operation = normalizeOperation(operationPayload);
        String nextStatus = batchStatusForOperation(operation, text(operationPayload.get("batchStatus")));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String operator = normalizeOperator(text(payload.get("operator")));
        if ("void".equals(operation)) {
            int voidedCount = mapper.voidAvailableCodesByBatch(row.batchId(), operator, now);
            payload.put("voidedCodeCount", voidedCount);
        }
        payload.put("batchStatus", nextStatus);
        payload.put("operation", operation);
        appendOperation(payload, operation, text(operationPayload.get("remark")));
        int affected = mapper.updateBatchOperation(row.batchId(), nextStatus, writeJson(payload), operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_BATCH_SAVE_FAILED", "保存三方券批次失败");
        }
        return toBatchRecord(resolveBatch(row.batchId()));
    }

    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> uploadRecords(String batchId, Map<String, String> query) {
        resolveBatch(batchId);
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String status = normalizeOptionalUploadStatus(firstNonBlank(safeQuery.get("uploadStatus"), safeQuery.get("status")));
        String keyword = trimToNull(safeQuery.get("keyword"));
        long total = mapper.countUploadRecords(batchId, status, keyword);
        List<ThirdPartyCouponRecords.ThirdPartyCouponRecord> list = mapper.findUploadRecords(
                        batchId,
                        status,
                        keyword,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toUploadRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord exportFailures(String uploadRecordId, Map<String, Object> request) {
        UploadRecordRow row = mapper.findUploadRecordByIdentity(requiredText(uploadRecordId, "uploadRecordId"));
        if (row == null) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_UPLOAD_RECORD_NOT_FOUND", "三方券上传记录不存在");
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String operator = normalizeOperator(text(mutable(request).get("operator")));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("uploadRecordId", row.uploadRecordId());
        filters.put("batchId", row.batchId());
        filters.put("failureCount", row.failCount());
        ThirdPartyCouponRecords.ThirdPartyCouponRecord record = createExportTask(
                "failures",
                row.batchId(),
                row.uploadRecordId(),
                filters,
                List.of("rowNo", "couponCode", "errorMessage", "rawData"),
                operator,
                now
        );
        String exportId = text(record.get("exportId"));
        exportTaskDispatcher.dispatchAfterCommit(exportId, () -> runFailureExportTask(exportId, row.uploadRecordId(), row.failureSnapshot(), operator));
        return record;
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord statistics(String batchId) {
        BatchRow batch = resolveBatch(batchId);
        StatisticsRow row = mapper.statisticsByBatchId(batch.batchId());
        if (row == null) {
            row = new StatisticsRow(batch.batchId(), batch.thirdPartyCouponId(), 0, 0, 0, 0, 0, 0, 0);
        }
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("batchId", row.batchId());
        view.put("thirdPartyCouponId", row.thirdPartyCouponId());
        view.put("batchName", batch.batchName());
        view.put("batchStatus", batch.batchStatus());
        view.put("uploadStatus", batch.uploadStatus());
        AdminDisplayLabels.addDisplayFields(view, "batchStatus", "uploadStatus");
        view.put("totalCount", row.totalCount());
        view.put("availableCount", row.availableCount());
        view.put("lockedCount", row.lockedCount());
        view.put("usedCount", row.usedCount());
        view.put("voidedCount", row.voidedCount());
        view.put("expiredCount", row.expiredCount());
        view.put("failedCount", row.failedCount());
        view.put("importSuccessCount", batch.successCount());
        view.put("importFailCount", batch.failCount());
        view.put("updatedAt", formatTime(batch.updatedAt()));
        return new ThirdPartyCouponRecords.ThirdPartyCouponRecord(view);
    }

    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> codes(String batchId, Map<String, String> query) {
        resolveBatch(batchId);
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String keyword = trimToNull(safeQuery.get("keyword"));
        String codeStatus = normalizeOptionalCodeStatus(firstNonBlank(safeQuery.get("codeStatus"), safeQuery.get("status")));
        long total = mapper.countCodes(batchId, keyword, codeStatus);
        List<ThirdPartyCouponRecords.ThirdPartyCouponRecord> list = mapper.findCodes(
                        batchId,
                        keyword,
                        codeStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toCodeRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public ThirdPartyCouponRecords.ThirdPartyCouponRecord exportCodes(String batchId, Map<String, Object> request) {
        BatchRow batch = resolveBatch(batchId);
        Map<String, Object> payload = mutable(request);
        String keyword = trimToNull(text(payload.get("keyword")));
        String codeStatus = normalizeOptionalCodeStatus(firstNonBlank(text(payload.get("codeStatus")), text(payload.get("status"))));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String operator = normalizeOperator(text(payload.get("operator")));
        Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("batchId", batch.batchId());
        filters.put("keyword", keyword);
        filters.put("codeStatus", codeStatus);
        filters.put("estimatedCount", mapper.countCodes(batch.batchId(), keyword, codeStatus));
        ThirdPartyCouponRecords.ThirdPartyCouponRecord record = createExportTask(
                "codes",
                batch.batchId(),
                null,
                filters,
                List.of("codeRecordId", "couponCode", "couponPassword", "externalCouponNo", "codeStatus", "validStartAt", "validEndAt"),
                operator,
                now
        );
        String exportId = text(record.get("exportId"));
        exportTaskDispatcher.dispatchAfterCommit(exportId, () -> runCodeExportTask(exportId, batch.batchId(), keyword, codeStatus, operator));
        return record;
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord saveTemplate(String thirdPartyCouponId, Map<String, Object> payload) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String operator = normalizeOperator(text(payload.get("operator")));
        int affected = mapper.updateTemplate(
                thirdPartyCouponId,
                requiredText(firstNonBlank(text(payload.get("couponName")), text(payload.get("title")), text(payload.get("name"))), "couponName"),
                defaultText(text(payload.get("providerCode")), ""),
                defaultText(text(payload.get("providerName")), ""),
                defaultText(text(payload.get("couponType")), "exchange"),
                normalizeTemplateStatus(text(payload.get("templateStatus"))),
                normalizePublishStatus(text(payload.get("publishStatus"))),
                nonNegativeLong(payload.get("faceValueCent")),
                nonNegativeLong(payload.get("salePriceCent")),
                parseApiTime(text(payload.get("validStartAt"))),
                parseApiTime(firstNonBlank(text(payload.get("validEndAt")), text(payload.get("expiredAt")))),
                writeJson(payload),
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_SAVE_FAILED", "保存三方券模板失败");
        }
        return template(thirdPartyCouponId);
    }

    private ImportResult importCodes(
            String batchId,
            String thirdPartyCouponId,
            Map<String, Object> batchPayload,
            String operator,
            OffsetDateTime now
    ) {
        List<Object> rows = firstList(
                batchPayload.get("codes"),
                batchPayload.get("codeRows"),
                batchPayload.get("rows"),
                batchPayload.get("items"),
                batchPayload.get("uploadRows")
        );
        List<Map<String, Object>> failures = new ArrayList<>();
        int totalCount = rows.size();
        int successCount = 0;
        int failCount = 0;
        int duplicateCount = 0;
        int skippedCount = 0;
        int rowNo = 0;
        for (Object rawRow : rows) {
            rowNo++;
            Map<String, Object> row = sanitizeImportRow(importRow(rawRow, rowNo));
            if (Boolean.TRUE.equals(row.get("skipImport"))) {
                skippedCount++;
                continue;
            }
            String couponCode = trimToNull(firstNonBlank(
                    text(row.get("couponCode")),
                    text(row.get("code")),
                    text(row.get("externalCouponNo"))
            ));
            if (couponCode == null) {
                failCount++;
                failures.add(failure(rowNo, "", "ADMIN_THIRD_PARTY_COUPON_CODE_REQUIRED", "券码不能为空", row, false));
                continue;
            }
            Map<String, Object> payload = new LinkedHashMap<>(row);
            payload.put("batchId", batchId);
            payload.put("thirdPartyCouponId", thirdPartyCouponId);
            payload.put("couponCode", couponCode);
            payload.putIfAbsent("rowNo", rowNo);
            String codeRecordId = firstText(
                    text(row.get("codeRecordId")),
                    "tpcc_" + UUID.randomUUID().toString().replace("-", "")
            );
            String codeStatus = normalizeCodeStatus(firstNonBlank(text(row.get("codeStatus")), text(row.get("status"))));
            OffsetDateTime validStartAt;
            OffsetDateTime validEndAt;
            try {
                validStartAt = parseApiTime(text(row.get("validStartAt")));
                validEndAt = parseApiTime(firstNonBlank(text(row.get("validEndAt")), text(row.get("expiredAt"))));
            } catch (BizException exception) {
                failCount++;
                failures.add(failure(rowNo, couponCode, exception.code(), exception.getMessage(), row, false));
                continue;
            }
            int inserted = mapper.insertCode(
                    codeRecordId,
                    batchId,
                    thirdPartyCouponId,
                    couponCode,
                    text(firstNonNull(row.get("couponPassword"), row.get("password"), row.get("pass"))),
                    text(row.get("externalCouponNo")),
                    codeStatus,
                    validStartAt,
                    validEndAt,
                    writeJson(payload),
                    operator,
                    now
            );
            if (inserted > 0) {
                successCount++;
            } else {
                duplicateCount++;
                failures.add(failure(rowNo, couponCode, "ADMIN_THIRD_PARTY_COUPON_CODE_DUPLICATED", "券码重复，未导入", row, true));
            }
        }
        return new ImportResult(totalCount, successCount, failCount, duplicateCount, skippedCount, failures);
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord createExportTask(
            String exportType,
            String batchId,
            String uploadRecordId,
            Map<String, Object> filters,
            List<String> columns,
            String operator,
            OffsetDateTime now
    ) {
        String exportId = "tpce_" + UUID.randomUUID().toString().replace("-", "");
        int affected = mapper.insertExportTask(
                exportId,
                exportType,
                batchId,
                uploadRecordId,
                "csv",
                "queued",
                null,
                null,
                writeJson(filters),
                writeJson(columns),
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_EXPORT_SAVE_FAILED", "保存三方券导出任务失败");
        }
        ExportTaskRow row = mapper.findExportTaskByIdentity(exportId);
        return toExportRecord(row == null
                ? new ExportTaskRow(exportId, exportType, batchId, uploadRecordId, "csv", "queued",
                null, null, null, writeJson(filters), writeJson(columns), operator, null, now, now)
                : row);
    }

    private void runFailureExportTask(String exportId, String uploadRecordId, String failureSnapshot, String operator) {
        try {
            mapper.startExportTask(exportId, operator, OffsetDateTime.now(DEFAULT_ZONE));
            StoredExport storedExport = exportStorage.writeCsv(
                    "third-party-coupon-exports",
                    "third-party-coupon-failures-" + uploadRecordId,
                    failureCsv(readList(failureSnapshot))
            );
            completeExportTask(exportId, storedExport, operator);
        } catch (RuntimeException exception) {
            failExportTask(exportId, operator, exception);
        }
    }

    private void runCodeExportTask(String exportId, String batchId, String keyword, String codeStatus, String operator) {
        try {
            mapper.startExportTask(exportId, operator, OffsetDateTime.now(DEFAULT_ZONE));
            List<CodeRow> rows = mapper.findCodesForExport(batchId, keyword, codeStatus, MAX_EXPORT_SIZE);
            StoredExport storedExport = exportStorage.writeCsv(
                    "third-party-coupon-exports",
                    "third-party-coupon-codes-" + batchId,
                    codeCsv(rows)
            );
            completeExportTask(exportId, storedExport, operator);
        } catch (RuntimeException exception) {
            failExportTask(exportId, operator, exception);
        }
    }

    private void completeExportTask(String exportId, StoredExport storedExport, String operator) {
        mapper.completeExportTask(
                exportId,
                "finished",
                storedExport.downloadUrl(),
                storedExport.filePath(),
                storedExport.fileSizeBytes(),
                null,
                operator,
                OffsetDateTime.now(DEFAULT_ZONE)
        );
    }

    private void failExportTask(String exportId, String operator, RuntimeException exception) {
        mapper.completeExportTask(
                exportId,
                "failed",
                null,
                null,
                null,
                firstNonBlank(exception.getMessage(), exception.getClass().getSimpleName()),
                operator,
                OffsetDateTime.now(DEFAULT_ZONE)
        );
    }

    private TemplateRow resolveTemplate(String identity) {
        TemplateRow row = mapper.findTemplateByIdentity(requiredText(identity, "thirdPartyCouponId"));
        if (row == null) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_NOT_FOUND", "三方券模板不存在");
        }
        return row;
    }

    private BatchRow resolveBatch(String identity) {
        BatchRow row = mapper.findBatchByIdentity(requiredText(identity, "batchId"));
        if (row == null) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_BATCH_NOT_FOUND", "三方券批次不存在");
        }
        return row;
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord toTemplateRecord(TemplateRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>(readMap(row.payload()));
        view.put("thirdPartyCouponId", row.thirdPartyCouponId());
        view.put("id", row.thirdPartyCouponId());
        view.put("couponName", row.couponName());
        view.put("title", row.couponName());
        view.put("providerCode", row.providerCode());
        view.put("providerName", row.providerName());
        view.put("couponType", row.couponType());
        view.put("templateStatus", row.templateStatus());
        view.put("status", row.templateStatus());
        view.put("publishStatus", row.publishStatus());
        view.put("statusCode", row.templateStatus());
        view.put("statusDisplay", AdminDisplayLabels.publishStatus(row.templateStatus()));
        AdminDisplayLabels.addDisplayFields(view, "couponType", "templateStatus", "publishStatus");
        view.put("faceValueCent", row.faceValueCent());
        view.put("salePriceCent", row.salePriceCent());
        view.put("validStartAt", formatTime(row.validStartAt()));
        view.put("validEndAt", formatTime(row.validEndAt()));
        view.put("batchCount", row.batchCount());
        view.put("totalCount", row.totalCount());
        view.put("availableCount", row.availableCount());
        view.put("lockedCount", row.lockedCount());
        view.put("usedCount", row.usedCount());
        view.put("voidedCount", row.voidedCount());
        view.put("operator", row.operator());
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return new ThirdPartyCouponRecords.ThirdPartyCouponRecord(view);
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord toBatchRecord(BatchRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>(readMap(row.payload()));
        view.put("batchId", row.batchId());
        view.put("id", row.batchId());
        view.putIfAbsent("importBatchNo", row.batchId());
        view.put("thirdPartyCouponId", row.thirdPartyCouponId());
        view.put("couponName", row.couponName());
        view.put("providerCode", row.providerCode());
        view.put("providerName", row.providerName());
        view.put("batchName", row.batchName());
        view.put("title", row.batchName());
        view.put("providerBatchNo", row.providerBatchNo());
        view.put("importFileName", row.importFileName());
        view.put("batchStatus", row.batchStatus());
        view.put("status", row.batchStatus());
        view.put("uploadStatus", row.uploadStatus());
        view.put("taskStatus", row.uploadStatus());
        view.put("statusCode", row.batchStatus());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.batchStatus()));
        AdminDisplayLabels.addDisplayFields(view, "batchStatus", "uploadStatus", "taskStatus");
        view.put("totalCount", row.totalCount());
        view.put("importTotal", row.totalCount());
        view.put("successCount", row.successCount());
        view.put("failCount", row.failCount());
        view.putIfAbsent("failedCount", row.failCount());
        view.putIfAbsent("duplicateCount", 0);
        view.putIfAbsent("skippedCount", 0);
        view.put("availableCount", row.availableCount());
        view.put("lockedCount", row.lockedCount());
        view.put("usedCount", row.usedCount());
        view.put("voidedCount", row.voidedCount());
        view.put("operator", row.operator());
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return new ThirdPartyCouponRecords.ThirdPartyCouponRecord(view);
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord toUploadRecord(UploadRecordRow row) {
        LinkedHashMap<String, Object> submitPayload = new LinkedHashMap<>(readMap(row.submitPayload()));
        LinkedHashMap<String, Object> view = new LinkedHashMap<>(submitPayload);
        view.put("uploadRecordId", row.uploadRecordId());
        view.put("id", row.uploadRecordId());
        view.put("batchId", row.batchId());
        view.put("fileName", row.fileName());
        view.put("fileUrl", row.fileUrl());
        view.put("status", row.status());
        view.put("uploadStatus", row.status());
        view.put("taskStatus", row.status());
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.status()));
        AdminDisplayLabels.addDisplayFields(view, "uploadStatus", "taskStatus");
        view.put("totalCount", row.totalCount());
        view.put("importTotal", row.totalCount());
        view.put("successCount", row.successCount());
        view.put("failCount", row.failCount());
        view.put("failureCount", row.failCount());
        view.putIfAbsent("failedCount", row.failCount());
        view.putIfAbsent("duplicateCount", 0);
        view.putIfAbsent("skippedCount", 0);
        view.put("failureRows", readList(row.failureSnapshot()));
        view.put("submitPayload", submitPayload);
        view.put("operator", row.operator());
        view.put("submittedAt", formatTime(row.submittedAt()));
        view.put("finishedAt", formatTime(row.finishedAt()));
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return new ThirdPartyCouponRecords.ThirdPartyCouponRecord(view);
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord toCodeRecord(CodeRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>(readMap(row.payload()));
        view.put("codeRecordId", row.codeRecordId());
        view.put("id", row.codeRecordId());
        view.put("batchId", row.batchId());
        view.put("thirdPartyCouponId", row.thirdPartyCouponId());
        view.put("couponCode", row.couponCode());
        view.put("couponPassword", row.couponPassword());
        view.put("externalCouponNo", row.externalCouponNo());
        view.put("codeStatus", row.codeStatus());
        view.put("status", row.codeStatus());
        view.put("statusCode", row.codeStatus());
        view.put("statusDisplay", AdminDisplayLabels.couponStatus(row.codeStatus()));
        AdminDisplayLabels.addDisplayFields(view, "codeStatus");
        view.put("validStartAt", formatTime(row.validStartAt()));
        view.put("validEndAt", formatTime(row.validEndAt()));
        view.put("operator", row.operator());
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return new ThirdPartyCouponRecords.ThirdPartyCouponRecord(view);
    }

    private ThirdPartyCouponRecords.ThirdPartyCouponRecord toExportRecord(ExportTaskRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("exportId", row.exportId());
        view.put("exportTaskNo", row.exportId());
        view.put("id", row.exportId());
        view.put("exportType", row.exportType());
        view.put("batchId", row.batchId());
        view.put("uploadRecordId", row.uploadRecordId());
        view.put("exportFormat", row.exportFormat());
        view.put("status", row.status());
        view.put("taskStatus", row.status());
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.status()));
        AdminDisplayLabels.addDisplayFields(view, "taskStatus");
        view.put("downloadUrl", row.downloadUrl());
        view.put("filePath", row.filePath());
        view.put("fileSizeBytes", row.fileSizeBytes());
        view.put("fileSize", row.fileSizeBytes());
        view.put("filters", readMap(row.filtersSnapshot()));
        view.put("columns", readList(row.columnsSnapshot()));
        view.put("operator", row.operator());
        view.put("finishedAt", formatTime(row.finishedAt()));
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return new ThirdPartyCouponRecords.ThirdPartyCouponRecord(view);
    }

    private void applyTemplateDefaults(Map<String, Object> payload, OffsetDateTime now) {
        payload.putIfAbsent("couponName", firstNonBlank(text(payload.get("title")), text(payload.get("name")), "三方券模板"));
        payload.putIfAbsent("providerCode", "");
        payload.putIfAbsent("providerName", "");
        payload.putIfAbsent("couponType", "exchange");
        payload.putIfAbsent("templateStatus", "draft");
        payload.putIfAbsent("publishStatus", "draft");
        payload.putIfAbsent("faceValueCent", 0);
        payload.putIfAbsent("salePriceCent", 0);
        payload.putIfAbsent("operator", "当前用户");
        payload.put("updatedAt", formatTime(now));
    }

    private void appendOperation(Map<String, Object> payload, String operation, String remark) {
        List<Object> operations = new ArrayList<>(firstList(payload.get("operationRecords")));
        operations.add(operationRecord(operation, remark, OffsetDateTime.now(DEFAULT_ZONE), normalizeOperator(text(payload.get("operator")))));
        payload.put("operationRecords", operations);
    }

    private Map<String, Object> operationRecord(String operation, String remark, OffsetDateTime now, String operator) {
        LinkedHashMap<String, Object> record = new LinkedHashMap<>();
        record.put("operation", defaultText(operation, "update"));
        record.put("remark", defaultText(remark, ""));
        record.put("operator", operator);
        record.put("operatedAt", formatTime(now));
        return record;
    }

    private String failureCsv(List<Object> failures) {
        StringBuilder builder = new StringBuilder();
        builder.append("rowNo,couponCode,failureCode,failureReason,errorMessage,canRetry,rawData\n");
        for (Object failure : failures) {
            Map<String, Object> row = failure instanceof Map<?, ?> map ? stringMap(map) : Map.of("rawData", failure);
            builder.append(csv(text(row.get("rowNo")))).append(',')
                    .append(csv(text(row.get("couponCode")))).append(',')
                    .append(csv(text(row.get("failureCode")))).append(',')
                    .append(csv(text(row.get("failureReason")))).append(',')
                    .append(csv(text(firstNonBlank(text(row.get("errorMessage")), text(row.get("failureReason")))))).append(',')
                    .append(csv(text(row.get("canRetry")))).append(',')
                    .append(csv(writeJson(row.get("rawData")))).append('\n');
        }
        return builder.toString();
    }

    private String codeCsv(List<CodeRow> rows) {
        StringBuilder builder = new StringBuilder();
        builder.append("codeRecordId,couponCode,couponPassword,externalCouponNo,codeStatus,validStartAt,validEndAt,createdAt,updatedAt\n");
        for (CodeRow row : rows) {
            builder.append(csv(row.codeRecordId())).append(',')
                    .append(csv(row.couponCode())).append(',')
                    .append(csv(row.couponPassword())).append(',')
                    .append(csv(row.externalCouponNo())).append(',')
                    .append(csv(row.codeStatus())).append(',')
                    .append(csv(formatTime(row.validStartAt()))).append(',')
                    .append(csv(formatTime(row.validEndAt()))).append(',')
                    .append(csv(formatTime(row.createdAt()))).append(',')
                    .append(csv(formatTime(row.updatedAt()))).append('\n');
        }
        return builder.toString();
    }

    private String csv(String value) {
        String safe = value == null ? "" : value;
        if (safe.contains("\"") || safe.contains(",") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private Map<String, Object> failure(
            int rowNo,
            String couponCode,
            String failureCode,
            String message,
            Map<String, Object> rawData,
            boolean canRetry
    ) {
        LinkedHashMap<String, Object> failure = new LinkedHashMap<>();
        failure.put("rowNo", rowNo);
        failure.put("couponCode", couponCode);
        failure.put("failureCode", failureCode);
        failure.put("failureReason", message);
        failure.put("errorMessage", message);
        failure.put("canRetry", canRetry);
        failure.put("externalCouponNo", text(rawData.get("externalCouponNo")));
        failure.put("rawData", rawData);
        return failure;
    }

    private Map<String, Object> importRow(Object rawRow, int rowNo) {
        if (rawRow instanceof Map<?, ?> map) {
            return stringMap(map);
        }
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("rowNo", rowNo);
        row.put("couponCode", text(rawRow));
        return row;
    }

    private Map<String, Object> sanitizeCreateBatchPayload(Map<String, Object> payload) {
        Map<String, Object> next = new LinkedHashMap<>(payload);
        next.remove("batchId");
        next.remove("importBatchId");
        next.remove("uploadRecordId");
        next.remove("fileId");
        next.remove("fileName");
        next.remove("importFileName");
        next.remove("fileUrl");
        next.remove("fileHash");
        next.remove("traceId");
        next.remove("taskStatus");
        next.remove("parseStatus");
        next.remove("operator");
        next.remove("defaultCodeStatus");
        next.remove("uploadStatus");
        next.remove("syncStatus");
        next.remove("successCount");
        next.remove("failCount");
        next.remove("failureCount");
        List<Object> rawCodes = firstList(
                next.get("codes"),
                next.get("codeRows"),
                next.get("rows"),
                next.get("items"),
                next.get("uploadRows")
        );
        if (!rawCodes.isEmpty()) {
            List<Object> sanitizedCodes = new ArrayList<>(rawCodes.size());
            for (int index = 0; index < rawCodes.size(); index++) {
                Object rawRow = rawCodes.get(index);
                sanitizedCodes.add(sanitizeImportRow(importRow(rawRow, index + 1)));
            }
            next.put("codes", sanitizedCodes);
            next.remove("codeRows");
            next.remove("rows");
            next.remove("items");
            next.remove("uploadRows");
        }
        return next;
    }

    private Map<String, Object> sanitizeImportRow(Map<String, Object> row) {
        Map<String, Object> next = new LinkedHashMap<>(row);
        next.remove("codeStatus");
        next.remove("status");
        return next;
    }

    private List<Object> firstList(Object... values) {
        for (Object value : values) {
            if (value instanceof List<?> list) {
                return new ArrayList<>(list);
            }
        }
        return List.of();
    }

    private Map<String, Object> mutable(Map<String, Object> value) {
        return value == null ? new LinkedHashMap<>() : new LinkedHashMap<>(value);
    }

    private Map<String, Object> stringObjectMap(Map<String, String> value) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (value == null) {
            return result;
        }
        value.forEach(result::put);
        return result;
    }

    private Map<String, Object> readMap(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }
        try {
            return new LinkedHashMap<>(objectMapper.readValue(json, MAP_TYPE));
        } catch (JacksonException exception) {
            log.warn("解析三方券 JSON 对象失败 message={}", exception.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private List<Object> readList(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, LIST_TYPE);
        } catch (JacksonException exception) {
            log.warn("解析三方券 JSON 数组失败 message={}", exception.getMessage());
            return List.of();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_JSON_INVALID", "三方券 JSON 序列化失败");
        }
    }

    private String uploadStatus(ImportResult result) {
        int exceptionCount = result.failCount() + result.duplicateCount() + result.skippedCount();
        if (exceptionCount == 0) {
            return "completed";
        }
        return result.successCount() > 0 ? "partialFailed" : "failed";
    }

    private String templateStatusForOperation(String operation, String explicitStatus) {
        if (StringUtils.hasText(explicitStatus)) {
            return normalizeTemplateStatus(explicitStatus);
        }
        return switch (operation) {
            case "enable", "publish", "resume" -> "enabled";
            case "disable", "pause", "offline" -> "disabled";
            case "archive" -> "archived";
            default -> "draft";
        };
    }

    private String batchStatusForOperation(String operation, String explicitStatus) {
        if (StringUtils.hasText(explicitStatus)) {
            return normalizeBatchStatus(explicitStatus);
        }
        return switch (operation) {
            case "enable", "publish", "resume" -> "active";
            case "pause", "disable" -> "paused";
            case "close", "finish" -> "closed";
            case "void", "cancel" -> "voided";
            case "archive" -> "archived";
            default -> "draft";
        };
    }

    private String normalizeOperation(Map<String, Object> payload) {
        return defaultText(firstNonBlank(
                text(payload.get("operation")),
                text(payload.get("operationType")),
                text(payload.get("action"))
        ), "update").trim();
    }

    private String normalizeTemplateStatus(String value) {
        return normalizeRequired(value, "draft", TEMPLATE_STATUSES, "ADMIN_THIRD_PARTY_COUPON_STATUS_INVALID", "三方券模板状态不合法");
    }

    private String normalizeOptionalTemplateStatus(String value) {
        return normalizeOptional(value, TEMPLATE_STATUSES, "ADMIN_THIRD_PARTY_COUPON_STATUS_INVALID", "三方券模板状态不合法");
    }

    private String normalizePublishStatus(String value) {
        return normalizeRequired(value, "draft", PUBLISH_STATUSES, "ADMIN_THIRD_PARTY_COUPON_PUBLISH_STATUS_INVALID", "三方券发布状态不合法");
    }

    private String normalizeOptionalPublishStatus(String value) {
        return normalizeOptional(value, PUBLISH_STATUSES, "ADMIN_THIRD_PARTY_COUPON_PUBLISH_STATUS_INVALID", "三方券发布状态不合法");
    }

    private String normalizeBatchStatus(String value) {
        return normalizeRequired(value, "draft", BATCH_STATUSES, "ADMIN_THIRD_PARTY_COUPON_BATCH_STATUS_INVALID", "三方券批次状态不合法");
    }

    private String normalizeOptionalBatchStatus(String value) {
        return normalizeOptional(value, BATCH_STATUSES, "ADMIN_THIRD_PARTY_COUPON_BATCH_STATUS_INVALID", "三方券批次状态不合法");
    }

    private String normalizeOptionalUploadStatus(String value) {
        return normalizeOptional(value, UPLOAD_STATUSES, "ADMIN_THIRD_PARTY_COUPON_UPLOAD_STATUS_INVALID", "三方券上传状态不合法");
    }

    private String normalizeCodeStatus(String value) {
        return normalizeRequired(value, "available", CODE_STATUSES, "ADMIN_THIRD_PARTY_COUPON_CODE_STATUS_INVALID", "三方券码状态不合法");
    }

    private String normalizeOptionalCodeStatus(String value) {
        return normalizeOptional(value, CODE_STATUSES, "ADMIN_THIRD_PARTY_COUPON_CODE_STATUS_INVALID", "三方券码状态不合法");
    }

    private String normalizeRequired(String value, String defaultValue, Set<String> allowed, String code, String message) {
        String normalized = StringUtils.hasText(value) ? value.trim() : defaultValue;
        if (!allowed.contains(normalized)) {
            throw new BizException(code, message);
        }
        return normalized;
    }

    private String normalizeOptional(String value, Set<String> allowed, String code, String message) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        if (!allowed.contains(normalized)) {
            throw new BizException(code, message);
        }
        return normalized;
    }

    private PageWindow pageWindow(Map<String, String> query) {
        int page = intValue(firstNonBlank(query.get("page"), query.get("current")), 1);
        int size = intValue(firstNonBlank(query.get("size"), query.get("pageSize")), DEFAULT_PAGE_SIZE);
        int normalizedPage = Math.max(1, page);
        int normalizedSize = Math.max(1, Math.min(MAX_PAGE_SIZE, size));
        return new PageWindow(normalizedPage, normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private OffsetDateTime parseApiTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String text = value.trim();
        try {
            return OffsetDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
            // 兼容管理台常见本地时间格式。
        }
        for (DateTimeFormatter formatter : List.of(API_TIME_FORMATTER, API_MINUTE_TIME_FORMATTER)) {
            try {
                return LocalDateTime.parse(text, formatter).atZone(DEFAULT_ZONE).toOffsetDateTime();
            } catch (DateTimeParseException ignored) {
                // 尝试下一种格式。
            }
        }
        throw new BizException("ADMIN_THIRD_PARTY_COUPON_TIME_INVALID", "三方券时间格式不合法");
    }

    private String formatTime(OffsetDateTime value) {
        return value == null ? null : API_TIME_FORMATTER.format(value.atZoneSameInstant(DEFAULT_ZONE));
    }

    private long nonNegativeLong(Object value) {
        return Math.max(0L, longValue(value, 0L));
    }

    private int intValue(String value, int defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private long longValue(Object value, long defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private String normalizeOperator(String value) {
        return defaultText(value, "当前用户");
    }

    private String requiredText(String value, String fieldName) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_FIELD_REQUIRED", fieldName + " 不能为空");
        }
        return normalized;
    }

    private String normalizeBusinessNoOrGenerate(String value, String fieldName) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return BusinessNoGenerator.nextCouponTemplateNo();
        }
        if (!normalized.matches("\\d{12,16}")) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_ID_INVALID", fieldName + " 必须为 12-16 位数字");
        }
        return normalized;
    }

    private String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private String firstText(String... values) {
        return defaultText(firstNonBlank(values), "");
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private Object firstNonNull(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Map<String, Object> stringMap(Map<?, ?> map) {
        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() != null) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return result;
    }

    private record PageWindow(int page, int limit, int offset) {
    }

    private record ImportResult(
            int totalCount,
            int successCount,
            int failCount,
            int duplicateCount,
            int skippedCount,
            List<Map<String, Object>> failures
    ) {
    }
}
