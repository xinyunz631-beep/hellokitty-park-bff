package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.repository.AdminExportCenterRepository;
import com.example.hellokitty.adminconfig.repository.AdminExportCenterRepository.ExportEstimate;
import com.example.hellokitty.adminconfig.repository.AdminExportCenterRepository.ExportFileDownload;
import com.example.hellokitty.adminconfig.repository.AdminExportCenterRepository.GenericExportTask;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 导出下载中心应用服务。
 */
@Service
public class AdminExportCenterService {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final int MAX_EXPORT_ROWS = 100_000;

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final AdminExportCenterRepository exportCenterRepository;

    private final MemberAdminService memberAdminService;

    private final MarketingAdminService marketingAdminService;

    private final ThirdPartyCouponAdminService thirdPartyCouponAdminService;

    private final TicketAdminService ticketAdminService;

    private final MallAdminService mallAdminService;

    private final HotelAdminService hotelAdminService;

    private final AdminGovernanceService adminGovernanceService;

    private final AdminExportTaskDispatcher exportTaskDispatcher;

    private final ObjectMapper objectMapper;

    public AdminExportCenterService(
            AdminExportCenterRepository exportCenterRepository,
            MemberAdminService memberAdminService,
            MarketingAdminService marketingAdminService,
            ThirdPartyCouponAdminService thirdPartyCouponAdminService,
            TicketAdminService ticketAdminService,
            MallAdminService mallAdminService,
            HotelAdminService hotelAdminService,
            AdminGovernanceService adminGovernanceService,
            AdminExportTaskDispatcher exportTaskDispatcher,
            ObjectMapper objectMapper
    ) {
        this.exportCenterRepository = exportCenterRepository;
        this.memberAdminService = memberAdminService;
        this.marketingAdminService = marketingAdminService;
        this.thirdPartyCouponAdminService = thirdPartyCouponAdminService;
        this.ticketAdminService = ticketAdminService;
        this.mallAdminService = mallAdminService;
        this.hotelAdminService = hotelAdminService;
        this.adminGovernanceService = adminGovernanceService;
        this.exportTaskDispatcher = exportTaskDispatcher;
        this.objectMapper = objectMapper;
    }

    @RateLimited(resource = "admin-config-export-center-task-list")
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
        return exportCenterRepository.tasks(keyword, bizDomain, exportObject, status, createdStartAt, createdEndAt, page, size);
    }

    @RateLimited(resource = "admin-config-export-center-task-detail")
    public Map<String, Object> detail(String taskId) {
        return exportCenterRepository.detail(taskId);
    }

    @RateLimited(resource = "admin-config-export-center-task-download")
    public Map<String, Object> download(String taskId) {
        return exportCenterRepository.download(taskId);
    }

    @RateLimited(resource = "admin-config-export-center-task-file")
    public ExportFileDownload file(String taskId) {
        return exportCenterRepository.file(taskId);
    }

    @Transactional
    @RateLimited(resource = "admin-config-export-center-task-retry")
    public Map<String, Object> retry(AdminConsoleUser user, String taskId) {
        return exportCenterRepository.retry(taskId, operator(user, null));
    }

    @RateLimited(resource = "admin-config-export-center-options")
    public Map<String, Object> options(String bizDomain, String exportObject) {
        return exportCenterRepository.options(bizDomain, exportObject);
    }

    @RateLimited(resource = "admin-config-export-center-estimate")
    public Map<String, Object> estimate(AdminConsoleUser user, Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        String exportObject = requireExportObject(payload);
        rejectOrderExportObject(exportObject);
        Map<String, Object> filters = filters(payload);
        long total = switch (exportObject) {
            case "couponCode" -> genericRows(user, exportObject, filters, 1).total();
            case "ticketProduct", "ticketInventory", "ticketInstance", "ticketVerification",
                    "ticketAudit", "mallProduct", "mallInventory", "hotelProfile", "hotelRoomInventory",
                    "operationAudit", "loginLog" -> genericRows(user, exportObject, filters, 1).total();
            default -> 0;
        };
        return exportCenterRepository.estimate(new ExportEstimate(exportObject, total, hasTimeRange(filters)));
    }

    @Transactional
    @RateLimited(resource = "admin-config-export-center-task-create")
    public Map<String, Object> createTask(AdminConsoleUser user, Map<String, Object> request) {
        Map<String, Object> payload = new LinkedHashMap<>(mutable(request));
        String exportObject = requireExportObject(payload);
        rejectOrderExportObject(exportObject);
        String exportFormat = normalizeExportFormat(text(payload.get("exportFormat")));
        String operator = operator(user, payload);
        payload.put("operator", operator);

        return switch (exportObject) {
            case "memberProfile", "memberAddress", "memberCode", "memberChange", "memberBlacklist", "memberAsset" ->
                    detailAfterCreate(memberAdminService.createExport(memberPayload(exportObject, payload)));
            case "couponInstance" -> detailAfterCreate(marketingAdminService.createCouponInstanceExport(payload));
            case "issueFailure" -> detailAfterCreate(marketingAdminService.createIssueTaskFailureExport(
                    requireBusinessId(payload, "issueTaskId", "taskId"), payload));
            case "thirdPartyUploadFailure" -> detailAfterCreate(thirdPartyCouponAdminService.exportFailures(
                    requireBusinessId(payload, "uploadRecordId", "uploadId"), payload));
            case "thirdPartyCouponCode" -> detailAfterCreate(thirdPartyCouponAdminService.exportCodes(
                    requireBusinessId(payload, "batchId", "thirdPartyCouponBatchId"), payload));
            default -> createGenericTask(user, exportObject, exportFormat, operator, payload);
        };
    }

    private Map<String, Object> createGenericTask(
            AdminConsoleUser user,
            String exportObject,
            String exportFormat,
            String operator,
            Map<String, Object> payload
    ) {
        Map<String, Object> filters = filters(payload);
        requireRangeForHeavyObject(exportObject, filters);
        Object columns = columns(payload.get("columns"));
        long totalCount = "couponCode".equals(exportObject)
                ? genericRows(user, exportObject, filters, 1).total()
                : 0;
        Map<String, Object> created = exportCenterRepository.createGenericTask(new GenericExportTask(
                firstNonBlank(text(payload.get("taskName")), taskName(exportObject)),
                bizDomain(exportObject),
                exportObject,
                exportFormat,
                operator,
                filters,
                columns,
                totalCount
        ));
        String taskId = text(created.get("taskId"));
        String taskName = text(created.get("taskName"));
        exportTaskDispatcher.dispatchAfterCommit(taskId, () -> runGenericExportTask(
                user,
                taskId,
                taskName,
                exportObject,
                exportFormat,
                operator,
                filters,
                columns
        ));
        return created;
    }

    private void runGenericExportTask(
            AdminConsoleUser user,
            String taskId,
            String taskName,
            String exportObject,
            String exportFormat,
            String operator,
            Map<String, Object> filters,
            Object columns
    ) {
        try {
            exportCenterRepository.startGenericTask(taskId, operator);
            ExportRows rows = genericRows(user, exportObject, filters, MAX_EXPORT_ROWS);
            exportCenterRepository.finishGenericTask(
                    taskId,
                    taskName,
                    exportFormat,
                    exportObject,
                    columns,
                    rows.total(),
                    rows.rows(),
                    operator
            );
        } catch (RuntimeException exception) {
            exportCenterRepository.failGenericTask(taskId, operator, exception);
        }
    }

    private ExportRows genericRows(AdminConsoleUser user, String exportObject, Map<String, Object> filters, int size) {
        return switch (exportObject) {
            case "couponCode" -> couponCodeRows(marketingAdminService.couponCodesForExport(exportQuery(filters, size), size));
            case "ticketProduct" -> pageRows(ticketAdminService.products(
                    text(filters.get("keyword")),
                    text(filters.get("publishStatus")),
                    text(filters.get("productType")),
                    text(filters.get("categorySection")),
                    text(filters.get("channel")),
                    1,
                    size
            ));
            case "ticketInventory" -> pageRows(ticketAdminService.inventoryDays(
                    text(filters.get("productId")),
                    text(filters.get("skuId")),
                    text(filters.get("startDate")),
                    text(filters.get("endDate")),
                    text(filters.get("publishStatus")),
                    text(filters.get("saleStatus")),
                    1,
                    size
            ));
            case "ticketInstance" -> pageRows(ticketAdminService.instances(
                    text(filters.get("ticketNo")),
                    text(filters.get("orderNo")),
                    text(filters.get("productId")),
                    text(filters.get("status")),
                    1,
                    size
            ));
            case "ticketVerification" -> pageRows(ticketAdminService.verifications(
                    text(filters.get("keyword")),
                    text(filters.get("status")),
                    text(filters.get("productType")),
                    text(filters.get("startAt")),
                    text(filters.get("endAt")),
                    1,
                    size
            ));
            case "ticketAudit" -> pageRows(ticketAdminService.audits(
                    text(filters.get("keyword")),
                    text(filters.get("auditStatus")),
                    1,
                    size
            ));
            case "mallProduct" -> pageRows(mallAdminService.products(
                    text(filters.get("keyword")),
                    text(filters.get("publishStatus")),
                    text(filters.get("saleStatus")),
                    text(filters.get("productType")),
                    text(filters.get("businessScope")),
                    text(filters.get("shelfStatus")),
                    text(filters.get("healthFlag")),
                    text(filters.get("categoryId")),
                    text(filters.get("merchantId")),
                    text(filters.get("channel")),
                    text(filters.get("updatedStartAt")),
                    text(filters.get("updatedEndAt")),
                    1,
                    size
            ));
            case "mallInventory" -> pageRows(mallAdminService.inventory(
                    text(filters.get("keyword")),
                    text(filters.get("publishStatus")),
                    1,
                    size
            ));
            case "hotelProfile" -> pageRows(hotelAdminService.profiles(
                    text(filters.get("keyword")),
                    text(filters.get("publishStatus")),
                    1,
                    size
            ));
            case "hotelRoomInventory" -> pageRows(hotelAdminService.inventoryDays(
                    text(filters.get("hotelId")),
                    text(filters.get("roomTypeId")),
                    text(filters.get("ratePlanId")),
                    text(filters.get("startDate")),
                    text(filters.get("endDate")),
                    text(filters.get("saleStatus")),
                    1,
                    size
            ));
            case "operationAudit" -> accessRows(adminGovernanceService.auditLogs(
                    user,
                    text(filters.get("keyword")),
                    text(filters.get("operatorAccountNo")),
                    text(filters.get("objectType")),
                    text(filters.get("objectId")),
                    text(filters.get("action")),
                    bool(filters.get("success")),
                    parseTime(text(filters.get("startAt"))),
                    parseTime(text(filters.get("endAt"))),
                    1,
                    size
            ));
            case "loginLog" -> accessRows(adminGovernanceService.loginLogs(
                    user,
                    text(filters.get("keyword")),
                    bool(filters.get("success")),
                    text(filters.get("accountNo")),
                    parseTime(text(filters.get("startAt"))),
                    parseTime(text(filters.get("endAt"))),
                    1,
                    size
            ));
            default -> throw new BizException("ADMIN_EXPORT_OBJECT_UNSUPPORTED", "导出对象暂不支持");
        };
    }

    private Map<String, Object> detailAfterCreate(Map<String, Object> response) {
        String taskId = firstNonBlank(
                text(response.get("exportId")),
                text(response.get("exportTaskId")),
                text(response.get("taskId"))
        );
        if (taskId == null) {
            return response;
        }
        return exportCenterRepository.detail(taskId);
    }

    private Map<String, Object> memberPayload(String exportObject, Map<String, Object> payload) {
        Map<String, Object> copy = new LinkedHashMap<>(payload);
        copy.put("exportObject", switch (exportObject) {
            case "memberAddress" -> "address";
            case "memberCode" -> "code";
            case "memberChange" -> "change";
            case "memberBlacklist" -> "blacklist";
            case "memberAsset" -> "asset";
            default -> "profile";
        });
        return copy;
    }

    private ExportRows pageRows(PageResult<?> page) {
        return new ExportRows(page.total(), toMapList(page.list()));
    }

    private ExportRows accessRows(AdminAccessPageResponse<?> page) {
        return new ExportRows(page.total(), toMapList(page.items()));
    }

    private ExportRows couponCodeRows(PageResult<?> page) {
        return new ExportRows(
                page.total(),
                toMapList(page.list()).stream()
                        .map(this::couponCodeExportRow)
                        .toList()
        );
    }

    private Map<String, Object> couponCodeExportRow(Map<String, Object> row) {
        Map<String, Object> data = new LinkedHashMap<>(row);
        String exchangeCode = firstNonBlank(text(data.get("exchangeCodeDisplay")), text(data.get("exchangeCode")));
        if (exchangeCode != null) {
            data.put("exchangeCode", exchangeCode);
        }
        data.put("issuedCouponNos", joinedValue(data.get("issuedCouponNos"), data.get("issuedCouponNo")));
        data.put("riskTags", joinedValue(data.get("riskTags"), null));
        return data;
    }

    private Map<String, String> exportQuery(Map<String, Object> filters, int size) {
        Map<String, String> query = new LinkedHashMap<>();
        filters.forEach((key, value) -> {
            String text = text(value);
            if (StringUtils.hasText(key) && StringUtils.hasText(text)) {
                query.put(key, text.trim());
            }
        });
        query.put("page", "1");
        query.put("pageSize", String.valueOf(Math.max(1, Math.min(size, MAX_EXPORT_ROWS))));
        return query;
    }

    private String joinedValue(Object value, Object fallback) {
        if (value instanceof Iterable<?> iterable) {
            List<String> values = new java.util.ArrayList<>();
            for (Object item : iterable) {
                String text = text(item);
                if (StringUtils.hasText(text)) {
                    values.add(text.trim());
                }
            }
            if (!values.isEmpty()) {
                return String.join(",", values);
            }
        }
        String text = text(value);
        if (StringUtils.hasText(text)) {
            return text.trim();
        }
        String fallbackText = text(fallback);
        return StringUtils.hasText(fallbackText) ? fallbackText.trim() : null;
    }

    private List<Map<String, Object>> toMapList(List<?> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream().map(this::toMap).toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(Object value) {
        if (value == null) {
            return Map.of();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> data = new LinkedHashMap<>();
            map.forEach((key, mapValue) -> data.put(String.valueOf(key), mapValue));
            return data;
        }
        try {
            return objectMapper.readValue(objectMapper.writeValueAsString(value), MAP_TYPE);
        } catch (JacksonException exception) {
            return Map.of("value", String.valueOf(value));
        }
    }

    private void requireRangeForHeavyObject(String exportObject, Map<String, Object> filters) {
        if (!Set.of("orderDetail", "operationAudit", "loginLog").contains(exportObject)) {
            return;
        }
        if (!hasTimeRange(filters)) {
            throw new BizException("ADMIN_EXPORT_TIME_RANGE_REQUIRED", "该导出对象必须选择开始和结束时间");
        }
    }

    private boolean hasTimeRange(Map<String, Object> filters) {
        return StringUtils.hasText(text(filters.get("startAt"))) && StringUtils.hasText(text(filters.get("endAt")))
                || StringUtils.hasText(text(filters.get("startDate"))) && StringUtils.hasText(text(filters.get("endDate")));
    }

    private Map<String, Object> filters(Map<String, Object> payload) {
        if (payload.get("filters") instanceof Map<?, ?> map) {
            Map<String, Object> data = new LinkedHashMap<>();
            map.forEach((key, value) -> data.put(String.valueOf(key), value));
            return data;
        }
        return Map.of();
    }

    private Object columns(Object value) {
        return value instanceof List<?> ? value : List.of();
    }

    private String requireExportObject(Map<String, Object> payload) {
        String value = text(payload.get("exportObject"));
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_EXPORT_OBJECT_REQUIRED", "exportObject 不能为空");
        }
        return value.trim();
    }

    private void rejectOrderExportObject(String exportObject) {
        if (Set.of("orderDetail", "orderFinance").contains(exportObject)) {
            throw new BizException("ADMIN_EXPORT_ORDER_DOMAIN_UNSUPPORTED", "订单导出必须使用订单中心专项导出接口");
        }
    }

    private String requireBusinessId(Map<String, Object> payload, String primaryKey, String fallbackKey) {
        String direct = firstNonBlank(text(payload.get(primaryKey)), text(payload.get(fallbackKey)));
        if (direct != null) {
            return direct;
        }
        String fromFilters = firstNonBlank(text(filters(payload).get(primaryKey)), text(filters(payload).get(fallbackKey)));
        if (fromFilters != null) {
            return fromFilters;
        }
        throw new BizException("ADMIN_EXPORT_BUSINESS_ID_REQUIRED", primaryKey + " 不能为空");
    }

    private String normalizeExportFormat(String value) {
        String normalized = StringUtils.hasText(value) ? value.trim().toLowerCase(Locale.ROOT) : "xlsx";
        if (!Set.of("xlsx", "csv").contains(normalized)) {
            throw new BizException("ADMIN_EXPORT_TASK_FORMAT_INVALID", "导出格式不合法");
        }
        return normalized;
    }

    private String operator(AdminConsoleUser user, Map<String, Object> payload) {
        return AdminConsoleOperators.operatorName(user);
    }

    private String bizDomain(String exportObject) {
        return switch (exportObject) {
            case "orderDetail", "orderFinance" -> "order";
            case "couponCode" -> "coupon";
            case "ticketProduct", "ticketInventory", "ticketInstance", "ticketVerification", "ticketAudit" -> "ticket";
            case "mallProduct", "mallInventory" -> "mall";
            case "hotelProfile", "hotelRoomInventory" -> "hotel";
            case "operationAudit", "loginLog" -> "audit";
            default -> "general";
        };
    }

    private String taskName(String exportObject) {
        return switch (exportObject) {
            case "orderDetail" -> "订单明细导出";
            case "couponCode" -> "券码清单导出";
            case "ticketProduct" -> "票务商品导出";
            case "ticketInventory" -> "票务库存导出";
            case "ticketInstance" -> "票码实例导出";
            case "ticketVerification" -> "票务核销导出";
            case "ticketAudit" -> "票务审核导出";
            case "mallProduct" -> "商城商品导出";
            case "mallInventory" -> "商城库存导出";
            case "hotelProfile" -> "酒店资料导出";
            case "hotelRoomInventory" -> "酒店房态库存导出";
            case "operationAudit" -> "操作审计日志导出";
            case "loginLog" -> "登录日志导出";
            default -> "通用导出";
        };
    }

    private OffsetDateTime parseTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String text = value.trim();
        try {
            if (text.length() <= 10) {
                return LocalDate.parse(text).atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
            }
            try {
                return OffsetDateTime.parse(text);
            } catch (DateTimeParseException ignored) {
                return LocalDateTime.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                        .atZone(DEFAULT_ZONE)
                        .toOffsetDateTime();
            }
        } catch (DateTimeParseException exception) {
            throw new BizException("ADMIN_EXPORT_TIME_INVALID", "导出时间筛选不合法");
        }
    }

    private Boolean bool(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = String.valueOf(value).trim();
        if (!StringUtils.hasText(text)) {
            return null;
        }
        return Set.of("true", "1", "yes", "y", "on").contains(text.toLowerCase(Locale.ROOT));
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Map<String, Object> mutable(Map<String, Object> request) {
        return request == null ? Map.of() : request;
    }

    private record ExportRows(long total, List<Map<String, Object>> rows) {
    }
}
