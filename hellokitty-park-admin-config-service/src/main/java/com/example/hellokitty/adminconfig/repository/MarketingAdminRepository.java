package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MarketingRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台营销中心配置仓库。
 */
@Repository
public class MarketingAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(MarketingAdminRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final int MAX_CODE_BATCH_SIZE = 500;

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final MarketingAdminMapper marketingAdminMapper;

    private final ObjectMapper objectMapper;

    public MarketingAdminRepository(MarketingAdminMapper marketingAdminMapper, ObjectMapper objectMapper) {
        this.marketingAdminMapper = marketingAdminMapper;
        this.objectMapper = objectMapper;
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
        Map<String, Object> next = mutablePayload(payload);
        String recordId = firstText(text(next.get(type.idKey())), type.prefix() + UUID.randomUUID().toString().replace("-", ""));
        return persist(type, recordId, next, now, true);
    }

    public MarketingAdminRecords.MarketingRecord update(RecordType type, String identity, Map<String, Object> payload) {
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        next.putAll(mutablePayload(payload));
        return persist(type, row.recordId(), next, OffsetDateTime.now(), false);
    }

    public MarketingAdminRecords.MarketingRecord patchStatus(RecordType type, String identity, Map<String, Object> payload) {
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
        int count = boundedCount(intValue(payload.get("generateTotal"), intValue(payload.get("successCount"), 1)));
        return createCouponCodes(payload, count, "self", "generate");
    }

    public List<MarketingAdminRecords.MarketingRecord> importCodes(Map<String, Object> payload) {
        int count = boundedCount(intValue(payload.get("successCount"), intValue(payload.get("importTotal"), 1)));
        return createCouponCodes(payload, count, "thirdParty", "import");
    }

    public MarketingAdminRecords.MarketingRecord grantPackage(String identity, Map<String, Object> payload) {
        RecordType type = RecordType.COUPON_PACKAGE;
        MarketingRow row = resolve(type, identity);
        Map<String, Object> next = readPayload(row.payload());
        int sendNumber = Math.max(1, intValue(payload.get("sendNumber"), 1));
        next.put("issuedPackageCount", intValue(next.get("issuedPackageCount"), 0) + sendNumber);
        next.put("instanceCount", intValue(next.get("instanceCount"), 0) + sendNumber);
        if ("finite".equals(text(next.get("packageStockMode")))) {
            next.put("availableStock", Math.max(0, intValue(next.get("availableStock"), 0) - sendNumber));
        }
        List<Object> memberRecords = listValue(next.get("memberRecords"));
        memberRecords.add(packageGrantRecord(row.recordId(), payload, sendNumber));
        next.put("memberRecords", memberRecords);
        appendOperation(type, next, "赠送券包", text(payload.get("remark")));
        return persist(type, row.recordId(), next, OffsetDateTime.now(), false);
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
            next.put("importBatchNo", text(payload.get("externalBatchNo")));
            next.put("importFileName", text(payload.get("fileName")));
            next.put("syncStatus", "thirdParty".equals(codeType) ? "pending" : null);
            next.put("riskTags", List.of());
            next.put("operationRecords", List.of(operationRecord(action, "券码生成导入")));
            records.add(persist(RecordType.COUPON_CODE, recordId, next, now, true));
        }
        return records;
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
        applyDefaults(type, next, now, create);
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
        return detail(type, recordId);
    }

    private void applyDefaults(RecordType type, Map<String, Object> payload, OffsetDateTime now, boolean create) {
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
                payload.putIfAbsent("activityName", title(type, payload));
                payload.putIfAbsent("placement", "couponCenter");
                payload.putIfAbsent("displayTab", "recommend");
                payload.putIfAbsent("claimLimitPerMember", 1);
                payload.putIfAbsent("claimedCount", 0);
                payload.putIfAbsent("usedCount", 0);
                payload.putIfAbsent("sortOrder", 1);
                payload.putIfAbsent("startAt", nowText);
                payload.putIfAbsent("activityStatus", "draft");
            }
            case ISSUE_TASK -> {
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

    private void applyOperationDefaults(RecordType type, Map<String, Object> payload) {
        String operationType = text(payload.get("operationType"));
        if (!StringUtils.hasText(operationType)) {
            return;
        }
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
                    payload.putIfAbsent("approvalStatus", "pendingReview");
                    payload.putIfAbsent("taskStatus", "waiting");
                }
                case "approve" -> payload.putIfAbsent("approvalStatus", "approved");
                case "execute", "retry" -> payload.putIfAbsent("taskStatus", "running");
                case "pause" -> payload.putIfAbsent("taskStatus", "paused");
                case "cancel" -> payload.putIfAbsent("taskStatus", "failed");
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
        return new MarketingAdminRecords.MarketingRecord(payload);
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

    private String writeJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_MARKETING_JSON_INVALID", "营销配置 JSON 字段不合法");
        }
    }

    private Map<String, Object> mutablePayload(Map<String, Object> payload) {
        return payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload);
    }

    private Map<String, Object> packageGrantRecord(String packageId, Map<String, Object> payload, int sendNumber) {
        String now = formatTime(OffsetDateTime.now());
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("packageRecordId", "pkg_record_" + UUID.randomUUID().toString().replace("-", ""));
        record.put("packageNo", packageId + "_" + System.currentTimeMillis());
        record.put("memberPhone", text(payload.get("mobile")));
        record.put("sourceType", "manual");
        record.put("sourceName", "后台赠送券包");
        record.put("packageStatus", "claimed");
        record.put("couponInstanceCount", sendNumber);
        record.put("redeemedCouponCount", 0);
        record.put("claimedAt", now);
        return record;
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
        return new PageWindow(safeSize, (safePage - 1) * safeSize);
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

    private record PageWindow(int limit, int offset) {
    }
}
