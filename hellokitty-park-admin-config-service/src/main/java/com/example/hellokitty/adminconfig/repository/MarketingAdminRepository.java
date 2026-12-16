package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponCodeBatchLedgerRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceExportTaskRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceStatisticsRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.CouponInstanceVerifyHistoryRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.ExchangeCodeSnapshotRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.IssueRecipientRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MarketingRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MemberCouponAssetRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MemberProfileRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.NewUserGiftRecordRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage.StoredExport;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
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
import java.util.concurrent.ThreadLocalRandom;

/**
 * 管理后台营销中心配置仓库。
 */
@Repository
public class MarketingAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(MarketingAdminRepository.class);

    private static final char[] EXCHANGE_CODE_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();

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

    private static final String PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE = "ADMIN_PROMOTION_DISCOUNT_FIELD_REQUIRED";

    private static final String PROMOTION_DISCOUNT_FIELD_INVALID_CODE = "ADMIN_PROMOTION_DISCOUNT_FIELD_INVALID";

    private static final String ISSUE_TASK_FIELD_REQUIRED_CODE = "ADMIN_MARKETING_ISSUE_TASK_FIELD_REQUIRED";

    private static final String ISSUE_TASK_FIELD_INVALID_CODE = "ADMIN_MARKETING_ISSUE_TASK_FIELD_INVALID";

    private static final String NEW_USER_GIFT_FIELD_REQUIRED_CODE = "ADMIN_NEW_USER_GIFT_FIELD_REQUIRED";

    private static final String NEW_USER_GIFT_FIELD_INVALID_CODE = "ADMIN_NEW_USER_GIFT_FIELD_INVALID";

    private static final String COUPON_CODE_TEMPLATE_REQUIRED_CODE = "ADMIN_MARKETING_COUPON_CODE_TEMPLATE_REQUIRED";

    private static final String COUPON_CODE_TEMPLATE_UNAVAILABLE_CODE = "ADMIN_MARKETING_COUPON_CODE_TEMPLATE_UNAVAILABLE";

    private static final int NEW_USER_GIFT_REQUIRED_ITEM_COUNT = 1;

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter API_SECOND_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int MAX_CODE_BATCH_SIZE = 100_000;

    private static final int MAX_CODE_GENERATE_RESPONSE_SIZE = 200;

    private static final int MAX_COUPON_CODE_PAGE_SIZE = 5_000;

    private static final int SMALL_SYNC_LIMIT = 500;

    private static final int MAX_EXPORT_ROWS = 100_000;

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final Set<String> SYNC_ISSUE_MODES = Set.of("SINGLE", "IMPORT", "SEGMENT", "TARGETED");

    private static final Set<String> PROMOTION_DISCOUNT_TYPES = Set.of(
            "ORDER_THRESHOLD_REDUCTION", "ORDER_DISCOUNT", "MEMBER_LEVEL_DISCOUNT"
    );

    private static final Set<String> PROMOTION_DISCOUNT_SCENES = Set.of("TICKET", "HOTEL", "MALL", "DINING");

    private static final Map<String, String> MEMBER_LEVEL_DISPLAY_NAMES = Map.of(
            "L1", "初级会员",
            "L2", "中级会员",
            "L3", "高级会员"
    );

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Object>> LIST_TYPE = new TypeReference<>() {
    };

    private final MarketingAdminMapper marketingAdminMapper;

    private final ObjectMapper objectMapper;

    private final AdminExportTaskDispatcher exportTaskDispatcher;

    private final AdminExportFileStorage exportStorage;

    public MarketingAdminRepository(
            MarketingAdminMapper marketingAdminMapper,
            ObjectMapper objectMapper,
            AdminExportTaskDispatcher exportTaskDispatcher,
            AdminExportFileStorage exportStorage
    ) {
        this.marketingAdminMapper = marketingAdminMapper;
        this.objectMapper = objectMapper;
        this.exportTaskDispatcher = exportTaskDispatcher;
        this.exportStorage = exportStorage;
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> list(RecordType type, Map<String, String> query) {
        if (type == RecordType.COUPON_CODE) {
            return couponCodes(query);
        }
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String keyword = trimToNull(safeQuery.get("keyword"));
        String publishStatus = normalizeOptionalPublishStatus(safeQuery.get("publishStatus"));
        String status = firstNonBlank(
                safeQuery.get("status"),
                safeQuery.get(type.statusKey()),
                safeQuery.get("codeStatus"),
                safeQuery.get("batchStatus"),
                safeQuery.get("activityStatus"),
                safeQuery.get("taskStatus"),
                safeQuery.get("packageStatus"),
                safeQuery.get("reconcileStatus")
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

    public PageResult<MarketingAdminRecords.MarketingRecord> couponCodes(Map<String, String> query) {
        return couponCodes(query, MAX_COUPON_CODE_PAGE_SIZE);
    }

    public List<MarketingAdminRecords.MarketingRecord> couponCodeBatchLedgers() {
        return marketingAdminMapper.findCouponCodeBatchLedgers().stream()
                .map(this::toCouponCodeBatchLedgerRecord)
                .toList();
    }

    private MarketingAdminRecords.MarketingRecord toCouponCodeBatchLedgerRecord(CouponCodeBatchLedgerRow row) {
        long total = row.exportTotal();
        long redeemed = row.redeemedCount();
        String usedRate = total <= 0 ? "0%" : Math.round((redeemed * 100.0d) / total) + "%";
        MarketingAdminRecords.MarketingRecord record = new MarketingAdminRecords.MarketingRecord();
        record.put("batchKey", firstText(row.batchKey(), "unknown"));
        record.put("importBatchNo", row.importBatchNo());
        record.put("batchName", firstText(row.issueSceneName(), row.batchTitle(), row.importBatchNo(), "券码批次"));
        record.put("codeType", firstText(row.codeType(), "self"));
        record.put("couponTemplateName", firstText(row.couponTemplateName()));
        record.put("batchId", firstText(row.batchId()));
        record.put("batchTitle", firstText(row.batchTitle()));
        record.put("exportTotal", total);
        record.put("redeemedCount", redeemed);
        record.put("unassignedCount", row.unassignedCount());
        record.put("abnormalCount", row.abnormalCount());
        record.put("usedRate", usedRate);
        record.put("createdAt", formatTime(row.createdAt()));
        record.put("operator", firstText(row.operatorName(), "系统"));
        return record;
    }

    public PageResult<MarketingAdminRecords.MarketingRecord> couponCodes(Map<String, String> query, int maxPageSize) {
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery, maxPageSize);
        CouponCodeQuery criteria = couponCodeQuery(safeQuery);
        long total = marketingAdminMapper.countCouponCodeRecords(
                criteria.keyword(),
                criteria.publishStatus(),
                criteria.codeStatus(),
                criteria.codeType(),
                criteria.couponTemplateId(),
                criteria.batchId(),
                criteria.exchangeStatus(),
                criteria.issueTaskId(),
                criteria.activityId(),
                criteria.memberNo(),
                criteria.memberPhone(),
                criteria.exchangeMemberNo(),
                criteria.exchangeMemberPhone(),
                criteria.importBatchNo(),
                criteria.providerName(),
                criteria.externalBatchNo()
        );
        List<MarketingAdminRecords.MarketingRecord> list = marketingAdminMapper.findCouponCodeRecords(
                        criteria.keyword(),
                        criteria.publishStatus(),
                        criteria.codeStatus(),
                        criteria.codeType(),
                        criteria.couponTemplateId(),
                        criteria.batchId(),
                        criteria.exchangeStatus(),
                        criteria.issueTaskId(),
                        criteria.activityId(),
                        criteria.memberNo(),
                        criteria.memberPhone(),
                        criteria.exchangeMemberNo(),
                        criteria.exchangeMemberPhone(),
                        criteria.importBatchNo(),
                        criteria.providerName(),
                        criteria.externalBatchNo(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(row -> toRecord(RecordType.COUPON_CODE, row))
                .toList();
        enrichCouponCodeExchangeFields(list);
        return new PageResult<>(total, list);
    }

    public MarketingAdminRecords.MarketingRecord detail(RecordType type, String identity) {
        MarketingAdminRecords.MarketingRecord record = toRecord(type, resolve(type, identity));
        if (type == RecordType.COUPON_CODE) {
            enrichCouponCodeExchangeFields(List.of(record));
        }
        return record;
    }

    public MarketingAdminRecords.MarketingRecord create(RecordType type, Map<String, Object> payload) {
        OffsetDateTime now = OffsetDateTime.now();
        Map<String, Object> next = sanitizeCreatePayload(type, mutablePayload(payload));
        String recordId = firstText(text(next.get(type.idKey())), newRecordId(type));
        MarketingAdminRecords.MarketingRecord record = persist(type, recordId, next, now, true);
        if (type == RecordType.ISSUE_TASK) {
            upsertCrmIssueTask(recordId, record, now, firstText(text(record.get("source")), "ISSUE_TASK"));
        }
        return record;
    }

    private String newRecordId(RecordType type) {
        if (type == RecordType.COUPON_TEMPLATE) {
            return BusinessNoGenerator.nextCouponTemplateNo();
        }
        return type.prefix() + UUID.randomUUID().toString().replace("-", "");
    }

    public MarketingAdminRecords.MarketingRecord update(RecordType type, String identity, Map<String, Object> payload) {
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        next.putAll(sanitizeUpdatePayload(type, mutablePayload(payload)));
        if (type == RecordType.NEW_USER_GIFT_ACTIVITY) {
            validateNewUserGiftActivityPayload(row.recordId(), next, false);
        }
        return persist(type, row.recordId(), next, OffsetDateTime.now(), false);
    }

    public MarketingAdminRecords.MarketingRecord patchStatus(RecordType type, String identity, Map<String, Object> payload) {
        if (type == RecordType.ISSUE_TASK) {
            return operateIssueTask(identity, payload);
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        next.putAll(mutablePayload(payload));
        applyOperationDefaults(type, next);
        if (type == RecordType.NEW_USER_GIFT_ACTIVITY) {
            validateNewUserGiftActivityOperation(row.recordId(), next, now);
        }
        appendOperation(type, next, "状态调整", text(next.get("remark")));
        MarketingAdminRecords.MarketingRecord record = persist(type, row.recordId(), next, now, false);
        if (type == RecordType.COUPON_CODE) {
            syncPromotionExchangeCode(record, now);
        }
        return record;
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

    public MarketingAdminRecords.MarketingRecord operateCouponPackageWithInstanceCompatibility(String identity, Map<String, Object> payload) {
        if (isCouponPackageInstanceOnlyOperation(payload)) {
            return operateCouponPackageInstance(identity, payload);
        }
        try {
            return operateCouponPackage(identity, payload);
        } catch (BizException exception) {
            if ("ADMIN_MARKETING_RECORD_NOT_FOUND".equals(exception.code()) && isCouponPackageInstanceCompatibleOperation(payload)) {
                return operateCouponPackageInstance(identity, payload);
            }
            throw exception;
        }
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
        Map<String, Object> safePayload = mutablePayload(payload);
        OffsetDateTime now = OffsetDateTime.now();
        Map<String, Object> record = new LinkedHashMap<>();
        String exportId = "issue_failure_export_" + UUID.randomUUID().toString().replace("-", "");
        String operator = normalizeOperator(text(safePayload.get("operator")));
        long total = issueTaskFailures(row.recordId(), Map.of("page", "1", "pageSize", "1")).total();
        record.put("exportId", exportId);
        record.put("exportTaskId", exportId);
        record.put("taskId", exportId);
        record.put("exportObject", "issueTaskFailures");
        record.put("status", "queued");
        record.put("taskStatus", "queued");
        record.put("totalCount", total);
        record.put("failureCount", total);
        record.put("downloadUrl", null);
        record.put("filePath", null);
        record.put("fileName", "issue-task-failures-" + row.recordId() + ".csv");
        record.put("filtersSnapshot", safePayload);
        record.put("createdAt", formatTime(now));
        marketingAdminMapper.insertIssueFailureExportTask(
                exportId,
                "发券失败行导出-" + row.recordId(),
                "queued",
                total,
                writeCrmJson(safePayload),
                "[]",
                operator,
                null,
                null,
                now
        );
        exportTaskDispatcher.dispatchAfterCommit(exportId, () -> runIssueFailureExportTask(exportId, row.recordId(), safePayload, operator));
        marketingAdminMapper.insertIssueFlowLog(
                newFlowNo(),
                row.recordId(),
                null,
                null,
                "ISSUE_FAILURE_EXPORT",
                "SUCCESS",
                "发券失败行导出任务已创建",
                writeCrmJson(record),
                operator,
                now
        );
        return new MarketingAdminRecords.MarketingRecord(record);
    }

    private void runIssueFailureExportTask(String exportId, String issueTaskId, Map<String, Object> payload, String operator) {
        try {
            marketingAdminMapper.startCouponExportTask(exportId, operator, OffsetDateTime.now(DEFAULT_ZONE));
            PageResult<MarketingAdminRecords.MarketingRecord> failures = issueTaskFailures(
                    issueTaskId,
                    Map.of("page", "1", "pageSize", String.valueOf(MAX_EXPORT_ROWS))
            );
            StoredExport storedExport = exportStorage.writeCsv(
                    "marketing-coupon-exports",
                    "issue-task-failures-" + issueTaskId,
                    issueTaskFailuresCsv(failures.list())
            );
            OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
            marketingAdminMapper.completeCouponExportTask(
                    exportId,
                    "finished",
                    failures.total(),
                    storedExport.downloadUrl(),
                    storedExport.filePath(),
                    storedExport.fileSizeBytes(),
                    null,
                    operator,
                    now,
                    null
            );
        } catch (RuntimeException exception) {
            failCouponExportTask(exportId, operator, exception);
        }
    }

    public MarketingAdminRecords.MarketingRecord retryIssueTaskFailures(String identity, Map<String, Object> payload) {
        Map<String, Object> request = mutablePayload(payload);
        request.put("operationType", "retry");
        request.put("retryFailedOnly", true);
        request.putIfAbsent("remark", "重试失败收件人");
        return operateIssueTask(identity, request);
    }

    public Map<String, Object> parseIssueTaskImportFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_ISSUE_IMPORT_FILE_REQUIRED", "请上传会员名单文件");
        }
        String fileName = firstText(file.getOriginalFilename(), "导入名单.xlsx");
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")
                && !lowerName.endsWith(".csv") && !lowerName.endsWith(".txt")) {
            throw new BizException("ADMIN_MARKETING_ISSUE_IMPORT_FILE_INVALID", "仅支持上传 xlsx、xls、csv、txt 格式的名单文件");
        }
        List<List<String>> rawRows = readIssueImportRows(file, lowerName);
        if (rawRows.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_ISSUE_IMPORT_EMPTY", "上传文件内容为空，请检查后重试");
        }
        List<String> firstRow = rawRows.get(0);
        int phoneColumnIndex = detectImportPhoneHeaderColumn(firstRow);
        boolean hasHeader = phoneColumnIndex >= 0 || looksLikeImportHeaderRow(firstRow);
        int startIndex = hasHeader ? 1 : 0;

        LinkedHashSet<String> uniquePhones = new LinkedHashSet<>();
        List<String> invalidSamples = new ArrayList<>();
        int totalRows = 0;
        int duplicateCount = 0;
        int invalidCount = 0;

        for (int index = startIndex; index < rawRows.size(); index++) {
            List<String> cells = rawRows.get(index);
            if (!hasNonBlankCell(cells)) {
                continue;
            }
            totalRows++;
            String candidate = extractImportPhoneCandidate(cells, phoneColumnIndex);
            String phone = normalizeChinaMobile(candidate);
            if (phone == null) {
                invalidCount++;
                if (invalidSamples.size() < 20) {
                    invalidSamples.add("第" + (index + 1) + "行: " + firstText(candidate, "(空)"));
                }
                continue;
            }
            if (!uniquePhones.add(phone)) {
                duplicateCount++;
            }
        }

        if (uniquePhones.isEmpty()) {
            throw new BizException("ADMIN_MARKETING_ISSUE_IMPORT_EMPTY", "未在文件中解析到有效手机号，请检查文件内容");
        }
        if (uniquePhones.size() > SMALL_SYNC_LIMIT) {
            throw new BizException(
                    ISSUE_TASK_FIELD_INVALID_CODE,
                    "导入名单去重后共 " + uniquePhones.size() + " 人，当前同步发券最多支持 " + SMALL_SYNC_LIMIT + " 人，请拆分后导入"
            );
        }

        List<String> recipientPhones = new ArrayList<>(uniquePhones);
        List<MemberProfileRow> matchedMembers = resolveMembersForPhones(recipientPhones);
        Set<String> matchedPhones = new LinkedHashSet<>();
        for (MemberProfileRow member : matchedMembers) {
            String phone = normalizePhone(member.memberPhone());
            if (StringUtils.hasText(phone)) {
                matchedPhones.add(phone);
            }
        }
        List<String> unmatchedSamples = new ArrayList<>();
        int unmatchedCount = 0;
        for (String phone : recipientPhones) {
            if (!matchedPhones.contains(phone)) {
                unmatchedCount++;
                if (unmatchedSamples.size() < 20) {
                    unmatchedSamples.add(maskPhone(phone));
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fileName", fileName);
        result.put("hasHeader", hasHeader);
        result.put("totalRows", totalRows);
        result.put("validCount", recipientPhones.size());
        result.put("duplicateCount", duplicateCount);
        result.put("invalidCount", invalidCount);
        result.put("matchedMemberCount", matchedPhones.size());
        result.put("unmatchedCount", unmatchedCount);
        result.put("recipientPhones", recipientPhones);
        result.put("invalidSamples", invalidSamples);
        result.put("unmatchedSamples", unmatchedSamples);
        return result;
    }

    private List<List<String>> readIssueImportRows(MultipartFile file, String lowerName) {
        try {
            byte[] bytes = file.getBytes();
            if (lowerName.endsWith(".xlsx") || lowerName.endsWith(".xls")) {
                return readExcelImportRows(bytes);
            }
            return readTextImportRows(new String(bytes, StandardCharsets.UTF_8));
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            log.warn("解析定向发券导入文件失败 fileName={}", file.getOriginalFilename(), exception);
            throw new BizException("ADMIN_MARKETING_ISSUE_IMPORT_FILE_READ_FAILED", "读取上传名单文件失败，请确认文件未损坏");
        }
    }

    private List<List<String>> readExcelImportRows(byte[] bytes) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            if (workbook.getNumberOfSheets() == 0) {
                return List.of();
            }
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                return List.of();
            }
            DataFormatter formatter = new DataFormatter();
            List<List<String>> rows = new ArrayList<>();
            int firstRowNum = sheet.getFirstRowNum();
            int lastRowNum = sheet.getLastRowNum();
            for (int r = firstRowNum; r <= lastRowNum; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                int lastCellNum = Math.max(0, row.getLastCellNum());
                List<String> values = new ArrayList<>(lastCellNum);
                for (int c = 0; c < lastCellNum; c++) {
                    values.add(readImportCellText(row.getCell(c), formatter));
                }
                if (hasNonBlankCell(values)) {
                    rows.add(values);
                }
            }
            return rows;
        }
    }

    private String readImportCellText(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            BigDecimal decimal = BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros();
            return decimal.toPlainString();
        }
        String formatted = formatter.formatCellValue(cell);
        return formatted == null ? "" : formatted.replace("\uFEFF", "").trim();
    }

    private List<List<String>> readTextImportRows(String content) {
        if (!StringUtils.hasText(content)) {
            return List.of();
        }
        String normalized = content.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n');
        List<List<String>> rows = new ArrayList<>();
        for (String line : normalized.split("\n")) {
            if (!StringUtils.hasText(line)) {
                continue;
            }
            String[] parts = line.split("[,;\t]");
            List<String> values = new ArrayList<>(parts.length);
            for (String part : parts) {
                String cleaned = part == null ? "" : part.trim();
                if (cleaned.length() >= 2 && cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
                    cleaned = cleaned.substring(1, cleaned.length() - 1).trim();
                }
                values.add(cleaned);
            }
            if (hasNonBlankCell(values)) {
                rows.add(values);
            }
        }
        return rows;
    }

    private int detectImportPhoneHeaderColumn(List<String> row) {
        for (int i = 0; i < row.size(); i++) {
            String normalized = normalizeHeaderToken(row.get(i));
            if (normalized.isEmpty()) {
                continue;
            }
            if (Set.of("手机号", "手机", "手机号码", "联系电话", "会员手机号", "电话", "电话号码",
                    "mobile", "phone", "phonenumber", "targetmobile", "memberphone", "tel").contains(normalized)) {
                return i;
            }
        }
        return -1;
    }

    private boolean looksLikeImportHeaderRow(List<String> row) {
        for (String cell : row) {
            if (normalizeChinaMobile(cell) != null) {
                return false;
            }
        }
        for (String cell : row) {
            String normalized = normalizeHeaderToken(cell);
            if (Set.of("会员编号", "会员号", "姓名", "昵称", "跳过原因", "备注",
                    "memberno", "memberid", "name", "nickname", "reason", "remark").contains(normalized)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeHeaderToken(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return value.replace("\uFEFF", "")
                .replaceAll("[\\s_\\-*（）()【】\\[\\]:：]", "")
                .toLowerCase(Locale.ROOT);
    }

    private boolean hasNonBlankCell(List<String> row) {
        for (String cell : row) {
            if (StringUtils.hasText(cell)) {
                return true;
            }
        }
        return false;
    }

    private String extractImportPhoneCandidate(List<String> cells, int phoneColumnIndex) {
        if (phoneColumnIndex >= 0 && phoneColumnIndex < cells.size()) {
            return cells.get(phoneColumnIndex);
        }
        for (String cell : cells) {
            if (normalizeChinaMobile(cell) != null) {
                return cell;
            }
        }
        for (String cell : cells) {
            if (StringUtils.hasText(cell)) {
                return cell;
            }
        }
        return "";
    }

    private String normalizeChinaMobile(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.replace("\uFEFF", "").trim();
        if (trimmed.matches("(?i)^1\\.[3-9]\\d*E\\+?10$")) {
            try {
                trimmed = new BigDecimal(trimmed).toPlainString();
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        if (trimmed.endsWith(".0")) {
            trimmed = trimmed.substring(0, trimmed.length() - 2);
        }
        String digits = trimmed.replaceAll("\\D", "");
        if (digits.length() == 13 && digits.startsWith("861")) {
            digits = digits.substring(2);
        }
        return digits.matches("^1[3-9]\\d{9}$") ? digits : null;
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
        exportTaskDispatcher.dispatchAfterCommit(taskId, () -> runCouponInstanceExportTask(
                taskId,
                filters,
                columns,
                exportFormat,
                operator
        ));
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
                null,
                now,
                now
        )
                : row);
    }

    private void runCouponInstanceExportTask(
            String taskId,
            Map<String, Object> filters,
            Object columns,
            String exportFormat,
            String operator
    ) {
        try {
            marketingAdminMapper.startCouponExportTask(taskId, operator, OffsetDateTime.now(DEFAULT_ZONE));
            CouponInstanceQuery criteria = couponInstanceQuery(stringQuery(filters));
            List<MarketingAdminRecords.MarketingRecord> rows = marketingAdminMapper.findCouponInstances(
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
                            MAX_EXPORT_ROWS,
                            0
                    )
                    .stream()
                    .map(this::toCouponInstanceRecord)
                    .toList();
            StoredExport storedExport = exportStorage.writeCsv(
                    "marketing-coupon-exports",
                    "coupon-instances-" + taskId,
                    couponInstanceExportCsv(rows, columns)
            );
            OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
            marketingAdminMapper.completeCouponExportTask(
                    taskId,
                    "finished",
                    (long) rows.size(),
                    storedExport.downloadUrl(),
                    storedExport.filePath(),
                    storedExport.fileSizeBytes(),
                    null,
                    operator,
                    now,
                    null
            );
        } catch (RuntimeException exception) {
            failCouponExportTask(taskId, operator, exception);
        }
    }

    private void failCouponExportTask(String taskId, String operator, RuntimeException exception) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        marketingAdminMapper.completeCouponExportTask(
                taskId,
                "failed",
                null,
                null,
                null,
                null,
                firstText(exception.getMessage(), exception.getClass().getSimpleName()),
                operator,
                now,
                now.plusDays(1)
        );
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
        AdminDisplayLabels.addDisplayFields(view, "taskStatus", "syncStatus");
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

    public PageResult<MarketingAdminRecords.MarketingRecord> newUserGiftRecords(
            String activityId,
            Map<String, String> query
    ) {
        String normalizedActivityId = trimToNull(activityId);
        if (normalizedActivityId == null) {
            throw new BizException("ADMIN_NEW_USER_GIFT_NOT_FOUND", "新人注册礼活动不存在");
        }
        resolve(RecordType.NEW_USER_GIFT_ACTIVITY, normalizedActivityId);
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        PageWindow window = pageWindow(safeQuery);
        String memberNo = trimToNull(safeQuery.get("memberNo"));
        String memberPhone = normalizePhone(safeQuery.get("memberPhone"));
        String issueStatus = trimToNull(safeQuery.get("issueStatus"));
        String popupStatus = trimToNull(safeQuery.get("popupStatus"));
        OffsetDateTime startAt = parseApiTime(trimToNull(safeQuery.get("startAt")));
        OffsetDateTime endAt = parseApiTime(trimToNull(safeQuery.get("endAt")));
        long total = marketingAdminMapper.countNewUserGiftRecords(
                normalizedActivityId,
                memberNo,
                memberPhone,
                issueStatus,
                popupStatus,
                startAt,
                endAt
        );
        List<MarketingAdminRecords.MarketingRecord> list = marketingAdminMapper.findNewUserGiftRecords(
                        normalizedActivityId,
                        memberNo,
                        memberPhone,
                        issueStatus,
                        popupStatus,
                        startAt,
                        endAt,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toNewUserGiftRecord)
                .toList();
        return new PageResult<>(total, list);
    }

    public MarketingAdminRecords.MarketingRecord retryNewUserGiftRecord(
            String activityId,
            String recordId,
            Map<String, Object> payload
    ) {
        String normalizedActivityId = trimToNull(activityId);
        if (normalizedActivityId == null) {
            throw new BizException("ADMIN_NEW_USER_GIFT_NOT_FOUND", "新人注册礼活动不存在");
        }
        NewUserGiftRecordRow row = requireNewUserGiftRecordRow(normalizedActivityId, recordId);
        if (!Set.of("failed", "pending").contains(firstText(row.issueStatus(), "pending"))) {
            throw new BizException("ADMIN_NEW_USER_GIFT_RECORD_NOT_RETRYABLE", "当前触发记录不能重试");
        }
        MemberProfileRow member = marketingAdminMapper.findMemberProfileByMemberNo(row.memberNo());
        if (member == null) {
            throw new BizException("ADMIN_MARKETING_MEMBER_NOT_FOUND", "会员不存在或已停用");
        }
        requirePromotionBindableMember(member);
        MarketingRow activityRow = resolve(RecordType.NEW_USER_GIFT_ACTIVITY, normalizedActivityId);
        Map<String, Object> request = mutablePayload(payload);
        Map<String, Object> view = issueNewUserGiftActivity(
                activityRow,
                member,
                row,
                firstText(text(request.get("triggerScene")), "manualRetry"),
                normalizeOperator(text(request.get("operator"))),
                OffsetDateTime.now(DEFAULT_ZONE)
        );
        return toNewUserGiftRecord(requireNewUserGiftRecordRow(normalizedActivityId, row.recordId()));
    }

    public Map<String, Object> currentNewUserGift(String memberNo) {
        String normalizedMemberNo = trimToNull(memberNo);
        if (normalizedMemberNo == null) {
            return null;
        }
        NewUserGiftRecordRow row = marketingAdminMapper.findLatestPendingNewUserGiftRecord(normalizedMemberNo);
        return row == null ? null : currentNewUserGiftView(row, OffsetDateTime.now(DEFAULT_ZONE));
    }

    public Map<String, Object> triggerNewUserGift(Map<String, Object> payload) {
        Map<String, Object> request = mutablePayload(payload);
        String memberNo = requireFieldText(request, "memberNo", NEW_USER_GIFT_FIELD_REQUIRED_CODE);
        MemberProfileRow member = marketingAdminMapper.findMemberProfileByMemberNo(memberNo);
        if (member == null) {
            throw new BizException("ADMIN_MARKETING_MEMBER_NOT_FOUND", "会员不存在或已停用");
        }
        MarketingRow activityRow = currentNewUserGiftActivity(OffsetDateTime.now(DEFAULT_ZONE));
        if (activityRow == null) {
            return null;
        }
        NewUserGiftRecordRow existing = marketingAdminMapper.findNewUserGiftRecordByMember(activityRow.recordId(), member.memberNo());
        if (existing != null) {
            Map<String, Object> existingView = currentNewUserGiftView(existing, OffsetDateTime.now(DEFAULT_ZONE));
            if (existingView != null) {
                return existingView;
            }
            if (!Set.of("failed", "pending").contains(firstText(existing.issueStatus(), "pending"))) {
                return null;
            }
        }
        requirePromotionBindableMember(member);
        return issueNewUserGiftActivity(
                activityRow,
                member,
                existing,
                firstText(text(request.get("triggerScene")), "register"),
                normalizeOperator(text(request.get("operator"))),
                OffsetDateTime.now(DEFAULT_ZONE)
        );
    }

    public Map<String, Object> confirmNewUserGift(String activityId, Map<String, Object> payload) {
        String normalizedActivityId = trimToNull(activityId);
        if (normalizedActivityId == null) {
            throw new BizException("BFF_NEW_USER_GIFT_NOT_FOUND", "当前会员没有待展示新人礼");
        }
        Map<String, Object> request = mutablePayload(payload);
        String memberNo = requireFieldText(request, "memberNo", NEW_USER_GIFT_FIELD_REQUIRED_CODE);
        String recordId = requireFieldText(request, "recordId", NEW_USER_GIFT_FIELD_REQUIRED_CODE);
        String action = requireFieldEnum(
                request,
                "action",
                Set.of("shown", "confirmed", "closed"),
                NEW_USER_GIFT_FIELD_REQUIRED_CODE,
                NEW_USER_GIFT_FIELD_INVALID_CODE
        );
        NewUserGiftRecordRow row = requireNewUserGiftRecordRow(normalizedActivityId, recordId);
        if (!memberNo.equals(row.memberNo())) {
            throw new BizException("BFF_NEW_USER_GIFT_RECORD_INVALID", "记录与当前会员不匹配");
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        Map<String, Object> activityPayload = readPayload(resolve(RecordType.NEW_USER_GIFT_ACTIVITY, normalizedActivityId).payload());
        if (newUserGiftExpired(activityPayload, now)) {
            upsertNewUserGiftRecord(row, row.issueStatus(), row.issueMessage(), couponNoList(row.couponNos()), row.packageNo(), "expired",
                    row.popupShownAt(), row.confirmedAt(), row.retryCount(), row.taskId(), readPayload(row.payload()), now,
                    normalizeOperator(text(request.get("operator"))));
            throw new BizException("BFF_NEW_USER_GIFT_EXPIRED", "新人礼已过期");
        }
        String popupStatus = firstText(row.popupStatus(), "pending");
        OffsetDateTime popupShownAt = row.popupShownAt();
        OffsetDateTime confirmedAt = row.confirmedAt();
        if ("shown".equals(action)) {
            popupStatus = "shown";
            popupShownAt = popupShownAt == null ? now : popupShownAt;
        } else {
            popupStatus = "confirmed";
            popupShownAt = popupShownAt == null ? now : popupShownAt;
            confirmedAt = confirmedAt == null ? now : confirmedAt;
        }
        upsertNewUserGiftRecord(row, row.issueStatus(), row.issueMessage(), couponNoList(row.couponNos()), row.packageNo(), popupStatus,
                popupShownAt, confirmedAt, row.retryCount(), row.taskId(), readPayload(row.payload()), now,
                normalizeOperator(text(request.get("operator"))));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("popupStatus", popupStatus);
        response.put("confirmedAt", confirmedAt == null ? null : formatTime(confirmedAt));
        return sanitizeMarketingResponse(response);
    }

    private void validateNewUserGiftActivityOperation(String activityId, Map<String, Object> payload, OffsetDateTime now) {
        String operation = normalizeOperation(payload);
        if (!StringUtils.hasText(operation)) {
            return;
        }
        switch (operation) {
            case "publish", "resume" -> {
                validateNewUserGiftActivityPayload(activityId, payload, false);
                if ("ended".equals(newUserGiftLifecycleStatus(payload, now))) {
                    throw new BizException("ADMIN_NEW_USER_GIFT_STATUS_INVALID", "活动已过期，不能发布或恢复");
                }
            }
            case "pause" -> {
                String status = firstText(text(payload.get("activityStatus")), "draft");
                if (!Set.of("running", "scheduled", "paused").contains(status)) {
                    throw new BizException("ADMIN_NEW_USER_GIFT_STATUS_INVALID", "当前活动状态不允许暂停");
                }
            }
            case "end", "syncStock" -> {
            }
            default -> throw new BizException("ADMIN_NEW_USER_GIFT_STATUS_INVALID", "当前活动状态不允许该操作");
        }
    }

    private void validateNewUserGiftOverlap(
            String activityId,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String publishStatus,
            String activityStatus
    ) {
        if (!"published".equals(publishStatus) || !Set.of("scheduled", "running", "paused").contains(activityStatus)) {
            return;
        }
        List<MarketingRow> rows = marketingAdminMapper.findRecords(
                RecordType.NEW_USER_GIFT_ACTIVITY.tableName(),
                null,
                "published",
                null,
                200,
                0
        );
        for (MarketingRow row : rows) {
            if (StringUtils.hasText(activityId) && activityId.equals(row.recordId())) {
                continue;
            }
            Map<String, Object> payload = readPayload(row.payload());
            String rowStatus = firstText(text(payload.get("activityStatus")), row.status());
            if (!Set.of("scheduled", "running", "paused").contains(rowStatus)) {
                continue;
            }
            OffsetDateTime rowStartAt = parseApiTime(firstText(text(payload.get("startAt")), text(payload.get("effectiveAt"))));
            OffsetDateTime rowEndAt = parseApiTime(firstText(text(payload.get("endAt")), text(payload.get("expiredAt"))));
            if (rowStartAt == null || rowEndAt == null) {
                continue;
            }
            if (startAt.isBefore(rowEndAt) && endAt.isAfter(rowStartAt)) {
                throw new BizException("ADMIN_NEW_USER_GIFT_OVERLAP", "存在时间重叠的有效新人注册礼");
            }
        }
    }

    private String newUserGiftLifecycleStatus(Map<String, Object> payload, OffsetDateTime now) {
        OffsetDateTime startAt = parseApiTime(firstText(text(payload.get("startAt")), text(payload.get("effectiveAt"))));
        OffsetDateTime endAt = parseApiTime(firstText(text(payload.get("endAt")), text(payload.get("expiredAt"))));
        if (endAt != null && !now.isBefore(endAt)) {
            return "ended";
        }
        if (startAt != null && now.isBefore(startAt)) {
            return "scheduled";
        }
        return "running";
    }

    private void applyNewUserGiftStats(Map<String, Object> payload, String activityId) {
        NewUserGiftStats stats = summarizeNewUserGiftStats(activityId);
        payload.put("triggeredCount", stats.triggeredCount());
        payload.put("issuedCount", stats.issuedCount());
        payload.put("issuedCouponCount", stats.issuedCouponCount());
        payload.put("failedCount", stats.failedCount());
        payload.put("shownCount", stats.shownCount());
        payload.put("confirmedCount", stats.confirmedCount());
        payload.put("claimedPackageCount", stats.claimedPackageCount());
    }

    private NewUserGiftStats summarizeNewUserGiftStats(String activityId) {
        List<NewUserGiftRecordRow> rows = marketingAdminMapper.findNewUserGiftRecords(
                activityId,
                null,
                null,
                null,
                null,
                null,
                null,
                1000,
                0
        );
        long triggeredCount = rows.size();
        long issuedCount = rows.stream().filter(row -> "success".equals(row.issueStatus())).count();
        long issuedCouponCount = rows.stream()
                .filter(row -> "success".equals(row.issueStatus()))
                .mapToLong(row -> couponNoList(row.couponNos()).stream().filter(StringUtils::hasText).count())
                .sum();
        long failedCount = rows.stream().filter(row -> "failed".equals(row.issueStatus())).count();
        long shownCount = rows.stream().filter(row -> Set.of("shown", "confirmed").contains(firstText(row.popupStatus(), "pending"))).count();
        long confirmedCount = rows.stream().filter(row -> "confirmed".equals(row.popupStatus())).count();
        long claimedPackageCount = rows.stream().filter(row -> StringUtils.hasText(trimToNull(row.packageNo()))).count();
        return new NewUserGiftStats(triggeredCount, issuedCount, issuedCouponCount, failedCount, shownCount, confirmedCount, claimedPackageCount);
    }

    private MarketingAdminRecords.MarketingRecord toNewUserGiftRecord(NewUserGiftRecordRow row) {
        Map<String, Object> payload = readPayload(row.payload());
        payload.put("recordId", row.recordId());
        payload.put("activityId", row.activityId());
        payload.putIfAbsent("memberNo", row.memberNo());
        payload.putIfAbsent("memberName", row.memberName());
        payload.put("memberPhone", maskPhone(row.memberPhone()));
        payload.putIfAbsent("triggerScene", row.triggerScene());
        payload.putIfAbsent("triggerAt", formatTime(row.triggerAt()));
        payload.putIfAbsent("issueStatus", row.issueStatus());
        payload.putIfAbsent("issueMessage", row.issueMessage());
        payload.put("couponNos", couponNoList(row.couponNos()));
        payload.putIfAbsent("packageNo", row.packageNo());
        payload.putIfAbsent("popupStatus", row.popupStatus());
        payload.put("popupShownAt", row.popupShownAt() == null ? null : formatTime(row.popupShownAt()));
        payload.put("confirmedAt", row.confirmedAt() == null ? null : formatTime(row.confirmedAt()));
        payload.putIfAbsent("retryCount", row.retryCount());
        payload.putIfAbsent("taskId", row.taskId());
        payload.putIfAbsent("createdAt", formatTime(row.createdAt()));
        payload.put("updatedAt", formatTime(row.updatedAt()));
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(payload));
    }

    private NewUserGiftRecordRow requireNewUserGiftRecordRow(String activityId, String recordId) {
        String normalizedRecordId = trimToNull(recordId);
        if (normalizedRecordId == null) {
            throw new BizException("BFF_NEW_USER_GIFT_RECORD_INVALID", "记录 ID 不能为空");
        }
        NewUserGiftRecordRow row = marketingAdminMapper.findNewUserGiftRecord(activityId, normalizedRecordId);
        if (row == null) {
            throw new BizException("BFF_NEW_USER_GIFT_RECORD_INVALID", "记录不存在或已失效");
        }
        return row;
    }

    private Map<String, Object> currentNewUserGiftView(NewUserGiftRecordRow row, OffsetDateTime now) {
        if (!"success".equals(firstText(row.issueStatus(), "pending"))) {
            return null;
        }
        if (!Set.of("pending", "shown").contains(firstText(row.popupStatus(), "pending"))) {
            return null;
        }
        MarketingRow activityRow;
        try {
            activityRow = resolve(RecordType.NEW_USER_GIFT_ACTIVITY, row.activityId());
        } catch (BizException exception) {
            return null;
        }
        Map<String, Object> activityPayload = readPayload(activityRow.payload());
        if (newUserGiftExpired(activityPayload, now)) {
            upsertNewUserGiftRecord(
                    row,
                    row.issueStatus(),
                    row.issueMessage(),
                    couponNoList(row.couponNos()),
                    row.packageNo(),
                    "expired",
                    row.popupShownAt(),
                    row.confirmedAt(),
                    row.retryCount(),
                    row.taskId(),
                    readPayload(row.payload()),
                    now,
                    "system"
            );
            return null;
        }
        return toNewUserGiftBffView(row, activityPayload);
    }

    private boolean newUserGiftExpired(Map<String, Object> activityPayload, OffsetDateTime now) {
        OffsetDateTime expiredAt = parseApiTime(firstText(text(activityPayload.get("endAt")), text(activityPayload.get("expiredAt"))));
        return expiredAt != null && !now.isBefore(expiredAt);
    }

    private MarketingRow currentNewUserGiftActivity(OffsetDateTime now) {
        List<MarketingRow> rows = marketingAdminMapper.findRecords(
                RecordType.NEW_USER_GIFT_ACTIVITY.tableName(),
                null,
                "published",
                null,
                200,
                0
        );
        for (MarketingRow row : rows) {
            Map<String, Object> payload = readPayload(row.payload());
            String status = firstText(text(payload.get("activityStatus")), row.status());
            if (!Set.of("scheduled", "running").contains(status)) {
                continue;
            }
            OffsetDateTime startAt = parseApiTime(firstText(text(payload.get("startAt")), text(payload.get("effectiveAt"))));
            OffsetDateTime endAt = parseApiTime(firstText(text(payload.get("endAt")), text(payload.get("expiredAt"))));
            if ((startAt == null || !now.isBefore(startAt)) && (endAt == null || now.isBefore(endAt))) {
                return row;
            }
        }
        return null;
    }

    private Map<String, Object> issueNewUserGiftActivity(
            MarketingRow activityRow,
            MemberProfileRow member,
            NewUserGiftRecordRow existing,
            String triggerScene,
            String operator,
            OffsetDateTime now
    ) {
        Map<String, Object> activityPayload = readPayload(activityRow.payload());
        List<Map<String, Object>> giftItems = newUserGiftGiftItems(activityPayload);
        List<String> couponNos = couponNoList(existing == null ? null : existing.couponNos());
        ensureCouponSlots(couponNos, giftItems.size());
        int missingCount = 0;
        for (String couponNo : couponNos) {
            if (!StringUtils.hasText(couponNo)) {
                missingCount++;
            }
        }
        if (missingCount == 0 && existing != null) {
            return currentNewUserGiftView(existing, now);
        }
        String taskId = existing != null && StringUtils.hasText(trimToNull(existing.taskId()))
                ? existing.taskId()
                : "task_" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> baseTask = newUserGiftTaskPayload(activityRow.recordId(), activityPayload, member, taskId, operator, missingCount, now);
        MarketingAdminRecords.MarketingRecord runningTask = persist(RecordType.ISSUE_TASK, taskId, baseTask, now, existing == null || !StringUtils.hasText(trimToNull(existing == null ? null : existing.taskId())));
        upsertCrmIssueTask(taskId, runningTask, now, "NEW_USER_GIFT");
        int successCount = 0;
        int failCount = 0;
        int skippedCount = 0;
        Map<String, Map<String, Object>> templateCache = new HashMap<>();
        for (int index = 0; index < giftItems.size(); index++) {
            if (StringUtils.hasText(trimToNull(couponNos.get(index)))) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>(giftItems.get(index));
            String couponTemplateId = firstText(text(item.get("giftObjectId")), text(item.get("couponTemplateId")));
            Map<String, Object> templatePayload = cachedRecordPayload(templateCache, RecordType.COUPON_TEMPLATE, couponTemplateId);
            String templateTitle = firstText(title(RecordType.COUPON_TEMPLATE, templatePayload), text(templatePayload.get("couponCode")), couponTemplateId);
            Map<String, Object> issueItemPayload = new LinkedHashMap<>(item);
            issueItemPayload.put("couponTemplateId", couponTemplateId);
            issueItemPayload.put("couponTemplateName", firstText(templateTitle, text(item.get("giftObjectName")), couponTemplateId));
            issueItemPayload.put("batchId", firstText(text(item.get("batchId")), text(templatePayload.get("batchId")), "batch_default"));
            issueItemPayload.put("activityId", activityRow.recordId());
            issueItemPayload.put("activityName", firstText(text(activityPayload.get("activityName")), activityRow.recordId()));
            issueItemPayload.put("giftMode", firstText(text(activityPayload.get("giftMode")), "couponList"));
            issueItemPayload.put("sourceName", "新人注册礼");
            issueItemPayload.put("sceneType", "ALL");
            Map<String, Object> taskPayload = new LinkedHashMap<>(baseTask);
            taskPayload.put("couponTemplateId", couponTemplateId);
            taskPayload.put("couponTemplateName", issueItemPayload.get("couponTemplateName"));
            taskPayload.put("batchId", issueItemPayload.get("batchId"));
            taskPayload.put("expiredAt", formatNullableTime(couponTemplateIssueExpiredAt(templatePayload, now)));
            IssueExecutionResult result = issueCouponInstances(
                    taskId,
                    "NEW_USER_GIFT",
                    List.of(member),
                    List.of(new CouponIssueItem(couponTemplateId, text(issueItemPayload.get("batchId")), 1, issueItemPayload)),
                    taskPayload,
                    now
            );
            successCount += result.successCount();
            failCount += result.failCount();
            skippedCount += result.skippedCount();
            if (!result.couponNos().isEmpty()) {
                couponNos.set(index, result.couponNos().get(0));
            }
        }
        String issueStatus;
        String issueMessage = null;
        if (failCount > 0) {
            issueStatus = "failed";
            issueMessage = "新人礼发券失败，请在后台参与记录页重试";
        } else if (skippedCount > 0 && successCount == 0) {
            issueStatus = "skipped";
            issueMessage = "新人礼已幂等跳过";
        } else if (skippedCount > 0) {
            issueStatus = "failed";
            issueMessage = "新人礼部分发放失败，请在后台参与记录页重试";
        } else {
            issueStatus = "success";
        }
        Map<String, Object> existingPayload = existing == null ? new LinkedHashMap<>() : readPayload(existing.payload());
        String popupStatus = "success".equals(issueStatus)
                ? firstText(existing == null ? null : existing.popupStatus(), "pending")
                : firstText(existing == null ? null : existing.popupStatus(), "none");
        OffsetDateTime popupShownAt = existing == null ? null : existing.popupShownAt();
        OffsetDateTime confirmedAt = existing == null ? null : existing.confirmedAt();
        int retryCount = existing == null ? 0 : existing.retryCount() + 1;
        Map<String, Object> recordPayload = newUserGiftRecordPayload(
                activityRow.recordId(),
                activityPayload,
                member,
                existing == null ? "newgift_record_" + UUID.randomUUID().toString().replace("-", "") : existing.recordId(),
                taskId,
                triggerScene,
                couponNos,
                popupStatus,
                popupShownAt,
                confirmedAt,
                retryCount,
                now,
                existingPayload
        );
        String recordId = text(recordPayload.get("recordId"));
        upsertNewUserGiftRecord(
                new NewUserGiftRecordRow(
                        recordId,
                        activityRow.recordId(),
                        member.memberNo(),
                        member.memberName(),
                        member.memberPhone(),
                        triggerScene,
                        now,
                        issueStatus,
                        issueMessage,
                        writeJsonValue(couponNos, List.of()),
                        text(recordPayload.get("packageNo")),
                        popupStatus,
                        popupShownAt,
                        confirmedAt,
                        retryCount,
                        taskId,
                        writeJsonValue(recordPayload, Map.of()),
                        now,
                        now
                ),
                issueStatus,
                issueMessage,
                couponNos,
                text(recordPayload.get("packageNo")),
                popupStatus,
                popupShownAt,
                confirmedAt,
                retryCount,
                taskId,
                recordPayload,
                now,
                operator
        );
        Map<String, Object> completedTask = new LinkedHashMap<>(runningTask);
        completedTask.put("taskStatus", failCount + skippedCount > 0 ? "partiallyCompleted" : "completed");
        completedTask.put("syncStatus", failCount + skippedCount > 0 ? "PARTIALLY_COMPLETED" : "COMPLETED");
        completedTask.put("successCount", successCount);
        completedTask.put("failCount", failCount);
        completedTask.put("skippedCount", skippedCount);
        completedTask.put("executedAt", formatTime(now));
        MarketingAdminRecords.MarketingRecord completedTaskRecord = persist(RecordType.ISSUE_TASK, taskId, completedTask, now, false);
        upsertCrmIssueTask(taskId, completedTaskRecord, now, "NEW_USER_GIFT");
        if (!"success".equals(issueStatus)) {
            return null;
        }
        return currentNewUserGiftView(requireNewUserGiftRecordRow(activityRow.recordId(), recordId), now);
    }

    private Map<String, Object> newUserGiftTaskPayload(
            String activityId,
            Map<String, Object> activityPayload,
            MemberProfileRow member,
            String taskId,
            String operator,
            int estimatedCoupons,
            OffsetDateTime now
    ) {
        Map<String, Object> task = new LinkedHashMap<>();
        task.put("taskId", taskId);
        task.put("taskName", firstText(text(activityPayload.get("activityName")), "新人注册礼") + "-自动发券");
        task.put("source", "NEW_USER_GIFT");
        task.put("sourceName", "新人注册礼");
        task.put("activityId", activityId);
        task.put("activityName", firstText(text(activityPayload.get("activityName")), activityId));
        task.put("issueMode", "targeted");
        task.put("issueTargetType", "singleMember");
        task.put("targetMemberNo", member.memberNo());
        task.put("targetMobile", member.memberPhone());
        task.put("estimatedMembers", 1);
        task.put("estimatedCoupons", Math.max(1, estimatedCoupons));
        task.put("approvalStatus", "approved");
        task.put("taskStatus", "running");
        task.put("operator", operator);
        task.put("businessType", "coupon");
        task.put("sceneType", "ALL");
        task.put("createdAt", formatTime(now));
        return task;
    }

    private Map<String, Object> newUserGiftRecordPayload(
            String activityId,
            Map<String, Object> activityPayload,
            MemberProfileRow member,
            String recordId,
            String taskId,
            String triggerScene,
            List<String> couponNos,
            String popupStatus,
            OffsetDateTime popupShownAt,
            OffsetDateTime confirmedAt,
            int retryCount,
            OffsetDateTime now,
            Map<String, Object> existingPayload
    ) {
        Map<String, Object> payload = existingPayload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(existingPayload);
        payload.put("recordId", recordId);
        payload.put("activityId", activityId);
        payload.put("activityName", firstText(text(activityPayload.get("activityName")), activityId));
        payload.put("giftMode", firstText(text(activityPayload.get("giftMode")), "couponList"));
        payload.put("couponPackageId", text(activityPayload.get("couponPackageId")));
        payload.put("couponPackageName", text(activityPayload.get("couponPackageName")));
        payload.put("memberNo", member.memberNo());
        payload.put("memberName", member.memberName());
        payload.put("memberPhone", member.memberPhone());
        payload.put("triggerScene", triggerScene);
        payload.put("triggerAt", formatTime(now));
        payload.put("taskId", taskId);
        payload.put("popupTitle", text(activityPayload.get("popupTitle")));
        payload.put("popupSubtitle", text(activityPayload.get("popupSubtitle")));
        payload.put("popupButtonText", text(activityPayload.get("popupButtonText")));
        payload.put("popupImageUrl", text(activityPayload.get("popupImageUrl")));
        payload.put("couponNos", couponNos);
        payload.put("packageNo", text(payload.get("packageNo")));
        payload.put("popupStatus", popupStatus);
        payload.put("popupShownAt", popupShownAt == null ? null : formatTime(popupShownAt));
        payload.put("confirmedAt", confirmedAt == null ? null : formatTime(confirmedAt));
        payload.put("retryCount", retryCount);
        payload.put("issuedAt", firstText(text(payload.get("issuedAt")), formatTime(now)));
        payload.put("giftItems", decorateNewUserGiftItems(activityPayload, couponNos));
        return payload;
    }

    private Map<String, Object> toNewUserGiftBffView(NewUserGiftRecordRow row, Map<String, Object> activityPayload) {
        Map<String, Object> payload = readPayload(row.payload());
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("activityId", row.activityId());
        view.put("activityName", firstText(text(payload.get("activityName")), firstText(text(activityPayload.get("activityName")), row.activityId())));
        view.put("recordId", row.recordId());
        view.put("popupTitle", firstText(text(payload.get("popupTitle")), text(activityPayload.get("popupTitle"))));
        view.put("popupSubtitle", firstText(text(payload.get("popupSubtitle")), text(activityPayload.get("popupSubtitle"))));
        view.put("popupButtonText", firstText(text(payload.get("popupButtonText")), text(activityPayload.get("popupButtonText"))));
        view.put("popupImageUrl", firstText(text(payload.get("popupImageUrl")), text(activityPayload.get("popupImageUrl"))));
        view.put("couponNos", couponNoList(row.couponNos()));
        view.put("packageNo", row.packageNo());
        view.put("giftItems", decorateNewUserGiftItems(activityPayload, couponNoList(row.couponNos())));
        view.put("issuedAt", firstText(text(payload.get("issuedAt")), formatTime(row.createdAt())));
        view.put("popupStatus", firstText(row.popupStatus(), "pending"));
        AdminDisplayLabels.addDisplayFields(view, "popupStatus");
        return sanitizeMarketingResponse(view);
    }

    private List<Map<String, Object>> decorateNewUserGiftItems(Map<String, Object> activityPayload, List<String> couponNos) {
        List<Map<String, Object>> items = newUserGiftGiftItems(activityPayload);
        List<Map<String, Object>> decorated = new ArrayList<>();
        Map<String, Map<String, Object>> templateCache = new HashMap<>();
        for (int index = 0; index < items.size(); index++) {
            Map<String, Object> item = new LinkedHashMap<>(items.get(index));
            String couponTemplateId = firstText(text(item.get("giftObjectId")), text(item.get("couponTemplateId")));
            Map<String, Object> templatePayload = cachedRecordPayload(templateCache, RecordType.COUPON_TEMPLATE, couponTemplateId);
            String templateTitle = firstText(title(RecordType.COUPON_TEMPLATE, templatePayload), text(templatePayload.get("couponCode")), couponTemplateId);
            String giftObjectName = text(item.get("giftObjectName"));
            String configuredCouponName = text(item.get("couponName"));
            String couponName = firstText(
                    sameText(configuredCouponName, giftObjectName) ? null : configuredCouponName,
                    text(item.get("templateName")),
                    templateTitle,
                    giftObjectName
            );
            String amountText = firstText(text(item.get("amountText")), "");
            item.put("couponTemplateId", couponTemplateId);
            item.put("couponName", couponName);
            item.put("displayName", firstText(text(item.get("displayName")), couponName));
            item.put("templateName", firstText(text(item.get("templateName")), templateTitle));
            if (sameText(amountText, giftObjectName) || sameText(amountText, configuredCouponName)) {
                item.put("amountText", buildCouponAmountText(templatePayload));
            }
            item.put("imageUrl", firstText(text(item.get("giftImageUrl")), text(item.get("imageUrl"))));
            item.put("couponNo", index < couponNos.size() ? couponNos.get(index) : null);
            decorated.add(sanitizeMarketingResponse(item));
        }
        return decorated;
    }

    private List<Map<String, Object>> newUserGiftGiftItems(Map<String, Object> activityPayload) {
        Object raw = activityPayload.get("giftItems");
        if (!(raw instanceof List<?> items)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                result.add(stringMap(map));
            }
        }
        return result;
    }

    private OffsetDateTime couponTemplateIssueExpiredAt(Map<String, Object> templatePayload, OffsetDateTime now) {
        String validityType = firstText(text(templatePayload.get("validityType")), "fixed");
        if ("afterClaim".equalsIgnoreCase(validityType)) {
            int days = Math.max(0, intValue(templatePayload.get("validDaysAfterClaim"), 0));
            return days > 0 ? now.plusDays(days) : null;
        }
        return parseApiTime(firstNonBlank(
                text(templatePayload.get("validEndAt")),
                text(templatePayload.get("endAt")),
                text(templatePayload.get("expiredAt"))
        ));
    }

    private void upsertNewUserGiftRecord(
            NewUserGiftRecordRow current,
            String issueStatus,
            String issueMessage,
            List<String> couponNos,
            String packageNo,
            String popupStatus,
            OffsetDateTime popupShownAt,
            OffsetDateTime confirmedAt,
            int retryCount,
            String taskId,
            Map<String, Object> payload,
            OffsetDateTime now,
            String operator
    ) {
        marketingAdminMapper.upsertNewUserGiftRecord(
                current.recordId(),
                current.activityId(),
                current.memberNo(),
                firstText(current.memberName(), text(payload.get("memberName"))),
                firstText(current.memberPhone(), text(payload.get("memberPhone"))),
                firstText(text(payload.get("triggerScene")), current.triggerScene()),
                current.triggerAt() == null ? now : current.triggerAt(),
                issueStatus,
                issueMessage,
                writeJsonValue(couponNos, List.of()),
                packageNo,
                popupStatus,
                popupShownAt,
                confirmedAt,
                retryCount,
                taskId,
                writeJsonValue(payload, Map.of()),
                operator,
                now
        );
    }

    private List<String> couponNoList(String rawValue) {
        List<String> values = new ArrayList<>();
        if (!StringUtils.hasText(trimToNull(rawValue))) {
            return values;
        }
        try {
            List<Object> source = objectMapper.readValue(rawValue, LIST_TYPE);
            for (Object item : source) {
                values.add(trimToNull(item == null ? null : String.valueOf(item)));
            }
            return values;
        } catch (JacksonException exception) {
            log.warn("marketing.new-user-gift.coupon-nos.parse-failed raw={}", rawValue, exception);
            return values;
        }
    }

    private void ensureCouponSlots(List<String> couponNos, int size) {
        while (couponNos.size() < size) {
            couponNos.add(null);
        }
    }

    private String buildCouponAmountText(Map<String, Object> templatePayload) {
        String couponType = firstText(text(templatePayload.get("couponType")), "amount");
        if ("gift".equalsIgnoreCase(couponType)) {
            return "专享";
        }
        if ("discount".equals(couponType)) {
            String discountRate = firstText(text(templatePayload.get("discountRate")), text(templatePayload.get("discountPercent")));
            return StringUtils.hasText(discountRate) ? discountRate + " 折" : "折扣券";
        }
        Long amountCent = parseLong(firstNonNull(templatePayload.get("discountAmountCent"), templatePayload.get("amountCent")));
        if (amountCent != null && amountCent > 0) {
            return formatCentAmount(amountCent);
        }
        String amount = firstText(text(templatePayload.get("amount")), text(templatePayload.get("discountAmount")));
        if (!StringUtils.hasText(amount)) {
            return "优惠券";
        }
        try {
            if (new BigDecimal(amount).compareTo(BigDecimal.ZERO) <= 0) {
                return "专享";
            }
        } catch (NumberFormatException exception) {
            return "￥" + amount;
        }
        return "￥" + amount;
    }

    private String buildCouponThresholdText(Map<String, Object> templatePayload) {
        String thresholdText = trimToNull(text(templatePayload.get("thresholdText")));
        if (thresholdText != null) {
            return thresholdText;
        }
        Long thresholdCent = parseLong(firstNonNull(templatePayload.get("thresholdAmountCent"), templatePayload.get("minSpendCent")));
        if (thresholdCent != null && thresholdCent > 0) {
            return "满 " + formatCentAmount(thresholdCent) + " 可用";
        }
        String thresholdAmount = trimToNull(text(templatePayload.get("thresholdAmount")));
        if (thresholdAmount != null) {
            return "满 ￥" + thresholdAmount + " 可用";
        }
        return "无门槛";
    }

    private String buildCouponValidityText(Map<String, Object> templatePayload) {
        String validityText = trimToNull(text(templatePayload.get("validityText")));
        if (validityText != null) {
            return validityText;
        }
        String validityType = firstText(text(templatePayload.get("validityType")), "fixed");
        if ("afterClaim".equals(validityType)) {
            int days = Math.max(0, intValue(templatePayload.get("validDaysAfterClaim"), 0));
            return days > 0 ? "领取后 " + days + " 天有效" : "有效期以后端规则为准";
        }
        String validStartAt = firstNonBlank(text(templatePayload.get("validStartAt")), text(templatePayload.get("startAt")));
        String validEndAt = firstNonBlank(text(templatePayload.get("validEndAt")), text(templatePayload.get("endAt")));
        if (StringUtils.hasText(validStartAt) && StringUtils.hasText(validEndAt)) {
            return validStartAt + " 至 " + validEndAt;
        }
        return "有效期以后端规则为准";
    }

    private String formatCentAmount(long cent) {
        BigDecimal value = BigDecimal.valueOf(cent).movePointLeft(2).stripTrailingZeros();
        return "￥" + value.toPlainString();
    }

    private Long parseLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return new BigDecimal(String.valueOf(value).trim()).longValue();
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String formatNullableTime(OffsetDateTime value) {
        return value == null ? null : formatTime(value);
    }

    private void putIfMissing(Map<String, Object> payload, String key, Object value) {
        if (!payload.containsKey(key) || payload.get(key) == null || "".equals(String.valueOf(payload.get(key)).trim())) {
            payload.put(key, value);
        }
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
        MarketingAdminRecords.MarketingRecord couponTemplate = requireCouponCodeTemplate(payload);
        List<MarketingAdminRecords.MarketingRecord> records = new ArrayList<>();
        boolean collectResponse = count <= MAX_CODE_GENERATE_RESPONSE_SIZE;
        OffsetDateTime now = OffsetDateTime.now();
        String couponTemplateId = text(couponTemplate.get("couponTemplateId"));
        String couponTemplateName = firstText(
                text(couponTemplate.get("title")),
                text(couponTemplate.get("templateDisplay")),
                text(couponTemplate.get("couponCode")),
                couponTemplateId
        );
        String couponType = firstText(text(couponTemplate.get("couponType")), text(payload.get("couponType")), "amount");
        Set<String> generatedExchangeCodes = new LinkedHashSet<>();
        for (int index = 0; index < count; index++) {
            String recordId = "code_" + UUID.randomUUID().toString().replace("-", "");
            String couponNo = BusinessNoGenerator.nextCouponNo();
            String externalCouponNo = "thirdParty".equals(codeType)
                    ? firstText(text(payload.get("externalCouponNo")), text(payload.get("exchangeCode")), couponNo)
                    : null;
            String exchangeCodeSource = firstText(text(payload.get("exchangeCode")), externalCouponNo, couponNo);
            String exchangeCode = "thirdParty".equals(codeType)
                    ? normalizeExchangeCode(exchangeCodeSource)
                    : newUniqueExchangeCode(generatedExchangeCodes);
            String exchangeCodeDisplay = "thirdParty".equals(codeType)
                    ? firstText(exchangeCodeSource, exchangeCode)
                    : exchangeCode;
            Map<String, Object> next = new LinkedHashMap<>();
            next.put("codeRecordId", recordId);
            next.put("codeType", codeType);
            next.put("couponNo", couponNo);
            next.put("exchangeCode", exchangeCode);
            next.put("exchangeCodeDisplay", exchangeCodeDisplay);
            next.put("legacyExchangeCode", exchangeCode.equals(couponNo) ? null : couponNo);
            next.put("exchangeCodeGeneratedAt", formatTime(now));
            next.put("couponPassword", "selfPassword".equals(text(payload.get("generateMode"))) ? randomShortCode() : null);
            next.put("couponTemplateId", couponTemplateId);
            next.put("couponTemplateName", couponTemplateName);
            next.put("couponType", couponType);
            next.put("batchId", firstText(text(payload.get("batchId")), "batch_default"));
            next.put("batchTitle", firstText(text(payload.get("batchTitle")), text(payload.get("batchName")), text(payload.get("importBatchName")), "发券批次"));
            next.put("providerName", text(payload.get("providerName")));
            next.put("externalCouponNo", externalCouponNo);
            next.put("externalBatchNo", text(payload.get("externalBatchNo")));
            next.put("issueSource", "thirdParty".equals(codeType) ? "thirdParty" : "batch");
            next.put("issueSceneName", firstText(text(payload.get("batchName")), text(payload.get("importBatchName")), "后台批量生成"));
            next.put("codeStatus", firstText(text(payload.get("defaultCodeStatus")), "unassigned"));
            next.put("importBatchNo", trimToNull(firstText(text(payload.get("importBatchNo")), text(payload.get("externalBatchNo")), text(payload.get("importBatchName")))));
            next.put("importFileName", trimToNull(firstText(text(payload.get("importFileName")), text(payload.get("fileName")))));
            next.put("syncStatus", "thirdParty".equals(codeType) ? "pending" : null);
            next.put("riskTags", List.of());
            next.put("operationRecords", List.of(operationRecord(action, "券码生成导入")));
            MarketingAdminRecords.MarketingRecord record = persist(RecordType.COUPON_CODE, recordId, next, now, true, collectResponse);
            syncPromotionExchangeCode(record, now);
            if (collectResponse) {
                records.add(record);
            }
        }
        return records;
    }

    private MarketingAdminRecords.MarketingRecord requireCouponCodeTemplate(Map<String, Object> payload) {
        String templateId = trimToNull(firstText(
                text(payload.get("couponTemplateId")),
                text(payload.get("templateId")),
                text(payload.get("templateNo"))
        ));
        if (templateId == null) {
            throw new BizException(COUPON_CODE_TEMPLATE_REQUIRED_CODE, "券码必须绑定券模板");
        }
        MarketingRow row = marketingAdminMapper.findRecordByIdentity(RecordType.COUPON_TEMPLATE.tableName(), templateId);
        if (row == null) {
            throw new BizException(COUPON_CODE_TEMPLATE_UNAVAILABLE_CODE, "券码绑定的券模板不存在，不能生成或导入兑换码");
        }
        MarketingAdminRecords.MarketingRecord record = toRecord(RecordType.COUPON_TEMPLATE, row);
        if (!"ENABLED".equals(promotionTemplateStatus(record))) {
            throw new BizException(COUPON_CODE_TEMPLATE_UNAVAILABLE_CODE, "券码绑定的券模板未发布，不能生成或导入兑换码");
        }
        return record;
    }

    private void syncPromotionExchangeCode(MarketingAdminRecords.MarketingRecord record, OffsetDateTime now) {
        String exchangeCode = couponExchangeCode(record);
        String templateNo = trimToNull(firstNonBlank(
                text(record.get("couponTemplateId")),
                text(record.get("templateNo")),
                text(record.get("templateId"))
        ));
        if (exchangeCode == null || templateNo == null) {
            throw new BizException("ADMIN_MARKETING_COUPON_CODE_EXCHANGE_SYNC_REQUIRED", "券码兑换同步缺少兑换码或券模板");
        }
        String exchangeStatus = promotionExchangeStatus(text(record.get("codeStatus")));
        OffsetDateTime expiredAt = parseApiTime(firstNonBlank(
                text(record.get("exchangeExpiredAt")),
                text(record.get("expiredAt")),
                text(record.get("validEndAt")),
                text(record.get("endAt"))
        ));
        int affected = marketingAdminMapper.upsertPromotionExchangeCode(
                exchangeCode,
                templateNo,
                exchangeStatus,
                expiredAt,
                normalizeOperator(text(record.get("operator"))),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MARKETING_COUPON_CODE_EXCHANGE_SYNC_FAILED", "券码兑换同步失败");
        }
        record.put("exchangeCode", exchangeCode);
        record.put("exchangeCodeDisplay", exchangeCodeDisplay(record, exchangeCode));
        String legacyExchangeCode = legacyExchangeCode(record, exchangeCode);
        if (legacyExchangeCode != null) {
            record.put("legacyExchangeCode", legacyExchangeCode);
        }
        record.put("exchangeStatus", exchangeStatus);
    }

    private void enrichCouponCodeExchangeFields(List<MarketingAdminRecords.MarketingRecord> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<String> exchangeCodes = new ArrayList<>();
        for (MarketingAdminRecords.MarketingRecord record : records) {
            String exchangeCode = couponExchangeCode(record);
            if (exchangeCode != null && !exchangeCodes.contains(exchangeCode)) {
                exchangeCodes.add(exchangeCode);
            }
        }
        if (exchangeCodes.isEmpty()) {
            return;
        }
        Map<String, ExchangeCodeSnapshotRow> snapshots = new HashMap<>();
        for (ExchangeCodeSnapshotRow snapshot : marketingAdminMapper.findExchangeCodeSnapshots(exchangeCodes)) {
            snapshots.put(snapshot.exchangeCode(), snapshot);
        }
        for (MarketingAdminRecords.MarketingRecord record : records) {
            String exchangeCode = couponExchangeCode(record);
            if (exchangeCode == null) {
                continue;
            }
            record.put("exchangeCode", exchangeCode);
            record.put("exchangeCodeDisplay", exchangeCodeDisplay(record, exchangeCode));
            String legacyExchangeCode = legacyExchangeCode(record, exchangeCode);
            if (legacyExchangeCode != null) {
                record.put("legacyExchangeCode", legacyExchangeCode);
            }
            ExchangeCodeSnapshotRow snapshot = snapshots.get(exchangeCode);
            if (snapshot == null) {
                record.put("exchangeStatus", "NOT_SYNCED");
                record.put("exchangeMemberNo", null);
                record.put("exchangeMemberName", null);
                record.put("exchangeMemberPhone", null);
                record.put("exchangeUsedAt", null);
                record.put("issuedCouponNo", null);
                continue;
            }
            record.put("exchangeStatus", snapshot.exchangeStatus());
            record.put("exchangeMemberNo", snapshot.exchangeMemberNo());
            record.put("exchangeMemberName", snapshot.exchangeMemberName());
            record.put("exchangeMemberPhone", snapshot.exchangeMemberPhone());
            record.put("exchangeUsedAt", snapshot.exchangeUsedAt() == null ? null : formatTime(snapshot.exchangeUsedAt()));
            record.put("issuedCouponNo", snapshot.issuedCouponNo());
            record.put("issuedCouponNos", StringUtils.hasText(snapshot.issuedCouponNo())
                    ? List.of(snapshot.issuedCouponNo())
                    : List.of());
        }
    }

    private String couponExchangeCode(Map<String, Object> record) {
        return trimToNull(firstNonBlank(text(record.get("exchangeCode")), text(record.get("couponNo"))));
    }

    private String exchangeCodeDisplay(Map<String, Object> record, String exchangeCode) {
        return firstText(text(record.get("exchangeCodeDisplay")), exchangeCode);
    }

    private String legacyExchangeCode(Map<String, Object> record, String exchangeCode) {
        String legacyExchangeCode = trimToNull(text(record.get("legacyExchangeCode")));
        if (legacyExchangeCode != null) {
            return legacyExchangeCode;
        }
        String couponNo = trimToNull(text(record.get("couponNo")));
        if (couponNo == null || couponNo.equals(exchangeCode)) {
            return null;
        }
        return couponNo;
    }

    private String newUniqueExchangeCode(Set<String> generatedExchangeCodes) {
        for (int attempt = 0; attempt < 64; attempt++) {
            String exchangeCode = randomExchangeCode();
            if (generatedExchangeCodes.contains(exchangeCode)) {
                continue;
            }
            if (!marketingAdminMapper.findExchangeCodeSnapshots(List.of(exchangeCode)).isEmpty()) {
                continue;
            }
            generatedExchangeCodes.add(exchangeCode);
            return exchangeCode;
        }
        throw new BizException("ADMIN_MARKETING_EXCHANGE_CODE_GENERATE_FAILED", "券码兑换码生成失败，请重试");
    }

    private String randomExchangeCode() {
        StringBuilder code = new StringBuilder(6);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int index = 0; index < 4; index++) {
            code.append(EXCHANGE_CODE_LETTERS[random.nextInt(EXCHANGE_CODE_LETTERS.length)]);
        }
        for (int index = 0; index < 2; index++) {
            code.append(random.nextInt(10));
        }
        return code.toString();
    }

    private String normalizeExchangeCode(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        return value.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
    }

    private String promotionExchangeStatus(String codeStatus) {
        String normalized = trimToNull(codeStatus);
        if (normalized == null) {
            return "AVAILABLE";
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "used", "redeemed", "exchanged" -> "USED";
            case "expired", "expire" -> "EXPIRED";
            case "disabled", "disable", "void", "voided", "invalid", "cancelled", "canceled", "stopped", "stop",
                    "offline", "unavailable" -> "DISABLED";
            default -> "AVAILABLE";
        };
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
        } else if (type == RecordType.PROMOTION_DISCOUNT_ACTIVITY) {
            sanitizePromotionDiscountActivityPayload(next);
            validatePromotionDiscountActivityPayload(next);
        } else if (type == RecordType.NEW_USER_GIFT_ACTIVITY) {
            sanitizeNewUserGiftActivityPayload(next);
            validateNewUserGiftActivityPayload(null, next, true);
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
        } else if (type == RecordType.PROMOTION_DISCOUNT_ACTIVITY) {
            sanitizePromotionDiscountActivityPayload(next);
            validatePromotionDiscountActivityPayload(next);
        } else if (type == RecordType.NEW_USER_GIFT_ACTIVITY) {
            sanitizeNewUserGiftActivityPayload(next);
        }
        return next;
    }

    private void sanitizeNewUserGiftActivityPayload(Map<String, Object> payload) {
        payload.remove("activityId");
        payload.remove("activityCode");
        payload.remove("triggeredCount");
        payload.remove("issuedCount");
        payload.remove("issuedCouponCount");
        payload.remove("failedCount");
        payload.remove("shownCount");
        payload.remove("confirmedCount");
        payload.remove("claimedPackageCount");
        payload.remove("auditRecords");
        payload.remove("operator");
        payload.remove("updatedAt");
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

    private void sanitizePromotionDiscountActivityPayload(Map<String, Object> payload) {
        payload.remove("activityId");
        payload.remove("activityCode");
        payload.remove("runtimeActivityNos");
        payload.remove("effectSummary");
        payload.remove("publishedAt");
        payload.put("promotionType", normalizePromotionDiscountType(text(payload.get("promotionType"))));
        payload.put("scenes", promotionDiscountScenes(payload));
        Object rawRules = payload.get("rules");
        if (rawRules instanceof List<?> rules) {
            List<Map<String, Object>> sanitizedRules = new ArrayList<>();
            for (Object rule : rules) {
                if (rule instanceof Map<?, ?> map) {
                    sanitizedRules.add(new LinkedHashMap<>(stringMap(map)));
                }
            }
            payload.put("rules", sanitizedRules);
        }
        Object rawMemberRules = payload.get("memberLevelRules");
        if (rawMemberRules instanceof List<?> rules) {
            List<Map<String, Object>> sanitizedRules = new ArrayList<>();
            for (Object rule : rules) {
                if (rule instanceof Map<?, ?> map) {
                    sanitizedRules.add(new LinkedHashMap<>(stringMap(map)));
                }
            }
            payload.put("memberLevelRules", sanitizedRules);
        }
        enrichPromotionMemberLevelDisplay(payload);
    }

    private void validatePromotionDiscountActivityPayload(Map<String, Object> payload) {
        requirePromotionDiscountText(payload, "activityName");
        String promotionType = normalizePromotionDiscountType(text(payload.get("promotionType")));
        if (!PROMOTION_DISCOUNT_TYPES.contains(promotionType)) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_INVALID_CODE, "promotionType 不合法");
        }
        List<String> scenes = promotionDiscountScenes(payload);
        if (scenes.isEmpty()) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE, "scenes 不能为空");
        }
        OffsetDateTime startAt = parseApiTime(text(payload.get("startAt")));
        OffsetDateTime endAt = parseApiTime(text(payload.get("endAt")));
        if (startAt == null || endAt == null) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE, "活动时间不能为空");
        }
        if (!endAt.isAfter(startAt)) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_INVALID_CODE, "活动结束时间必须晚于开始时间");
        }
        if ("MEMBER_LEVEL_DISCOUNT".equals(promotionType)) {
            validatePromotionMemberLevelRules(payload);
            return;
        }
        List<Map<String, Object>> rules = promotionDiscountRuleList(payload);
        if (rules.isEmpty()) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE, "rules 不能为空");
        }
        for (Map<String, Object> rule : rules) {
            long threshold = Math.max(0L, longValue(firstNonNull(rule.get("thresholdAmountCent"), payload.get("thresholdAmountCent")), 0L));
            if ("ORDER_THRESHOLD_REDUCTION".equals(promotionType)) {
                long discount = longValue(firstNonNull(rule.get("discountAmountCent"), payload.get("discountAmountCent")), 0L);
                if (threshold <= 0 || discount <= 0 || discount >= threshold) {
                    throw new BizException(PROMOTION_DISCOUNT_FIELD_INVALID_CODE, "满减规则必须满足 thresholdAmountCent > discountAmountCent > 0");
                }
            } else {
                BigDecimal percent = promotionDiscountPercentValue(firstNonNull(rule.get("discountPercent"), payload.get("discountPercent")));
                if (percent == null || percent.compareTo(BigDecimal.ZERO) <= 0 || percent.compareTo(BigDecimal.valueOf(100)) >= 0) {
                    throw new BizException(PROMOTION_DISCOUNT_FIELD_INVALID_CODE, "折扣规则 discountPercent 必须大于 0 且小于 100");
                }
            }
        }
        if ("targeted".equals(text(payload.get("targetMode"))) && stringList(payload.get("targetIds")).isEmpty()) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE, "定向活动 targetIds 不能为空");
        }
    }

    private void validatePromotionMemberLevelRules(Map<String, Object> payload) {
        List<Map<String, Object>> rules = promotionMemberLevelRuleList(payload);
        if (rules.isEmpty()) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE, "memberLevelRules 不能为空");
        }
        Set<String> levelCodes = new LinkedHashSet<>();
        for (Map<String, Object> rule : rules) {
            String levelCode = firstText(text(rule.get("memberLevel")), text(rule.get("levelCode")), text(rule.get("memberLevelCode")));
            if (!StringUtils.hasText(levelCode)) {
                throw new BizException(PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE, "memberLevelRules[].memberLevel 不能为空");
            }
            if (!levelCodes.add(levelCode.trim().toUpperCase(Locale.ROOT))) {
                throw new BizException(PROMOTION_DISCOUNT_FIELD_INVALID_CODE, "memberLevelRules 会员等级不能重复");
            }
            BigDecimal percent = promotionDiscountPercentValue(rule.get("discountPercent"));
            if (percent == null || percent.compareTo(BigDecimal.ZERO) <= 0 || percent.compareTo(BigDecimal.valueOf(100)) >= 0) {
                throw new BizException(PROMOTION_DISCOUNT_FIELD_INVALID_CODE, "memberLevelRules[].discountPercent 必须大于 0 且小于 100");
            }
        }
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
        sanitizeCouponTemplateDisplayTexts(payload);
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

    /**
     * 券详情四项展示配置（使用门槛/适用范围/领取来源/使用说明富文本）。
     * 展示文案不属于交易规则：缺失保持 null，空值归一为空串；长文本超限明确报错不截断；
     * 富文本去除脚本/事件属性和不安全 URL 后整体保存。
     */
    private static final int COUPON_DISPLAY_TEXT_MAX_LENGTH = 500;

    private static final List<String> COUPON_DISPLAY_TEXT_KEYS = List.of(
            "usageThresholdText", "applicableScopeText", "claimSourceText", "usageInstructionHtml"
    );

    private void sanitizeCouponTemplateDisplayTexts(Map<String, Object> payload) {
        for (String key : COUPON_DISPLAY_TEXT_KEYS) {
            if (!payload.containsKey(key)) {
                continue;
            }
            Object raw = payload.get(key);
            String value = raw == null ? "" : String.valueOf(raw);
            boolean html = "usageInstructionHtml".equals(key);
            value = html ? sanitizeCouponRichText(value) : value.strip();
            if (!html && value.length() > COUPON_DISPLAY_TEXT_MAX_LENGTH) {
                throw new BizException(
                        "ADMIN_MARKETING_COUPON_DISPLAY_TEXT_TOO_LONG",
                        "「" + couponDisplayTextLabel(key) + "」最多 " + COUPON_DISPLAY_TEXT_MAX_LENGTH + " 字"
                );
            }
            payload.put(key, value);
        }
    }

    private String couponDisplayTextLabel(String key) {
        return switch (key) {
            case "usageThresholdText" -> "使用门槛";
            case "applicableScopeText" -> "适用范围";
            case "claimSourceText" -> "领取来源";
            default -> "使用说明";
        };
    }

    /**
     * 富文本加固：去 script/style 块、内联事件属性与 javascript: 地址，保留段落/换行/加粗/列表结构。
     */
    private String sanitizeCouponRichText(String value) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty()) {
            return "";
        }
        String sanitized = normalized
                .replaceAll("(?is)<\\s*(script|style|iframe|object|embed)[^>]*>.*?<\\s*/\\s*\\1\\s*>", "")
                .replaceAll("(?is)<\\s*(script|style|iframe|object|embed)[^>]*/?\\s*>", "")
                .replaceAll("(?i)\\son\\w+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", "")
                .replaceAll("(?i)href\\s*=\\s*(\"|')\\s*javascript:[^\"']*(\"|')", "href=\"#\"")
                .replaceAll("(?i)src\\s*=\\s*(\"|')\\s*javascript:[^\"']*(\"|')", "src=\"\"");
        return sanitized.strip();
    }

    private void sanitizeIssueTaskPayload(Map<String, Object> payload) {
        payload.remove("taskId");
        payload.remove("targetMemberNo");
        payload.remove("targetMemberName");
        payload.remove("memberVerifyStatus");
        if (!"importFile".equals(text(payload.get("issueTargetType")))) {
            payload.remove("importFileName");
        }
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
                Set.of("singleMember", "segment", "importFile", "advisorTask", "automationRule"),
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
        if ("importFile".equals(issueTargetType)) {
            List<String> phones = recipientPhones(payload);
            if (phones.isEmpty()) {
                throw new BizException(ISSUE_TASK_FIELD_REQUIRED_CODE, "导入名单发券必须上传并解析至少 1 个有效手机号");
            }
            if (phones.size() > SMALL_SYNC_LIMIT) {
                throw new BizException(
                        ISSUE_TASK_FIELD_INVALID_CODE,
                        "导入名单去重后最多支持 " + SMALL_SYNC_LIMIT + " 人同步发券，请拆分后导入"
                );
            }
            payload.put("recipientPhones", phones);
            payload.put("importFileName", firstText(text(payload.get("importFileName")), "导入名单"));
            payload.put("estimatedMembers", phones.size());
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
        payload.put("displayTab", normalizeCouponCenterDisplayTab(requireFieldEnum(
                payload,
                "displayTab",
                Set.of("recommend", "kcoin", "memberOnly", "codeExchange"),
                CLAIM_ACTIVITY_FIELD_REQUIRED_CODE,
                CLAIM_ACTIVITY_FIELD_INVALID_CODE
        )));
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

    private void validateNewUserGiftActivityPayload(String activityId, Map<String, Object> payload, boolean create) {
        payload.put("activityName", requireFieldText(payload, "activityName", NEW_USER_GIFT_FIELD_REQUIRED_CODE));
        String giftMode = requireFieldEnum(
                payload,
                "giftMode",
                Set.of("couponList", "couponPackage"),
                NEW_USER_GIFT_FIELD_REQUIRED_CODE,
                NEW_USER_GIFT_FIELD_INVALID_CODE
        );
        payload.put("giftMode", giftMode);
        payload.put("triggerType", "register");
        payload.put("channel", "miniProgram");
        payload.put("channels", List.of("miniProgram"));
        payload.put("memberScope", "allNewMembers");
        payload.put("limitPerMember", 1);
        payload.put("dedupeKey", "memberNoActivityId");
        payload.put("popupTitle", requireFieldText(payload, "popupTitle", NEW_USER_GIFT_FIELD_REQUIRED_CODE));
        payload.put("popupSubtitle", requireFieldText(payload, "popupSubtitle", NEW_USER_GIFT_FIELD_REQUIRED_CODE));
        payload.put("popupButtonText", requireFieldText(payload, "popupButtonText", NEW_USER_GIFT_FIELD_REQUIRED_CODE));
        String startAtText = requireFieldText(payload, "startAt", NEW_USER_GIFT_FIELD_REQUIRED_CODE);
        String endAtText = requireFieldText(payload, "endAt", NEW_USER_GIFT_FIELD_REQUIRED_CODE);
        OffsetDateTime startAt = parseApiTime(startAtText);
        OffsetDateTime endAt = parseApiTime(endAtText);
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw new BizException("ADMIN_NEW_USER_GIFT_TIME_RANGE_INVALID", "活动有效期不合法");
        }
        payload.put("effectiveAt", startAtText);
        payload.put("expiredAt", endAtText);
        if ("couponPackage".equals(giftMode)) {
            String couponPackageId = requireFieldText(payload, "couponPackageId", NEW_USER_GIFT_FIELD_REQUIRED_CODE);
            payload.put("couponPackageId", couponPackageId);
            Map<String, Object> packagePayload = cachedRecordPayload(new HashMap<>(), RecordType.COUPON_PACKAGE, couponPackageId);
            if (packagePayload.isEmpty()) {
                throw new BizException("ADMIN_NEW_USER_GIFT_PACKAGE_NOT_FOUND", "新人礼券包不存在");
            }
            payload.put("couponPackageName", firstText(
                    text(payload.get("couponPackageName")),
                    title(RecordType.COUPON_PACKAGE, packagePayload),
                    couponPackageId
            ));
        } else {
            payload.remove("couponPackageId");
            payload.remove("couponPackageName");
        }
        Object rawGiftItems = payload.get("giftItems");
        if (!(rawGiftItems instanceof List<?> giftItems) || giftItems.isEmpty()) {
            throw new BizException("ADMIN_NEW_USER_GIFT_ITEMS_INVALID", "新人礼至少需要配置1张券");
        }
        Map<String, Map<String, Object>> templateCache = new HashMap<>();
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        for (Object rawGiftItem : giftItems) {
            if (!(rawGiftItem instanceof Map<?, ?> map)) {
                throw new BizException("ADMIN_NEW_USER_GIFT_ITEMS_INVALID", "新人礼至少需要配置1张券");
            }
            Map<String, Object> item = new LinkedHashMap<>(stringMap(map));
            String couponTemplateId = requireFieldText(item, "giftObjectId", NEW_USER_GIFT_FIELD_REQUIRED_CODE);
            Map<String, Object> templatePayload = cachedRecordPayload(templateCache, RecordType.COUPON_TEMPLATE, couponTemplateId);
            if (templatePayload.isEmpty()) {
                throw new BizException("ADMIN_NEW_USER_GIFT_COUPON_UNAVAILABLE", "存在无效的新人礼券模板");
            }
            item.put("giftType", "coupon");
            item.put("giftObjectId", couponTemplateId);
            item.put("giftObjectName", firstText(
                    text(item.get("giftObjectName")),
                    title(RecordType.COUPON_TEMPLATE, templatePayload),
                    couponTemplateId
            ));
            item.put("sendNumber", 1);
            putIfMissing(item, "amountText", buildCouponAmountText(templatePayload));
            putIfMissing(item, "thresholdText", buildCouponThresholdText(templatePayload));
            putIfMissing(item, "validityText", buildCouponValidityText(templatePayload));
            putIfMissing(item, "giftImageUrl", firstText(text(templatePayload.get("mobileImageUrl")), text(templatePayload.get("imageUrl"))));
            sanitizedItems.add(item);
        }
        payload.put("giftItems", sanitizedItems);
        if ("published".equals(firstNonBlank(text(payload.get("publishStatus")), "draft"))) {
            validateNewUserGiftOverlap(
                    activityId,
                    startAt,
                    endAt,
                    firstNonBlank(text(payload.get("publishStatus")), "draft"),
                    firstNonBlank(text(payload.get("activityStatus")), "draft")
            );
        }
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
        return persist(type, recordId, payload, now, create, true);
    }

    private MarketingAdminRecords.MarketingRecord persist(
            RecordType type,
            String recordId,
            Map<String, Object> payload,
            OffsetDateTime now,
            boolean create,
            boolean reloadDetail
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
        if (type == RecordType.PROMOTION_DISCOUNT_ACTIVITY && shouldSyncPromotionDiscountActivity(next)) {
            syncPromotionDiscountActivities(recordId, next, now);
        }
        if (!reloadDetail) {
            MarketingAdminRecords.MarketingRecord record = new MarketingAdminRecords.MarketingRecord();
            record.putAll(next);
            return record;
        }
        return detail(type, recordId);
    }

    private boolean shouldSyncPromotionDiscountActivity(Map<String, Object> payload) {
        String publishStatus = firstText(text(payload.get("publishStatus")), "draft");
        String activityStatus = firstText(text(payload.get("activityStatus")));
        return "published".equals(publishStatus) || Set.of("scheduled", "running", "paused", "ended").contains(activityStatus);
    }

    private void syncPromotionDiscountActivities(String recordId, Map<String, Object> payload, OffsetDateTime now) {
        String promotionType = normalizePromotionDiscountType(text(payload.get("promotionType")));
        List<String> scenes = promotionDiscountScenes(payload);
        OffsetDateTime startAt = parseApiTime(text(payload.get("startAt")));
        OffsetDateTime endAt = parseApiTime(text(payload.get("endAt")));
        String operator = normalizeOperator(text(payload.get("operator")));
        List<PromotionDiscountRuntimeRow> rows = new ArrayList<>();
        if ("MEMBER_LEVEL_DISCOUNT".equals(promotionType)) {
            for (String scene : scenes) {
                for (Map<String, Object> rule : promotionMemberLevelRuleList(payload)) {
                    rows.add(promotionMemberLevelRuntimeRow(recordId, payload, rule, scene, startAt, endAt));
                }
            }
        } else {
            for (String scene : scenes) {
                int index = 1;
                for (Map<String, Object> rule : promotionDiscountRuleList(payload)) {
                    rows.add(promotionOrderRuntimeRow(recordId, payload, rule, scene, startAt, endAt, index++));
                }
            }
        }
        for (PromotionDiscountRuntimeRow row : rows) {
            int affected = marketingAdminMapper.upsertPromotionActivity(
                    row.activityNo(),
                    row.sceneType(),
                    row.activityType(),
                    row.activityName(),
                    row.description(),
                    promotionRuntimeStatus(payload),
                    row.priority(),
                    row.mutualGroupCode(),
                    row.stackMode(),
                    row.holidayAvailable(),
                    row.discountMethod(),
                    row.thresholdAmountCent(),
                    row.discountAmountCent(),
                    row.discountPercent(),
                    row.maxDiscountCent(),
                    row.targetScope(),
                    row.targetIdsJson(),
                    row.ruleExpressionJson(),
                    row.ruleScriptKey(),
                    row.budgetTotalCent(),
                    row.totalStock(),
                    row.perUserLimit(),
                    startAt,
                    endAt,
                    operator,
                    now
            );
            if (affected <= 0) {
                throw new BizException("ADMIN_PROMOTION_DISCOUNT_SYNC_FAILED", "同步促销活动运行表失败");
            }
        }
    }

    private PromotionDiscountRuntimeRow promotionOrderRuntimeRow(
            String recordId,
            Map<String, Object> payload,
            Map<String, Object> rule,
            String scene,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            int index
    ) {
        String promotionType = normalizePromotionDiscountType(text(payload.get("promotionType")));
        long thresholdAmountCent = Math.max(0L, longValue(firstNonNull(rule.get("thresholdAmountCent"), payload.get("thresholdAmountCent")), 0L));
        long discountAmountCent = "ORDER_THRESHOLD_REDUCTION".equals(promotionType)
                ? Math.max(0L, longValue(firstNonNull(rule.get("discountAmountCent"), payload.get("discountAmountCent")), 0L))
                : 0L;
        BigDecimal discountPercent = "ORDER_DISCOUNT".equals(promotionType)
                ? promotionDiscountPercentValue(firstNonNull(rule.get("discountPercent"), payload.get("discountPercent")))
                : null;
        String activityType = "ORDER_THRESHOLD_REDUCTION".equals(promotionType) ? "ORDER_THRESHOLD" : "ORDER_PERCENT";
        String discountMethod = "ORDER_THRESHOLD_REDUCTION".equals(promotionType) ? "AMOUNT" : "PERCENT";
        String suffix = "ORDER_THRESHOLD_REDUCTION".equals(promotionType)
                ? "ORDER_" + thresholdAmountCent + "_" + discountAmountCent
                : "ORDER_PERCENT_" + promotionPercentKey(discountPercent);
        suffix = suffix + "_" + runtimeRecordKey(recordId);
        String activityNo = runtimeActivityNo(scene, suffix, index);
        Map<String, Object> expression = new LinkedHashMap<>();
        expression.put("sourceActivityId", recordId);
        expression.put("promotionType", promotionType);
        expression.put("sceneType", scene);
        expression.put("rule", rule);
        expression.put("startAt", nullableTime(startAt));
        expression.put("endAt", nullableTime(endAt));
        String targetScope = promotionTargetScope(payload);
        return new PromotionDiscountRuntimeRow(
                activityNo,
                scene,
                activityType,
                title(RecordType.PROMOTION_DISCOUNT_ACTIVITY, payload),
                text(payload.get("description")),
                Math.max(0, intValue(firstNonNull(rule.get("priority"), payload.get("priority")), 50)),
                firstText(text(payload.get("mutualGroupCode")), scene + "_PROMOTION_DISCOUNT"),
                promotionStackMode(payload),
                booleanValue(payload.get("holidayAvailable"), true),
                discountMethod,
                thresholdAmountCent,
                discountAmountCent,
                discountPercent,
                promotionMaxDiscountCent(rule, payload),
                targetScope,
                promotionTargetIdsJson(payload, targetScope),
                writeJsonValue(expression, Map.of()),
                activityNo.toLowerCase(Locale.ROOT),
                positiveOptionalLong(payload.get("budgetTotalCent")),
                positiveOptionalInt(payload.get("totalStock")),
                positiveOptionalInt(payload.get("perUserLimit"))
        );
    }

    private PromotionDiscountRuntimeRow promotionMemberLevelRuntimeRow(
            String recordId,
            Map<String, Object> payload,
            Map<String, Object> rule,
            String scene,
            OffsetDateTime startAt,
            OffsetDateTime endAt
    ) {
        String memberLevel = firstText(text(rule.get("memberLevel")), text(rule.get("levelCode")), text(rule.get("memberLevelCode")));
        String memberLevelCode = memberLevel.trim().toUpperCase(Locale.ROOT);
        String memberLevelDisplay = resolveMemberLevelDisplayName(rule, memberLevelCode);
        BigDecimal discountPercent = promotionDiscountPercentValue(rule.get("discountPercent"));
        String suffix = "MEMBER_" + memberLevelCode + "_" + promotionPercentKey(discountPercent) + "_"
                + runtimeRecordKey(recordId);
        String activityNo = runtimeActivityNo(scene, suffix, 1);
        Map<String, Object> expression = new LinkedHashMap<>();
        expression.put("sourceActivityId", recordId);
        expression.put("promotionType", "MEMBER_LEVEL_DISCOUNT");
        expression.put("sceneType", scene);
        expression.put("memberLevel", memberLevelCode);
        expression.put("memberLevelName", memberLevelDisplay);
        expression.put("rule", rule);
        expression.put("startAt", nullableTime(startAt));
        expression.put("endAt", nullableTime(endAt));
        return new PromotionDiscountRuntimeRow(
                activityNo,
                scene,
                "MEMBER_DISCOUNT",
                title(RecordType.PROMOTION_DISCOUNT_ACTIVITY, payload) + "-" + memberLevelDisplay,
                text(payload.get("description")),
                Math.max(0, intValue(firstNonNull(rule.get("priority"), payload.get("priority")), 75)),
                firstText(text(payload.get("mutualGroupCode")), scene + "_MEMBER"),
                promotionStackMode(payload),
                booleanValue(payload.get("holidayAvailable"), true),
                "PERCENT",
                0L,
                0L,
                discountPercent,
                promotionMaxDiscountCent(rule, payload),
                "ORDER",
                "{}",
                writeJsonValue(expression, Map.of()),
                activityNo.toLowerCase(Locale.ROOT),
                positiveOptionalLong(payload.get("budgetTotalCent")),
                positiveOptionalInt(payload.get("totalStock")),
                positiveOptionalInt(payload.get("perUserLimit"))
        );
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
                promotionRefundReturnPolicy(payload),
                trimToNull(firstText(text(payload.get("mutualGroupCode")), text(payload.get("mutexGroup")), text(payload.get("stackingPolicyId")))),
                booleanValue(payload.get("stackable"), true) ? "STACKABLE" : "EXCLUSIVE",
                booleanValue(payload.get("holidayAvailable"), true),
                issueStartAt,
                issueEndAt,
                validStartAt,
                validEndAt,
                positiveOptionalInt(firstNonNull(payload.get("totalStock"), payload.get("stockTotal"))),
                positiveOptionalInt(firstNonNull(payload.get("claimLimitPerMember"), payload.get("perUserLimit"))),
                couponDisplayTextValue(payload, "usageThresholdText"),
                couponDisplayTextValue(payload, "applicableScopeText"),
                couponDisplayTextValue(payload, "claimSourceText"),
                couponDisplayTextValue(payload, "usageInstructionHtml"),
                firstText(text(payload.get("description")), text(payload.get("remark"))),
                normalizeOperator(text(payload.get("operator"))),
                now
        );
    }

    /**
     * 四项展示配置缺省为 null（未配置），与契约"历史模板可为 null/缺失"一致。
     */
    private String couponDisplayTextValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        return text.strip();
    }

    private String promotionValidityType(Map<String, Object> payload) {
        String validityType = trimToNull(text(payload.get("validityType")));
        if (!StringUtils.hasText(validityType)) {
            return "FIXED";
        }
        return "afterClaim".equalsIgnoreCase(validityType) ? "AFTER_CLAIM" : "FIXED";
    }

    private String promotionRefundReturnPolicy(Map<String, Object> payload) {
        String refundReturnPolicy = trimToNull(text(payload.get("refundReturnPolicy")));
        if (!StringUtils.hasText(refundReturnPolicy)) {
            return "MANUAL_REVIEW";
        }
        return switch (refundReturnPolicy) {
            case "returnOnFullRefund" -> "RETURN_ON_FULL_REFUND";
            case "noReturnAfterRedeem" -> "NO_RETURN_AFTER_REDEEM";
            case "partialReturn" -> "PARTIAL_RETURN";
            case "manualReview" -> "MANUAL_REVIEW";
            default -> "MANUAL_REVIEW";
        };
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
                text(taskPayload.get("validEndAt")),
                text(taskPayload.get("endAt"))
        ));
        if (expiredAt == null && "afterIssue".equals(text(taskPayload.get("validityType")))) {
            int validDays = intValue(taskPayload.get("validDaysAfterIssue"), 0);
            if (validDays > 0) {
                expiredAt = now.plusDays(validDays);
            }
        }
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
                    marketingAdminMapper.upsertMemberStatCouponCount(member.memberNo(), 1, now);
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
        String couponTemplateId = firstText(
                text(request.get("couponTemplateId")),
                text(request.get("templateId")),
                firstListText(request.get("couponTemplateIds")),
                "coupon_template"
        );
        task.put("couponTemplateId", couponTemplateId);
        OffsetDateTime taskExpiredAt = parseApiTime(firstNonBlank(
                text(request.get("expiredAt")),
                text(request.get("validUntil")),
                text(request.get("endAt"))
        ));
        if (taskExpiredAt == null) {
            Map<String, Object> templatePayload = cachedRecordPayload(
                    new HashMap<>(),
                    RecordType.COUPON_TEMPLATE,
                    couponTemplateId
            );
            taskExpiredAt = couponTemplateIssueExpiredAt(templatePayload, now);
        }
        if (taskExpiredAt != null) {
            // issueCouponInstances reads taskPayload.expiredAt when creating crm_member_coupon_instance.
            // Keep the offset and seconds so afterClaim is anchored to this issuance time.
            task.put("expiredAt", taskExpiredAt.toString());
        }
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
                payload.putIfAbsent("displayTab", "memberOnly");
                payload.putIfAbsent("claimLimitPerMember", 1);
                payload.putIfAbsent("claimedCount", 0);
                payload.putIfAbsent("usedCount", 0);
                payload.putIfAbsent("sortOrder", 1);
                payload.putIfAbsent("startAt", nowText);
                payload.putIfAbsent("activityStatus", "draft");
                applyClaimActivityEntryDefaults(payload, recordId, now);
            }
            case PROMOTION_DISCOUNT_ACTIVITY -> {
                payload.putIfAbsent("activityCode", recordId);
                payload.putIfAbsent("activityName", title(type, payload));
                payload.putIfAbsent("promotionType", "ORDER_THRESHOLD_REDUCTION");
                payload.putIfAbsent("scenes", List.of("MALL"));
                payload.putIfAbsent("targetMode", "all");
                payload.putIfAbsent("targetScope", "ORDER");
                payload.putIfAbsent("stackMode", "STACKABLE");
                payload.putIfAbsent("holidayAvailable", true);
                payload.putIfAbsent("priority", 50);
                payload.putIfAbsent("rules", List.of());
                payload.putIfAbsent("memberLevelRules", List.of());
                payload.putIfAbsent("startAt", nowText);
                payload.putIfAbsent("endAt", now.plusDays(90).format(API_SECOND_TIME_FORMATTER));
                payload.putIfAbsent("activityStatus", "draft");
                payload.putIfAbsent("effectSummary", Map.of(
                        "quoteCount", 0,
                        "usedCount", 0,
                        "discountAmountCent", 0,
                        "orderAmountCent", 0
                ));
                payload.putIfAbsent("operationRecords", List.of(operationRecord(create ? "create" : "update", "保存促销折扣活动")));
            }
            case NEW_USER_GIFT_ACTIVITY -> {
                payload.putIfAbsent("activityCode", recordId);
                payload.putIfAbsent("activityName", title(type, payload));
                payload.putIfAbsent("triggerType", "register");
                payload.putIfAbsent("channel", "miniProgram");
                payload.putIfAbsent("channels", List.of("miniProgram"));
                payload.putIfAbsent("memberScope", "allNewMembers");
                payload.putIfAbsent("limitPerMember", 1);
                payload.putIfAbsent("dedupeKey", "memberNoActivityId");
                payload.putIfAbsent("giftMode", "couponList");
                payload.putIfAbsent("giftItems", List.of());
                payload.putIfAbsent("startAt", nowText);
                payload.putIfAbsent("endAt", now.plusDays(90).format(API_SECOND_TIME_FORMATTER));
                payload.putIfAbsent("effectiveAt", firstText(text(payload.get("startAt")), nowText));
                payload.putIfAbsent("expiredAt", firstText(text(payload.get("endAt")), text(payload.get("effectiveAt"))));
                payload.putIfAbsent("activityStatus", "draft");
                payload.putIfAbsent("triggeredCount", 0);
                payload.putIfAbsent("issuedCount", 0);
                payload.putIfAbsent("issuedCouponCount", 0);
                payload.putIfAbsent("failedCount", 0);
                payload.putIfAbsent("shownCount", 0);
                payload.putIfAbsent("confirmedCount", 0);
                payload.putIfAbsent("claimedPackageCount", 0);
                payload.putIfAbsent("riskTags", List.of());
                payload.putIfAbsent("auditRecords", List.of(operationRecord(create ? "create" : "update", "保存新人注册礼活动")));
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
        String displayTab = normalizeCouponCenterDisplayTab(firstText(text(payload.get("displayTab")), "memberOnly"));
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

    private String normalizeCouponCenterDisplayTab(String displayTab) {
        if ("recommend".equals(displayTab)) {
            return "memberOnly";
        }
        return firstText(displayTab, "memberOnly");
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
                    payload.put("publishStatus", "published");
                    payload.put("activityStatus", claimActivityLifecycleStatus(payload, OffsetDateTime.now(DEFAULT_ZONE)));
                }
                case "pause" -> payload.putIfAbsent("activityStatus", "paused");
                case "resume" -> {
                    payload.put("publishStatus", "published");
                    payload.put("activityStatus", claimActivityLifecycleStatus(payload, OffsetDateTime.now(DEFAULT_ZONE)));
                }
                case "syncStock" -> payload.putIfAbsent("activityStatus", "running");
                case "end" -> payload.putIfAbsent("activityStatus", "ended");
                default -> {
                }
            }
        }
        if (type == RecordType.PROMOTION_DISCOUNT_ACTIVITY) {
            switch (operationType) {
                case "publish" -> {
                    payload.put("publishStatus", "published");
                    payload.put("activityStatus", promotionDiscountLifecycleStatus(payload, OffsetDateTime.now(DEFAULT_ZONE)));
                    payload.put("publishedAt", formatTime(OffsetDateTime.now(DEFAULT_ZONE)));
                }
                case "pause" -> payload.put("activityStatus", "paused");
                case "resume" -> {
                    payload.put("publishStatus", "published");
                    payload.put("activityStatus", promotionDiscountLifecycleStatus(payload, OffsetDateTime.now(DEFAULT_ZONE)));
                }
                case "end" -> {
                    payload.put("publishStatus", "offline");
                    payload.put("activityStatus", "ended");
                }
                case "copy" -> payload.putIfAbsent("activityStatus", "draft");
                default -> {
                }
            }
        }
        if (type == RecordType.NEW_USER_GIFT_ACTIVITY) {
            switch (operationType) {
                case "publish" -> {
                    payload.put("publishStatus", "published");
                    payload.put("activityStatus", newUserGiftLifecycleStatus(payload, OffsetDateTime.now(DEFAULT_ZONE)));
                }
                case "pause" -> payload.put("activityStatus", "paused");
                case "resume" -> {
                    payload.put("publishStatus", "published");
                    payload.put("activityStatus", newUserGiftLifecycleStatus(payload, OffsetDateTime.now(DEFAULT_ZONE)));
                }
                case "end" -> {
                    payload.put("publishStatus", "offline");
                    payload.put("activityStatus", "ended");
                }
                case "syncStock" -> payload.putIfAbsent("activityStatus", firstNonBlank(text(payload.get("activityStatus")), "running"));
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

    private String claimActivityLifecycleStatus(Map<String, Object> payload, OffsetDateTime now) {
        OffsetDateTime startAt = parseApiTime(text(payload.get("startAt")));
        OffsetDateTime endAt = parseApiTime(text(payload.get("endAt")));
        if (endAt != null && !now.isBefore(endAt)) {
            return "ended";
        }
        if (startAt != null && now.isBefore(startAt)) {
            return "scheduled";
        }
        return "running";
    }

    private String promotionDiscountLifecycleStatus(Map<String, Object> payload, OffsetDateTime now) {
        OffsetDateTime startAt = parseApiTime(text(payload.get("startAt")));
        OffsetDateTime endAt = parseApiTime(text(payload.get("endAt")));
        if (endAt != null && !now.isBefore(endAt)) {
            return "ended";
        }
        if (startAt != null && now.isBefore(startAt)) {
            return "scheduled";
        }
        return "running";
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
        if (type == RecordType.NEW_USER_GIFT_ACTIVITY) {
            applyNewUserGiftStats(payload, row.recordId());
        }
        if (type == RecordType.PROMOTION_DISCOUNT_ACTIVITY) {
            enrichPromotionMemberLevelDisplay(payload);
        }
        return new MarketingAdminRecords.MarketingRecord(sanitizeMarketingResponse(payload));
    }

    private void enrichPromotionMemberLevelDisplay(Map<String, Object> payload) {
        Object rawRules = payload.get("memberLevelRules");
        if (!(rawRules instanceof List<?> rules)) {
            return;
        }
        List<Map<String, Object>> enrichedRules = new ArrayList<>();
        LinkedHashSet<String> levelCodes = new LinkedHashSet<>();
        List<String> levelDisplays = new ArrayList<>();
        for (Object rule : rules) {
            if (!(rule instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> next = new LinkedHashMap<>(stringMap(map));
            String levelCode = firstText(text(next.get("memberLevel")), text(next.get("levelCode")), text(next.get("memberLevelCode")));
            if (StringUtils.hasText(levelCode)) {
                String normalized = levelCode.trim().toUpperCase(Locale.ROOT);
                String displayName = resolveMemberLevelDisplayName(next, normalized);
                next.put("memberLevel", normalized);
                next.put("memberLevelCode", normalized);
                next.put("levelCode", normalized);
                next.put("memberLevelName", displayName);
                if (levelCodes.add(normalized)) {
                    levelDisplays.add(displayName);
                }
            }
            enrichedRules.add(next);
        }
        payload.put("memberLevelRules", enrichedRules);
        if (!levelCodes.isEmpty()) {
            payload.put("memberLevelCodes", new ArrayList<>(levelCodes));
            payload.put("memberLevelDisplays", levelDisplays);
        }
    }

    private String resolveMemberLevelDisplayName(Map<String, Object> rule, String levelCode) {
        String configured = trimToNull(text(rule == null ? null : rule.get("memberLevelName")));
        if (configured != null) {
            String mappedConfigured = MEMBER_LEVEL_DISPLAY_NAMES.get(configured.trim().toUpperCase(Locale.ROOT));
            if (mappedConfigured != null) {
                return mappedConfigured;
            }
            if (!configured.equalsIgnoreCase(levelCode)) {
                return configured;
            }
        }
        return memberLevelDisplayName(levelCode);
    }

    private String memberLevelDisplayName(String levelCode) {
        if (!StringUtils.hasText(levelCode)) {
            return levelCode;
        }
        String normalized = levelCode.trim().toUpperCase(Locale.ROOT);
        return MEMBER_LEVEL_DISPLAY_NAMES.getOrDefault(normalized, levelCode.trim());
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
        AdminDisplayLabels.addDisplayFields(view, "recipientStatus");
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

    private String couponInstanceExportCsv(List<MarketingAdminRecords.MarketingRecord> rows, Object columns) {
        List<CouponInstanceExportColumn> exportColumns = couponInstanceExportColumns(columns);
        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF');
        csv.append(String.join(",", exportColumns.stream()
                .map(column -> csvCell(column.label()))
                .toList())).append('\n');
        for (MarketingAdminRecords.MarketingRecord row : rows) {
            csv.append(String.join(",", exportColumns.stream()
                    .map(column -> csvCell(couponInstanceExportValue(row, column.key())))
                    .toList())).append('\n');
        }
        return csv.toString();
    }

    private List<CouponInstanceExportColumn> couponInstanceExportColumns(Object columns) {
        List<CouponInstanceExportColumn> exportColumns = new ArrayList<>();
        if (columns instanceof Collection<?> collection) {
            for (Object item : collection) {
                String key;
                String requestedLabel = null;
                if (item instanceof Map<?, ?> map) {
                    key = firstText(text(map.get("key")), text(map.get("dataIndex")), text(map.get("value")));
                    requestedLabel = firstText(text(map.get("title")), text(map.get("label")), text(map.get("name")));
                } else {
                    key = text(item);
                }
                if (StringUtils.hasText(key)) {
                    exportColumns.add(new CouponInstanceExportColumn(
                            key,
                            couponInstanceExportHeaderLabel(key, requestedLabel)
                    ));
                }
            }
        }
        if (!exportColumns.isEmpty()) {
            for (String requiredKey : List.of(
                    "couponTemplateName",
                    "memberPhone",
                    "memberName",
                    "claimAt",
                    "redeemedAt"
            )) {
                boolean included = exportColumns.stream().anyMatch(column -> requiredKey.equals(column.key()));
                if (!included) {
                    exportColumns.add(couponInstanceExportColumn(requiredKey));
                }
            }
            return List.copyOf(exportColumns);
        }
        return List.of(
                couponInstanceExportColumn("couponNo"),
                couponInstanceExportColumn("couponTemplateId"),
                couponInstanceExportColumn("couponTemplateName"),
                couponInstanceExportColumn("memberNo"),
                couponInstanceExportColumn("memberName"),
                couponInstanceExportColumn("memberPhone"),
                couponInstanceExportColumn("couponStatus"),
                couponInstanceExportColumn("businessType"),
                couponInstanceExportColumn("source"),
                couponInstanceExportColumn("sourceName"),
                couponInstanceExportColumn("orderNo"),
                couponInstanceExportColumn("claimAt"),
                couponInstanceExportColumn("redeemedAt"),
                couponInstanceExportColumn("expiredAt"),
                couponInstanceExportColumn("updatedAt")
        );
    }

    private CouponInstanceExportColumn couponInstanceExportColumn(String key) {
        return new CouponInstanceExportColumn(key, couponInstanceExportHeaderLabel(key, null));
    }

    private String couponInstanceExportHeaderLabel(String key, String requestedLabel) {
        return switch (key) {
            case "couponNo" -> "券实例编号";
            case "memberNo" -> "会员编号";
            case "memberName" -> "用户昵称";
            case "memberPhone" -> "用户手机号";
            case "couponTemplateId" -> "优惠券模板编号";
            case "couponTemplateName" -> "券名";
            case "batchId" -> "发放批次";
            case "couponStatus", "couponStatusDisplay" -> "券状态";
            case "businessType", "businessTypeDisplay" -> "业务类型";
            case "source", "sourceDisplay" -> "发放来源";
            case "sourceName" -> "来源名称";
            case "orderNo" -> "关联订单号";
            case "claimAt" -> "领取时间";
            case "lockedAt" -> "锁定时间";
            case "redeemedAt" -> "核销时间";
            case "expiredAt" -> "过期时间";
            case "refundReturnStatus", "refundReturnStatusDisplay" -> "退款返还状态";
            case "storeName" -> "核销门店";
            case "posTerminalId" -> "POS终端编号";
            case "deviceId" -> "核销设备编号";
            case "operatorName" -> "核销操作人";
            case "createdAt" -> "创建时间";
            case "updatedAt" -> "更新时间";
            default -> firstText(requestedLabel, key);
        };
    }

    private String couponInstanceExportValue(MarketingAdminRecords.MarketingRecord row, String key) {
        String displayKey = switch (key) {
            case "couponStatus" -> "couponStatusDisplay";
            case "businessType" -> "businessTypeDisplay";
            case "source" -> "sourceDisplay";
            case "refundReturnStatus" -> "refundReturnStatusDisplay";
            default -> key;
        };
        return text(row.get(displayKey));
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
        AdminDisplayLabels.addDisplayFields(view, "couponStatus");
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
        AdminDisplayLabels.addDisplayFields(view, "source", "businessType", "refundReturnStatus");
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
        AdminDisplayLabels.addDisplayFields(view, "source", "packageStatus");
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
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.verificationStatus(row.status()));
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
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.status()));
        AdminDisplayLabels.addDisplayFields(view, "exportType", "taskStatus");
        view.put("totalCount", row.totalCount());
        view.put("fileName", taskName + "." + exportFormat);
        view.put("filters", readPayload(row.filters()));
        view.put("columns", readJsonList(row.columns()));
        view.put("operatorName", row.operatorName());
        view.put("downloadUrl", row.downloadUrl());
        view.put("filePath", row.filePath());
        view.put("fileSizeBytes", row.fileSizeBytes());
        view.put("fileSize", row.fileSizeBytes());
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
        AdminDisplayLabels.addDisplayFields(result, "taskStatus", "syncStatus");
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
        if (count > MAX_CODE_BATCH_SIZE) {
            throw new BizException("ADMIN_MARKETING_COUPON_CODE_BATCH_TOO_LARGE", "单次最多生成或导入 " + MAX_CODE_BATCH_SIZE + " 张券码");
        }
        return count;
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
        return pageWindow(query, 200);
    }

    private PageWindow pageWindow(Map<String, String> query, int maxPageSize) {
        int page = intValue(firstNonBlank(query.get("current"), query.get("page")), 1);
        int size = intValue(firstNonBlank(query.get("pageSize"), query.get("size")), 20);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), Math.max(maxPageSize, 1));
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

    private CouponCodeQuery couponCodeQuery(Map<String, String> query) {
        Map<String, String> safeQuery = query == null ? Map.of() : query;
        return new CouponCodeQuery(
                trimToNull(safeQuery.get("keyword")),
                normalizeOptionalPublishStatus(safeQuery.get("publishStatus")),
                trimToNull(firstNonBlank(safeQuery.get("codeStatus"), safeQuery.get("status"))),
                trimToNull(safeQuery.get("codeType")),
                trimToNull(firstNonBlank(safeQuery.get("couponTemplateId"), safeQuery.get("templateId"), safeQuery.get("templateNo"))),
                trimToNull(firstNonBlank(safeQuery.get("batchId"), safeQuery.get("issueBatchId"))),
                trimToNull(safeQuery.get("exchangeStatus")),
                trimToNull(firstNonBlank(safeQuery.get("issueTaskId"), safeQuery.get("taskId"))),
                trimToNull(firstNonBlank(safeQuery.get("activityId"), safeQuery.get("claimActivityId"))),
                trimToNull(firstNonBlank(safeQuery.get("memberNo"), safeQuery.get("assignedMemberNo"))),
                trimToNull(firstNonBlank(safeQuery.get("memberPhone"), safeQuery.get("assignedMemberPhone"), safeQuery.get("phone"))),
                trimToNull(safeQuery.get("exchangeMemberNo")),
                trimToNull(firstNonBlank(safeQuery.get("exchangeMemberPhone"), safeQuery.get("exchangePhone"))),
                trimToNull(safeQuery.get("importBatchNo")),
                trimToNull(safeQuery.get("providerName")),
                trimToNull(safeQuery.get("externalBatchNo"))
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

    private boolean sameText(String left, String right) {
        String normalizedLeft = trimToNull(left);
        String normalizedRight = trimToNull(right);
        return normalizedLeft != null && normalizedLeft.equals(normalizedRight);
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

    private Long positiveOptionalLong(Object value) {
        long parsed = longValue(value, -1L);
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

    private String normalizePromotionDiscountType(String value) {
        String normalized = firstText(value, "ORDER_THRESHOLD_REDUCTION").trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ORDER_THRESHOLD", "THRESHOLD_REDUCTION", "FULL_REDUCTION", "FULL_MINUS" -> "ORDER_THRESHOLD_REDUCTION";
            case "ORDER_PERCENT", "ORDER_PERCENT_DISCOUNT", "DISCOUNT" -> "ORDER_DISCOUNT";
            case "MEMBER_DISCOUNT", "MEMBER_LEVEL", "MEMBER_LEVEL_PERCENT" -> "MEMBER_LEVEL_DISCOUNT";
            default -> normalized;
        };
    }

    private List<String> promotionDiscountScenes(Map<String, Object> payload) {
        LinkedHashSet<String> scenes = new LinkedHashSet<>();
        Object rawScenes = firstNonNull(payload.get("scenes"), payload.get("sceneTypes"), payload.get("applicableScenes"));
        if (rawScenes instanceof Collection<?> collection) {
            for (Object item : collection) {
                addPromotionDiscountScene(scenes, text(item));
            }
        } else {
            addPromotionDiscountScene(scenes, text(rawScenes));
        }
        addPromotionDiscountScene(scenes, text(payload.get("sceneType")));
        addPromotionDiscountScene(scenes, text(payload.get("businessType")));
        return new ArrayList<>(scenes);
    }

    private void addPromotionDiscountScene(Set<String> scenes, String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return;
        }
        String upper = normalized.toUpperCase(Locale.ROOT);
        if ("ALL".equals(upper)) {
            return;
        }
        if ("HOTEL_ROOM".equals(upper)) {
            upper = "HOTEL";
        }
        if (!PROMOTION_DISCOUNT_SCENES.contains(upper)) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_INVALID_CODE, "scenes 只支持 TICKET/HOTEL/MALL/DINING");
        }
        scenes.add(upper);
    }

    private String requirePromotionDiscountText(Map<String, Object> payload, String field) {
        String value = trimToNull(text(payload.get(field)));
        if (value == null) {
            throw new BizException(PROMOTION_DISCOUNT_FIELD_REQUIRED_CODE, field + " 不能为空");
        }
        payload.put(field, value);
        return value;
    }

    private List<Map<String, Object>> promotionDiscountRuleList(Map<String, Object> payload) {
        Object rawRules = payload.get("rules");
        if (rawRules instanceof List<?> rules && !rules.isEmpty()) {
            List<Map<String, Object>> values = new ArrayList<>();
            for (Object rule : rules) {
                if (rule instanceof Map<?, ?> map) {
                    values.add(new LinkedHashMap<>(stringMap(map)));
                }
            }
            return values;
        }
        Map<String, Object> singleRule = new LinkedHashMap<>();
        copyPayloadIfPresent(singleRule, payload, "thresholdAmountCent", "discountAmountCent", "discountPercent", "maxDiscountCent", "priority");
        return singleRule.isEmpty() ? List.of() : List.of(singleRule);
    }

    private List<Map<String, Object>> promotionMemberLevelRuleList(Map<String, Object> payload) {
        Object rawRules = payload.get("memberLevelRules");
        if (!(rawRules instanceof List<?> rules)) {
            return List.of();
        }
        List<Map<String, Object>> values = new ArrayList<>();
        for (Object rule : rules) {
            if (rule instanceof Map<?, ?> map) {
                values.add(new LinkedHashMap<>(stringMap(map)));
            }
        }
        return values;
    }

    private void copyPayloadIfPresent(Map<String, Object> target, Map<String, Object> source, String... keys) {
        for (String key : keys) {
            Object value = source.get(key);
            if (value != null) {
                target.put(key, value);
            }
        }
    }

    private BigDecimal promotionDiscountPercentValue(Object value) {
        BigDecimal parsed = decimalValue(value);
        if (parsed == null || parsed.signum() <= 0) {
            return null;
        }
        BigDecimal normalized = parsed;
        if (parsed.compareTo(BigDecimal.ONE) <= 0) {
            normalized = parsed.multiply(BigDecimal.valueOf(100));
        } else if (parsed.compareTo(BigDecimal.TEN) <= 0) {
            normalized = parsed.multiply(BigDecimal.TEN);
        }
        return normalized.setScale(2, RoundingMode.HALF_UP);
    }

    private String promotionPercentKey(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString().replace(".", "_");
    }

    private Long promotionMaxDiscountCent(Map<String, Object> rule, Map<String, Object> payload) {
        Object value = firstNonNull(rule.get("maxDiscountCent"), payload.get("maxDiscountCent"));
        if (value == null) {
            return null;
        }
        long parsed = longValue(value, -1L);
        return parsed >= 0 ? parsed : null;
    }

    private String promotionStackMode(Map<String, Object> payload) {
        String value = firstText(text(payload.get("stackMode")), "STACKABLE").trim().toUpperCase(Locale.ROOT);
        return Set.of("STACKABLE", "EXCLUSIVE", "SCENE_EXCLUSIVE").contains(value) ? value : "STACKABLE";
    }

    private String promotionRuntimeStatus(Map<String, Object> payload) {
        String publishStatus = firstText(text(payload.get("publishStatus")), "draft");
        String activityStatus = firstText(text(payload.get("activityStatus")), "draft");
        if ("published".equals(publishStatus) && Set.of("scheduled", "running").contains(activityStatus)) {
            return "ENABLED";
        }
        return "DISABLED";
    }

    private String runtimeActivityNo(String scene, String suffix, int index) {
        String normalizedSuffix = suffix.replaceAll("[^A-Za-z0-9_]", "_").toUpperCase(Locale.ROOT);
        String base = "ACT_" + scene + "_" + normalizedSuffix;
        if (index > 1) {
            base = base + "_" + index;
        }
        return base.length() <= 64 ? base : base.substring(0, 64);
    }

    private String runtimeRecordKey(String recordId) {
        String normalized = firstText(recordId, "activity").replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (normalized.length() <= 8) {
            return normalized;
        }
        return normalized.substring(normalized.length() - 8);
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

    private boolean isCouponPackageInstanceOnlyOperation(Map<String, Object> payload) {
        String normalized = normalizedCouponPackageOperationToken(payload);
        if (!StringUtils.hasText(normalized)) {
            return false;
        }
        return switch (normalized) {
            case "expire", "expired", "unlock", "release", "released", "extend", "extension", "delay", "postpone",
                    "freeze", "frozen", "lockmanual", "unfreeze", "thaw", "unfrozen", "refundreturn", "returnrefund",
                    "refundreturned" -> true;
            default -> false;
        };
    }

    private boolean isCouponPackageInstanceCompatibleOperation(Map<String, Object> payload) {
        String normalized = normalizedCouponPackageOperationToken(payload);
        if (!StringUtils.hasText(normalized)) {
            return false;
        }
        return switch (normalized) {
            case "void", "voided", "cancel", "canceled", "cancelled", "disable", "disabled",
                    "expire", "expired", "unlock", "release", "released", "extend", "extension", "delay", "postpone",
                    "freeze", "frozen", "lockmanual", "unfreeze", "thaw", "unfrozen", "refundreturn", "returnrefund",
                    "refundreturned" -> true;
            default -> false;
        };
    }

    private String normalizedCouponPackageOperationToken(Map<String, Object> payload) {
        Map<String, Object> safePayload = payload == null ? Map.of() : payload;
        String value = firstNonBlank(
                text(safePayload.get("operationType")),
                text(safePayload.get("operation")),
                text(safePayload.get("action")),
                text(safePayload.get("operateType")),
                text(safePayload.get("targetStatus")),
                text(safePayload.get("packageStatus")),
                text(safePayload.get("status"))
        );
        return StringUtils.hasText(value)
                ? value.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "")
                : null;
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
        return BusinessNoGenerator.nextCouponNo();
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

    private record PromotionDiscountRuntimeRow(
            String activityNo,
            String sceneType,
            String activityType,
            String activityName,
            String description,
            int priority,
            String mutualGroupCode,
            String stackMode,
            boolean holidayAvailable,
            String discountMethod,
            long thresholdAmountCent,
            long discountAmountCent,
            BigDecimal discountPercent,
            Long maxDiscountCent,
            String targetScope,
            String targetIdsJson,
            String ruleExpressionJson,
            String ruleScriptKey,
            Long budgetTotalCent,
            Integer totalStock,
            Integer perUserLimit
    ) {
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

    private record CouponInstanceExportColumn(String key, String label) {
    }

    private record CouponCodeQuery(
            String keyword,
            String publishStatus,
            String codeStatus,
            String codeType,
            String couponTemplateId,
            String batchId,
            String exchangeStatus,
            String issueTaskId,
            String activityId,
            String memberNo,
            String memberPhone,
            String exchangeMemberNo,
            String exchangeMemberPhone,
            String importBatchNo,
            String providerName,
            String externalBatchNo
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
        PROMOTION_DISCOUNT_ACTIVITY(
                "admin_marketing_promotion_discount_activity",
                "activityId",
                "discount_",
                "促销折扣活动",
                "activityStatus",
                List.of("activityName", "name", "activityId")
        ),
        NEW_USER_GIFT_ACTIVITY(
                "admin_marketing_new_user_gift_activity",
                "activityId",
                "newgift_",
                "新人注册礼",
                "activityStatus",
                List.of("activityName", "activityCode", "activityId")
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

    private record NewUserGiftStats(
            long triggeredCount,
            long issuedCount,
            long issuedCouponCount,
            long failedCount,
            long shownCount,
            long confirmedCount,
            long claimedPackageCount
    ) {
    }
}
