package com.example.hellokitty.adminconfig.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessPageResponse;
import com.example.hellokitty.adminconfig.mapper.AdminSystemConfigMapper;
import com.example.hellokitty.adminconfig.mapper.AdminSystemConfigMapper.SystemConfigRow;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 管理后台系统配置仓库。
 */
@Repository
public class AdminSystemConfigRepository {

    private static final ZoneOffset DEFAULT_OFFSET = ZoneOffset.ofHours(8);
    private static final DateTimeFormatter FRONTEND_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };
    private static final Set<String> KINDS = Set.of(
            "devices", "dictionaries", "assets", "notifications", "exports", "integrations",
            "messageTemplates", "messageChannels", "messageRecords", "eventTopics", "eventScenes", "events", "tasks"
    );
    private static final Set<String> STATUSES = Set.of("active", "pending", "disabled", "warning");

    private final AdminSystemConfigMapper adminSystemConfigMapper;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public AdminSystemConfigRepository(AdminSystemConfigMapper adminSystemConfigMapper) {
        this.adminSystemConfigMapper = adminSystemConfigMapper;
    }

    public AdminAccessPageResponse<Map<String, Object>> list(String keyword, String kind, String status, int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        String keywordLike = StringUtils.hasText(keyword) ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : null;
        String normalizedKind = normalizeOptionalKind(kind);
        String normalizedStatus = normalizeOptionalStatus(status);
        long total = adminSystemConfigMapper.countConfigs(keywordLike, normalizedKind, normalizedStatus);
        List<Map<String, Object>> items = adminSystemConfigMapper.findConfigs(
                keywordLike,
                normalizedKind,
                normalizedStatus,
                normalizedSize,
                (normalizedPage - 1) * normalizedSize
        ).stream().map(this::toView).toList();
        return new AdminAccessPageResponse<>(items, total, normalizedPage, normalizedSize);
    }

    public Map<String, Object> create(Map<String, Object> request, String operator) {
        return save(null, request, operator, false);
    }

    public Map<String, Object> update(String configId, Map<String, Object> request, String operator) {
        return save(normalizeIdentity(configId), request, operator, true);
    }

    private Map<String, Object> save(String identity, Map<String, Object> request, String operator, boolean requireExisting) {
        if (request == null) {
            throw new BizException("ADMIN_SYSTEM_CONFIG_PAYLOAD_EMPTY", "系统配置不能为空");
        }
        SystemConfigRow existing = identity == null ? null : adminSystemConfigMapper.findConfigById(identity);
        if (requireExisting && existing == null) {
            throw new BizException("ADMIN_SYSTEM_CONFIG_NOT_FOUND", "系统配置不存在");
        }

        OffsetDateTime now = OffsetDateTime.now(DEFAULT_OFFSET);
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        if (existing != null) {
            payload.putAll(readPayload(existing.payload()));
        }
        payload.putAll(request);

        String configId = identity != null ? identity : text(payload, "configId", "system_config_" + System.currentTimeMillis());
        String kind = normalizeRequiredKind(text(payload, "kind", existing == null ? "devices" : existing.kind()));
        String status = normalizeRequiredStatus(text(payload, "status", existing == null ? "pending" : existing.status()));
        String configCode = text(payload, "configCode", existing == null ? "SYS-" + System.currentTimeMillis() : existing.configCode());
        String title = text(payload, "title", existing == null ? "系统配置" : existing.title());
        String bizDomain = text(payload, "bizDomain", existing == null ? "access" : existing.bizDomain());
        String ownerTeam = text(payload, "ownerTeam", existing == null ? "系统运营部" : existing.ownerTeam());
        String ownerName = text(payload, "ownerName", existing == null ? "系统管理员" : existing.ownerName());
        String summary = text(payload, "summary", existing == null ? "" : existing.summary());
        Integer sortOrder = number(payload.get("sortOrder"));
        String publishStatus = text(payload, "publishStatus", existing == null ? "draft" : existing.publishStatus());
        Object channels = payload.get("channels") == null ? List.of("admin") : payload.get("channels");
        OffsetDateTime effectiveAt = dateTime(payload.get("effectiveAt"), now);
        OffsetDateTime expiredAt = dateTime(payload.get("expiredAt"), null);

        payload.put("configId", configId);
        payload.put("configCode", configCode);
        payload.put("title", title);
        payload.put("kind", kind);
        payload.put("bizDomain", bizDomain);
        payload.put("status", status);
        payload.put("ownerTeam", ownerTeam);
        payload.put("ownerName", ownerName);
        payload.put("summary", summary);
        payload.put("publishStatus", publishStatus);
        payload.put("channels", channels);
        payload.put("effectiveAt", formatDate(effectiveAt));
        payload.put("expiredAt", expiredAt == null ? null : formatDate(expiredAt));
        payload.put("operator", operator);
        payload.put("updatedAt", formatDate(now));

        adminSystemConfigMapper.upsertConfig(
                configId,
                configCode,
                title,
                kind,
                bizDomain,
                status,
                ownerTeam,
                ownerName,
                summary,
                sortOrder,
                publishStatus,
                writeJson(channels),
                effectiveAt,
                expiredAt,
                operator,
                writeJson(payload)
        );
        return toView(adminSystemConfigMapper.findConfigById(configId));
    }

    private Map<String, Object> toView(SystemConfigRow row) {
        LinkedHashMap<String, Object> view = readPayload(row.payload());
        view.put("configId", row.configId());
        view.put("configCode", row.configCode());
        view.put("title", row.title());
        view.put("kind", row.kind());
        view.put("bizDomain", row.bizDomain());
        view.put("status", row.status());
        view.put("ownerTeam", row.ownerTeam());
        view.put("ownerName", row.ownerName());
        view.put("summary", row.summary());
        view.put("sortOrder", row.sortOrder());
        view.put("publishStatus", row.publishStatus());
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.publishStatus(row.status()));
        AdminDisplayLabels.addDisplayFields(view, "publishStatus");
        view.put("channels", readList(row.channels()));
        view.put("effectiveAt", formatDate(row.effectiveAt()));
        view.put("expiredAt", row.expiredAt() == null ? null : formatDate(row.expiredAt()));
        view.put("operator", row.operator());
        view.put("updatedAt", formatDate(row.updatedAt()));
        return view;
    }

    private LinkedHashMap<String, Object> readPayload(String value) {
        if (!StringUtils.hasText(value)) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(value, MAP_TYPE);
        } catch (Exception exception) {
            throw new BizException("ADMIN_SYSTEM_CONFIG_PAYLOAD_INVALID", "系统配置 JSON 不正确");
        }
    }

    private List<?> readList(String value) {
        if (!StringUtils.hasText(value)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(value, List.class);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BizException("ADMIN_SYSTEM_CONFIG_PAYLOAD_INVALID", "系统配置 JSON 不正确");
        }
    }

    private String text(Map<String, Object> payload, String key, String fallback) {
        Object value = payload.get(key);
        if (value instanceof String stringValue && StringUtils.hasText(stringValue)) {
            return stringValue.trim();
        }
        return fallback;
    }

    private Integer number(Object value) {
        if (value instanceof Number numberValue) {
            return numberValue.intValue();
        }
        if (value instanceof String stringValue && StringUtils.hasText(stringValue)) {
            return Integer.parseInt(stringValue.trim());
        }
        return null;
    }

    private OffsetDateTime dateTime(Object value, OffsetDateTime fallback) {
        if (!(value instanceof String stringValue) || !StringUtils.hasText(stringValue)) {
            return fallback;
        }
        String text = stringValue.trim();
        try {
            return OffsetDateTime.parse(text);
        } catch (Exception ignored) {
            return LocalDateTime.parse(text, FRONTEND_DATE_TIME).atOffset(DEFAULT_OFFSET);
        }
    }

    private String formatDate(OffsetDateTime value) {
        return value == null ? null : value.withOffsetSameInstant(DEFAULT_OFFSET).format(FRONTEND_DATE_TIME);
    }

    private String normalizeIdentity(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_SYSTEM_CONFIG_ID_EMPTY", "系统配置 ID 不能为空");
        }
        return value.trim();
    }

    private String normalizeOptionalKind(String value) {
        return StringUtils.hasText(value) ? normalizeRequiredKind(value) : null;
    }

    private String normalizeRequiredKind(String value) {
        String normalized = value == null ? "" : value.trim();
        if (!KINDS.contains(normalized)) {
            throw new BizException("ADMIN_SYSTEM_CONFIG_KIND_INVALID", "系统配置类型不合法：" + value);
        }
        return normalized;
    }

    private String normalizeOptionalStatus(String value) {
        return StringUtils.hasText(value) ? normalizeRequiredStatus(value) : null;
    }

    private String normalizeRequiredStatus(String value) {
        String normalized = value == null ? "" : value.trim();
        if (!STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_SYSTEM_CONFIG_STATUS_INVALID", "系统配置状态不合法：" + value);
        }
        return normalized;
    }
}
