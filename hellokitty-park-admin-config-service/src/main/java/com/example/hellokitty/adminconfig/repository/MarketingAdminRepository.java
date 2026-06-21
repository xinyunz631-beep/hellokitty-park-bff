package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceExportTaskRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceStatisticsRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceVerifyHistoryRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.IssueRecipientRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MarketingRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MemberCouponAssetRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MemberProfileRow;
import com.example.hellokitty.adminconfig.storage.AdminThirdPartyCouponExportStorage;
import com.example.hellokitty.adminconfig.storage.AdminThirdPartyCouponExportStorage.StoredExport;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台营销中心配置仓库。
 */
@Repository
public class MarketingAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(MarketingAdminRepository.class);

    private static final String MEMBER_EXTERNAL_USER_ID_REQUIRED_CODE = "ADMIN_MARKETING_MEMBER_EXTERNAL_USER_ID_REQUIRED";

    private static final String MEMBER_EXTERNAL_USER_ID_REQUIRED_MESSAGE = "目标会员未绑定小程序身份，不能同步小程序券资产";

    private static final String ISSUE_TASK_ASYNC_WORKER_REQUIRED_CODE = "ADMIN_MARKETING_ISSUE_TASK_ASYNC_WORKER_REQUIRED";

    private static final String ISSUE_TASK_ASYNC_WORKER_REQUIRED_MESSAGE = "当前版本未启用异步发券 worker，请缩小到小批量同步任务后再执行";

    private static final String ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_CODE = "ADMIN_MARKETING_ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED";

    private static final String ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_MESSAGE = "券包发放内容需要先开放券包批次和包内券快照，当前请先使用普通优惠券批次";

    private static final String COUPON_BATCH_FIELD_REQUIRED_CODE = "ADMIN_MARKETING_COUPON_BATCH_FIELD_REQUIRED";

    private static final String COUPON_BATCH_FIELD_INVALID_CODE = "ADMIN_MARKETING_COUPON_BATCH_FIELD_INVALID";

    private static final String COUPON_PACKAGE_FIELD_REQUIRED_CODE = "ADMIN_MARKETING_COUPON_PACKAGE_FIELD_REQUIRED";

    private static final String COUPON_PACKAGE_FIELD_INVALID_CODE = "ADMIN_MARKETING_COUPON_PACKAGE_FIELD_INVALID";

    private static final String COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE = "ADMIN_MARKETING_COUPON_PACKAGE_BATCH_FIELD_REQUIRED";

    private static final String COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE = "ADMIN_MARKETING_COUPON_PACKAGE_BATCH_FIELD_INVALID";

    private static final String CLAIM_ACTIVITY_FIELD_REQUIRED_CODE = "ADMIN_MARKETING_CLAIM_ACTIVITY_FIELD_REQUIRED";

    private static final String CLAIM_ACTIVITY_FIELD_INVALID_CODE = "ADMIN_MARKETING_CLAIM_ACTIVITY_FIELD_INVALID";

    private static final String ISSUE_TASK_FIELD_REQUIRED_CODE = "ADMIN_MARKETING_ISSUE_TASK_FIELD_REQUIRED";

    private static final String ISSUE_TASK_FIELD_INVALID_CODE = "ADMIN_MARKETING_ISSUE_TASK_FIELD_INVALID";

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter API_SECOND_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int MAX_CODE_BATCH_SIZE = 500;

    private static final int SMALL_SYNC_LIMIT = 500;

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final Set<String> SYNC_ISSUE_MODES = Set.of("SINGLE", "IMPORT", "SEGMENT", "TARGETED");

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Object>> LIST_TYPE = new TypeReference<>() {
    };

    private final MarketingAdminMapper marketingAdminMapper;

    private final ObjectMapper objectMapper;

    private final AdminThirdPartyCouponExportStorage exportStorage;

    public MarketingAdminRepository(
            MarketingAdminMapper marketingAdminMapper,
            ObjectMapper objectMapper,
            AdminThirdPartyCouponExportStorage exportStorage
    ) {
        this.marketingAdminMapper = marketingAdminMapper;
        this.objectMapper = objectMapper;
        this.exportStorage = exportStorage;
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> list(RecordType type, Map<String, String> query) {
        PageWindow window = pageWindow(query);
        String keyword = trimToNull(query.get("keyword"));
        String publishStatus = normalizeOptionalPublishStatus(query.get("publishStatus"));
        String status = firstNonBlank(
                query.get("status"),
                query.get(type.statusKey()),
                query.get("codeStatus"),
                query.get("batchStatus"),
                query.get("activityStatus"),
                query.get("taskStatus"),
                query.get("packageStatus"),
                query.get("reconcileStatus")
        );
        long total = marketingAdminMapper.countRecords(type.tableName(), keyword, publishStatus, trimToNull(status));
        List<MarketingAdminRecords.MarketingRecord> list = marketingAdminMapper.findRecords(
                        type.tableName(),
                        keyword,
                        publishStatus,
                        trimToNull(status),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(row -> toRecord(type, row))
                .toList();
        return new PageResult<>(total, list);
    }

    public MarketingAdminRecords.MarketingRecord detail(RecordType type, String identity) {
        return toRecord(type, resolve(type, identity));
    }

    public MarketingAdminRecords.MarketingRecord create(RecordType type, Map<String, Object> payload) {
        OffsetDateTime now = OffsetDateTime.now();
        Map<String, Object> next = sanitizeCreatePayload(type, mutablePayload(payload));
        String recordId = firstText(text(next.get(type.idKey())), type.prefix() + UUID.randomUUID().toString().replace("-", ""));
        MarketingAdminRecords.MarketingRecord record = persist(type, recordId, next, now, true);
        if (type == RecordType.ISSUE_TASK) {
            upsertCrmIssueTask(recordId, record, now, firstText(text(record.get("source")), "ISSUE_TASK"));
        }
        return record;
    }

    public MarketingAdminRecords.MarketingRecord update(RecordType type, String identity, Map<String, Object> payload) {
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        next.putAll(sanitizeUpdatePayload(type, mutablePayload(payload)));
        return persist(type, row.recordId(), next, OffsetDateTime.now(), false);
    }

    public MarketingAdminRecords.MarketingRecord patchStatus(RecordType type, String identity, Map<String, Object> payload) {
        if (type == RecordType.ISSUE_TASK) {
            return operateIssueTask(identity, payload);
        }
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        next.putAll(mutablePayload(payload));
        applyOperationDefaults(type, next);
        appendOperation(type, next, "状态调整", text(next.get("remark")));
        return persist(type, row.recordId(), next, OffsetDateTime.now(), false);
    }

    public MarketingAdminRecords.MarketingRecord updateBatchStock(String identity, Map<String, Object> payload) {
        RecordType type = RecordType.COUPON_BATCH;
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        int changeStock = intValue(payload.get("changeStock"), 0);
        next.put("totalStock", Math.max(0, intValue(next.get("totalStock"), 0) + changeStock));
        next.put("availableStock", Math.max(0, intValue(next.get("availableStock"), 0) + changeStock));
        next.put("lockedStock", Math.max(0, intValue(next.get("lockedStock"), 0)));
        appendOperation(type, next, "库存调整", firstNonBlank(text(payload.get("remark")), "变更库存 " + changeStock));
        return persist(type, row.recordId(), next, OffsetDateTime.now(), false);
    }

    public List<MarketingAdminRecords.MarketingRecord> generateCodes(Map<String, Object> payload) {
        Map<String, Object> request = sanitizeCouponCodeGeneratePayload(mutablePayload(payload));
        int count = boundedCount(intValue(request.get("generateTotal"), 1));
        OffsetDateTime now = OffsetDateTime.now();
        String batchNo = firstText(text(request.get("batchNo")), text(request.get("importBatchNo")), "GEN_" + now.toInstant().toEpochMilli());
        request.put("importBatchNo", batchNo);
        request.put("codePrefix", resolveRequestedCouponCodePrefix(request));
        return createCouponCodes(request, count, "self", "generate");
    }

    public List<MarketingAdminRecords.MarketingRecord> importCodes(Map<String, Object> payload) {
        Map<String, Object> request = sanitizeCouponCodeImportPayload(mutablePayload(payload));
        int count = boundedCount(intValue(request.get("importTotal"), 1));
        request.put("codePrefix", resolveRequestedCouponCodePrefix(request));
        return createCouponCodes(request, count, "thirdParty", "import");
    }

    public MarketingAdminRecords.MarketingRecord grantPackage(String identity, Map<String, Object> payload) {
        RecordType type = RecordType.COUPON_PACKAGE;
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        Map<String, Object> request = mutablePayload(payload);
        sanitizeCouponPackageGrantPayload(request);
        int sendNumber = Math.max(1, intValue(request.get("sendNumber"), 1));
        OffsetDateTime now = OffsetDateTime.now();
        String phone = requirePhone(request);
        MemberProfileRow member = marketingAdminMapper.findMemberProfileByPhone(phone);
        if (member == null) {
            throw new BizException("ADMIN_MARKETING_MEMBER_NOT_FOUND", "手机号未匹配到可用会员");
        }
        requirePromotionBindableMember(member);
        List<CouponIssueItem> items = couponPackageIssueItems(next, sendNumber);
        int instanceCount = totalIssueQuantity(items);
        if (instanceCount > SMALL_SYNC_LIMIT) {
            throw new BizException("ADMIN_MARKETING_PACKAGE_GRANT_TOO_LARGE", "券包赠送数量超过 P0 同步发放上限");
        }
        String taskId = "task_" + UUID.randomUUID().toString().replace("-", "");
        String packageNo = newPackageNo(row.recordId());
        request.putIfAbsent("packageNo", packageNo);
        Map<String, Object> taskPayload = packageGrantTaskPayload(taskId, row.recordId(), packageNo, next, request, member, instanceCount, now);
        MarketingAdminRecords.MarketingRecord taskRecord = persist(RecordType.ISSUE_TASK, taskId, taskPayload, now, true);
        upsertCrmIssueTask(taskId, taskRecord, now, "PACKAGE_GRANT");
        IssueExecutionResult result = issueCouponInstances(taskId, "PACKAGE_GRANT", List.of(member), items, taskRecord, now);
        Map<String, Object> completedTask = new LinkedHashMap<>(taskRecord);
        completedTask.put("taskStatus", result.failCount() > 0 ? "partiallyCompleted" : "completed");
        completedTask.put("syncStatus", result.failCount() > 0 ? "PARTIALLY_COMPLETED" : "COMPLETED");
        completedTask.put("successCount", result.successCount());
        completedTask.put("failCount", result.failCount());
        completedTask.put("skippedCount", result.skippedCount());
        completedTask.put("couponNos", result.couponNos());
        completedTask.put("executedAt", formatTime(now));
        MarketingAdminRecords.MarketingRecord completedRecord = persist(RecordType.ISSUE_TASK, taskId, completedTask, now, false);
        upsertCrmIssueTask(taskId, completedRecord, now, "PACKAGE_GRANT");

        next.put("issuedPackageCount", intValue(next.get("issuedPackageCount"), 0) + sendNumber);
        next.put("instanceCount", intValue(next.get("instanceCount"), 0) + sendNumber);
        if ("finite".equals(text(next.get("packageStockMode")))) {
            next.put("availableStock", Math.max(0, intValue(next.get("availableStock"), 0) - sendNumber));
        }
        List<Object> memberRecords = listValue(next.get("memberRecords"));
        memberRecords.add(packageGrantRecord(row.recordId(), packageNo, taskId, request, member, result.successCount(), now));
        next.put("memberRecords", memberRecords);
        appendOperation(type, next, "赠送券包", text(request.get("remark")));
        persist(type, row.recordId(), next, now, false);
        return couponPackageGrantResult(taskId, packageNo, member, sendNumber, result, completedRecord, now);
    }

    public MarketingAdminRecords.MarketingRecord copyCouponPackage(String identity, Map<String, Object> payload) {
        RecordType type = RecordType.COUPON_PACKAGE;
        MarketingRow row = resolve(type, identity);
        Map<String, Object> source = readPayload(row.payload());
        Map<String, Object> request = mutablePayload(payload);
        OffsetDateTime now = OffsetDateTime.now();
        String recordId = type.prefix() + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> next = new LinkedHashMap<>(source);
        next.put("packageId", recordId);
        next.put("packageCode", recordId);
        next.put("packageName", firstText(text(request.get("packageName")), title(type, source) + "副本"));
        next.put("packageStatus", "draft");
        next.put("lockStatus", "editable");
        next.put("availableStock", intValue(source.get("totalStock"), 0));
        next.put("batchCount", 0);
        next.put("instanceCount", 0);
        next.put("issuedPackageCount", 0);
        next.put("redeemedPackageCount", 0);
        next.put("linkedBatchIds", List.of());
        next.put("linkedActivityIds", List.of());
        next.put("linkedCampaignIds", List.of());
        next.put("memberRecords", List.of());
        next.put("riskTags", List.of());
        next.put("publishStatus", "draft");
        next.put("packageItems", cloneCouponPackageItems(source.get("packageItems")));
        next.put("auditRecords", List.of(operationRecord("copy", "复制券包模板")));
        return persist(type, recordId, next, now, true);
    }

    public MarketingAdminRecords.MarketingRecord operateCouponPackage(String identity, Map<String, Object> payload) {
        RecordType type = RecordType.COUPON_PACKAGE;
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        Map<String, Object> request = mutablePayload(payload);
        String operation = normalizeCouponPackageOperation(request);
        next.putAll(request);
        next.put("operationType", operation);
        switch (operation) {
            case "stop" -> {
                next.put("packageStatus", "stopped");
                next.put("publishStatus", "offline");
            }
            case "void" -> {
                next.put("packageStatus", "voided");
                next.put("publishStatus", "offline");
                next.put("availableStock", 0);
                List<String> riskTags = new ArrayList<>(new LinkedHashSet<>(stringList(next.get("riskTags"))));
                riskTags.add("人工作废");
                next.put("riskTags", riskTags);
            }
            case "restore" -> {
                next.put("packageStatus", "active");
                next.put("publishStatus", "published");
            }
            case "archive" -> {
                next.put("packageStatus", "archived");
                next.put("publishStatus", "archived");
            }
            default -> throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_OPERATION_INVALID", "券包模板动作不支持：" + operation);
        }
        appendOperation(type, next, couponPackageOperationDescription(operation), firstText(text(request.get("remark")), text(request.get("voidReason"))));
        return persist(type, row.recordId(), next, OffsetDateTime.now(), false);
    }

    public MarketingAdminRecords.MarketingRecord createCouponPackageBatch(String identity, Map<String, Object> payload) {
        MarketingRow row = resolve(RecordType.COUPON_PACKAGE, identity);
        Map<String, Object> packagePayload = readPayload(row.payload());
        Map<String, Object> request = mutablePayload(payload);
        sanitizeCouponPackageBatchPayload(request);
        validateCouponPackageBatchCreatePayload(request);
        OffsetDateTime now = OffsetDateTime.now();
        String batchId = RecordType.COUPON_BATCH.prefix() + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> batchPayload = new LinkedHashMap<>(request);
        batchPayload.put("batchId", batchId);
        batchPayload.putIfAbsent("templateId", row.recordId());
        batchPayload.putIfAbsent("templateTitle", title(RecordType.COUPON_PACKAGE, packagePayload));
        MarketingAdminRecords.MarketingRecord batch = persist(RecordType.COUPON_BATCH, batchId, batchPayload, now, true);

        Map<String, Object> nextPackage = new LinkedHashMap<>(packagePayload);
        if ("draft".equals(text(nextPackage.get("packageStatus")))) {
            nextPackage.put("packageStatus", "active");
        }
        if ("editable".equals(text(nextPackage.get("lockStatus")))) {
            nextPackage.put("lockStatus", "batchRelated");
        }
        nextPackage.put("batchCount", intValue(nextPackage.get("batchCount"), 0) + 1);
        List<String> linkedBatchIds = new ArrayList<>(new LinkedHashSet<>(stringList(nextPackage.get("linkedBatchIds"))));
        linkedBatchIds.add(firstText(text(batch.get("batchId")), batchId));
        nextPackage.put("linkedBatchIds", linkedBatchIds);
        appendOperation(RecordType.COUPON_PACKAGE, nextPackage, "创建券包批次", firstText(text(request.get("remark")), "券包批次已创建"));
        persist(RecordType.COUPON_PACKAGE, row.recordId(), nextPackage, now, false);
        return batch;
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> recipients(String identity, Map<String, String> query) {
        MarketingRow row = resolve(RecordType.ISSUE_TASK, identity);
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String status = crmRecipientStatusQuery(safeQuery.get("status"));
        String keyword = trimToNull(safeQuery.get("keyword"));
        Integer chunkNo = optionalInt(safeQuery.get("chunkNo"));
        long total = marketingAdminMapper.countIssueRecipients(row.recordId(), status, keyword, chunkNo);
        List<MarketingAdminRecords.MarketingRecord> list = marketingAdminMapper.findIssueRecipients(
                        row.recordId(),
                        status,
                        keyword,
                        chunkNo,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toRecipientRecord)
                .toList();
        return new PageResult<>(total, list, window.page(), window.limit());
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> issueTaskFailures(String identity, Map<String, String> query) {
        Map<String, String> safeQuery = new LinkedHashMap<>(query == null ? Map.of() : query);
        safeQuery.put("status", "FAILED");
        PageResult<MarketingAdminRecords.MarketingRecord> page = recipients(identity, safeQuery);
        List<MarketingAdminRecords.MarketingRecord> list = page.list()
                .stream()
                .map(this::toIssueTaskFailureRecord)
                .toList();
        return new PageResult<>(page.total(), list, page.page(), page.pageSize());
    }

    public MarketingAdminRecords.MarketingRecord createIssueTaskFailureExport(String identity, Map<String, Object> payload) {
        MarketingRow row = resolve(RecordType.ISSUE_TASK, identity);
        PageResult<MarketingAdminRecords.MarketingRecord> failures = issueTaskFailures(
                row.recordId(),
                Map.of("page", "1", "pageSize", "200")
        );
        OffsetDateTime now = OffsetDateTime.now();
        Map<String, Object> record = new LinkedHashMap<>();
        String exportId = "issue_failure_export_" + UUID.randomUUID().toString().replace("-", "");
        StoredExport storedExport = exportStorage.writeCsv(
                "issue-task-failures-" + row.recordId(),
                issueTaskFailuresCsv(failures.list())
        );
        record.put("exportId", exportId);
        record.put("exportTaskId", exportId);
        record.put("taskId", row.recordId());
        record.put("exportObject", "issueTaskFailures");
        record.put("status", "completed");
        record.put("totalCount", failures.total());
        record.put("failureCount", failures.total());
        record.put("downloadUrl", storedExport.downloadUrl());
        record.put("filePath", storedExport.filePath());
        record.put("objectKey", storedExport.objectKey());
        record.put("fileName", "issue-task-failures-" + row.recordId() + ".csv");
        record.put("filtersSnapshot", mutablePayload(payload));
        record.put("createdAt", formatTime(now));
        record.put("finishedAt", formatTime(now));
        marketingAdminMapper.insertIssueFlowLog(
                newFlowNo(),
                row.recordId(),
                null,
                null,
                "ISSUE_FAILURE_EXPORT",
                "SUCCESS",
                "发券失败行导出任务已创建",
                writeCrmJson(record),
                normalizeOperator(text(mutablePayload(payload).get("operator"))),
                now
        );
        return new MarketingAdminRecords.MarketingRecord(record);
    }

    public MarketingAdminRecords.MarketingRecord retryIssueTaskFailures(String identity, Map<String, Object> payload) {
        Map<String, Object> request = mutablePayload(payload);
        request.put("operationType", "retry");
        request.put("retryFailedOnly", true);
        request.putIfAbsent("remark", "重试失败收件人");
        return operateIssueTask(identity, request);
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> couponInstances(Map<String, String> query) {
        CouponInstanceQuery criteria = couponInstanceQuery(query);
        PageWindow window = pageWindow(query == null ? Map.of() : query);
        long total = marketingAdminMapper.countCouponInstances(
                criteria.status(),
                criteria.keyword(),
                criteria.memberNo(),
                criteria.couponTemplateId(),
                criteria.batchId(),
                criteria.issueTaskId(),
                criteria.source(),
                criteria.activityId(),
                criteria.packageNo(),
                criteria.orderNo(),
                criteria.businessType()
        );
        List<MarketingAdminRecords.MarketingRecord> list = marketingAdminMapper.findCouponInstances(
                        criteria.status(),
                        criteria.keyword(),
                        criteria.memberNo(),
                        criteria.couponTemplateId(),
                        criteria.batchId(),
                        criteria.issueTaskId(),
                        criteria.source(),
                        criteria.activityId(),
                        criteria.packageNo(),
                        criteria.orderNo(),
                        criteria.businessType(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toCouponInstanceRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public MarketingAdminRecords.MarketingRecord couponInstance(String couponNo) {
        CouponInstanceRow row = marketingAdminMapper.findCouponInstanceByCouponNo(couponNo);
        if (row == null) {
            throw new BizException("ADMIN_MARKETING_COUPON_INSTANCE_NOT_FOUND", "会员券实例不存在");
        }
        return toCouponInstanceRecord(row);
    }

    public MarketingAdminRecords.MarketingRecord couponInstanceStatistics(Map<String, String> query) {
        CouponInstanceQuery criteria = couponInstanceQuery(query);
        CouponInstanceStatisticsRow row = marketingAdminMapper.couponInstanceStatistics(
                criteria.status(),
                criteria.keyword(),
                criteria.memberNo(),
                criteria.couponTemplateId(),
                criteria.batchId(),
                criteria.issueTaskId(),
                criteria.source(),
                criteria.activityId(),
                criteria.packageNo(),
                criteria.orderNo(),
                criteria.businessType()
        );
        long total = row == null ? 0 : row.totalCount();
        long used = row == null ? 0 : row.usedCount();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("totalCount", total);
        view.put("availableCount", row == null ? 0 : row.availableCount());
        view.put("lockedCount", row == null ? 0 : row.lockedCount());
        view.put("usedCount", used);
        view.put("redeemedCount", used);
        view.put("expiredCount", row == null ? 0 : row.expiredCount());
        view.put("voidedCount", row == null ? 0 : row.voidedCount());
        view.put("activeCount", row == null ? 0 : row.availableCount() + row.lockedCount());
        view.put("memberCount", row == null ? 0 : row.memberCount());
        view.put("packageCount", row == null ? 0 : row.packageCount());
        view.put("redeemRate", total == 0 ? 0 : Math.round((used * 10000.0d) / total) / 100.0d);
        return new MarketingAdminRecords.MarketingRecord(view);
    }

    public MarketingAdminRecords.MarketingRecord operateCouponInstance(String couponNo, Map<String, Object> payload) {
        CouponInstanceRow row = requireCouponInstanceRow(couponNo);
        Map<String, Object> request = mutablePayload(payload);
        String operation = normalizeCouponInstanceOperation(request);
        CouponInstanceOperationPlan plan = couponInstanceOperationPlan(operation);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String newExpiredAtText = firstText(text(request.get("newExpiredAt")), text(request.get("expiredAt")));
        if ("extend".equals(operation) && !StringUtils.hasText(newExpiredAtText)) {
            throw new BizException("ADMIN_MARKETING_COUPON_INSTANCE_NEW_EXPIRED_AT_REQUIRED", "newExpiredAt 不能为空");
        }
        OffsetDateTime newExpiredAt = "extend".equals(operation) ? parseApiTime(newExpiredAtText) : null;
        Map<String, Object> operationRecord = couponInstanceOperationRecord(
                operation,
                couponInstanceOperationDescription(operation),
                normalizeOperator(text(request.get("operator"))),
                text(request.get("remark")),
                request,
                now
        );
        int updated = marketingAdminMapper.updateCouponInstanceOperation(
                row.couponNo(),
                plan.targetStatus(),
                plan.operationType(),
                plan.allowedStatuses(),
                newExpiredAt,
                writeJsonValue(List.of(operationRecord), List.of()),
                now
        );
        if (updated != 1) {
            throw new BizException(
                    "ADMIN_MARKETING_COUPON_INSTANCE_OPERATION_NOT_ALLOWED",
                    "当前券状态不允许" + couponInstanceOperationDescription(operation) + "：" + row.couponStatus()
            );
        }
        int promotionUpdated = marketingAdminMapper.updatePromotionMemberCouponOperation(
                row.couponNo(),
                plan.targetStatus(),
                plan.operationType(),
                newExpiredAt,
                now
        );
        if (promotionUpdated == 0 && backfillPromotionMemberCouponFromInstance(row, now)) {
            promotionUpdated = marketingAdminMapper.updatePromotionMemberCouponOperation(
                    row.couponNo(),
                    plan.targetStatus(),
                    plan.operationType(),
                    newExpiredAt,
                    now
            );
        }
        if (promotionUpdated == 0) {
            log.warn("marketing.coupon-instance.operation.promotion-miss couponNo={} operation={} memberNo={}",
                    row.couponNo(), plan.operationType(), row.memberNo());
        }
        return couponInstance(row.couponNo());
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> couponInstanceVerifyHistory(
            String couponNo,
            Map<String, String> query
    ) {
        CouponInstanceRow row = requireCouponInstanceRow(couponNo);
        PageWindow window = pageWindow(query == null ? Map.of() : query);
        long total = marketingAdminMapper.countCouponInstanceVerifyHistory(row.couponNo());
        List<MarketingAdminRecords.MarketingRecord> list = marketingAdminMapper.findCouponInstanceVerifyHistory(
                        row.couponNo(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toCouponInstanceVerifyHistoryRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public MarketingAdminRecords.MarketingRecord createCouponInstanceExport(Map<String, Object> payload) {
        Map<String, Object> request = mutablePayload(payload);
        Map<String, Object> filters = couponInstanceExportFilters(request);
        Map<String, String> query = stringQuery(filters);
        CouponInstanceQuery criteria = couponInstanceQuery(query);
        long total = marketingAdminMapper.countCouponInstances(
                criteria.status(),
                criteria.keyword(),
                criteria.memberNo(),
                criteria.couponTemplateId(),
                criteria.batchId(),
                criteria.issueTaskId(),
                criteria.source(),
                criteria.activityId(),
                criteria.packageNo(),
                criteria.orderNo(),
                criteria.businessType()
        );
        Object columns = exportColumns(request.get("columns"));
        String exportFormat = normalizeExportFormat(text(request.get("exportFormat")));
        String operator = normalizeOperator(text(request.get("operator")));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String taskId = "MKT-CPN-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        String taskName = "优惠券实例导出-" + now.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        marketingAdminMapper.insertCouponInstanceExportTask(
                taskId,
                taskName,
                exportFormat,
                "queued",
                total,
                writeJsonValue(filters, Map.of()),
                writeJsonValue(columns, List.of()),
                operator,
                now
        );
        CouponInstanceExportTaskRow row = marketingAdminMapper.findCouponInstanceExportTaskById(taskId);
        return toCouponInstanceExportTask(row == null
                ? new CouponInstanceExportTaskRow(
                taskId,
                taskName,
                exportFormat,
                "queued",
                total,
                writeJsonValue(filters, Map.of()),
                writeJsonValue(columns, List.of()),
                operator,
                null,
                null,
                null,
                null,
                null,
                null,
                now,
                now
        )
                : row);
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> memberCouponAssets(Map<String, String> query) {
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String status = crmCouponStatusQuery(firstNonBlank(safeQuery.get("couponStatus"), safeQuery.get("status")));
        String keyword = trimToNull(safeQuery.get("keyword"));
        String memberNo = trimToNull(safeQuery.get("memberNo"));
        String couponTemplateId = trimToNull(safeQuery.get("couponTemplateId"));
        String source = trimToNull(safeQuery.get("source"));
        String businessType = crmSceneTypeQuery(safeQuery.get("businessType"));
        long total = marketingAdminMapper.countMemberCouponAssets(status, keyword, memberNo, couponTemplateId, source, businessType);
        List<MarketingAdminRecords.MarketingRecord> list = marketingAdminMapper.findMemberCouponAssets(
                        status,
                        keyword,
                        memberNo,
                        couponTemplateId,
                        source,
                        businessType,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toMemberCouponAssetRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public MarketingAdminRecords.MarketingRecord grantMemberCouponAsset(String memberNo, Map<String, Object> payload) {
        String normalizedMemberNo = trimToNull(memberNo);
        if (normalizedMemberNo == null) {
            throw new BizException("ADMIN_MARKETING_MEMBER_NOT_FOUND", "会员不存在");
        }
        MemberProfileRow member = marketingAdminMapper.findMemberProfileByMemberNo(normalizedMemberNo);
        if (member == null) {
            throw new BizException("ADMIN_MARKETING_MEMBER_NOT_FOUND", "会员不存在或已停用");
        }
        requirePromotionBindableMember(member);
        Map<String, Object> request = mutablePayload(payload);
        int sendNumber = Math.max(1, intValue(firstNonNull(
                request.get("sendNumber"),
                request.get("quantity"),
                request.get("count")
        ), 1));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        List<CouponIssueItem> items = couponIssueItems(request, request, sendNumber);
        int instanceCount = totalIssueQuantity(items);
        if (instanceCount > SMALL_SYNC_LIMIT) {
            throw new BizException("ADMIN_MARKETING_MEMBER_COUPON_GRANT_TOO_LARGE", "会员发券数量超过 P0 同步发放上限");
        }
        String taskId = "task_" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> taskPayload = memberCouponGrantTaskPayload(taskId, request, member, instanceCount, now);
        MarketingAdminRecords.MarketingRecord taskRecord = persist(RecordType.ISSUE_TASK, taskId, taskPayload, now, true);
        upsertCrmIssueTask(taskId, taskRecord, now, "MANUAL");
        IssueExecutionResult result = issueCouponInstances(taskId, "MANUAL", List.of(member), items, taskRecord, now);
        Map<String, Object> completedTask = new LinkedHashMap<>(taskRecord);
        completedTask.put("taskStatus", result.failCount() > 0 ? "partiallyCompleted" : "completed");
        completedTask.put("syncStatus", result.failCount() > 0 ? "PARTIALLY_COMPLETED" : "COMPLETED");
        completedTask.put("successCount", result.successCount());
        completedTask.put("failCount", result.failCount());
        completedTask.put("skippedCount", result.skippedCount());
        completedTask.put("executedAt", formatTime(now));
        MarketingAdminRecords.MarketingRecord completedRecord = persist(RecordType.ISSUE_TASK, taskId, completedTask, now, false);
        upsertCrmIssueTask(taskId, completedRecord, now, "MANUAL");
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", taskId);
        view.put("memberNo", member.memberNo());
        view.put("memberName", member.memberName());
        view.put("memberPhone", maskPhone(member.memberPhone()));
        view.put("couponNos", result.couponNos());
        view.put("successCount", result.successCount());
        view.put("failCount", result.failCount());
        view.put("skippedCount", result.skippedCount());
        view.put("taskStatus", completedRecord.get("taskStatus"));
        view.put("syncStatus", completedRecord.get("syncStatus"));
        view.put("createdAt", formatTime(now));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(view));
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> couponPackageInstances(Map<String, String> query) {
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String keyword = trimToNull(safeQuery.get("keyword"));
        String memberNo = trimToNull(safeQuery.get("memberNo"));
        String packageNo = trimToNull(safeQuery.get("packageNo"));
        String packageId = trimToNull(firstNonBlank(safeQuery.get("packageId"), safeQuery.get("couponPackageId")));
        String source = trimToNull(safeQuery.get("source"));
        String packageStatus = trimToNull(safeQuery.get("packageStatus"));
        long total = marketingAdminMapper.countCouponPackageInstances(keyword, memberNo, packageNo, packageId, source, packageStatus);
        List<String> packageNos = marketingAdminMapper.findCouponPackageInstanceNos(
                keyword,
                memberNo,
                packageNo,
                packageId,
                source,
                packageStatus,
                window.limit(),
                window.offset()
        );
        if (packageNos.isEmpty()) {
            return new PageResult<>(total, List.of());
        }
        Map<String, List<CouponInstanceRow>> groupedRows = groupCouponInstancesByPackageNo(
                marketingAdminMapper.findCouponInstancesByPackageNos(packageNos),
                packageNos
        );
        List<MarketingAdminRecords.MarketingRecord> list = groupedRows.entrySet()
                .stream()
                .map(entry -> toCouponPackageInstanceRecord(entry.getKey(), entry.getValue()))
                .toList();
        return new PageResult<>(total, list);
    }

    public MarketingAdminRecords.MarketingRecord couponPackageInstance(String packageNo) {
        String normalizedPackageNo = trimToNull(packageNo);
        if (normalizedPackageNo == null) {
            throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_INSTANCE_NOT_FOUND", "会员券包实例不存在");
        }
        Map<String, List<CouponInstanceRow>> groupedRows = groupCouponInstancesByPackageNo(
                marketingAdminMapper.findCouponInstancesByPackageNos(List.of(normalizedPackageNo)),
                List.of(normalizedPackageNo)
        );
        List<CouponInstanceRow> rows = groupedRows.get(normalizedPackageNo);
        if (rows == null || rows.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_INSTANCE_NOT_FOUND", "会员券包实例不存在");
        }
        return toCouponPackageInstanceRecord(normalizedPackageNo, rows);
    }

    public MarketingAdminRecords.MarketingRecord operateCouponPackageInstance(String packageNo, Map<String, Object> payload) {
        String normalizedPackageNo = trimToNull(packageNo);
        if (normalizedPackageNo == null) {
            throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_INSTANCE_NOT_FOUND", "会员券包实例不存在");
        }
        Map<String, Object> request = mutablePayload(payload);
        String operation = normalizeCouponInstanceOperation(request);
        List<CouponInstanceRow> rows = marketingAdminMapper.findCouponInstancesByPackageNos(List.of(normalizedPackageNo));
        if (rows.isEmpty()) {
            List<String> packageNos = marketingAdminMapper.findCouponPackageInstanceNos(
                    null,
                    null,
                    null,
                    normalizedPackageNo,
                    null,
                    null,
                    1,
                    0
            );
            if (!packageNos.isEmpty()) {
                normalizedPackageNo = packageNos.get(0);
                rows = marketingAdminMapper.findCouponInstancesByPackageNos(List.of(normalizedPackageNo));
            }
        }
        if (rows.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_INSTANCE_NOT_FOUND", "会员券包实例不存在");
        }
        List<String> allowedStatuses = couponInstanceOperationPlan(operation).allowedStatuses();
        List<CouponInstanceRow> eligibleRows = rows.stream()
                .filter(row -> allowedStatuses.contains(row.couponStatus()))
                .toList();
        if (eligibleRows.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_OPERATION_NOT_ALLOWED", "当前券包状态不允许执行该操作");
        }
        request.put("operationType", operation);
        for (CouponInstanceRow row : eligibleRows) {
            operateCouponInstance(row.couponNo(), request);
        }
        return couponPackageInstance(normalizedPackageNo);
    }

    private MarketingAdminRecords.MarketingRecord operateIssueTask(String identity, Map<String, Object> payload) {
        MarketingRow row = resolve(RecordType.ISSUE_TASK, identity);
        Map<String, Object> next = readPayload(row.payload());
        Map<String, Object> request = mutablePayload(payload);
        String operation = normalizeOperation(request);
        next.putAll(request);
        if (StringUtils.hasText(operation)) {
            next.put("operationType", operation);
        }
        OffsetDateTime now = OffsetDateTime.now();
        if ("execute".equals(operation) || "retry".equals(operation)) {
            return executeIssueTask(row.recordId(), next, now, operation);
        }
        applyOperationDefaults(RecordType.ISSUE_TASK, next);
        appendOperation(RecordType.ISSUE_TASK, next, operationDescription(operation), text(next.get("remark")));
        MarketingAdminRecords.MarketingRecord record = persist(RecordType.ISSUE_TASK, row.recordId(), next, now, false);
        upsertCrmIssueTask(row.recordId(), record, now, firstText(text(record.get("source")), "ISSUE_TASK"));
        return record;
    }

    private MarketingAdminRecords.MarketingRecord executeIssueTask(
            String taskId,
            Map<String, Object> payload,
            OffsetDateTime now,
            String operation
    ) {
        upsertCrmIssueTask(taskId, payload, now, firstText(text(payload.get("source")), "ISSUE_TASK"));
        List<String> phones = recipientPhones(payload);
        String issueMode = normalizedIssueMode(payload, phones.size());
        int estimatedMembers = estimatedMembers(payload, phones.size());
        if (requiresWorker(issueMode, phones, estimatedMembers)) {
            throw new BizException(ISSUE_TASK_ASYNC_WORKER_REQUIRED_CODE, ISSUE_TASK_ASYNC_WORKER_REQUIRED_MESSAGE);
        }
        if (phones.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_ISSUE_RECIPIENT_REQUIRED", "SINGLE 发券任务必须提供会员手机号");
        }
        payload.put("issueMode", issueMode);
        payload.put("taskStatus", "running");
        payload.put("syncStatus", "RUNNING");
        MarketingAdminRecords.MarketingRecord runningRecord = persist(RecordType.ISSUE_TASK, taskId, payload, now, false);
        upsertCrmIssueTask(taskId, runningRecord, now, firstText(text(runningRecord.get("source")), "ISSUE_TASK"));
        List<MemberProfileRow> members = resolveMembersForPhones(phones);
        List<CouponIssueItem> items = couponIssueItems(payload, Map.of(), 1);
        IssueExecutionResult result = issueCouponInstances(
                taskId,
                firstText(text(payload.get("source")), "ISSUE_TASK"),
                members,
                items,
                runningRecord,
                now
        );
        int missingCount = Math.max(0, phones.size() - members.size()) * Math.max(1, totalIssueQuantity(items));
        if (missingCount > 0) {
            insertMissingMemberRecipients(
                    taskId,
                    phones,
                    members,
                    firstText(text(payload.get("source")), "ISSUE_TASK"),
                    runningRecord,
                    items,
                    now
            );
        }
        payload.put("taskStatus", result.failCount() + missingCount > 0 ? "partiallyCompleted" : "completed");
        payload.put("syncStatus", result.failCount() + missingCount > 0 ? "PARTIALLY_COMPLETED" : "COMPLETED");
        payload.put("successCount", result.successCount());
        payload.put("failCount", result.failCount() + missingCount);
        payload.put("skippedCount", result.skippedCount());
        payload.put("couponNos", result.couponNos());
        payload.put("executedAt", formatTime(now));
        appendOperation(RecordType.ISSUE_TASK, payload, operationDescription(operation), text(payload.get("remark")));
        MarketingAdminRecords.MarketingRecord completed = persist(RecordType.ISSUE_TASK, taskId, payload, now, false);
        upsertCrmIssueTask(taskId, completed, now, firstText(text(completed.get("source")), "ISSUE_TASK"));
        return completed;
    }

    private List<MarketingAdminRecords.MarketingRecord> createCouponCodes(
            Map<String, Object> payload,
            int count,
            String codeType,
            String action
    ) {
        List<MarketingAdminRecords.MarketingRecord> records = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();
        String prefix = firstText(text(payload.get("codePrefix")), "HKP");
        for (int index = 0; index < count; index++) {
            String recordId = "code_" + UUID.randomUUID().toString().replace("-", "");
            String couponNo = prefix + now.toInstant().toEpochMilli() + String.format("%04d", index + 1);
            Map<String, Object> next = new LinkedHashMap<>();
            next.put("codeRecordId", recordId);
            next.put("codeType", codeType);
            next.put("couponNo", couponNo);
            next.put("couponPassword", "selfPassword".equals(text(payload.get("generateMode"))) ? randomShortCode() : null);
            next.put("couponTemplateId", firstText(text(payload.get("couponTemplateId")), "coupon_template"));
            next.put("couponTemplateName", firstText(text(payload.get("couponTemplateName")), "优惠券模板"));
            next.put("couponType", firstText(text(payload.get("couponType")), "amount"));
            next.put("batchId", firstText(text(payload.get("batchId")), "batch_default"));
            next.put("batchTitle", firstText(text(payload.get("batchTitle")), text(payload.get("batchName")), text(payload.get("importBatchName")), "发券批次"));
            next.put("providerName", text(payload.get("providerName")));
            next.put("externalCouponNo", "thirdParty".equals(codeType) ? firstText(text(payload.get("externalCouponNo")), couponNo) : null);
            next.put("externalBatchNo", text(payload.get("externalBatchNo")));
            next.put("issueSource", "thirdParty".equals(codeType) ? "thirdParty" : "batch");
            next.put("issueSceneName", firstText(text(payload.get("batchName")), text(payload.get("importBatchName")), "后台批量生成"));
            next.put("codeStatus", firstText(text(payload.get("defaultCodeStatus")), "unassigned"));
            next.put("importBatchNo", trimToNull(firstText(text(payload.get("importBatchNo")), text(payload.get("externalBatchNo")), text(payload.get("importBatchName")))));
            next.put("importFileName", trimToNull(firstText(text(payload.get("importFileName")), text(payload.get("fileName")))));
            next.put("syncStatus", "thirdParty".equals(codeType) ? "pending" : null);
            next.put("riskTags", List.of());
            next.put("operationRecords", List.of(operationRecord(action, "券码生成导入")));
            records.add(persist(RecordType.COUPON_CODE, recordId, next, now, true));
        }
        return records;
    }

    private Map<String, Object> sanitizeCreatePayload(RecordType type, Map<String, Object> payload) {
        Map<String, Object> next = new LinkedHashMap<>(payload);
        if (type == RecordType.CAMPAIGN) {
            sanitizeCampaignPayload(next);
        } else if (type == RecordType.COUPON_PACKAGE) {
            sanitizeCouponPackagePayload(next);
            validateCouponPackageCreatePayload(next);
        } else if (type == RecordType.COUPON_TEMPLATE) {
            sanitizeCouponTemplatePayload(next);
        } else if (type == RecordType.COUPON_BATCH) {
            sanitizeCouponBatchCreatePayload(next);
        } else if (type == RecordType.ISSUE_TASK) {
            sanitizeIssueTaskPayload(next);
            validateIssueTaskCreatePayload(next);
        } else if (type == RecordType.CLAIM_ACTIVITY) {
            sanitizeClaimActivityCreatePayload(next);
            validateClaimActivityPayload(next);
            validateClaimActivityCreatePayload(next);
        }
        return next;
    }

    private Map<String, Object> sanitizeUpdatePayload(RecordType type, Map<String, Object> payload) {
        Map<String, Object> next = new LinkedHashMap<>(payload);
        if (type == RecordType.CAMPAIGN) {
            sanitizeCampaignPayload(next);
        } else if (type == RecordType.COUPON_PACKAGE) {
            sanitizeCouponPackagePayload(next);
        } else if (type == RecordType.COUPON_TEMPLATE) {
            sanitizeCouponTemplatePayload(next);
        } else if (type == RecordType.ISSUE_TASK) {
            sanitizeIssueTaskPayload(next);
        } else if (type == RecordType.CLAIM_ACTIVITY) {
            sanitizeClaimActivityCreatePayload(next);
            validateClaimActivityPayload(next);
        }
        return next;
    }

    private void sanitizeCampaignPayload(Map<String, Object> payload) {
        payload.remove("campaignId");
        payload.remove("activityCode");
    }

    private void sanitizeClaimActivityCreatePayload(Map<String, Object> payload) {
        payload.remove("activityId");
        payload.remove("activityCode");
        payload.remove("pagePath");
        payload.remove("sharePath");
        payload.remove("miniCodeUrl");
        payload.remove("scene");
        payload.remove("envVersion");
        payload.remove("entryGeneratedAt");
        payload.remove("entryStatus");
        Object rawGiftItems = payload.get("giftItems");
        if (!(rawGiftItems instanceof List<?> giftItems)) {
            return;
        }
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        for (Object giftItem : giftItems) {
            if (!(giftItem instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> nextItem = new LinkedHashMap<>(stringMap(map));
            nextItem.remove("giftId");
            sanitizedItems.add(nextItem);
        }
        payload.put("giftItems", sanitizedItems);
    }

    private void sanitizeCouponPackagePayload(Map<String, Object> payload) {
        payload.remove("packageId");
        payload.remove("packageCode");
        payload.remove("publishStatus");
        payload.remove("packageStatus");
        payload.remove("lockStatus");
        payload.remove("packageCostAmount");
        payload.remove("availableStock");
        payload.remove("batchCount");
        payload.remove("instanceCount");
        payload.remove("issuedPackageCount");
        payload.remove("redeemedPackageCount");
        payload.remove("linkedBatchIds");
        payload.remove("linkedActivityIds");
        payload.remove("linkedCampaignIds");
        payload.remove("riskTags");
        payload.remove("memberRecords");
        payload.remove("auditRecords");
        Object rawPackageItems = payload.get("packageItems");
        if (!(rawPackageItems instanceof List<?> items)) {
            return;
        }
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> nextItem = new LinkedHashMap<>(stringMap(map));
            nextItem.remove("itemId");
            sanitizedItems.add(nextItem);
        }
        payload.put("packageItems", sanitizedItems);
    }

    private void validateCouponPackageCreatePayload(Map<String, Object> payload) {
        payload.put("packageName", requireFieldText(payload, "packageName", COUPON_PACKAGE_FIELD_REQUIRED_CODE));
        payload.put("packageType", requireFieldEnum(
                payload,
                "packageType",
                Set.of("normal", "memberBenefit", "festival", "newUser", "birthday", "kcoinExchange"),
                COUPON_PACKAGE_FIELD_REQUIRED_CODE,
                COUPON_PACKAGE_FIELD_INVALID_CODE
        ));
        String stockMode = requireFieldEnum(
                payload,
                "packageStockMode",
                Set.of("finite", "unlimited"),
                COUPON_PACKAGE_FIELD_REQUIRED_CODE,
                COUPON_PACKAGE_FIELD_INVALID_CODE
        );
        payload.put("packageStockMode", stockMode);
        payload.put("claimLimitPerMember", requireFieldPositiveInt(payload, "claimLimitPerMember", COUPON_PACKAGE_FIELD_REQUIRED_CODE, COUPON_PACKAGE_FIELD_INVALID_CODE));
        payload.put("channels", requireFieldStringList(payload, "channels", COUPON_PACKAGE_FIELD_REQUIRED_CODE));
        payload.put("effectiveAt", requireFieldText(payload, "effectiveAt", COUPON_PACKAGE_FIELD_REQUIRED_CODE));
        payload.put("expiredAt", requireFieldText(payload, "expiredAt", COUPON_PACKAGE_FIELD_REQUIRED_CODE));
        if ("finite".equals(stockMode)) {
            payload.put("totalStock", requireFieldPositiveInt(payload, "totalStock", COUPON_PACKAGE_FIELD_REQUIRED_CODE, COUPON_PACKAGE_FIELD_INVALID_CODE));
        } else {
            payload.put("totalStock", 0);
        }

        Object rawPackageItems = payload.get("packageItems");
        if (!(rawPackageItems instanceof List<?> items) || items.isEmpty()) {
            throw new BizException(COUPON_PACKAGE_FIELD_REQUIRED_CODE, "packageItems 不能为空");
        }
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new BizException(COUPON_PACKAGE_FIELD_INVALID_CODE, "packageItems 不合法");
            }
            Map<String, Object> nextItem = new LinkedHashMap<>(stringMap(map));
            nextItem.put("couponTemplateId", requireFieldText(nextItem, "couponTemplateId", COUPON_PACKAGE_FIELD_REQUIRED_CODE));
            nextItem.put("quantity", requireFieldPositiveInt(nextItem, "quantity", COUPON_PACKAGE_FIELD_REQUIRED_CODE, COUPON_PACKAGE_FIELD_INVALID_CODE));
            String validityType = requireFieldEnum(
                    nextItem,
                    "validityType",
                    Set.of("followTemplate", "fixed", "afterIssue"),
                    COUPON_PACKAGE_FIELD_REQUIRED_CODE,
                    COUPON_PACKAGE_FIELD_INVALID_CODE
            );
            nextItem.put("validityType", validityType);
            String effectType = requireFieldEnum(
                    nextItem,
                    "effectType",
                    Set.of("immediate", "fixedHour", "afterDays"),
                    COUPON_PACKAGE_FIELD_REQUIRED_CODE,
                    COUPON_PACKAGE_FIELD_INVALID_CODE
            );
            nextItem.put("effectType", effectType);
            if ("afterIssue".equals(validityType)) {
                nextItem.put("validDaysAfterIssue", requireFieldPositiveInt(nextItem, "validDaysAfterIssue", COUPON_PACKAGE_FIELD_REQUIRED_CODE, COUPON_PACKAGE_FIELD_INVALID_CODE));
            } else {
                nextItem.remove("validDaysAfterIssue");
            }
            if ("fixed".equals(validityType)) {
                nextItem.put("effectStartAt", requireFieldText(nextItem, "effectStartAt", COUPON_PACKAGE_FIELD_REQUIRED_CODE));
                nextItem.put("effectEndAt", requireFieldText(nextItem, "effectEndAt", COUPON_PACKAGE_FIELD_REQUIRED_CODE));
            } else {
                nextItem.remove("effectStartAt");
                nextItem.remove("effectEndAt");
            }
            if ("fixedHour".equals(effectType)) {
                nextItem.put("effectDelayHours", requireFieldIntInRange(nextItem, "effectDelayHours", 0, 23, COUPON_PACKAGE_FIELD_REQUIRED_CODE, COUPON_PACKAGE_FIELD_INVALID_CODE));
            } else {
                nextItem.remove("effectDelayHours");
            }
            if ("afterDays".equals(effectType)) {
                nextItem.put("effectDelayDays", requireFieldPositiveInt(nextItem, "effectDelayDays", COUPON_PACKAGE_FIELD_REQUIRED_CODE, COUPON_PACKAGE_FIELD_INVALID_CODE));
            } else {
                nextItem.remove("effectDelayDays");
            }
            sanitizedItems.add(nextItem);
        }
        payload.put("packageItems", sanitizedItems);
    }

    private void sanitizeCouponTemplatePayload(Map<String, Object> payload) {
        payload.remove("couponTemplateId");
        payload.remove("couponCode");
        Object rawIssueRules = payload.get("issueRules");
        if (!(rawIssueRules instanceof List<?> issueRules)) {
            return;
        }
        List<Object> sanitizedRules = new ArrayList<>(issueRules.size());
        for (Object issueRule : issueRules) {
            if (issueRule instanceof Map<?, ?> map) {
                Map<String, Object> nextRule = new LinkedHashMap<>(stringMap(map));
                nextRule.remove("status");
                sanitizedRules.add(nextRule);
                continue;
            }
            sanitizedRules.add(issueRule);
        }
        payload.put("issueRules", sanitizedRules);
    }

    private void sanitizeIssueTaskPayload(Map<String, Object> payload) {
        payload.remove("taskId");
        payload.remove("targetMemberNo");
        payload.remove("targetMemberName");
        payload.remove("memberVerifyStatus");
        payload.remove("importFileName");
        payload.remove("memberFileList");
        sanitizeIssueTaskItems(payload);
    }

    private void sanitizeIssueTaskItems(Map<String, Object> payload) {
        Object rawIssueItems = payload.get("issueItems");
        if (!(rawIssueItems instanceof List<?> issueItems)) {
            return;
        }
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        for (Object issueItem : issueItems) {
            if (!(issueItem instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> nextItem = new LinkedHashMap<>(stringMap(map));
            String itemType = normalizeIssueItemType(nextItem);
            if ("couponPackage".equals(itemType)) {
                throw new BizException(
                        ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_CODE,
                        ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_MESSAGE
                );
            }
            nextItem.remove("itemId");
            nextItem.remove("couponNos");
            nextItem.remove("packageNos");
            nextItem.remove("recipientStats");
            nextItem.remove("traceId");
            nextItem.remove("businessCode");
            nextItem.remove("nextActions");
            sanitizedItems.add(nextItem);
        }
        payload.put("issueItems", sanitizedItems);
    }

    private void validateIssueTaskCreatePayload(Map<String, Object> payload) {
        payload.put("taskName", requireFieldText(payload, "taskName", ISSUE_TASK_FIELD_REQUIRED_CODE));
        payload.put("batchId", requireFieldText(payload, "batchId", ISSUE_TASK_FIELD_REQUIRED_CODE));
        payload.put("issueMode", requireFieldEnum(
                payload,
                "issueMode",
                Set.of("targeted", "segment", "import", "advisor", "automation"),
                ISSUE_TASK_FIELD_REQUIRED_CODE,
                ISSUE_TASK_FIELD_INVALID_CODE
        ));
        String issueTargetType = requireFieldEnum(
                payload,
                "issueTargetType",
                Set.of("singleMember", "segment", "advisorTask", "automationRule"),
                ISSUE_TASK_FIELD_REQUIRED_CODE,
                ISSUE_TASK_FIELD_INVALID_CODE
        );
        payload.put("issueTargetType", issueTargetType);
        payload.put("relateChannel", requireFieldEnum(
                payload,
                "relateChannel",
                Set.of("manualGift", "campaign", "memberCare", "advisor", "offlineCompensation"),
                ISSUE_TASK_FIELD_REQUIRED_CODE,
                ISSUE_TASK_FIELD_INVALID_CODE
        ));
        payload.put("sendNumber", requireFieldPositiveInt(payload, "sendNumber", ISSUE_TASK_FIELD_REQUIRED_CODE, ISSUE_TASK_FIELD_INVALID_CODE));
        payload.put("validityType", requireFieldEnum(
                payload,
                "validityType",
                Set.of("followBatch", "afterIssue", "fixed"),
                ISSUE_TASK_FIELD_REQUIRED_CODE,
                ISSUE_TASK_FIELD_INVALID_CODE
        ));
        payload.put("effectType", requireFieldEnum(
                payload,
                "effectType",
                Set.of("immediate", "fixedHour", "nextDay", "afterDays"),
                ISSUE_TASK_FIELD_REQUIRED_CODE,
                ISSUE_TASK_FIELD_INVALID_CODE
        ));
        payload.put("duplicateStrategy", requireFieldEnum(
                payload,
                "duplicateStrategy",
                Set.of("skipIssued", "mergeSameBatch", "forceIssue"),
                ISSUE_TASK_FIELD_REQUIRED_CODE,
                ISSUE_TASK_FIELD_INVALID_CODE
        ));
        payload.put("blacklistPolicy", requireFieldEnum(
                payload,
                "blacklistPolicy",
                Set.of("skip", "blockTask", "manualReview"),
                ISSUE_TASK_FIELD_REQUIRED_CODE,
                ISSUE_TASK_FIELD_INVALID_CODE
        ));

        if ("singleMember".equals(issueTargetType)) {
            payload.put("targetMobile", requireFieldText(payload, "targetMobile", ISSUE_TASK_FIELD_REQUIRED_CODE));
        }
        if ("segment".equals(issueTargetType)) {
            payload.put("segmentId", requireFieldText(payload, "segmentId", ISSUE_TASK_FIELD_REQUIRED_CODE));
        }
        String validityType = text(payload.get("validityType"));
        if ("afterIssue".equals(validityType)) {
            payload.put("validDaysAfterIssue", requireFieldPositiveInt(payload, "validDaysAfterIssue", ISSUE_TASK_FIELD_REQUIRED_CODE, ISSUE_TASK_FIELD_INVALID_CODE));
        } else {
            payload.remove("validDaysAfterIssue");
        }
        if ("fixed".equals(validityType)) {
            payload.put("validStartAt", requireFieldText(payload, "validStartAt", ISSUE_TASK_FIELD_REQUIRED_CODE));
            payload.put("validEndAt", requireFieldText(payload, "validEndAt", ISSUE_TASK_FIELD_REQUIRED_CODE));
        } else {
            payload.remove("validStartAt");
            payload.remove("validEndAt");
        }
        String effectType = text(payload.get("effectType"));
        if ("fixedHour".equals(effectType)) {
            payload.put("effectDelayHours", requireFieldIntInRange(payload, "effectDelayHours", 0, 23, ISSUE_TASK_FIELD_REQUIRED_CODE, ISSUE_TASK_FIELD_INVALID_CODE));
        } else {
            payload.remove("effectDelayHours");
        }
        if ("afterDays".equals(effectType)) {
            payload.put("effectDelayDays", requireFieldPositiveInt(payload, "effectDelayDays", ISSUE_TASK_FIELD_REQUIRED_CODE, ISSUE_TASK_FIELD_INVALID_CODE));
        } else {
            payload.remove("effectDelayDays");
        }
        if (booleanValue(payload.get("notifyEnabled"), false)) {
            payload.put("notifyChannels", requireFieldStringList(payload, "notifyChannels", ISSUE_TASK_FIELD_REQUIRED_CODE));
        } else {
            payload.put("notifyChannels", stringList(payload.get("notifyChannels")));
        }
    }

    private void validateClaimActivityPayload(Map<String, Object> payload) {
        Object rawGiftItems = payload.get("giftItems");
        if (!(rawGiftItems instanceof List<?> giftItems)) {
            return;
        }
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        for (Object giftItem : giftItems) {
            if (!(giftItem instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> nextItem = new LinkedHashMap<>(stringMap(map));
            String giftType = trimToNull(text(nextItem.get("giftType")));
            if ("couponPackage".equals(giftType)) {
                throw new BizException(
                        "ADMIN_MARKETING_CLAIM_ACTIVITY_COUPON_PACKAGE_UNSUPPORTED",
                        "券包礼品需要先开放券包批次选择，当前请先使用优惠券批次礼品"
                );
            }
            nextItem.remove("validityType");
            nextItem.remove("effectType");
            nextItem.remove("validDaysAfterIssue");
            nextItem.remove("effectDelayHours");
            nextItem.remove("effectDelayDays");
            nextItem.remove("effectStartAt");
            nextItem.remove("effectEndAt");
            sanitizedItems.add(nextItem);
        }
        payload.put("giftItems", sanitizedItems);
    }

    private void validateClaimActivityCreatePayload(Map<String, Object> payload) {
        payload.put("activityName", requireFieldText(payload, "activityName", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE));
        payload.put("activityType", requireFieldEnum(
                payload,
                "activityType",
                Set.of("couponCenter", "festival", "memberDay", "birthday", "newUser", "repurchase"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        ));
        payload.put("batchId", requireFieldText(payload, "batchId", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE));
        payload.put("placement", requireFieldEnum(
                payload,
                "placement",
                Set.of("couponCenter", "homeMemberBenefits", "mallProductDetail", "ticketDetail", "hotelDetail"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        ));
        payload.put("displayTab", requireFieldEnum(
                payload,
                "displayTab",
                Set.of("recommend", "kcoin", "memberOnly"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        ));
        payload.put("claimMethod", requireFieldEnum(
                payload,
                "claimMethod",
                Set.of("manualClaim", "autoIssue", "pointsExchange"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        ));
        String eligibilityType = requireFieldEnum(
                payload,
                "eligibilityType",
                Set.of("all", "memberLevel", "segment", "tag", "orderCondition"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        );
        payload.put("eligibilityType", eligibilityType);
        String participateLimitType = requireFieldEnum(
                payload,
                "participateLimitType",
                Set.of("unlimited", "total", "period"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        );
        payload.put("participateLimitType", participateLimitType);
        payload.put("giftJoinType", requireFieldEnum(
                payload,
                "giftJoinType",
                Set.of("wholeActivity", "daily"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        ));
        payload.put("giftSendType", requireFieldEnum(
                payload,
                "giftSendType",
                Set.of("random", "all"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        ));
        payload.put("claimLimitPerMember", requireFieldPositiveInt(payload, "claimLimitPerMember", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, CLAIM_ACTIVITY_FIELD_INVALID_CODE));
        payload.put("sortOrder", requireFieldNonNegativeInt(payload, "sortOrder", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, CLAIM_ACTIVITY_FIELD_INVALID_CODE));
        payload.put("startAt", requireFieldText(payload, "startAt", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE));
        payload.put("endAt", requireFieldText(payload, "endAt", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE));

        if (!"all".equals(eligibilityType)) {
            payload.put("eligibilityRules", requireFieldStringList(payload, "eligibilityRules", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE));
        } else {
            payload.put("eligibilityRules", List.of());
        }
        if ("total".equals(participateLimitType)) {
            payload.put("participateLimitTimes", requireFieldPositiveInt(payload, "participateLimitTimes", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, CLAIM_ACTIVITY_FIELD_INVALID_CODE));
        } else if ("period".equals(participateLimitType)) {
            payload.put("participatePeriodDays", requireFieldPositiveInt(payload, "participatePeriodDays", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, CLAIM_ACTIVITY_FIELD_INVALID_CODE));
            payload.put("participateLimitTimes", requireFieldPositiveInt(payload, "participateLimitTimes", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, CLAIM_ACTIVITY_FIELD_INVALID_CODE));
        } else {
            payload.remove("participatePeriodDays");
            payload.remove("participateLimitTimes");
        }

        Object rawGiftItems = payload.get("giftItems");
        if (!(rawGiftItems instanceof List<?> giftItems) || giftItems.isEmpty()) {
            throw new BizException(CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, "giftItems 不能为空");
        }
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        for (Object giftItem : giftItems) {
            if (!(giftItem instanceof Map<?, ?> map)) {
                throw new BizException(CLAIM_ACTIVITY_FIELD_INVALID_CODE, "giftItems 不合法");
            }
            Map<String, Object> nextItem = new LinkedHashMap<>(stringMap(map));
            nextItem.put("giftType", requireFieldEnum(
                    nextItem,
                    "giftType",
                    Set.of("coupon"),
                    CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                    CLAIM_ACTIVITY_FIELD_INVALID_CODE
            ));
            nextItem.put("giftObjectId", requireFieldText(nextItem, "giftObjectId", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE));
            nextItem.put("giftTotalCount", requireFieldPositiveInt(nextItem, "giftTotalCount", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, CLAIM_ACTIVITY_FIELD_INVALID_CODE));
            nextItem.put("sendNumber", requireFieldPositiveInt(nextItem, "sendNumber", CLAIM_ACTIVITY_FIELD_REQUIRED_CODE, CLAIM_ACTIVITY_FIELD_INVALID_CODE));
            sanitizedItems.add(nextItem);
        }
        payload.put("giftItems", sanitizedItems);
    }

    private void sanitizeCouponPackageGrantPayload(Map<String, Object> payload) {
        payload.remove("items");
        payload.remove("couponItems");
        payload.remove("packageItems");
    }

    private void sanitizeCouponPackageBatchPayload(Map<String, Object> payload) {
        payload.remove("batchId");
        payload.remove("templateId");
        payload.remove("templateTitle");
        payload.remove("couponTemplateId");
        payload.remove("batchType");
        payload.remove("externalBatchNo");
        payload.remove("packageCode");
        payload.remove("packageStatus");
        payload.remove("availableStock");
        payload.remove("lockedStock");
        payload.remove("issuedPackageCount");
        payload.remove("instanceCount");
        payload.remove("usedBudgetAmount");
        payload.remove("approvalStatus");
        payload.remove("batchStatus");
        payload.remove("riskLevel");
        payload.remove("thirdPartyBindStatus");
        payload.remove("linkedActivityIds");
        payload.remove("linkedTaskIds");
        payload.remove("auditRecords");
    }

    private void validateCouponPackageBatchCreatePayload(Map<String, Object> payload) {
        payload.put("batchName", requireFieldText(payload, "batchName", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE));
        String stockLimitMode = requireFieldEnum(
                payload,
                "stockLimitMode",
                Set.of("finite", "unlimited"),
                COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE,
                COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE
        );
        payload.put("stockLimitMode", stockLimitMode);
        payload.put("sendNumber", requireFieldPositiveInt(payload, "sendNumber", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE, COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE));
        payload.put("budgetAmount", requireFieldNonNegativeInt(payload, "budgetAmount", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE, COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE));
        payload.put("validityType", requireFieldEnum(
                payload,
                "validityType",
                Set.of("followTemplate", "fixed", "afterIssue"),
                COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE,
                COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE
        ));
        payload.put("effectType", requireFieldEnum(
                payload,
                "effectType",
                Set.of("immediate", "fixedHour", "nextDay", "afterDays"),
                COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE,
                COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE
        ));
        payload.put("startAt", requireFieldText(payload, "startAt", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE));
        payload.put("endAt", requireFieldText(payload, "endAt", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE));
        payload.put("channels", requireFieldStringList(payload, "channels", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE));
        payload.put("settlementSubject", requireFieldText(payload, "settlementSubject", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE));
        if ("finite".equals(stockLimitMode)) {
            payload.put("totalStock", requireFieldPositiveInt(payload, "totalStock", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE, COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE));
        } else {
            payload.put("totalStock", 0);
        }
        String validityType = text(payload.get("validityType"));
        if ("afterIssue".equals(validityType)) {
            payload.put("validDaysAfterIssue", requireFieldPositiveInt(payload, "validDaysAfterIssue", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE, COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE));
        } else {
            payload.remove("validDaysAfterIssue");
        }
        String effectType = text(payload.get("effectType"));
        if ("fixedHour".equals(effectType)) {
            payload.put("effectDelayHours", requireFieldIntInRange(payload, "effectDelayHours", 0, 23, COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE, COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE));
        } else {
            payload.remove("effectDelayHours");
        }
        if ("afterDays".equals(effectType)) {
            payload.put("effectDelayDays", requireFieldPositiveInt(payload, "effectDelayDays", COUPON_PACKAGE_BATCH_FIELD_REQUIRED_CODE, COUPON_PACKAGE_BATCH_FIELD_INVALID_CODE));
        } else {
            payload.remove("effectDelayDays");
        }
    }

    private void sanitizeCouponBatchCreatePayload(Map<String, Object> payload) {
        payload.remove("batchId");
        String templateId = requireCouponBatchText(payload, "templateId");
        MarketingAdminRecords.MarketingRecord template = resolveCouponBatchTemplate(templateId);
        payload.put("templateId", templateId);
        payload.put("templateTitle", couponBatchTemplateTitle(template, templateId));

        payload.put("batchName", requireCouponBatchText(payload, "batchName"));
        payload.put("batchType", requireCouponBatchEnum(
                payload,
                "batchType",
                Set.of("claim", "targeted", "automation", "offline", "import")
        ));
        String stockLimitMode = requireCouponBatchEnum(
                payload,
                "stockLimitMode",
                Set.of("finite", "unlimited")
        );
        payload.put("stockLimitMode", stockLimitMode);
        payload.put("sendNumber", requireCouponBatchPositiveInt(payload, "sendNumber"));
        payload.put("budgetAmount", requireCouponBatchNonNegativeInt(payload, "budgetAmount"));
        String validityType = requireCouponBatchEnum(
                payload,
                "validityType",
                Set.of("followTemplate", "fixed", "afterIssue")
        );
        payload.put("validityType", validityType);
        String effectType = requireCouponBatchEnum(
                payload,
                "effectType",
                Set.of("immediate", "fixedHour", "nextDay", "afterDays")
        );
        payload.put("effectType", effectType);
        payload.put("startAt", requireCouponBatchText(payload, "startAt"));
        payload.put("channels", requireCouponBatchStringList(payload, "channels"));

        if ("finite".equals(stockLimitMode)) {
            payload.put("totalStock", requireCouponBatchPositiveInt(payload, "totalStock"));
        } else {
            payload.put("totalStock", 0);
        }
        if ("afterIssue".equals(validityType)) {
            payload.put("validDaysAfterIssue", requireCouponBatchPositiveInt(payload, "validDaysAfterIssue"));
        } else {
            payload.remove("validDaysAfterIssue");
        }
        if ("fixedHour".equals(effectType)) {
            payload.put("effectDelayHours", requireCouponBatchIntInRange(payload, "effectDelayHours", 0, 23));
        } else {
            payload.remove("effectDelayHours");
        }
        if ("afterDays".equals(effectType)) {
            payload.put("effectDelayDays", requireCouponBatchPositiveInt(payload, "effectDelayDays"));
        } else {
            payload.remove("effectDelayDays");
        }
    }

    private String requireCouponBatchText(Map<String, Object> payload, String field) {
        String value = trimToNull(text(payload.get(field)));
        if (!StringUtils.hasText(value)) {
            throw new BizException(COUPON_BATCH_FIELD_REQUIRED_CODE, field + " 不能为空");
        }
        return value;
    }

    private String requireCouponBatchEnum(Map<String, Object> payload, String field, Set<String> allowedValues) {
        String value = requireCouponBatchText(payload, field);
        if (!allowedValues.contains(value)) {
            throw new BizException(COUPON_BATCH_FIELD_INVALID_CODE, field + " 不合法");
        }
        return value;
    }

    private int requireCouponBatchPositiveInt(Map<String, Object> payload, String field) {
        Integer value = parseInteger(payload.get(field));
        if (value == null) {
            throw new BizException(COUPON_BATCH_FIELD_REQUIRED_CODE, field + " 不能为空");
        }
        if (value < 1) {
            throw new BizException(COUPON_BATCH_FIELD_INVALID_CODE, field + " 需大于 0");
        }
        return value;
    }

    private int requireCouponBatchNonNegativeInt(Map<String, Object> payload, String field) {
        Integer value = parseInteger(payload.get(field));
        if (value == null) {
            throw new BizException(COUPON_BATCH_FIELD_REQUIRED_CODE, field + " 不能为空");
        }
        if (value < 0) {
            throw new BizException(COUPON_BATCH_FIELD_INVALID_CODE, field + " 不能小于 0");
        }
        return value;
    }

    private int requireCouponBatchIntInRange(Map<String, Object> payload, String field, int min, int max) {
        Integer value = parseInteger(payload.get(field));
        if (value == null) {
            throw new BizException(COUPON_BATCH_FIELD_REQUIRED_CODE, field + " 不能为空");
        }
        if (value < min || value > max) {
            throw new BizException(COUPON_BATCH_FIELD_INVALID_CODE, field + " 不合法");
        }
        return value;
    }

    private List<String> requireCouponBatchStringList(Map<String, Object> payload, String field) {
        if (!(payload.get(field) instanceof Collection<?> collection)) {
            throw new BizException(COUPON_BATCH_FIELD_REQUIRED_CODE, field + " 不能为空");
        }
        List<String> values = new ArrayList<>();
        for (Object item : collection) {
            String text = trimToNull(item == null ? null : String.valueOf(item));
            if (StringUtils.hasText(text)) {
                values.add(text);
            }
        }
        if (values.isEmpty()) {
            throw new BizException(COUPON_BATCH_FIELD_REQUIRED_CODE, field + " 不能为空");
        }
        return values;
    }

    private String requireFieldText(Map<String, Object> payload, String field, String requiredCode) {
        String value = trimToNull(text(payload.get(field)));
        if (!StringUtils.hasText(value)) {
            throw new BizException(requiredCode, field + " 不能为空");
        }
        return value;
    }

    private String requireFieldEnum(
            Map<String, Object> payload,
            String field,
            Set<String> allowedValues,
            String requiredCode,
            String invalidCode
    ) {
        String value = requireFieldText(payload, field, requiredCode);
        if (!allowedValues.contains(value)) {
            throw new BizException(invalidCode, field + " 不合法");
        }
        return value;
    }

    private int requireFieldPositiveInt(Map<String, Object> payload, String field, String requiredCode, String invalidCode) {
        Integer value = parseInteger(payload.get(field));
        if (value == null) {
            throw new BizException(requiredCode, field + " 不能为空");
        }
        if (value < 1) {
            throw new BizException(invalidCode, field + " 需大于 0");
        }
        return value;
    }

    private int requireFieldNonNegativeInt(Map<String, Object> payload, String field, String requiredCode, String invalidCode) {
        Integer value = parseInteger(payload.get(field));
        if (value == null) {
            throw new BizException(requiredCode, field + " 不能为空");
        }
        if (value < 0) {
            throw new BizException(invalidCode, field + " 不能小于 0");
        }
        return value;
    }

    private int requireFieldIntInRange(
            Map<String, Object> payload,
            String field,
            int min,
            int max,
            String requiredCode,
            String invalidCode
    ) {
        Integer value = parseInteger(payload.get(field));
        if (value == null) {
            throw new BizException(requiredCode, field + " 不能为空");
        }
        if (value < min || value > max) {
            throw new BizException(invalidCode, field + " 不合法");
        }
        return value;
    }

    private List<String> requireFieldStringList(Map<String, Object> payload, String field, String requiredCode) {
        if (!(payload.get(field) instanceof Collection<?> collection)) {
            throw new BizException(requiredCode, field + " 不能为空");
        }
        List<String> values = new ArrayList<>();
        for (Object item : collection) {
            String next = trimToNull(item == null ? null : String.valueOf(item));
            if (StringUtils.hasText(next)) {
                values.add(next);
            }
        }
        if (values.isEmpty()) {
            throw new BizException(requiredCode, field + " 不能为空");
        }
        return values;
    }

    private Map<String, Object> sanitizeCouponCodeGeneratePayload(Map<String, Object> payload) {
        Map<String, Object> next = new LinkedHashMap<>(payload);
        next.remove("successCount");
        next.remove("failedCount");
        next.remove("fileName");
        return next;
    }

    private Map<String, Object> sanitizeCouponCodeImportPayload(Map<String, Object> payload) {
        Map<String, Object> next = new LinkedHashMap<>(payload);
        next.remove("successCount");
        next.remove("failedCount");
        return next;
    }

    private String resolveRequestedCouponCodePrefix(Map<String, Object> payload) {
        String requested = trimToNull(text(payload.get("codePrefix")));
        return StringUtils.hasText(requested) ? requested : resolveCouponCodePrefix(payload);
    }

    private String resolveCouponCodePrefix(Map<String, Object> payload) {
        String seed = firstText(
                text(payload.get("batchId")),
                text(payload.get("codeBatchId")),
                text(payload.get("batchNo")),
                text(payload.get("importBatchNo")),
                text(payload.get("externalBatchNo")),
                "HKP"
        );
        String normalized = seed.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (!StringUtils.hasText(normalized)) {
            return "HKP";
        }
        return normalized.length() > 12 ? normalized.substring(0, 12) : normalized;
    }

    private MarketingAdminRecords.MarketingRecord resolveCouponBatchTemplate(String templateId) {
        MarketingRow couponTemplate = marketingAdminMapper.findRecordByIdentity(RecordType.COUPON_TEMPLATE.tableName(), templateId);
        if (couponTemplate != null) {
            return toRecord(RecordType.COUPON_TEMPLATE, couponTemplate);
        }
        MarketingRow couponPackage = marketingAdminMapper.findRecordByIdentity(RecordType.COUPON_PACKAGE.tableName(), templateId);
        if (couponPackage != null) {
            return toRecord(RecordType.COUPON_PACKAGE, couponPackage);
        }
        throw new BizException("ADMIN_MARKETING_RECORD_NOT_FOUND", "营销配置不存在");
    }

    private String couponBatchTemplateTitle(Map<String, Object> template, String templateId) {
        return firstText(
                text(template.get("title")),
                text(template.get("packageName")),
                text(template.get("couponCode")),
                text(template.get("packageCode")),
                templateId
        );
    }

    private MarketingAdminRecords.MarketingRecord persist(
            RecordType type,
            String recordId,
            Map<String, Object> payload,
            OffsetDateTime now,
            boolean create
    ) {
        Map<String, Object> next = new LinkedHashMap<>(payload);
        next.put(type.idKey(), recordId);
        applyDefaults(type, recordId, next, now, create);
        String title = title(type, next);
        String publishStatus = normalizePublishStatus(firstNonBlank(text(next.get("publishStatus")), "draft"));
        String status = trimToNull(status(type, next));
        int affected = marketingAdminMapper.upsertRecord(
                type.tableName(),
                recordId,
                title,
                publishStatus,
                status,
                writeJson(next),
                normalizeOperator(text(next.get("operator"))),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MARKETING_SAVE_FAILED", "保存营销配置失败");
        }
        if (type == RecordType.COUPON_TEMPLATE) {
            syncPromotionCouponTemplate(recordId, next, now);
        }
        return detail(type, recordId);
    }

    private void syncPromotionCouponTemplate(String recordId, Map<String, Object> payload, OffsetDateTime now) {
        String templateNo = firstText(
                text(payload.get("couponTemplateId")),
                text(payload.get("couponCode")),
                text(payload.get("templateId")),
                recordId
        );
        String targetScope = promotionTargetScope(payload);
        String targetIds = promotionTargetIdsJson(payload, targetScope);
        OffsetDateTime issueStartAt = firstApiTime(
                now.minusMinutes(1),
                text(payload.get("issueStartAt")),
                text(payload.get("startAt")),
                text(payload.get("effectiveAt"))
        );
        OffsetDateTime issueEndAt = firstApiTime(
                now.plusYears(20),
                text(payload.get("issueEndAt")),
                text(payload.get("endAt")),
                text(payload.get("expiredAt")),
                text(payload.get("validEndAt"))
        );
        if (!issueEndAt.isAfter(issueStartAt)) {
            issueEndAt = issueStartAt.plusYears(20);
        }
        OffsetDateTime validStartAt = firstApiTime(
                issueStartAt,
                text(payload.get("validStartAt")),
                text(payload.get("startAt")),
                text(payload.get("effectiveAt"))
        );
        OffsetDateTime validEndAt = firstApiTime(
                issueEndAt,
                text(payload.get("validEndAt")),
                text(payload.get("endAt")),
                text(payload.get("expiredAt"))
        );
        if (!validEndAt.isAfter(validStartAt)) {
            validEndAt = validStartAt.plusYears(20);
        }
        marketingAdminMapper.upsertPromotionCouponTemplate(
                templateNo,
                title(RecordType.COUPON_TEMPLATE, payload),
                promotionSceneTypeForWrite(payload),
                promotionCouponType(text(payload.get("couponType"))),
                promotionTemplateStatus(payload),
                longValue(firstNonNull(
                        payload.get("thresholdAmountCent"),
                        payload.get("thresholdAmount"),
                        payload.get("minSpendCent"),
                        payload.get("conditionAmountCent")
                ), 0L),
                longValue(firstNonNull(
                        payload.get("discountAmountCent"),
                        payload.get("discountAmount"),
                        payload.get("faceValueCent"),
                        payload.get("amountCent"),
                        payload.get("amount")
                ), 0L),
                promotionDiscountPercent(payload),
                promotionMaxDiscountCent(payload),
                promotionValidityType(payload),
                positiveOptionalInt(firstNonNull(payload.get("validDaysAfterClaim"), payload.get("validDaysAfterIssue"))),
                targetScope,
                targetIds,
                trimToNull(firstText(text(payload.get("mutualGroupCode")), text(payload.get("mutexGroup")), text(payload.get("stackingPolicyId")))),
                booleanValue(payload.get("stackable"), true) ? "STACKABLE" : "EXCLUSIVE",
                booleanValue(payload.get("holidayAvailable"), true),
                issueStartAt,
                issueEndAt,
                validStartAt,
                validEndAt,
                positiveOptionalInt(firstNonNull(payload.get("totalStock"), payload.get("stockTotal"))),
                positiveOptionalInt(firstNonNull(payload.get("claimLimitPerMember"), payload.get("perUserLimit"))),
                firstText(text(payload.get("description")), text(payload.get("remark"))),
                normalizeOperator(text(payload.get("operator"))),
                now
        );
    }

    private String promotionValidityType(Map<String, Object> payload) {
        String validityType = trimToNull(text(payload.get("validityType")));
        if (!StringUtils.hasText(validityType)) {
            return "FIXED";
        }
        return "afterClaim".equalsIgnoreCase(validityType) ? "AFTER_CLAIM" : "FIXED";
    }

    private String promotionTargetScope(Map<String, Object> payload) {
        String explicit = normalizePromotionTargetScope(text(payload.get("targetScope")));
        if (StringUtils.hasText(explicit)) {
            return explicit;
        }
        List<String> targetIds = stringList(firstNonNull(payload.get("targetIds"), payload.get("applicableObjectIds")));
        if (targetIds.isEmpty()) {
            return "delivery".equalsIgnoreCase(text(payload.get("couponType"))) ? "FREIGHT" : "ORDER";
        }
        return inferPromotionTargetScope(targetIds, text(payload.get("couponType")));
    }

    private String normalizePromotionTargetScope(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case "ORDER", "ITEM", "SKU", "CATEGORY", "BRAND", "FREIGHT" -> normalized.toUpperCase(Locale.ROOT);
            default -> null;
        };
    }

    private String inferPromotionTargetScope(List<String> targetIds, String couponType) {
        if ("delivery".equalsIgnoreCase(couponType)) {
            return "FREIGHT";
        }
        for (String targetId : targetIds) {
            String normalized = targetId == null ? "" : targetId.toLowerCase(Locale.ROOT);
            if (normalized.contains("sku")) {
                return "SKU";
            }
            if (normalized.contains("category") || normalized.contains("cat_")) {
                return "CATEGORY";
            }
            if (normalized.contains("brand")) {
                return "BRAND";
            }
            if (normalized.contains("freight") || normalized.contains("delivery") || normalized.contains("shipping")) {
                return "FREIGHT";
            }
        }
        return "ITEM";
    }

    private String promotionTargetIdsJson(Map<String, Object> payload, String targetScope) {
        List<String> targetIds = new ArrayList<>(new LinkedHashSet<>(stringList(firstNonNull(
                payload.get("targetIds"),
                payload.get("applicableObjectIds")
        ))));
        if (targetIds.isEmpty() || "ORDER".equals(targetScope)) {
            return null;
        }
        return writeJsonValue(targetIds, List.of());
    }

    private String promotionSceneTypeForWrite(Map<String, Object> payload) {
        LinkedHashSet<String> sceneTypes = new LinkedHashSet<>();
        addSceneType(sceneTypes, text(payload.get("sceneType")));
        addSceneType(sceneTypes, text(payload.get("businessType")));
        stringList(payload.get("applicableBusinessTypes")).forEach(value -> addSceneType(sceneTypes, value));
        stringList(payload.get("applicableSceneTypes")).forEach(value -> addSceneType(sceneTypes, value));
        if (sceneTypes.isEmpty() || sceneTypes.contains("ALL") || sceneTypes.size() > 1) {
            return "ALL";
        }
        return sceneTypes.iterator().next();
    }

    private void addSceneType(Set<String> sceneTypes, String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return;
        }
        String normalized = crmSceneTypeForWrite(trimmed);
        if (StringUtils.hasText(normalized)) {
            sceneTypes.add(normalized);
        }
    }

    private BigDecimal promotionDiscountPercent(Map<String, Object> payload) {
        BigDecimal parsed = decimalValue(firstNonNull(
                payload.get("discountPercent"),
                payload.get("discountRate")
        ));
        if (parsed == null || parsed.signum() <= 0) {
            return null;
        }
        BigDecimal normalized = parsed.compareTo(BigDecimal.TEN) <= 0
                ? parsed.multiply(BigDecimal.TEN)
                : parsed;
        return normalized.setScale(2, RoundingMode.HALF_UP);
    }

    private Long promotionMaxDiscountCent(Map<String, Object> payload) {
        Object value = firstNonNull(
                payload.get("maxDiscountCent"),
                payload.get("discountUpperAmountCent"),
                payload.get("discountUpperAmount")
        );
        if (value == null) {
            return null;
        }
        long parsed = longValue(value, -1L);
        return parsed >= 0 ? parsed : null;
    }

    private void upsertCrmIssueTask(String taskId, Map<String, Object> payload, OffsetDateTime now, String source) {
        String issueMode = normalizedIssueMode(payload, recipientPhones(payload).size());
        int affected = marketingAdminMapper.upsertIssueTask(
            taskId,
            title(RecordType.ISSUE_TASK, payload),
            crmIssueType(issueMode, source),
            crmTargetScope(issueMode),
            firstText(text(payload.get("couponTemplateId")), text(payload.get("templateId")), firstListText(payload.get("couponTemplateIds")), ""),
            Math.max(0, intValue(payload.get("estimatedMembers"), intValue(payload.get("targetMemberCount"), 0))),
            Math.max(0, intValue(payload.get("successCount"), 0)),
            Math.max(0, intValue(payload.get("failCount"), 0)),
            Math.max(0, intValue(payload.get("skippedCount"), 0)),
            crmTaskStatus(text(payload.get("taskStatus"))),
            crmIssueChannel(source),
            writeCrmJson(payload),
                normalizeOperator(text(payload.get("operator"))),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MARKETING_ISSUE_TASK_SAVE_FAILED", "保存 CRM 发券任务失败");
        }
    }

    private void syncPromotionMemberCoupon(
            String couponNo,
            String templateNo,
            MemberProfileRow member,
            String sceneType,
            Map<String, Object> payload,
            OffsetDateTime expiredAt,
            OffsetDateTime now
    ) {
        String userId = member == null ? null : trimToNull(member.externalUserId());
        if (!StringUtils.hasText(userId)) {
            return;
        }
        marketingAdminMapper.upsertPromotionMemberCoupon(
                couponNo,
                templateNo,
                userId,
                crmSceneTypeForWrite(sceneType),
                "AVAILABLE",
                expiredAt,
                promotionCouponSource(text(payload.get("source"))),
                firstText(text(payload.get("sourceName")), text(payload.get("taskName")), text(payload.get("packageName"))),
                trimToNull(firstText(text(payload.get("packageNo")), text(payload.get("packageRecordNo")))),
                now
        );
    }

    private boolean backfillPromotionMemberCouponFromInstance(CouponInstanceRow row, OffsetDateTime now) {
        String memberNo = trimToNull(row.memberNo());
        if (!StringUtils.hasText(memberNo)) {
            return false;
        }
        MemberProfileRow member = marketingAdminMapper.findMemberProfileByMemberNo(memberNo);
        if (member == null || !StringUtils.hasText(trimToNull(member.externalUserId()))) {
            return false;
        }
        Map<String, Object> payload = readPayload(row.payload());
        String source = firstText(text(payload.get("source")), row.source());
        marketingAdminMapper.upsertPromotionMemberCoupon(
                row.couponNo(),
                row.couponTemplateId(),
                trimToNull(member.externalUserId()),
                crmSceneTypeForWrite(row.sceneType()),
                firstText(row.couponStatus(), "AVAILABLE"),
                row.expiredAt(),
                promotionCouponSource(source),
                firstText(
                        text(payload.get("sourceName")),
                        text(payload.get("issueSceneName")),
                        text(payload.get("taskName")),
                        text(payload.get("packageName")),
                        row.source()
                ),
                trimToNull(firstText(text(payload.get("packageNo")), text(payload.get("packageRecordNo")))),
                now
        );
        return true;
    }

    private void requirePromotionBindableMember(MemberProfileRow member) {
        if (member == null || !StringUtils.hasText(trimToNull(member.externalUserId()))) {
            throw new BizException(MEMBER_EXTERNAL_USER_ID_REQUIRED_CODE, MEMBER_EXTERNAL_USER_ID_REQUIRED_MESSAGE);
        }
    }

    private List<CouponIssueItem> resolveCouponIssueItems(List<CouponIssueItem> items, Map<String, Object> taskPayload) {
        if (items.isEmpty()) {
            return items;
        }
        Map<String, Map<String, Object>> batchPayloadCache = new HashMap<>();
        Map<String, Map<String, Object>> templatePayloadCache = new HashMap<>();
        List<CouponIssueItem> resolvedItems = new ArrayList<>(items.size());
        for (CouponIssueItem item : items) {
            Map<String, Object> payload = new LinkedHashMap<>(item.payload());
            String batchId = trimToNull(firstText(
                    item.batchId(),
                    text(payload.get("batchId")),
                    text(payload.get("couponBatchId")),
                    text(taskPayload.get("batchId"))
            ));
            String templateId = trimToNull(firstText(
                    item.couponTemplateId(),
                    text(payload.get("couponTemplateId")),
                    text(payload.get("templateId")),
                    text(taskPayload.get("couponTemplateId")),
                    text(taskPayload.get("templateId"))
            ));
            String templateName = trimToNull(firstText(
                    text(payload.get("couponTemplateName")),
                    text(payload.get("templateName")),
                    text(taskPayload.get("couponTemplateName")),
                    text(taskPayload.get("templateName"))
            ));
            String batchTitle = trimToNull(firstText(
                    text(payload.get("batchTitle")),
                    text(payload.get("batchName")),
                    text(taskPayload.get("batchTitle")),
                    text(taskPayload.get("batchName"))
            ));

            Map<String, Object> batchPayload = cachedRecordPayload(batchPayloadCache, RecordType.COUPON_BATCH, batchId);
            if (isPlaceholderCouponTemplateId(templateId)) {
                templateId = trimToNull(firstText(
                        text(batchPayload.get("templateId")),
                        text(batchPayload.get("couponTemplateId")),
                        templateId
                ));
            }
            if (!StringUtils.hasText(batchTitle) || "发券批次".equals(batchTitle)) {
                batchTitle = firstText(text(batchPayload.get("batchName")), text(batchPayload.get("templateTitle")), batchTitle);
            }
            if (!StringUtils.hasText(templateName) || "优惠券模板".equals(templateName)) {
                templateName = firstText(text(batchPayload.get("templateTitle")), templateName);
            }

            Map<String, Object> templatePayload = cachedRecordPayload(templatePayloadCache, RecordType.COUPON_TEMPLATE, templateId);
            if (!StringUtils.hasText(templateName) || "优惠券模板".equals(templateName)) {
                templateName = firstText(title(RecordType.COUPON_TEMPLATE, templatePayload), text(templatePayload.get("couponCode")), templateName);
            }

            String normalizedTemplateId = firstText(templateId, "coupon_template");
            String normalizedBatchId = firstText(batchId, "batch_default");
            payload.put("couponTemplateId", normalizedTemplateId);
            payload.put("couponTemplateName", firstText(templateName, text(batchPayload.get("templateTitle")), "优惠券模板"));
            payload.put("batchId", normalizedBatchId);
            if (StringUtils.hasText(batchTitle)) {
                payload.put("batchTitle", batchTitle);
            }
            resolvedItems.add(new CouponIssueItem(normalizedTemplateId, normalizedBatchId, item.quantity(), payload));
        }
        return resolvedItems;
    }

    private Map<String, Object> cachedRecordPayload(
            Map<String, Map<String, Object>> cache,
            RecordType type,
            String identity
    ) {
        String normalizedIdentity = trimToNull(identity);
        if (!StringUtils.hasText(normalizedIdentity)) {
            return Map.of();
        }
        Map<String, Object> cached = cache.get(normalizedIdentity);
        if (cached != null) {
            return cached;
        }
        MarketingRow row = marketingAdminMapper.findRecordByIdentity(type.tableName(), normalizedIdentity);
        Map<String, Object> payload = row == null ? Map.of() : readPayload(row.payload());
        cache.put(normalizedIdentity, payload);
        return payload;
    }

    private boolean isPlaceholderCouponTemplateId(String templateId) {
        String normalized = trimToNull(templateId);
        return !StringUtils.hasText(normalized) || "coupon_template".equals(normalized);
    }

    private IssueExecutionResult issueCouponInstances(
            String taskId,
            String source,
            List<MemberProfileRow> members,
            List<CouponIssueItem> items,
            Map<String, Object> taskPayload,
            OffsetDateTime now
    ) {
        int successCount = 0;
        int failCount = 0;
        int skippedCount = 0;
        List<String> couponNos = new ArrayList<>();
        List<CouponIssueItem> resolvedItems = resolveCouponIssueItems(items, taskPayload);
        String operator = normalizeOperator(text(taskPayload.get("operator")));
        OffsetDateTime expiredAt = parseApiTime(firstNonBlank(
                text(taskPayload.get("expiredAt")),
                text(taskPayload.get("validUntil")),
                text(taskPayload.get("endAt"))
        ));
        for (MemberProfileRow member : members) {
            for (CouponIssueItem item : resolvedItems) {
                for (int index = 0; index < item.quantity(); index++) {
                    if (!StringUtils.hasText(trimToNull(member.externalUserId()))) {
                        String recipientId = "recipient_" + UUID.randomUUID().toString().replace("-", "");
                        Map<String, Object> failurePayload = new LinkedHashMap<>(taskPayload);
                        failurePayload.put("recipientId", recipientId);
                        failurePayload.put("memberNo", member.memberNo());
                        failurePayload.put("memberPhone", member.memberPhone());
                        failurePayload.put("couponTemplateId", item.couponTemplateId());
                        failurePayload.put("batchId", item.batchId());
                        failurePayload.put("source", source);
                        failurePayload.put("failureCode", MEMBER_EXTERNAL_USER_ID_REQUIRED_CODE);
                        failurePayload.put("failureReason", MEMBER_EXTERNAL_USER_ID_REQUIRED_MESSAGE);
                        marketingAdminMapper.insertIssueRecipient(
                                recipientId,
                                taskId,
                                0,
                                member.memberNo(),
                                member.memberPhone(),
                                null,
                                item.couponTemplateId(),
                                "FAILED",
                                MEMBER_EXTERNAL_USER_ID_REQUIRED_MESSAGE,
                                writeCrmJson(failurePayload),
                                now
                        );
                        marketingAdminMapper.insertIssueFlowLog(
                                newFlowNo(),
                                taskId,
                                recipientId,
                                null,
                                "COUPON_SKIPPED",
                                "FAILED",
                                MEMBER_EXTERNAL_USER_ID_REQUIRED_MESSAGE,
                                writeCrmJson(failurePayload),
                                operator,
                                now
                        );
                        failCount++;
                        continue;
                    }
                    String couponNo = newCouponNo();
                    String recipientId = "recipient_" + UUID.randomUUID().toString().replace("-", "");
                    Map<String, Object> payload = new LinkedHashMap<>(item.payload());
                    copyPayloadIfAbsent(payload, taskPayload,
                            "activityId",
                            "activityName",
                            "packageNo",
                            "packageId",
                            "packageName",
                            "couponTemplateName",
                            "templateName",
                            "batchTitle",
                            "brandId",
                            "brandName",
                            "sourceName",
                            "sourceId",
                            "businessType",
                            "sceneType"
                    );
                    payload.put("couponTemplateId", item.couponTemplateId());
                    payload.put("batchId", item.batchId());
                    payload.put("issueTaskId", taskId);
                    payload.put("taskId", taskId);
                    payload.put("recipientId", recipientId);
                    payload.put("couponNo", couponNo);
                    payload.put("memberNo", member.memberNo());
                    payload.put("source", source);
                    payload.putIfAbsent("sourceId", taskId);
                    payload.putIfAbsent("sourceName", firstText(
                            text(taskPayload.get("sourceName")),
                            text(taskPayload.get("taskName")),
                            text(taskPayload.get("activityName")),
                            text(taskPayload.get("packageName")),
                            source
                    ));
                    payload.putIfAbsent("operatorName", operator);
                    payload.putIfAbsent("operationRecords", List.of(operationRecord("issueCoupon", "会员券实例已生成")));
                    String sceneType = crmSceneTypeForWrite(firstNonBlank(text(payload.get("businessType")), text(payload.get("sceneType"))));
                    int inserted = marketingAdminMapper.insertCouponInstance(
                            couponNo,
                            recipientId,
                            member.memberNo(),
                            item.couponTemplateId(),
                            taskId,
                            "AVAILABLE",
                            now,
                            expiredAt,
                            sceneType,
                            source,
                            writeCrmJson(payload),
                            now
                    );
                    if (inserted <= 0) {
                        skippedCount++;
                        continue;
                    }
                    syncPromotionMemberCoupon(couponNo, item.couponTemplateId(), member, sceneType, payload, expiredAt, now);
                    marketingAdminMapper.insertIssueRecipient(
                            recipientId,
                            taskId,
                            0,
                            member.memberNo(),
                            member.memberPhone(),
                            couponNo,
                            item.couponTemplateId(),
                            "SUCCESS",
                            null,
                            writeCrmJson(payload),
                            now
                    );
                    marketingAdminMapper.insertIssueFlowLog(
                            newFlowNo(),
                            taskId,
                            recipientId,
                            couponNo,
                            "COUPON_ISSUED",
                            "SUCCESS",
                            "会员券实例已生成",
                            writeCrmJson(payload),
                            operator,
                            now
                    );
                    successCount++;
                    couponNos.add(couponNo);
                }
            }
        }
        return new IssueExecutionResult(successCount, failCount, skippedCount, couponNos);
    }

    private void insertMissingMemberRecipients(
            String taskId,
            List<String> phones,
            List<MemberProfileRow> members,
            String source,
            Map<String, Object> taskPayload,
            List<CouponIssueItem> items,
            OffsetDateTime now
    ) {
        Set<String> resolvedPhones = new LinkedHashSet<>();
        for (MemberProfileRow member : members) {
            String phone = normalizePhone(member.memberPhone());
            if (StringUtils.hasText(phone)) {
                resolvedPhones.add(phone);
            }
        }
        for (String phone : phones) {
            if (resolvedPhones.contains(phone)) {
                continue;
            }
            for (CouponIssueItem item : items) {
                int quantity = Math.max(1, item.quantity());
                for (int index = 0; index < quantity; index++) {
                    String recipientId = "recipient_" + UUID.randomUUID().toString().replace("-", "");
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("taskId", taskId);
                    payload.put("maskedPhone", maskPhone(phone));
                    payload.put("source", source);
                    payload.put("batchId", item.batchId());
                    payload.put("couponTemplateId", item.couponTemplateId());
                    marketingAdminMapper.insertIssueRecipient(
                            recipientId,
                            taskId,
                            0,
                            null,
                            phone,
                            null,
                            item.couponTemplateId(),
                            "FAILED",
                            "手机号未匹配到可用会员",
                            writeCrmJson(payload),
                            now
                    );
                    marketingAdminMapper.insertIssueFlowLog(
                            newFlowNo(),
                            taskId,
                            recipientId,
                            null,
                            "COUPON_ISSUE_FAILED",
                            "FAILED",
                            "手机号未匹配到可用会员",
                            writeCrmJson(payload),
                            normalizeOperator(text(taskPayload.get("operator"))),
                            now
                    );
                }
            }
        }
    }

    private List<MemberProfileRow> resolveMembersForPhones(List<String> phones) {
        if (phones.isEmpty()) {
            return List.of();
        }
        List<MemberProfileRow> rows = marketingAdminMapper.findMemberProfilesByPhones(phones);
        Map<String, MemberProfileRow> byPhone = new HashMap<>();
        for (MemberProfileRow row : rows) {
            String phone = normalizePhone(row.memberPhone());
            if (StringUtils.hasText(phone) && !byPhone.containsKey(phone)) {
                byPhone.put(phone, row);
            }
        }
        List<MemberProfileRow> ordered = new ArrayList<>();
        for (String phone : phones) {
            MemberProfileRow row = byPhone.get(phone);
            if (row != null) {
                ordered.add(row);
            }
        }
        return ordered;
    }

    private Map<String, Object> packageGrantTaskPayload(
            String taskId,
            String packageId,
            String packageNo,
            Map<String, Object> packagePayload,
            Map<String, Object> request,
            MemberProfileRow member,
            int instanceCount,
            OffsetDateTime now
    ) {
        Map<String, Object> task = new LinkedHashMap<>();
        task.put("taskId", taskId);
        task.put("taskName", "券包赠送-" + firstText(member.memberName(), member.memberNo()));
        task.put("taskType", "PACKAGE_GRANT");
        task.put("issueMode", "SINGLE");
        task.put("source", "PACKAGE_GRANT");
        task.put("sourceName", "后台赠送券包");
        task.put("packageId", packageId);
        task.put("packageNo", packageNo);
        task.put("packageName", title(RecordType.COUPON_PACKAGE, packagePayload));
        task.put("memberNo", member.memberNo());
        task.put("memberName", member.memberName());
        task.put("memberPhone", member.memberPhone());
        task.put("couponTemplateId", firstText(text(request.get("couponTemplateId")), text(packagePayload.get("couponTemplateId")), ""));
        task.put("batchId", firstText(text(request.get("batchId")), text(packagePayload.get("batchId")), ""));
        task.put("estimatedMembers", 1);
        task.put("estimatedCoupons", instanceCount);
        task.put("approvalStatus", "approved");
        task.put("taskStatus", "running");
        task.put("syncStatus", "RUNNING");
        task.put("successCount", 0);
        task.put("failCount", 0);
        task.put("skippedCount", 0);
        task.put("operator", firstText(text(request.get("operator")), "当前用户"));
        task.put("remark", text(request.get("remark")));
        task.put("createdAt", formatTime(now));
        task.put("operationRecords", List.of(operationRecord("grantPackage", "赠送券包创建发券任务")));
        return task;
    }

    private Map<String, Object> memberCouponGrantTaskPayload(
            String taskId,
            Map<String, Object> request,
            MemberProfileRow member,
            int instanceCount,
            OffsetDateTime now
    ) {
        Map<String, Object> task = new LinkedHashMap<>(request);
        task.put("taskId", taskId);
        task.put("taskName", firstText(text(request.get("taskName")), "会员发券-" + firstText(member.memberName(), member.memberNo())));
        task.put("taskType", "MEMBER_COUPON_GRANT");
        task.put("issueMode", "SINGLE");
        task.put("source", firstText(text(request.get("source")), "MANUAL"));
        task.put("sourceName", firstText(text(request.get("sourceName")), "后台会员发券"));
        task.put("memberNo", member.memberNo());
        task.put("memberName", member.memberName());
        task.put("memberPhone", member.memberPhone());
        task.put("couponTemplateId", firstText(
                text(request.get("couponTemplateId")),
                text(request.get("templateId")),
                firstListText(request.get("couponTemplateIds")),
                "coupon_template"
        ));
        task.put("batchId", firstText(text(request.get("batchId")), "batch_default"));
        task.put("estimatedMembers", 1);
        task.put("estimatedCoupons", instanceCount);
        task.put("approvalStatus", "approved");
        task.put("taskStatus", "running");
        task.put("syncStatus", "RUNNING");
        task.put("successCount", 0);
        task.put("failCount", 0);
        task.put("skippedCount", 0);
        task.put("operator", normalizeOperator(text(request.get("operator"))));
        task.put("createdAt", formatTime(now));
        task.put("operationRecords", List.of(operationRecord("grantMemberCoupon", "后台会员发券创建发券任务")));
        return task;
    }

    private List<CouponIssueItem> couponIssueItems(Map<String, Object> payload, Map<String, Object> request, int copies) {
        List<Object> itemValues = firstList(
                payload.get("issueItems"),
                payload.get("packageItems"),
                payload.get("couponItems"),
                payload.get("items"),
                request.get("issueItems"),
                request.get("packageItems"),
                request.get("couponItems"),
                request.get("items")
        );
        List<CouponIssueItem> items = new ArrayList<>();
        if (!itemValues.isEmpty()) {
            for (Object value : itemValues) {
                if (value instanceof Map<?, ?> rawMap) {
                    Map<String, Object> itemPayload = stringMap(rawMap);
                    String itemType = normalizeIssueItemType(itemPayload);
                    if ("couponPackage".equals(itemType)) {
                        throw new BizException(
                                ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_CODE,
                                ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_MESSAGE
                        );
                    }
                    Object rawQuantity = firstNonNull(
                            itemPayload.get("sendNumber"),
                            itemPayload.get("quantity"),
                            itemPayload.get("count")
                    );
                    int quantity = Math.max(1, intValue(rawQuantity, 1));
                    if (rawQuantity == null) {
                        quantity = quantity * copies;
                    }
                    items.add(new CouponIssueItem(
                            firstText(text(itemPayload.get("couponTemplateId")), text(itemPayload.get("templateId")), text(payload.get("couponTemplateId")), "coupon_template"),
                            firstText(
                                    text(itemPayload.get("couponBatchId")),
                                    text(itemPayload.get("batchId")),
                                    text(payload.get("batchId")),
                                    "batch_default"
                            ),
                            quantity,
                            itemPayload
                    ));
                }
            }
        }
        if (items.isEmpty()) {
            Map<String, Object> itemPayload = new LinkedHashMap<>();
            itemPayload.put("couponTemplateId", firstText(text(request.get("couponTemplateId")), text(payload.get("couponTemplateId")), text(payload.get("templateId")), "coupon_template"));
            itemPayload.put("batchId", firstText(text(request.get("batchId")), text(payload.get("batchId")), "batch_default"));
            items.add(new CouponIssueItem(
                    text(itemPayload.get("couponTemplateId")),
                    text(itemPayload.get("batchId")),
                    Math.max(1, copies),
                    itemPayload
            ));
        }
        return items;
    }

    private List<CouponIssueItem> couponPackageIssueItems(Map<String, Object> packagePayload, int copies) {
        List<Object> itemValues = listValue(packagePayload.get("packageItems"));
        List<CouponIssueItem> items = new ArrayList<>();
        for (Object value : itemValues) {
            if (!(value instanceof Map<?, ?> rawMap)) {
                continue;
            }
            Map<String, Object> itemPayload = stringMap(rawMap);
            String couponTemplateId = firstText(
                    text(itemPayload.get("couponTemplateId")),
                    text(itemPayload.get("templateId"))
            );
            if (!StringUtils.hasText(couponTemplateId)) {
                continue;
            }
            int quantity = Math.max(1, intValue(firstNonNull(
                    itemPayload.get("quantity"),
                    itemPayload.get("count"),
                    itemPayload.get("sendNumber")
            ), 1)) * copies;
            items.add(new CouponIssueItem(
                    couponTemplateId,
                    firstText(text(itemPayload.get("batchId")), text(packagePayload.get("batchId")), "batch_default"),
                    quantity,
                    itemPayload
            ));
        }
        if (items.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_ITEMS_REQUIRED", "券包未配置包内券，不能赠送");
        }
        return items;
    }

    private int totalIssueQuantity(List<CouponIssueItem> items) {
        int total = 0;
        for (CouponIssueItem item : items) {
            total += Math.max(0, item.quantity());
        }
        return Math.max(1, total);
    }

    private void applyIssueTaskContentDefaults(Map<String, Object> payload) {
        List<Object> issueItems = listValue(payload.get("issueItems"));
        if (issueItems.isEmpty()) {
            return;
        }
        int estimatedCoupons = 0;
        String couponTemplateId = null;
        String batchId = trimToNull(text(payload.get("batchId")));
        for (Object issueItem : issueItems) {
            if (!(issueItem instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> itemPayload = stringMap(map);
            String itemType = normalizeIssueItemType(itemPayload);
            if ("couponPackage".equals(itemType)) {
                throw new BizException(
                        ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_CODE,
                        ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED_MESSAGE
                );
            }
            estimatedCoupons += Math.max(1, intValue(firstNonNull(
                    itemPayload.get("sendNumber"),
                    itemPayload.get("quantity"),
                    itemPayload.get("count")
            ), 1));
            if (couponTemplateId == null) {
                couponTemplateId = trimToNull(firstText(
                        text(itemPayload.get("couponTemplateId")),
                        text(itemPayload.get("templateId"))
                ));
            }
            if (batchId == null) {
                batchId = trimToNull(firstText(
                        text(itemPayload.get("couponBatchId")),
                        text(itemPayload.get("batchId"))
                ));
            }
        }
        if (couponTemplateId != null) {
            payload.putIfAbsent("couponTemplateId", couponTemplateId);
        }
        payload.putIfAbsent("batchId", batchId == null ? "batch_default" : batchId);
        payload.putIfAbsent("estimatedCoupons", Math.max(1, estimatedCoupons));
    }

    private String normalizeIssueItemType(Map<String, Object> itemPayload) {
        return firstText(
                text(itemPayload.get("itemType")),
                text(itemPayload.get("giftType")),
                "coupon"
        );
    }

    private void applyDefaults(RecordType type, String recordId, Map<String, Object> payload, OffsetDateTime now, boolean create) {
        String nowText = formatTime(now);
        payload.putIfAbsent("operator", "当前用户");
        payload.put("updatedAt", nowText);
        payload.putIfAbsent("publishStatus", "draft");
        payload.putIfAbsent("channels", List.of("miniProgram"));
        payload.putIfAbsent("effectiveAt", nowText);
        switch (type) {
            case CAMPAIGN -> {
                payload.putIfAbsent("campaignName", title(type, payload));
                payload.putIfAbsent("campaignType", "activity");
                payload.putIfAbsent("title", title(type, payload));
                payload.putIfAbsent("activityCode", recordId);
                payload.putIfAbsent("entryPlacement", "couponCenter");
                payload.putIfAbsent("triggerType", "manual");
                payload.putIfAbsent("linkedContentIds", List.of());
                payload.putIfAbsent("linkedCouponTemplateIds", List.of());
                payload.putIfAbsent("linkedBatchIds", List.of());
                payload.putIfAbsent("linkedProductIds", List.of());
                payload.putIfAbsent("startAt", nowText);
                payload.putIfAbsent("executeStatus", create ? "notStarted" : status(type, payload));
                payload.putIfAbsent("validStatus", "valid");
                payload.putIfAbsent("budgetAmount", 0);
                payload.putIfAbsent("budgetUsedAmount", 0);
                payload.putIfAbsent("auditRecords", List.of(operationRecord(create ? "create" : "update", "保存营销活动")));
            }
            case COUPON_TEMPLATE -> {
                payload.putIfAbsent("couponCode", text(payload.get(type.idKey())));
                payload.putIfAbsent("title", title(type, payload));
                payload.putIfAbsent("couponType", "amount");
                payload.putIfAbsent("validityType", "fixed");
                payload.putIfAbsent("useType", "online");
                payload.putIfAbsent("applicableBusinessTypes", List.of());
                payload.putIfAbsent("applicableObjectIds", List.of());
                payload.putIfAbsent("excludeObjectIds", List.of());
                payload.putIfAbsent("actionText", "立即使用");
                payload.putIfAbsent("issueRules", List.of());
                payload.putIfAbsent("templateVersion", 1);
                payload.putIfAbsent("templateLockStatus", "editable");
                payload.putIfAbsent("auditRecords", List.of(operationRecord(create ? "create" : "update", "保存优惠券模板")));
            }
            case COUPON_PACKAGE -> {
                payload.putIfAbsent("packageCode", text(payload.get(type.idKey())));
                payload.putIfAbsent("packageName", title(type, payload));
                payload.putIfAbsent("packageType", "normal");
                payload.putIfAbsent("brandId", "brand_kitty");
                payload.putIfAbsent("brandName", "Hello Kitty 乐园");
                payload.putIfAbsent("packageStatus", "draft");
                payload.putIfAbsent("lockStatus", "editable");
                payload.putIfAbsent("packageItems", List.of());
                payload.putIfAbsent("totalFaceValue", 0);
                payload.putIfAbsent("packageCostAmount", 0);
                payload.putIfAbsent("claimLimitPerMember", 1);
                payload.putIfAbsent("packageStockMode", "finite");
                payload.putIfAbsent("totalStock", 0);
                payload.putIfAbsent("availableStock", intValue(payload.get("totalStock"), 0));
                payload.putIfAbsent("batchCount", 0);
                payload.putIfAbsent("instanceCount", 0);
                payload.putIfAbsent("issuedPackageCount", 0);
                payload.putIfAbsent("redeemedPackageCount", 0);
                payload.putIfAbsent("linkedBatchIds", List.of());
                payload.putIfAbsent("linkedActivityIds", List.of());
                payload.putIfAbsent("linkedCampaignIds", List.of());
                payload.putIfAbsent("riskTags", List.of());
                payload.putIfAbsent("memberRecords", List.of());
                payload.putIfAbsent("auditRecords", List.of(operationRecord(create ? "create" : "update", "保存券包模板")));
            }
            case COUPON_BATCH -> {
                payload.putIfAbsent("batchName", title(type, payload));
                payload.putIfAbsent("templateId", "coupon_template");
                payload.putIfAbsent("templateTitle", "优惠券模板");
                payload.putIfAbsent("batchType", "claim");
                payload.putIfAbsent("totalStock", 0);
                payload.putIfAbsent("availableStock", intValue(payload.get("totalStock"), 0));
                payload.putIfAbsent("lockedStock", 0);
                payload.putIfAbsent("budgetAmount", 0);
                payload.putIfAbsent("usedBudgetAmount", 0);
                payload.putIfAbsent("startAt", nowText);
                payload.putIfAbsent("approvalStatus", "draft");
                payload.putIfAbsent("batchStatus", "draft");
                payload.putIfAbsent("riskLevel", "normal");
                payload.putIfAbsent("linkedActivityIds", List.of());
                payload.putIfAbsent("linkedTaskIds", List.of());
            }
            case COUPON_CODE -> {
                payload.putIfAbsent("codeType", "self");
                payload.putIfAbsent("couponNo", text(payload.get(type.idKey())));
                payload.putIfAbsent("couponTemplateId", "coupon_template");
                payload.putIfAbsent("couponTemplateName", "优惠券模板");
                payload.putIfAbsent("couponType", "amount");
                payload.putIfAbsent("batchId", "batch_default");
                payload.putIfAbsent("batchTitle", "发券批次");
                payload.putIfAbsent("issueSource", "batch");
                payload.putIfAbsent("issueSceneName", "后台发券");
                payload.putIfAbsent("codeStatus", "unassigned");
                payload.putIfAbsent("riskTags", List.of());
                payload.putIfAbsent("operationRecords", List.of());
            }
            case CLAIM_ACTIVITY -> {
                payload.putIfAbsent("batchId", "batch_default");
                payload.putIfAbsent("batchTitle", "发券批次");
                payload.putIfAbsent("activityCode", recordId);
                payload.putIfAbsent("activityName", title(type, payload));
                payload.putIfAbsent("placement", "couponCenter");
                payload.putIfAbsent("displayTab", "recommend");
                payload.putIfAbsent("claimLimitPerMember", 1);
                payload.putIfAbsent("claimedCount", 0);
                payload.putIfAbsent("usedCount", 0);
                payload.putIfAbsent("sortOrder", 1);
                payload.putIfAbsent("startAt", nowText);
                payload.putIfAbsent("activityStatus", "draft");
                applyClaimActivityEntryDefaults(payload, recordId, now);
            }
            case ISSUE_TASK -> {
                applyIssueTaskContentDefaults(payload);
                payload.putIfAbsent("taskName", title(type, payload));
                payload.putIfAbsent("batchId", "batch_default");
                payload.putIfAbsent("batchTitle", "发券批次");
                payload.putIfAbsent("issueMode", "targeted");
                payload.putIfAbsent("estimatedMembers", 0);
                payload.putIfAbsent("estimatedCoupons", 0);
                payload.putIfAbsent("estimatedBudget", 0);
                payload.putIfAbsent("approvalStatus", "draft");
                payload.putIfAbsent("taskStatus", "waiting");
                payload.putIfAbsent("successCount", 0);
                payload.putIfAbsent("failCount", 0);
                payload.putIfAbsent("skippedCount", 0);
            }
            case SEGMENT -> {
                payload.putIfAbsent("segmentName", title(type, payload));
                payload.putIfAbsent("segmentType", "dynamic");
                payload.putIfAbsent("ruleSummary", "后台人群分组");
                payload.putIfAbsent("memberCount", 0);
                payload.putIfAbsent("estimatedCount", 0);
                payload.putIfAbsent("excludeSegmentIds", List.of());
                payload.putIfAbsent("consentRequired", false);
                payload.putIfAbsent("consentRate", 100);
                payload.putIfAbsent("tags", List.of());
                payload.putIfAbsent("lastCalculatedAt", nowText);
                payload.putIfAbsent("usedCampaignCount", 0);
            }
            case BUDGET -> {
                payload.putIfAbsent("title", title(type, payload));
                payload.putIfAbsent("totalBudgetAmount", 0);
                payload.putIfAbsent("issuedCount", 0);
                payload.putIfAbsent("claimedCount", 0);
                payload.putIfAbsent("usedCount", 0);
                payload.putIfAbsent("expiredCount", 0);
                payload.putIfAbsent("writeOffAmount", 0);
                payload.putIfAbsent("refundReturnCount", 0);
                payload.putIfAbsent("warningThreshold", 80);
                payload.putIfAbsent("writeOffRecords", List.of());
            }
            case MUTEX_SCHEME -> {
                payload.putIfAbsent("schemeName", title(type, payload));
                payload.putIfAbsent("brandId", "brand_kitty");
                payload.putIfAbsent("brandName", "Hello Kitty 乐园");
                payload.putIfAbsent("orgType", "brand");
                payload.putIfAbsent("orgNames", List.of("Hello Kitty 乐园"));
                payload.putIfAbsent("benefitTypes", List.of());
                payload.putIfAbsent("matrix", List.of());
                payload.putIfAbsent("couponRules", List.of());
                payload.putIfAbsent("impactSummary", Map.of(
                        "riskLevel", "notice",
                        "riskReasons", List.of("待预校验"),
                        "lastPreCheckStatus", "pending",
                        "affectedCouponCount", 0,
                        "affectedCampaignCount", 0,
                        "affectedOrderSceneCount", 0,
                        "dailyOrderSampleCount", 0,
                        "estimatedDiscountDriftAmount", 0
                ));
                payload.putIfAbsent("simulationCases", List.of());
                payload.putIfAbsent("operationRecords", List.of(operationRecord(create ? "create" : "update", "保存共享互斥方案")));
            }
        }
    }

    private void applyClaimActivityEntryDefaults(Map<String, Object> payload, String activityId, OffsetDateTime now) {
        String placement = firstText(text(payload.get("placement")), "couponCenter");
        String displayTab = firstText(text(payload.get("displayTab")), "recommend");
        String claimMethod = firstText(text(payload.get("claimMethod")), "manualClaim");
        String pagePath = generateClaimActivityPagePath(placement, displayTab, claimMethod, activityId);
        if (!StringUtils.hasText(pagePath)) {
            payload.remove("pagePath");
            payload.remove("sharePath");
            payload.remove("miniCodeUrl");
            payload.remove("scene");
            payload.remove("envVersion");
            payload.remove("entryGeneratedAt");
            payload.put("entryStatus", "notGenerated");
            return;
        }
        payload.put("pagePath", pagePath);
        payload.put("sharePath", pagePath);
        payload.put("scene", activityId);
        payload.put("envVersion", "release");
        payload.put("entryStatus", "generated");
        payload.put("entryGeneratedAt", formatTime(now));
        payload.putIfAbsent("miniCodeUrl", null);
    }

    private String generateClaimActivityPagePath(
            String placement,
            String displayTab,
            String claimMethod,
            String activityId
    ) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("activityId", activityId);
        query.put("tab", displayTab);
        if (!"manualClaim".equals(claimMethod)) {
            query.put("claimMethod", claimMethod);
        }
        return switch (placement) {
            case "couponCenter" -> appendMiniProgramQuery("/pkg-member/pages/coupon-center/index", query);
            case "homeMemberBenefits" -> {
                query.put("entry", "memberBenefits");
                yield appendMiniProgramQuery("/pkg-member/pages/index/index", query);
            }
            default -> null;
        };
    }

    private String appendMiniProgramQuery(String path, Map<String, String> query) {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, String> entry : query.entrySet()) {
            String key = trimToNull(entry.getKey());
            String value = trimToNull(entry.getValue());
            if (StringUtils.hasText(key) && StringUtils.hasText(value)) {
                parts.add(key + "=" + value);
            }
        }
        if (parts.isEmpty()) {
            return path;
        }
        return path + "?" + String.join("&", parts);
    }

    private void applyOperationDefaults(RecordType type, Map<String, Object> payload) {
        String operationType = normalizeOperation(payload);
        if (!StringUtils.hasText(operationType)) {
            return;
        }
        payload.put("operationType", operationType);
        if (type == RecordType.CLAIM_ACTIVITY) {
            switch (operationType) {
                case "publish" -> {
                    payload.putIfAbsent("activityStatus", "running");
                    payload.put("publishStatus", firstNonBlank(text(payload.get("publishStatus")), "published"));
                }
                case "pause" -> payload.putIfAbsent("activityStatus", "paused");
                case "resume", "syncStock" -> payload.putIfAbsent("activityStatus", "running");
                case "end" -> payload.putIfAbsent("activityStatus", "ended");
                default -> {
                }
            }
        }
        if (type == RecordType.ISSUE_TASK) {
            switch (operationType) {
                case "submitReview" -> {
                    payload.put("approvalStatus", "pendingReview");
                    payload.put("taskStatus", "waiting");
                }
                case "approve" -> {
                    payload.put("approvalStatus", "approved");
                    payload.putIfAbsent("taskStatus", "waiting");
                }
                case "execute", "retry" -> payload.put("taskStatus", "running");
                case "pause" -> payload.put("taskStatus", "paused");
                case "resume" -> payload.put("taskStatus", "waiting");
                case "cancel" -> payload.put("taskStatus", "canceled");
                default -> {
                }
            }
        }
    }

    private MarketingAdminRecords.MarketingRecord toRecord(RecordType type, MarketingRow row) {
        Map<String, Object> payload = readPayload(row.payload());
        payload.putIfAbsent(type.idKey(), row.recordId());
        payload.putIfAbsent("publishStatus", row.publishStatus());
        if (StringUtils.hasText(type.statusKey()) && StringUtils.hasText(row.status())) {
            payload.putIfAbsent(type.statusKey(), row.status());
        }
        payload.putIfAbsent("operator", row.operator());
        payload.putIfAbsent("createdAt", formatTime(row.createdAt()));
        payload.put("updatedAt", formatTime(row.updatedAt()));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(payload));
    }

    private MarketingRow resolve(RecordType type, String identity) {
        MarketingRow row = marketingAdminMapper.findRecordByIdentity(type.tableName(), identity);
        if (row == null) {
            throw new BizException("ADMIN_MARKETING_RECORD_NOT_FOUND", "营销配置不存在");
        }
        return row;
    }

    private Map<String, Object> readPayload(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> payload = objectMapper.readValue(json, MAP_TYPE);
            return payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload);
        } catch (Exception exception) {
            log.warn("解析营销配置 JSON 失败 message={}", exception.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private List<Object> readJsonList(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<Object> payload = objectMapper.readValue(json, LIST_TYPE);
            return payload == null ? List.of() : payload;
        } catch (Exception exception) {
            log.warn("解析营销列表 JSON 失败 message={}", exception.getMessage());
            return List.of();
        }
    }

    private String writeJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_MARKETING_JSON_INVALID", "营销配置 JSON 字段不合法");
        }
    }

    private String writeJsonValue(Object value, Object defaultValue) {
        try {
            return objectMapper.writeValueAsString(value == null ? defaultValue : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_MARKETING_JSON_INVALID", "营销配置 JSON 字段不合法");
        }
    }

    private Map<String, Object> mutablePayload(Map<String, Object> payload) {
        return payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload);
    }

    private Map<String, Object> sanitizeMarketingResponse(Map<String, Object> payload) {
        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String key = entry.getKey();
            if (isInternalMemberIdentifier(key)) {
                continue;
            }
            sanitized.put(key, sanitizeMarketingResponseValue(key, entry.getValue()));
        }
        return sanitized;
    }

    private Object sanitizeMarketingResponseValue(String key, Object value) {
        if (value instanceof Map<?, ?> map) {
            return sanitizeMarketingResponse(stringMap(map));
        }
        if (value instanceof Collection<?> collection) {
            List<Object> sanitized = new ArrayList<>();
            for (Object item : collection) {
                sanitized.add(sanitizeMarketingResponseValue(key, item));
            }
            return sanitized;
        }
        if (isPhoneField(key)) {
            return maskPhone(text(value));
        }
        return value;
    }

    private boolean isInternalMemberIdentifier(String key) {
        String normalized = normalizeFieldName(key);
        return "openid".equals(normalized)
                || "externaluserid".equals(normalized)
                || "memberid".equals(normalized);
    }

    private boolean isPhoneField(String key) {
        String normalized = normalizeFieldName(key);
        return "phone".equals(normalized)
                || "mobile".equals(normalized)
                || "memberphone".equals(normalized)
                || "phonenumber".equals(normalized)
                || normalized.endsWith("phone")
                || normalized.endsWith("mobile");
    }

    private String normalizeFieldName(String key) {
        return key == null ? "" : key.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    private MarketingAdminRecords.MarketingRecord toRecipientRecord(IssueRecipientRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("recipientId", row.recipientId());
        view.put("taskId", row.taskId());
        view.put("chunkNo", row.chunkNo());
        view.put("memberNo", row.memberNo());
        view.put("memberName", row.memberName());
        view.put("memberPhone", maskPhone(row.memberPhone()));
        view.put("couponNo", row.couponNo());
        view.put("status", row.status());
        view.put("failReason", row.failReason());
        view.put("source", row.source());
        view.put("payload", readPayload(row.payload()));
        view.put("createdAt", nullableTime(row.createdAt()));
        view.put("updatedAt", nullableTime(row.updatedAt()));
        return new MarketingAdminRecords.MarketingRecord(view);
    }

    private MarketingAdminRecords.MarketingRecord toIssueTaskFailureRecord(MarketingAdminRecords.MarketingRecord recipient) {
        Map<String, Object> view = new LinkedHashMap<>(recipient);
        String couponNo = text(view.get("couponNo"));
        Map<String, Object> payload = view.get("payload") instanceof Map<?, ?> map ? stringMap(map) : Map.of();
        view.put("recipientStatus", firstText(text(view.get("recipientStatus")), text(view.get("status"))));
        view.put("failureReason", firstText(text(view.get("failureReason")), text(view.get("failReason"))));
        view.put("retryCount", Math.max(0, intValue(firstNonNull(payload.get("retryCount"), view.get("retryCount")), 0)));
        view.put("couponNos", StringUtils.hasText(couponNo) ? List.of(couponNo) : List.of());
        view.put("packageNos", stringList(firstNonNull(payload.get("packageNos"), payload.get("packageNo"), view.get("packageNos"))));
        view.remove("status");
        view.remove("failReason");
        return new MarketingAdminRecords.MarketingRecord(view);
    }

    private String issueTaskFailuresCsv(List<MarketingAdminRecords.MarketingRecord> rows) {
        StringBuilder csv = new StringBuilder("recipientNo,memberNo,memberPhone,recipientStatus,failureReason,retryCount,couponNos,packageNos\n");
        for (MarketingAdminRecords.MarketingRecord row : rows) {
            csv.append(csvCell(text(row.get("recipientNo")))).append(',')
                    .append(csvCell(text(row.get("memberNo")))).append(',')
                    .append(csvCell(text(row.get("memberPhone")))).append(',')
                    .append(csvCell(text(row.get("recipientStatus")))).append(',')
                    .append(csvCell(text(row.get("failureReason")))).append(',')
                    .append(csvCell(text(row.get("retryCount")))).append(',')
                    .append(csvCell(text(row.get("couponNos")))).append(',')
                    .append(csvCell(text(row.get("packageNos")))).append('\n');
        }
        return csv.toString();
    }

    private String csvCell(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private MarketingAdminRecords.MarketingRecord toCouponInstanceRecord(CouponInstanceRow row) {
        Map<String, Object> view = readPayload(row.payload());
        view.put("couponNo", row.couponNo());
        view.put("memberNo", row.memberNo());
        view.put("memberName", row.memberName());
        view.put("memberPhone", maskPhone(row.memberPhone()));
        view.put("couponTemplateId", firstText(row.couponTemplateId(), text(view.get("couponTemplateId")), text(view.get("templateId"))));
        view.put("couponTemplateName", firstText(text(view.get("couponTemplateName")), text(view.get("templateName")), text(view.get("title"))));
        view.put("batchId", firstText(row.batchId(), text(view.get("batchId"))));
        view.put("issueTaskId", firstText(row.issueTaskId(), text(view.get("issueTaskId")), text(view.get("taskId"))));
        view.put("activityId", firstText(text(view.get("activityId")), text(view.get("claimActivityId"))));
        view.put("activityName", firstText(text(view.get("activityName")), text(view.get("claimActivityName"))));
        view.put("packageNo", firstText(text(view.get("packageNo")), text(view.get("packageRecordNo"))));
        view.put("packageId", firstText(text(view.get("packageId")), text(view.get("packageCode"))));
        view.put("packageName", firstText(text(view.get("packageName")), text(view.get("couponPackageName"))));
        view.put("couponStatus", row.couponStatus());
        view.put("claimAt", nullableTime(row.claimAt()));
        view.put("lockedAt", nullableTime(row.lockedAt()));
        view.put("redeemedAt", nullableTime(row.redeemedAt()));
        view.put("expiredAt", nullableTime(row.expiredAt()));
        view.put("source", row.source());
        view.put("sourceName", firstText(text(view.get("sourceName")), text(view.get("issueSceneName")), row.source()));
        view.put("orderNo", firstText(text(view.get("orderNo")), row.usedOrderNo(), row.lockOrderNo(), text(view.get("usedOrderNo")), text(view.get("lockOrderNo"))));
        view.put("businessType", apiBusinessType(firstText(text(view.get("businessType")), text(view.get("sceneType")), row.sceneType())));
        view.put("storeName", firstText(text(view.get("storeName")), text(view.get("writeOffStoreName"))));
        view.put("posTerminalId", firstText(text(view.get("posTerminalId")), text(view.get("terminalId"))));
        view.put("deviceId", firstText(text(view.get("deviceId")), text(view.get("verifierDeviceNo"))));
        view.put("operatorName", firstText(text(view.get("operatorName")), text(view.get("verifierName")), text(view.get("operator"))));
        view.put("refundReturnStatus", firstText(text(view.get("refundReturnStatus")), "none"));
        view.put("operationRecords", listValue(view.get("operationRecords")));
        view.put("createdAt", nullableTime(row.createdAt()));
        view.put("updatedAt", nullableTime(row.updatedAt()));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(view));
    }

    private Map<String, List<CouponInstanceRow>> groupCouponInstancesByPackageNo(List<CouponInstanceRow> rows, List<String> packageNos) {
        Map<String, List<CouponInstanceRow>> groupedRows = new LinkedHashMap<>();
        for (String packageNo : packageNos) {
            groupedRows.put(packageNo, new ArrayList<>());
        }
        for (CouponInstanceRow row : rows) {
            String packageNo = firstText(text(readPayload(row.payload()).get("packageNo")));
            if (StringUtils.hasText(packageNo)) {
                groupedRows.computeIfAbsent(packageNo, ignored -> new ArrayList<>()).add(row);
            }
        }
        return groupedRows;
    }

    private MarketingAdminRecords.MarketingRecord toCouponPackageInstanceRecord(String packageNo, List<CouponInstanceRow> rows) {
        Map<String, Object> view = new LinkedHashMap<>();
        List<String> couponNos = new ArrayList<>();
        List<Object> operationRecords = new ArrayList<>();
        OffsetDateTime claimAt = null;
        OffsetDateTime expiredAt = null;
        CouponInstanceRow firstRow = rows.isEmpty() ? null : rows.get(0);
        for (CouponInstanceRow row : rows) {
            Map<String, Object> payload = readPayload(row.payload());
            couponNos.add(row.couponNo());
            operationRecords.addAll(listValue(payload.get("operationRecords")));
            operationRecords.addAll(listValue(payload.get("auditRecords")));
            if (claimAt == null || (row.claimAt() != null && row.claimAt().isBefore(claimAt))) {
                claimAt = row.claimAt();
            }
            OffsetDateTime rowExpiredAt = row.expiredAt();
            if (expiredAt == null || (rowExpiredAt != null && rowExpiredAt.isAfter(expiredAt))) {
                expiredAt = rowExpiredAt;
            }
        }
        Map<String, Object> firstPayload = firstRow == null ? Map.of() : readPayload(firstRow.payload());
        view.put("packageNo", packageNo);
        view.put("packageId", firstPayloadText(rows, "packageId", "packageCode"));
        view.put("packageName", firstPayloadText(rows, "packageName", "couponPackageName"));
        view.put("memberNo", firstRow == null ? "" : firstRow.memberNo());
        view.put("memberName", firstRow == null ? "" : firstRow.memberName());
        view.put("memberPhone", firstRow == null ? "" : maskPhone(firstRow.memberPhone()));
        view.put("source", firstText(text(firstPayload.get("source")), firstRow == null ? "" : firstRow.source()));
        view.put("sourceId", firstText(text(firstPayload.get("sourceId")), text(firstPayload.get("issueTaskId")), text(firstPayload.get("taskId")), firstRow == null ? "" : firstRow.issueTaskId()));
        view.put("sourceName", firstPayloadText(rows, "sourceName", "issueSceneName"));
        view.put("couponNos", couponNos);
        view.put("packageStatus", packageStatus(rows));
        view.put("claimAt", nullableTime(claimAt));
        view.put("expiredAt", nullableTime(expiredAt));
        view.put("operationRecords", operationRecords);
        view.put("couponInstanceCount", rows.size());
        view.put("redeemedCouponCount", rows.stream().filter(row -> "USED".equals(row.couponStatus())).count());
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(view));
    }

    private MarketingAdminRecords.MarketingRecord toCouponInstanceVerifyHistoryRecord(CouponInstanceVerifyHistoryRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("verificationNo", row.verificationNo());
        view.put("couponCode", row.couponCode());
        view.put("couponName", row.couponName());
        view.put("status", row.status());
        view.put("operatorName", row.operatorName());
        view.put("deviceNo", row.deviceNo());
        view.put("vendorCode", row.vendorCode());
        view.put("vendorMessage", row.vendorMessage());
        view.put("vendorTransaction", row.vendorTransaction());
        view.put("vendorReference", row.vendorReference());
        view.put("message", row.message());
        view.put("recordedAt", nullableTime(row.recordedAt()));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(view));
    }

    private MarketingAdminRecords.MarketingRecord toMemberCouponAssetRecord(MemberCouponAssetRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("memberNo", row.memberNo());
        view.put("memberName", row.memberName());
        view.put("memberPhone", maskPhone(row.memberPhone()));
        view.put("totalCount", row.totalCount());
        view.put("availableCount", row.availableCount());
        view.put("lockedCount", row.lockedCount());
        view.put("usedCount", row.usedCount());
        view.put("redeemedCount", row.usedCount());
        view.put("expiredCount", row.expiredCount());
        view.put("voidedCount", row.voidedCount());
        view.put("activeCount", row.availableCount() + row.lockedCount());
        view.put("latestCouponNo", row.latestCouponNo());
        view.put("latestClaimAt", nullableTime(row.latestClaimAt()));
        view.put("latestUsedAt", nullableTime(row.latestUsedAt()));
        view.put("latestExpiredAt", nullableTime(row.latestExpiredAt()));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(view));
    }

    private MarketingAdminRecords.MarketingRecord toCouponInstanceExportTask(CouponInstanceExportTaskRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        String taskName = firstText(row.taskName(), "优惠券实例导出-" + row.taskId());
        String exportFormat = firstText(row.exportFormat(), "xlsx");
        view.put("taskId", row.taskId());
        view.put("exportId", row.taskId());
        view.put("exportTaskNo", row.taskId());
        view.put("taskName", taskName);
        view.put("exportType", "couponInstances");
        view.put("exportObject", "couponInstances");
        view.put("exportFormat", exportFormat);
        view.put("status", row.status());
        view.put("taskStatus", row.status());
        view.put("totalCount", row.totalCount());
        view.put("fileName", taskName + "." + exportFormat);
        view.put("filters", readPayload(row.filters()));
        view.put("columns", readJsonList(row.columns()));
        view.put("operatorName", row.operatorName());
        view.put("downloadUrl", row.downloadUrl());
        view.put("filePath", row.filePath());
        view.put("failureReason", row.failureReason());
        view.put("failedReason", row.failureReason());
        view.put("startedAt", nullableTime(row.startedAt()));
        view.put("finishedAt", nullableTime(row.finishedAt()));
        view.put("expiresAt", nullableTime(row.expiresAt()));
        view.put("createdAt", nullableTime(row.createdAt()));
        view.put("updatedAt", nullableTime(row.updatedAt()));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(view));
    }

    private String firstPayloadText(List<CouponInstanceRow> rows, String... keys) {
        for (CouponInstanceRow row : rows) {
            Map<String, Object> payload = readPayload(row.payload());
            for (String key : keys) {
                String value = text(payload.get(key));
                if (StringUtils.hasText(value)) {
                    return value.trim();
                }
            }
        }
        return "";
    }

    private String packageStatus(List<CouponInstanceRow> rows) {
        if (rows.isEmpty()) {
            return "available";
        }
        long total = rows.size();
        long used = rows.stream().filter(row -> "USED".equals(row.couponStatus())).count();
        long expired = rows.stream().filter(row -> "EXPIRED".equals(row.couponStatus())).count();
        long voided = rows.stream().filter(row -> "VOIDED".equals(row.couponStatus())).count();
        long locked = rows.stream().filter(row -> "LOCKED".equals(row.couponStatus())).count();
        if (voided == total) {
            return "voided";
        }
        if (expired == total) {
            return "expired";
        }
        if (used == total) {
            return "used";
        }
        if (used > 0 || locked > 0) {
            return "partiallyUsed";
        }
        return "available";
    }

    private Map<String, Object> packageGrantRecord(
            String packageId,
            String packageNo,
            String taskId,
            Map<String, Object> payload,
            MemberProfileRow member,
            int instanceCount,
            OffsetDateTime now
    ) {
        String nowText = formatTime(now);
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("packageRecordId", "pkg_record_" + UUID.randomUUID().toString().replace("-", ""));
        record.put("packageNo", packageNo);
        record.put("issueTaskId", taskId);
        record.put("memberNo", member.memberNo());
        record.put("memberName", member.memberName());
        record.put("memberPhone", firstText(text(payload.get("mobile")), text(payload.get("phone")), text(payload.get("memberPhone")), member.memberPhone()));
        record.put("sourceType", "manual");
        record.put("sourceName", "后台赠送券包");
        record.put("packageStatus", "claimed");
        record.put("couponInstanceCount", instanceCount);
        record.put("redeemedCouponCount", 0);
        record.put("claimedAt", nowText);
        return record;
    }

    private MarketingAdminRecords.MarketingRecord couponPackageGrantResult(
            String taskId,
            String packageNo,
            MemberProfileRow member,
            int sendNumber,
            IssueExecutionResult issueResult,
            MarketingAdminRecords.MarketingRecord taskRecord,
            OffsetDateTime now
    ) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskId", taskId);
        result.put("memberNo", member.memberNo());
        result.put("memberName", member.memberName());
        result.put("memberPhone", member.memberPhone());
        result.put("packageNos", issueResult.successCount() > 0 ? List.of(packageNo) : List.of());
        result.put("couponNos", issueResult.couponNos());
        result.put("successCount", issueResult.failCount() > 0 ? 0 : sendNumber);
        result.put("failCount", issueResult.failCount() > 0 ? sendNumber : 0);
        result.put("skippedCount", issueResult.skippedCount());
        result.put("taskStatus", taskRecord.get("taskStatus"));
        result.put("syncStatus", taskRecord.get("syncStatus"));
        result.put("createdAt", formatTime(now));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(result));
    }

    private List<Object> cloneCouponPackageItems(Object value) {
        List<Object> items = listValue(value);
        List<Object> cloned = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> next = stringMap(map);
                next.put("itemId", "pkg_item_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
                cloned.add(next);
            } else {
                cloned.add(item);
            }
        }
        return cloned;
    }

    private Map<String, Object> operationRecord(String action, String description) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("id", "marketing_op_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        record.put("recordId", record.get("id"));
        record.put("action", action);
        record.put("operateType", action);
        record.put("ruleScope", "basic");
        record.put("operator", "当前用户");
        record.put("operatedAt", formatTime(OffsetDateTime.now()));
        record.put("description", description);
        record.put("remark", description);
        return record;
    }

    private void appendOperation(RecordType type, Map<String, Object> payload, String action, String remark) {
        String fieldName = type == RecordType.COUPON_CODE || type == RecordType.ISSUE_TASK || type == RecordType.MUTEX_SCHEME
                ? "operationRecords"
                : "auditRecords";
        List<Object> records = listValue(payload.get(fieldName));
        records.add(operationRecord(action, firstNonBlank(remark, action)));
        payload.put(fieldName, records);
    }

    private List<Object> listValue(Object value) {
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        return new ArrayList<>();
    }

    private List<String> stringList(Object value) {
        if (value instanceof Collection<?> collection) {
            return collection.stream()
                    .map(this::text)
                    .filter(StringUtils::hasText)
                    .toList();
        }
        String single = text(value);
        return StringUtils.hasText(single) ? List.of(single) : List.of();
    }

    private String title(RecordType type, Map<String, Object> payload) {
        List<String> candidates = new ArrayList<>();
        for (String titleKey : type.titleKeys()) {
            candidates.add(text(payload.get(titleKey)));
        }
        candidates.add(text(payload.get(type.idKey())));
        candidates.add(type.defaultTitle());
        return firstText(candidates.toArray(new String[0]));
    }

    private String status(RecordType type, Map<String, Object> payload) {
        if (!StringUtils.hasText(type.statusKey())) {
            return null;
        }
        return text(payload.get(type.statusKey()));
    }

    private int boundedCount(int count) {
        if (count <= 0) {
            return 1;
        }
        return Math.min(count, MAX_CODE_BATCH_SIZE);
    }

    private int intValue(Object value, int defaultValue) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private Integer parseInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String randomShortCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    private String normalizePublishStatus(String value) {
        String normalized = firstNonBlank(value, "draft");
        if (!PUBLISH_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MARKETING_PUBLISH_STATUS_INVALID", "publishStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalPublishStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizePublishStatus(value);
    }

    private String normalizeOperator(String value) {
        return firstNonBlank(value, "当前用户");
    }

    private PageWindow pageWindow(Map<String, String> query) {
        int page = intValue(firstNonBlank(query.get("current"), query.get("page")), 1);
        int size = intValue(firstNonBlank(query.get("pageSize"), query.get("size")), 20);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 200);
        return new PageWindow(safePage, safeSize, (safePage - 1) * safeSize);
    }

    private CouponInstanceQuery couponInstanceQuery(Map<String, String> query) {
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        return new CouponInstanceQuery(
                crmCouponStatusQuery(firstNonBlank(safeQuery.get("couponStatus"), safeQuery.get("status"))),
                trimToNull(safeQuery.get("keyword")),
                trimToNull(safeQuery.get("memberNo")),
                trimToNull(safeQuery.get("couponTemplateId")),
                trimToNull(safeQuery.get("batchId")),
                trimToNull(safeQuery.get("issueTaskId")),
                trimToNull(safeQuery.get("source")),
                trimToNull(safeQuery.get("activityId")),
                trimToNull(safeQuery.get("packageNo")),
                trimToNull(safeQuery.get("orderNo")),
                crmSceneTypeQuery(safeQuery.get("businessType"))
        );
    }

    private CouponInstanceRow requireCouponInstanceRow(String couponNo) {
        CouponInstanceRow row = marketingAdminMapper.findCouponInstanceByCouponNo(couponNo);
        if (row == null) {
            throw new BizException("ADMIN_MARKETING_COUPON_INSTANCE_NOT_FOUND", "会员券实例不存在");
        }
        return row;
    }

    private Map<String, Object> couponInstanceExportFilters(Map<String, Object> request) {
        Map<String, Object> filters = new LinkedHashMap<>();
        Object rawFilters = request.get("filters");
        if (rawFilters instanceof Map<?, ?> map) {
            filters.putAll(stringMap(map));
        }
        for (String key : List.of(
                "keyword",
                "couponStatus",
                "status",
                "memberNo",
                "couponTemplateId",
                "batchId",
                "issueTaskId",
                "activityId",
                "packageNo",
                "source",
                "orderNo",
                "businessType"
        )) {
            Object value = request.get(key);
            if (value != null) {
                filters.putIfAbsent(key, value);
            }
        }
        return filters;
    }

    private Map<String, String> stringQuery(Map<String, Object> source) {
        Map<String, String> query = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String value = text(entry.getValue());
            if (StringUtils.hasText(value)) {
                query.put(entry.getKey(), value.trim());
            }
        }
        return query;
    }

    private Object exportColumns(Object value) {
        if (value instanceof Collection<?> collection) {
            return new ArrayList<>(collection);
        }
        return List.of();
    }

    private String normalizeExportFormat(String value) {
        String normalized = firstText(value, "xlsx").toLowerCase(Locale.ROOT);
        if (!Set.of("xlsx", "csv").contains(normalized)) {
            throw new BizException("ADMIN_MARKETING_EXPORT_FORMAT_INVALID", "exportFormat 不合法");
        }
        return normalized;
    }

    private String formatTime(OffsetDateTime value) {
        if (value == null) {
            return formatTime(OffsetDateTime.now());
        }
        LocalDateTime local = value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime();
        return API_TIME_FORMATTER.format(local);
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private void copyPayloadIfAbsent(Map<String, Object> target, Map<String, Object> source, String... keys) {
        if (source == null) {
            return;
        }
        for (String key : keys) {
            Object value = source.get(key);
            if (value == null) {
                continue;
            }
            if (value instanceof String text && !StringUtils.hasText(text)) {
                continue;
            }
            target.putIfAbsent(key, value);
        }
    }

    private Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private Integer optionalInt(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer positiveOptionalInt(Object value) {
        int parsed = intValue(value, -1);
        return parsed >= 0 ? parsed : null;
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
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private BigDecimal decimalValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        String text = trimToNull(String.valueOf(value));
        if (text == null) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private boolean booleanValue(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = trimToNull(String.valueOf(value));
        if (text == null) {
            return defaultValue;
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        if (Set.of("true", "1", "yes", "y", "是").contains(normalized)) {
            return true;
        }
        if (Set.of("false", "0", "no", "n", "否").contains(normalized)) {
            return false;
        }
        return defaultValue;
    }

    private OffsetDateTime firstApiTime(OffsetDateTime fallback, String... values) {
        for (String value : values) {
            if (!StringUtils.hasText(value)) {
                continue;
            }
            OffsetDateTime parsed = parseApiTime(value);
            if (parsed != null) {
                return parsed;
            }
        }
        return fallback;
    }

    private String nullableTime(OffsetDateTime value) {
        return value == null ? null : formatTime(value);
    }

    private OffsetDateTime parseApiTime(String value) {
        String text = trimToNull(value);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(text, API_SECOND_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(text, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            throw new BizException("ADMIN_MARKETING_TIME_INVALID", "时间字段格式不合法");
        }
    }

    private String promotionCouponType(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return "AMOUNT";
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "percent", "discount", "折扣", "折扣券" -> "PERCENT";
            case "freight", "shipping", "运费", "运费券" -> "FREIGHT";
            case "gift", "present", "赠品", "礼品券" -> "GIFT";
            case "amount", "cash", "fullreduction", "full_reduction", "满减", "金额", "代金券" -> "AMOUNT";
            default -> {
                String upper = normalized.toUpperCase(Locale.ROOT);
                if (Set.of("AMOUNT", "PERCENT", "FREIGHT", "GIFT").contains(upper)) {
                    yield upper;
                }
                yield "AMOUNT";
            }
        };
    }

    private String promotionTemplateStatus(Map<String, Object> payload) {
        String normalized = firstText(
                text(payload.get("publishStatus")),
                text(payload.get("status")),
                text(payload.get("templateStatus"))
        ).toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "published", "enabled", "enable", "active", "上架", "启用" -> "ENABLED";
            default -> "DISABLED";
        };
    }

    private String promotionCouponSource(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return "manual";
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case "PACKAGE_GRANT" -> "package";
            case "MANUAL" -> "manual";
            case "CRM_TASK", "ISSUE_TASK" -> "task";
            default -> normalized.toLowerCase(Locale.ROOT);
        };
    }

    private String normalizeOperation(Map<String, Object> payload) {
        String value = firstNonBlank(
                text(payload.get("operationType")),
                text(payload.get("operation")),
                text(payload.get("action")),
                text(payload.get("operateType"))
        );
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        return switch (normalized.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "")) {
            case "submitreview" -> "submitReview";
            case "approve" -> "approve";
            case "execute" -> "execute";
            case "pause" -> "pause";
            case "resume" -> "resume";
            case "retry" -> "retry";
            case "cancel" -> "cancel";
            default -> normalized;
        };
    }

    private String normalizeCouponPackageOperation(Map<String, Object> payload) {
        String value = firstNonBlank(
                text(payload.get("operationType")),
                text(payload.get("operation")),
                text(payload.get("action")),
                text(payload.get("operateType")),
                text(payload.get("packageStatus")),
                text(payload.get("status"))
        );
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_OPERATION_REQUIRED", "operationType 不能为空");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return switch (normalized) {
            case "stop", "stopped", "offline", "disable", "disabled" -> "stop";
            case "void", "voided", "cancel", "canceled", "cancelled" -> "void";
            case "restore", "resume", "recover", "active", "published" -> "restore";
            case "archive", "archived" -> "archive";
            default -> throw new BizException("ADMIN_MARKETING_COUPON_PACKAGE_OPERATION_INVALID", "券包模板动作不支持：" + value);
        };
    }

    private String normalizeCouponInstanceOperation(Map<String, Object> payload) {
        String value = firstNonBlank(
                text(payload.get("operationType")),
                text(payload.get("operation")),
                text(payload.get("action")),
                text(payload.get("operateType")),
                text(payload.get("targetStatus")),
                text(payload.get("status"))
        );
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_MARKETING_COUPON_INSTANCE_OPERATION_REQUIRED", "operationType 不能为空");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return switch (normalized) {
            case "void", "voided", "cancel", "canceled", "cancelled", "disable", "disabled" -> "void";
            case "expire", "expired" -> "expire";
            case "unlock", "release", "released" -> "unlock";
            case "extend", "extension", "delay", "postpone" -> "extend";
            case "freeze", "frozen", "lockmanual" -> "freeze";
            case "unfreeze", "thaw", "unfrozen" -> "unfreeze";
            case "refundreturn", "returnrefund", "refundreturned" -> "refundReturn";
            default -> throw new BizException(
                    "ADMIN_MARKETING_COUPON_INSTANCE_OPERATION_INVALID",
                    "券实例运营动作不支持：" + value
            );
        };
    }

    private CouponInstanceOperationPlan couponInstanceOperationPlan(String operation) {
        return switch (operation) {
            case "void" -> new CouponInstanceOperationPlan("VOIDED", "void", List.of("AVAILABLE", "LOCKED", "FROZEN"));
            case "expire" -> new CouponInstanceOperationPlan("EXPIRED", "expire", List.of("AVAILABLE", "LOCKED", "FROZEN"));
            case "unlock" -> new CouponInstanceOperationPlan("AVAILABLE", "unlock", List.of("LOCKED"));
            case "extend" -> new CouponInstanceOperationPlan(null, "extend", List.of("AVAILABLE", "LOCKED", "FROZEN"));
            case "freeze" -> new CouponInstanceOperationPlan("FROZEN", "freeze", List.of("AVAILABLE", "LOCKED"));
            case "unfreeze" -> new CouponInstanceOperationPlan("AVAILABLE", "unfreeze", List.of("FROZEN"));
            case "refundReturn" -> new CouponInstanceOperationPlan("RETURNED", "refundReturn", List.of("AVAILABLE", "LOCKED", "FROZEN", "USED"));
            default -> throw new BizException(
                    "ADMIN_MARKETING_COUPON_INSTANCE_OPERATION_INVALID",
                    "券实例运营动作不支持：" + operation
            );
        };
    }

    private String couponInstanceOperationDescription(String operation) {
        return switch (operation) {
            case "void" -> "作废券实例";
            case "expire" -> "标记券实例过期";
            case "unlock" -> "释放券实例锁定";
            case "extend" -> "延长券实例有效期";
            case "freeze" -> "冻结券实例";
            case "unfreeze" -> "解冻券实例";
            case "refundReturn" -> "人工退款返还";
            default -> "操作券实例";
        };
    }

    private String couponPackageOperationDescription(String operation) {
        return switch (operation) {
            case "stop" -> "停用券包";
            case "void" -> "作废券包";
            case "restore" -> "恢复券包";
            case "archive" -> "归档券包";
            default -> "操作券包";
        };
    }

    private Map<String, Object> couponInstanceOperationRecord(
            String operation,
            String description,
            String operator,
            String remark,
            Map<String, Object> request,
            OffsetDateTime now
    ) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("id", "coupon_op_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        record.put("recordId", record.get("id"));
        record.put("action", operation);
        record.put("operateType", operation);
        record.put("operator", operator);
        record.put("operatedAt", formatTime(now));
        record.put("description", description);
        record.put("remark", firstText(remark, description));
        putIfPresent(record, "reason", text(request.get("reason")));
        putIfPresent(record, "idempotencyKey", text(request.get("idempotencyKey")));
        putIfPresent(record, "newExpiredAt", text(request.get("newExpiredAt")));
        putIfPresent(record, "orderNo", text(request.get("orderNo")));
        putIfPresent(record, "afterSaleNo", text(request.get("afterSaleNo")));
        return record;
    }

    private void putIfPresent(Map<String, Object> target, String key, String value) {
        if (StringUtils.hasText(value)) {
            target.put(key, value.trim());
        }
    }

    private String operationDescription(String operation) {
        return switch (firstText(operation)) {
            case "submitReview" -> "提交审批";
            case "approve" -> "审批通过";
            case "execute" -> "执行发券";
            case "pause" -> "暂停发券";
            case "resume" -> "恢复发券";
            case "retry" -> "重试发券";
            case "cancel" -> "取消发券";
            default -> "状态调整";
        };
    }

    private String normalizedIssueMode(Map<String, Object> payload, int recipientCount) {
        String value = firstNonBlank(
                text(payload.get("issueMode")),
                text(payload.get("taskMode")),
                text(payload.get("targetType")),
                text(payload.get("sourceType"))
        );
        if (!StringUtils.hasText(value)) {
            return recipientCount > 1 ? "IMPORT" : "SINGLE";
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace("-", "_");
        return switch (normalized) {
            case "SINGLE", "SINGLE_MEMBER", "MEMBER", "PHONE" -> "SINGLE";
            case "IMPORT", "IMPORT_FILE", "FILE" -> "IMPORT";
            case "SEGMENT", "GROUP", "TAG", "TARGET_GROUP" -> "SEGMENT";
            case "TARGETED" -> recipientCount > 1 ? "IMPORT" : "SINGLE";
            default -> normalized;
        };
    }

    private String crmIssueType(String issueMode, String source) {
        if ("PACKAGE_GRANT".equalsIgnoreCase(firstText(source))) {
            return "MANUAL";
        }
        return switch (issueMode) {
            case "IMPORT" -> "IMPORT";
            case "SEGMENT" -> "SEGMENT";
            default -> "MANUAL";
        };
    }

    private String crmTargetScope(String issueMode) {
        return switch (issueMode) {
            case "IMPORT" -> "IMPORT";
            case "SEGMENT" -> "SEGMENT";
            default -> "MEMBER";
        };
    }

    private String crmTaskStatus(String value) {
        String normalized = firstText(value).toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "ready" -> "READY";
            case "running" -> "RUNNING";
            case "paused" -> "PAUSED";
            case "completed", "partiallycompleted" -> "COMPLETED";
            case "failed" -> "FAILED";
            case "canceled", "cancelled" -> "CANCELED";
            default -> "DRAFT";
        };
    }

    private String crmRecipientStatusQuery(String value) {
        String normalized = trimToNull(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private String crmCouponStatusQuery(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "claimed", "available" -> "AVAILABLE";
            case "locked" -> "LOCKED";
            case "redeemed", "used" -> "USED";
            case "expired" -> "EXPIRED";
            case "voided", "void" -> "VOIDED";
            default -> normalized.toUpperCase(Locale.ROOT);
        };
    }

    private String crmSceneTypeQuery(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        return crmSceneTypeForWrite(normalized);
    }

    private String crmSceneTypeForWrite(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return "ALL";
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "ticket", "ticketing", "门票", "票务" -> "TICKET";
            case "mall", "shop", "retail", "商城", "零售" -> "MALL";
            case "hotel", "酒店" -> "HOTEL";
            case "dining", "restaurant", "餐饮" -> "DINING";
            case "all", "全部", "全场景" -> "ALL";
            default -> {
                String upper = normalized.toUpperCase(Locale.ROOT);
                if (Set.of("TICKET", "MALL", "HOTEL", "DINING", "ALL").contains(upper)) {
                    yield upper;
                }
                yield "ALL";
            }
        };
    }

    private String apiBusinessType(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return "";
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case "TICKET" -> "ticket";
            case "MALL" -> "mall";
            case "HOTEL" -> "hotel";
            case "DINING" -> "dining";
            case "ALL" -> "all";
            default -> normalized;
        };
    }

    private String crmIssueChannel(String source) {
        String normalized = firstText(source).toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "API" -> "API";
            case "AUTO" -> "AUTO";
            case "PACKAGE_GRANT", "MANUAL" -> "MANUAL";
            default -> "CRM_TASK";
        };
    }

    private boolean requiresWorker(String issueMode, List<String> phones, int estimatedMembers) {
        if (!SYNC_ISSUE_MODES.contains(issueMode)) {
            return true;
        }
        if (estimatedMembers > SMALL_SYNC_LIMIT || phones.size() > SMALL_SYNC_LIMIT) {
            return true;
        }
        return phones.isEmpty() && ("IMPORT".equals(issueMode) || "SEGMENT".equals(issueMode));
    }

    private int estimatedMembers(Map<String, Object> payload, int fallback) {
        int estimated = intValue(firstNonNull(
                payload.get("estimatedMembers"),
                payload.get("targetMemberCount"),
                payload.get("memberCount"),
                payload.get("importTotal"),
                payload.get("totalCount")
        ), fallback);
        return Math.max(estimated, fallback);
    }

    private List<String> recipientPhones(Map<String, Object> payload) {
        LinkedHashSet<String> phones = new LinkedHashSet<>();
        addPhone(phones, payload.get("mobile"));
        addPhone(phones, payload.get("targetMobile"));
        addPhone(phones, payload.get("phone"));
        addPhone(phones, payload.get("targetPhone"));
        addPhone(phones, payload.get("memberPhone"));
        addPhone(phones, payload.get("targetMemberPhone"));
        addPhone(phones, payload.get("phoneNumber"));
        addPhoneValues(phones, payload.get("mobiles"));
        addPhoneValues(phones, payload.get("targetMobiles"));
        addPhoneValues(phones, payload.get("phones"));
        addPhoneValues(phones, payload.get("targetPhones"));
        addPhoneValues(phones, payload.get("memberPhones"));
        addPhoneValues(phones, payload.get("phoneList"));
        addPhoneValues(phones, payload.get("recipientPhones"));
        addRecipientValues(phones, payload.get("recipients"));
        addRecipientValues(phones, payload.get("recipientList"));
        return new ArrayList<>(phones);
    }

    private String requirePhone(Map<String, Object> payload) {
        List<String> phones = recipientPhones(payload);
        if (phones.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_MEMBER_PHONE_REQUIRED", "请提交会员手机号");
        }
        if (phones.size() > 1) {
            throw new BizException("ADMIN_MARKETING_SINGLE_PHONE_REQUIRED", "券包赠送只支持单个会员手机号");
        }
        return phones.get(0);
    }

    private void addRecipientValues(Set<String> phones, Object value) {
        if (!(value instanceof Collection<?> collection)) {
            return;
        }
        for (Object item : collection) {
            if (item instanceof Map<?, ?> map) {
                addPhone(phones, map.get("mobile"));
                addPhone(phones, map.get("phone"));
                addPhone(phones, map.get("memberPhone"));
                addPhone(phones, map.get("phoneNumber"));
            } else {
                addPhone(phones, item);
            }
        }
    }

    private void addPhoneValues(Set<String> phones, Object value) {
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                addPhone(phones, item);
            }
            return;
        }
        addPhone(phones, value);
    }

    private void addPhone(Set<String> phones, Object value) {
        String phone = normalizePhone(text(value));
        if (StringUtils.hasText(phone)) {
            phones.add(phone);
        }
    }

    private String normalizePhone(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String digits = value.replaceAll("\\D", "");
        return digits.length() >= 7 ? digits : null;
    }

    private String maskPhone(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String digits = value.replaceAll("\\D", "");
        if (digits.length() < 7) {
            return value;
        }
        return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 4);
    }

    private List<Object> firstList(Object... values) {
        for (Object value : values) {
            if (value instanceof List<?> list && !list.isEmpty()) {
                return new ArrayList<>(list);
            }
        }
        return List.of();
    }

    private String firstListText(Object value) {
        if (value instanceof List<?> list) {
            for (Object item : list) {
                String text = text(item);
                if (StringUtils.hasText(text)) {
                    return text.trim();
                }
            }
        }
        return "";
    }

    private Map<String, Object> stringMap(Map<?, ?> source) {
        Map<String, Object> target = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() != null) {
                target.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return target;
    }

    private String writeCrmJson(Map<String, Object> value) {
        return writeJson(sanitizeCrmPayload(value));
    }

    private Map<String, Object> sanitizeCrmPayload(Map<String, Object> value) {
        Map<String, Object> sanitized = new LinkedHashMap<>();
        if (value == null) {
            return sanitized;
        }
        for (Map.Entry<String, Object> entry : value.entrySet()) {
            String key = entry.getKey();
            if (key == null) {
                continue;
            }
            String normalized = key.toLowerCase(Locale.ROOT);
            if (normalized.equals("phone") || normalized.equals("mobile") || normalized.equals("memberphone")
                    || normalized.equals("phonenumber") || normalized.equals("phones")
                    || normalized.equals("mobiles") || normalized.equals("memberphones")
                    || normalized.equals("phonelist") || normalized.equals("recipientphones")
                    || normalized.equals("recipients") || normalized.equals("recipientlist")) {
                continue;
            }
            sanitized.put(key, entry.getValue());
        }
        List<String> phones = recipientPhones(value);
        if (!phones.isEmpty()) {
            sanitized.put("maskedPhone", maskPhone(phones.get(0)));
        }
        return sanitized;
    }

    private String newCouponNo() {
        return "CP" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private String newPackageNo(String packageId) {
        String normalizedPackageId = firstText(packageId, "package").replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        String prefix = normalizedPackageId.length() <= 12 ? normalizedPackageId : normalizedPackageId.substring(0, 12);
        return "PKG" + prefix + System.currentTimeMillis();
    }

    private String newFlowNo() {
        return "flow_" + UUID.randomUUID().toString().replace("-", "");
    }

    private record CouponIssueItem(String couponTemplateId, String batchId, int quantity, Map<String, Object> payload) {
    }

    private record IssueExecutionResult(int successCount, int failCount, int skippedCount, List<String> couponNos) {
    }

    private record CouponInstanceQuery(
            String status,
            String keyword,
            String memberNo,
            String couponTemplateId,
            String batchId,
            String issueTaskId,
            String source,
            String activityId,
            String packageNo,
            String orderNo,
            String businessType
    ) {
    }

    private record CouponInstanceOperationPlan(String targetStatus, String operationType, List<String> allowedStatuses) {
    }

    public enum RecordType {
        CAMPAIGN(
                "admin_marketing_campaign",
                "campaignId",
                "campaign_",
                "营销活动",
                "executeStatus",
                List.of("campaignName", "title", "activityCode")
        ),
        COUPON_TEMPLATE(
                "admin_marketing_coupon_template",
                "couponTemplateId",
                "coupon_",
                "优惠券模板",
                "",
                List.of("title", "couponCode", "couponTemplateId")
        ),
        COUPON_PACKAGE(
                "admin_marketing_coupon_package",
                "packageId",
                "package_",
                "券包",
                "packageStatus",
                List.of("packageName", "packageCode", "packageId")
        ),
        COUPON_BATCH(
                "admin_marketing_coupon_batch",
                "batchId",
                "batch_",
                "券批次",
                "batchStatus",
                List.of("batchName", "templateTitle", "batchId")
        ),
        COUPON_CODE(
                "admin_marketing_coupon_code",
                "codeRecordId",
                "code_",
                "券码",
                "codeStatus",
                List.of("couponNo", "couponTemplateName", "codeRecordId")
        ),
        CLAIM_ACTIVITY(
                "admin_marketing_claim_activity",
                "activityId",
                "claim_",
                "领券活动",
                "activityStatus",
                List.of("activityName", "batchTitle", "activityId")
        ),
        ISSUE_TASK(
                "admin_marketing_issue_task",
                "taskId",
                "task_",
                "发券任务",
                "taskStatus",
                List.of("taskName", "batchTitle", "taskId")
        ),
        SEGMENT(
                "admin_marketing_segment",
                "segmentId",
                "segment_",
                "人群分组",
                "",
                List.of("segmentName", "ruleSummary", "segmentId")
        ),
        BUDGET(
                "admin_marketing_budget",
                "budgetId",
                "budget_",
                "预算与核销",
                "reconcileStatus",
                List.of("title", "templateTitle", "campaignName", "budgetId")
        ),
        MUTEX_SCHEME(
                "admin_marketing_mutex_scheme",
                "schemeId",
                "mutex_",
                "共享互斥方案",
                "",
                List.of("schemeName", "brandName", "schemeId")
        );

        private final String tableName;

        private final String idKey;

        private final String prefix;

        private final String defaultTitle;

        private final String statusKey;

        private final List<String> titleKeys;

        RecordType(String tableName, String idKey, String prefix, String defaultTitle, String statusKey, List<String> titleKeys) {
            this.tableName = tableName;
            this.idKey = idKey;
            this.prefix = prefix;
            this.defaultTitle = defaultTitle;
            this.statusKey = statusKey;
            this.titleKeys = titleKeys;
        }

        public String tableName() {
            return tableName;
        }

        public String idKey() {
            return idKey;
        }

        public String prefix() {
            return prefix;
        }

        public String defaultTitle() {
            return defaultTitle;
        }

        public String statusKey() {
            return statusKey;
        }

        public List<String> titleKeys() {
            return titleKeys;
        }
    }

    private record PageWindow(int page, int limit, int offset) {
    }
}
