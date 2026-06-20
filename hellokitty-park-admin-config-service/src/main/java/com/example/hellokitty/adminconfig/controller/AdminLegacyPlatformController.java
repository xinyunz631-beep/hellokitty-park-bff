package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.repository.AdminSystemConfigRepository;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理平台历史全版本路径兼容接口。
 */
@Tag(name = "管理平台全版本兼容接口")
@RestController
public class AdminLegacyPlatformController {

    private static final Logger log = LoggerFactory.getLogger(AdminLegacyPlatformController.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> CONTENT_RESOURCE_TYPES = Set.of("notice", "navigation", "parkGuide");

    private static final Set<String> MODULE_KEYS = Set.of(
            "member", "ticket", "order", "marketing", "queue", "content", "analytics", "access", "mall", "hotel"
    );

    private final AdminSystemConfigRepository systemConfigRepository;

    public AdminLegacyPlatformController(AdminSystemConfigRepository systemConfigRepository) {
        this.systemConfigRepository = systemConfigRepository;
    }

    @GetMapping("/api/content/{resourceType}")
    @Operation(summary = "兼容内容中心记录列表", description = "非 banner 资源复用系统配置 JSONB 快照持久化。")
    public ApiResponse<PageResult<Map<String, Object>>> contentRecords(
            @PathVariable String resourceType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        validateContentResourceType(resourceType);
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("兼容查询内容记录 resourceType={} keyword={} publishStatus={} page={} size={}",
                resourceType, keyword, publishStatus, resolvedPage, resolvedSize);
        List<Map<String, Object>> records = contentSnapshots(keyword).stream()
                .filter(item -> resourceType.equals(text(item.get("resourceType"))))
                .map(this::toContentRecord)
                .filter(item -> matchesStatus(item, publishStatus))
                .toList();
        return ApiResponse.ok(page(records, resolvedPage, resolvedSize));
    }

    @PostMapping("/api/content/{resourceType}")
    @Operation(summary = "兼容新增内容中心记录", description = "保存到系统配置 JSONB 快照，不在前端造本地 mock。")
    public ApiResponse<Map<String, Object>> createContentRecord(
            @PathVariable String resourceType,
            @RequestBody Map<String, Object> request
    ) {
        validateContentResourceType(resourceType);
        log.info("兼容新增内容记录 resourceType={} title={}", resourceType, request == null ? null : request.get("title"));
        Map<String, Object> payload = contentPayload(resourceType, null, request);
        return ApiResponse.ok(toContentRecord(systemConfigRepository.create(payload, "admin")));
    }

    @PutMapping("/api/content/{resourceType}/{id}")
    @Operation(summary = "兼容编辑内容中心记录", description = "按兼容记录 id 更新系统配置 JSONB 快照。")
    public ApiResponse<Map<String, Object>> updateContentRecord(
            @PathVariable String resourceType,
            @PathVariable String id,
            @RequestBody Map<String, Object> request
    ) {
        validateContentResourceType(resourceType);
        log.info("兼容编辑内容记录 resourceType={} id={}", resourceType, id);
        Map<String, Object> payload = contentPayload(resourceType, id, request);
        return ApiResponse.ok(toContentRecord(systemConfigRepository.update(normalizeContentId(resourceType, id), payload, "admin")));
    }

    @PatchMapping("/api/content/{resourceType}/{id}/status")
    @Operation(summary = "兼容变更内容中心发布状态", description = "只更新 publishStatus 和运行状态映射。")
    public ApiResponse<Map<String, Object>> updateContentStatus(
            @PathVariable String resourceType,
            @PathVariable String id,
            @RequestBody Map<String, Object> request
    ) {
        validateContentResourceType(resourceType);
        String publishStatus = defaultText(text(request == null ? null : request.get("publishStatus")), "draft");
        log.info("兼容变更内容状态 resourceType={} id={} publishStatus={}", resourceType, id, publishStatus);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("publishStatus", publishStatus);
        payload.put("status", toSystemStatus(publishStatus));
        payload.put("updatedAt", nowText());
        payload.put("operator", "admin");
        return ApiResponse.ok(toContentRecord(systemConfigRepository.update(normalizeContentId(resourceType, id), payload, "admin")));
    }

    @GetMapping({"/api/domains/summary", "/api/admin-config/domains/summary"})
    @Operation(summary = "兼容业务域摘要", description = "返回管理平台全版本领域入口摘要，支持 admin-config 标准路径。")
    public ApiResponse<List<Map<String, Object>>> domainSummaries() {
        log.info("兼容查询业务域摘要");
        return ApiResponse.ok(List.of(
                domain("content", "内容中心", "广告、公告、导览", "运营部"),
                domain("ticket", "票务中心", "票务商品、库存、核销", "票务运营部"),
                domain("order", "订单中心", "订单、售后、履约", "订单运营部"),
                domain("member", "会员中心", "会员、等级、权益", "会员运营部"),
                domain("marketing", "营销中心", "活动、优惠、投放", "营销部"),
                domain("mall", "商城中心", "商品、库存、配送", "商城运营部"),
                domain("hotel", "酒店中心", "房型、库存、价格", "酒店运营部"),
                domain("access", "权限中心", "账号、角色、审计", "系统运营部")
        ));
    }

    @GetMapping({"/api/domains/publish-statuses", "/api/admin-config/domains/publish-statuses"})
    @Operation(summary = "兼容发布状态选项", description = "返回统一发布生命周期枚举，支持 admin-config 标准路径。")
    public ApiResponse<List<Map<String, Object>>> publishStatuses() {
        log.info("兼容查询发布状态选项");
        return ApiResponse.ok(List.of(
                status("draft", "草稿", "default"),
                status("pendingReview", "待审核", "processing"),
                status("published", "已发布", "success"),
                status("offline", "已下线", "warning"),
                status("archived", "已归档", "error")
        ));
    }

    @GetMapping({"/api/dashboard/overview", "/api/admin-config/dashboard/overview"})
    @Operation(summary = "兼容管理端首页概览", description = "返回真实接口结构，空数据由后端明确给出，支持 admin-config 标准路径。")
    public ApiResponse<Map<String, Object>> dashboardOverview() {
        log.info("兼容查询管理端首页概览");
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("updatedAt", nowText());
        overview.put("metrics", List.of());
        overview.put("trafficTrend", List.of());
        overview.put("channelOrders", List.of());
        overview.put("businessRevenue", List.of());
        overview.put("attractionRanks", List.of());
        overview.put("moduleHealth", List.of());
        overview.put("todos", List.of());
        return ApiResponse.ok(overview);
    }

    @GetMapping({"/api/modules/{moduleKey}/records", "/api/admin-config/modules/{moduleKey}/records"})
    @Operation(summary = "兼容模块业务记录列表", description = "复用系统配置 tasks 快照保存模块扩展记录，支持 admin-config 标准路径。")
    public ApiResponse<PageResult<Map<String, Object>>> moduleRecords(
            @PathVariable String moduleKey,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        validateModuleKey(moduleKey);
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("兼容查询模块记录 moduleKey={} keyword={} status={} page={} size={}",
                moduleKey, keyword, status, resolvedPage, resolvedSize);
        List<Map<String, Object>> records = moduleSnapshots(keyword).stream()
                .filter(item -> moduleKey.equals(text(item.get("moduleKey"))))
                .map(this::toBusinessRecord)
                .filter(item -> !StringUtils.hasText(status) || status.equals(text(item.get("status"))))
                .toList();
        return ApiResponse.ok(page(records, resolvedPage, resolvedSize));
    }

    @PostMapping({"/api/modules/{moduleKey}/records", "/api/admin-config/modules/{moduleKey}/records"})
    @Operation(summary = "兼容新增模块业务记录", description = "保存到系统配置 tasks 快照，支持刷新后继续读取，支持 admin-config 标准路径。")
    public ApiResponse<Map<String, Object>> createModuleRecord(
            @PathVariable String moduleKey,
            @RequestBody Map<String, Object> request
    ) {
        validateModuleKey(moduleKey);
        log.info("兼容新增模块记录 moduleKey={} title={}", moduleKey, request == null ? null : request.get("title"));
        Map<String, Object> payload = modulePayload(moduleKey, request);
        return ApiResponse.ok(toBusinessRecord(systemConfigRepository.create(payload, "admin")));
    }

    private List<Map<String, Object>> contentSnapshots(String keyword) {
        AdminAccessPageResponse<Map<String, Object>> page = systemConfigRepository.list(keyword, "assets", null, 1, 1000);
        return page.items();
    }

    private List<Map<String, Object>> moduleSnapshots(String keyword) {
        AdminAccessPageResponse<Map<String, Object>> page = systemConfigRepository.list(keyword, "tasks", null, 1, 1000);
        return page.items();
    }

    private Map<String, Object> contentPayload(String resourceType, String id, Map<String, Object> request) {
        Map<String, Object> source = mutable(request);
        String configId = normalizeContentId(resourceType, firstText(id, text(source.get("id"))));
        Map<String, Object> payload = baseSystemPayload(configId, "assets", "content", source);
        payload.put("id", configId);
        payload.put("resourceType", resourceType);
        payload.put("title", defaultText(text(source.get("title")), "内容记录"));
        payload.put("placement", defaultText(text(source.get("placement")), resourceType));
        payload.put("imageUrl", text(source.get("imageUrl")));
        payload.put("mobileImageUrl", text(source.get("mobileImageUrl")));
        payload.put("targetType", defaultText(text(source.get("targetType")), "miniProgramRoute"));
        payload.put("targetValue", defaultText(text(source.get("targetValue")), ""));
        payload.put("priority", number(source.get("priority"), 999));
        payload.put("summary", defaultText(text(source.get("summary")), ""));
        payload.put("publishStatus", defaultText(text(source.get("publishStatus")), "draft"));
        payload.put("channels", source.getOrDefault("channels", List.of("miniProgram")));
        payload.put("effectiveAt", defaultText(text(source.get("effectiveAt")), nowText()));
        payload.put("expiredAt", text(source.get("expiredAt")));
        payload.put("operator", "admin");
        payload.put("updatedAt", nowText());
        payload.put("status", toSystemStatus(text(payload.get("publishStatus"))));
        return payload;
    }

    private Map<String, Object> modulePayload(String moduleKey, Map<String, Object> request) {
        Map<String, Object> source = mutable(request);
        String configId = "MODULE_" + moduleKey + "_" + System.currentTimeMillis();
        Map<String, Object> payload = baseSystemPayload(configId, "tasks", moduleKey, source);
        payload.put("id", configId);
        payload.put("moduleKey", moduleKey);
        payload.put("title", defaultText(text(source.get("title")), "模块记录"));
        payload.put("status", defaultText(text(source.get("status")), "active"));
        payload.put("owner", defaultText(text(source.get("owner")), "admin"));
        payload.put("amount", number(source.get("amount"), 0));
        payload.put("remark", defaultText(text(source.get("remark")), ""));
        payload.put("publishStatus", "published");
        payload.put("channels", List.of("admin"));
        payload.put("effectiveAt", nowText());
        payload.put("operator", "admin");
        payload.put("updatedAt", nowText());
        return payload;
    }

    private Map<String, Object> baseSystemPayload(String configId, String kind, String bizDomain, Map<String, Object> source) {
        Map<String, Object> payload = new LinkedHashMap<>(source);
        payload.put("configId", configId);
        payload.put("configCode", defaultText(text(source.get("configCode")), configId));
        payload.put("kind", kind);
        payload.put("bizDomain", bizDomain);
        payload.put("ownerTeam", defaultText(text(source.get("ownerTeam")), "管理平台"));
        payload.put("ownerName", defaultText(text(source.get("ownerName")), "admin"));
        payload.put("summary", defaultText(text(source.get("summary")), ""));
        return payload;
    }

    private Map<String, Object> toContentRecord(Map<String, Object> source) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", text(source.get("id")));
        view.put("resourceType", text(source.get("resourceType")));
        view.put("title", text(source.get("title")));
        view.put("placement", text(source.get("placement")));
        view.put("imageUrl", source.get("imageUrl"));
        view.put("mobileImageUrl", source.get("mobileImageUrl"));
        view.put("targetType", defaultText(text(source.get("targetType")), "miniProgramRoute"));
        view.put("targetValue", defaultText(text(source.get("targetValue")), ""));
        view.put("priority", number(source.get("priority"), 999));
        view.put("summary", defaultText(text(source.get("summary")), ""));
        view.put("publishStatus", defaultText(text(source.get("publishStatus")), "draft"));
        view.put("channels", source.getOrDefault("channels", List.of("miniProgram")));
        view.put("effectiveAt", defaultText(text(source.get("effectiveAt")), nowText()));
        view.put("expiredAt", source.get("expiredAt"));
        view.put("operator", defaultText(text(source.get("operator")), "admin"));
        view.put("updatedAt", defaultText(text(source.get("updatedAt")), nowText()));
        return view;
    }

    private Map<String, Object> toBusinessRecord(Map<String, Object> source) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", defaultText(text(source.get("id")), text(source.get("configId"))));
        view.put("title", defaultText(text(source.get("title")), "模块记录"));
        view.put("status", defaultText(text(source.get("status")), "active"));
        view.put("owner", defaultText(text(source.get("owner")), text(source.get("ownerName"))));
        view.put("amount", number(source.get("amount"), 0));
        view.put("updatedAt", defaultText(text(source.get("updatedAt")), nowText()));
        view.put("remark", defaultText(text(source.get("remark")), text(source.get("summary"))));
        return view;
    }

    private Map<String, Object> domain(String key, String title, String workPackage, String owner) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("key", key);
        view.put("title", title);
        view.put("workPackage", workPackage);
        view.put("owner", owner);
        view.put("publishStatus", "published");
        view.put("pendingCount", 0);
        view.put("publishedCount", 0);
        view.put("updatedAt", nowText());
        return view;
    }

    private Map<String, Object> status(String value, String label, String color) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("status", value);
        view.put("label", label);
        view.put("color", color);
        return view;
    }

    private PageResult<Map<String, Object>> page(List<Map<String, Object>> records, int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        int from = Math.min((normalizedPage - 1) * normalizedSize, records.size());
        int to = Math.min(from + normalizedSize, records.size());
        return new PageResult<>(records.size(), new ArrayList<>(records.subList(from, to)));
    }

    private boolean matchesStatus(Map<String, Object> item, String publishStatus) {
        return !StringUtils.hasText(publishStatus) || publishStatus.equals(text(item.get("publishStatus")));
    }

    private void validateContentResourceType(String resourceType) {
        if (!CONTENT_RESOURCE_TYPES.contains(resourceType)) {
            throw new BizException("ADMIN_CONTENT_RESOURCE_TYPE_INVALID", "内容资源类型不支持：" + resourceType);
        }
    }

    private void validateModuleKey(String moduleKey) {
        if (!MODULE_KEYS.contains(moduleKey)) {
            throw new BizException("ADMIN_MODULE_KEY_INVALID", "模块 key 不支持：" + moduleKey);
        }
    }

    private String normalizeContentId(String resourceType, String id) {
        String value = StringUtils.hasText(id) ? id.trim() : "CONTENT_" + resourceType + "_" + System.currentTimeMillis();
        if (value.startsWith("CONTENT_")) {
            return value;
        }
        return "CONTENT_" + resourceType + "_" + value;
    }

    private String toSystemStatus(String publishStatus) {
        return switch (defaultText(publishStatus, "draft")) {
            case "published" -> "active";
            case "offline", "archived" -> "disabled";
            case "pendingReview" -> "pending";
            default -> "pending";
        };
    }

    private Map<String, Object> mutable(Map<String, Object> request) {
        return request == null ? Map.of() : request;
    }

    private String text(Object value) {
        return value == null || !StringUtils.hasText(String.valueOf(value)) ? null : String.valueOf(value).trim();
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private int number(Object value, int fallback) {
        if (value instanceof Number numberValue) {
            return numberValue.intValue();
        }
        if (value instanceof String stringValue && StringUtils.hasText(stringValue)) {
            try {
                return Integer.parseInt(stringValue.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private String nowText() {
        return OffsetDateTime.now(DEFAULT_ZONE).format(API_TIME_FORMATTER);
    }
}
