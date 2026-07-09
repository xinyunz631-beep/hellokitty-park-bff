package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.AdminConstantMapper;
import com.example.hellokitty.adminconfig.mapper.AdminConstantMapper.GroupRow;
import com.example.hellokitty.adminconfig.mapper.AdminConstantMapper.ItemRow;
import com.example.hellokitty.adminconfig.mapper.AdminConstantMapper.ReferenceRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台全局常量中心仓库。
 */
@Repository
public class AdminConstantRepository {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> CONFIG_TYPES = Set.of("OPTION_LIST", "SINGLE_VALUE");

    private static final Set<String> STATUSES = Set.of("ENABLED", "DISABLED");

    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Map<String, Object>>> OBJECT_MAP_LIST_TYPE = new TypeReference<>() {
    };

    private final AdminConstantMapper adminConstantMapper;

    private final ObjectMapper objectMapper;

    public AdminConstantRepository(AdminConstantMapper adminConstantMapper, ObjectMapper objectMapper) {
        this.adminConstantMapper = adminConstantMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<Map<String, Object>> groups(
            String keyword,
            String bizDomain,
            String sceneCode,
            String configType,
            String status,
            int page,
            int size
    ) {
        PageWindow window = window(page, size);
        String normalizedKeyword = trimToNull(keyword);
        String normalizedBizDomain = normalizeUpper(bizDomain);
        String normalizedSceneCode = trimToNull(sceneCode);
        String normalizedConfigType = normalizeConfigType(configType, false);
        String normalizedStatus = normalizeStatus(status, false);
        long total = adminConstantMapper.countGroups(
                normalizedKeyword,
                normalizedBizDomain,
                normalizedSceneCode,
                normalizedConfigType,
                normalizedStatus
        );
        List<Map<String, Object>> rows = adminConstantMapper.findGroups(
                normalizedKeyword,
                normalizedBizDomain,
                normalizedSceneCode,
                normalizedConfigType,
                normalizedStatus,
                window.limit(),
                window.offset()
        ).stream().map(this::groupMap).toList();
        return new PageResult<>(total, rows, window.page(), window.limit());
    }

    public Map<String, Object> createGroup(Map<String, Object> request, String operator) {
        Map<String, Object> safe = safeMap(request);
        String groupCode = requiredString(safe, "groupCode", "ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "groupCode 不能为空");
        if (adminConstantMapper.countGroupCodeConflicts(groupCode, null) > 0) {
            throw new BizException("ADMIN_CONSTANT_GROUP_CODE_DUPLICATED", "常量分组编码已存在");
        }
        String groupId = "ACG" + compactUuid();
        OffsetDateTime now = now();
        adminConstantMapper.insertGroup(
                groupId,
                groupCode,
                requiredString(safe, "groupName", "ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "groupName 不能为空"),
                valueOrDefault(normalizeUpper(str(safe.get("bizDomain"))), "GENERAL"),
                trimToNull(str(safe.get("sceneCode"))),
                normalizeConfigType(str(safe.get("configType")), true),
                valueOrDefault(trimToNull(str(safe.get("controlType"))), "select"),
                boolValue(safe.get("allowCustomItem"), true),
                boolValue(safe.get("allowDelete"), true),
                boolValue(safe.get("linkable"), true),
                boolValue(safe.get("defaultLinked"), true),
                boolValue(safe.get("systemBuiltIn"), false),
                normalizeStatus(str(safe.get("status")), true),
                intValue(safe.get("sortOrder"), 0),
                trimToNull(str(safe.get("remark"))),
                operator,
                now
        );
        return groupMap(requireGroupById(groupId));
    }

    public Map<String, Object> updateGroup(String groupId, Map<String, Object> request, String operator) {
        GroupRow current = requireGroupById(groupId);
        Map<String, Object> safe = safeMap(request);
        if (current.systemBuiltIn() && boolValue(safe.get("allowDelete"), current.allowDelete())) {
            throw new BizException("ADMIN_CONSTANT_GROUP_BUILT_IN_DELETE_FORBIDDEN", "系统内置常量分组不能开启删除");
        }
        OffsetDateTime now = now();
        adminConstantMapper.updateGroup(
                groupId,
                valueOrDefault(trimToNull(str(safe.get("groupName"))), current.groupName()),
                valueOrDefault(normalizeUpper(str(safe.get("bizDomain"))), current.bizDomain()),
                valueOrDefault(trimToNull(str(safe.get("sceneCode"))), current.sceneCode()),
                normalizeConfigType(valueOrDefault(trimToNull(str(safe.get("configType"))), current.configType()), true),
                valueOrDefault(trimToNull(str(safe.get("controlType"))), current.controlType()),
                boolValue(safe.get("allowCustomItem"), current.allowCustomItem()),
                boolValue(safe.get("allowDelete"), current.allowDelete()),
                boolValue(safe.get("linkable"), current.linkable()),
                boolValue(safe.get("defaultLinked"), current.defaultLinked()),
                normalizeStatus(valueOrDefault(trimToNull(str(safe.get("status"))), current.status()), true),
                intValue(safe.get("sortOrder"), current.sortOrder()),
                valueOrDefault(trimToNull(str(safe.get("remark"))), current.remark()),
                operator,
                now
        );
        return groupMap(requireGroupById(groupId));
    }

    public Map<String, Object> deleteGroup(String groupId, String operator) {
        GroupRow current = requireGroupById(groupId);
        if (current.systemBuiltIn() || !current.allowDelete()) {
            throw new BizException("ADMIN_CONSTANT_GROUP_BUILT_IN_DELETE_FORBIDDEN", "系统内置或禁止删除的常量分组不能删除");
        }
        if (adminConstantMapper.countGroupItems(groupId) > 0 || adminConstantMapper.countGroupReferences(current.groupCode()) > 0) {
            throw new BizException("ADMIN_CONSTANT_GROUP_REFERENCED_DELETE_FORBIDDEN", "常量分组存在常量项或业务引用，不能删除");
        }
        adminConstantMapper.softDeleteGroup(groupId, operator, now());
        return Map.of("groupId", groupId, "deleted", true);
    }

    public PageResult<Map<String, Object>> items(
            String groupId,
            String groupCode,
            String keyword,
            String status,
            boolean includeDisabled,
            int page,
            int size
    ) {
        PageWindow window = window(page, size);
        String normalizedStatus = normalizeStatus(status, false);
        String normalizedGroupId = trimToNull(groupId);
        String normalizedGroupCode = trimToNull(groupCode);
        long total = adminConstantMapper.countItems(
                normalizedGroupId,
                normalizedGroupCode,
                trimToNull(keyword),
                normalizedStatus,
                includeDisabled
        );
        List<Map<String, Object>> rows = adminConstantMapper.findItems(
                normalizedGroupId,
                normalizedGroupCode,
                trimToNull(keyword),
                normalizedStatus,
                includeDisabled,
                window.limit(),
                window.offset()
        ).stream().map(this::itemMap).toList();
        return new PageResult<>(total, rows, window.page(), window.limit());
    }

    public Map<String, Object> createItem(Map<String, Object> request, String operator) {
        Map<String, Object> safe = safeMap(request);
        GroupRow group = requireGroup(safe);
        boolean systemBuiltIn = boolValue(safe.get("systemBuiltIn"), false);
        if (!group.allowCustomItem() && !systemBuiltIn) {
            throw new BizException("ADMIN_CONSTANT_ITEM_VALUE_CHANGE_FORBIDDEN", "该常量分组不允许新增自定义项");
        }
        String itemCode = requiredString(safe, "itemCode", "ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "itemCode 不能为空");
        if (adminConstantMapper.countItemCodeConflicts(group.groupId(), itemCode, null) > 0) {
            throw new BizException("ADMIN_CONSTANT_ITEM_CODE_DUPLICATED", "常量项编码已存在");
        }
        String itemId = "ACI" + compactUuid();
        boolean defaultFlag = boolValue(safe.get("defaultFlag"), false);
        OffsetDateTime now = now();
        if (defaultFlag) {
            adminConstantMapper.clearOtherDefaultItems(group.groupId(), itemId, operator, now);
        }
        adminConstantMapper.insertItem(
                itemId,
                group.groupId(),
                group.groupCode(),
                itemCode,
                requiredString(safe, "label", "ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "label 不能为空"),
                requiredString(safe, "value", "ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "value 不能为空"),
                jsonValue(safe.get("extra"), "{}"),
                defaultFlag,
                systemBuiltIn,
                normalizeStatus(str(safe.get("status")), true),
                intValue(safe.get("sortOrder"), 0),
                trimToNull(str(safe.get("remark"))),
                operator,
                now
        );
        return itemMap(requireItemById(itemId));
    }

    public Map<String, Object> updateItem(String itemId, Map<String, Object> request, String operator) {
        ItemRow current = requireItemById(itemId);
        Map<String, Object> safe = safeMap(request);
        String nextItemCode = valueOrDefault(trimToNull(str(safe.get("itemCode"))), current.itemCode());
        String nextValue = valueOrDefault(trimToNull(str(safe.get("value"))), current.value());
        long referenceCount = adminConstantMapper.countItemReferences(itemId);
        if (current.systemBuiltIn() && (!current.itemCode().equals(nextItemCode) || !current.value().equals(nextValue))) {
            throw new BizException("ADMIN_CONSTANT_ITEM_BUILT_IN_DELETE_FORBIDDEN", "系统内置常量项编码和值不能修改");
        }
        if (referenceCount > 0 && (!current.itemCode().equals(nextItemCode) || !current.value().equals(nextValue))) {
            throw new BizException("ADMIN_CONSTANT_ITEM_VALUE_CHANGE_FORBIDDEN", "常量项已被业务引用，编码和值不能修改");
        }
        if (adminConstantMapper.countItemCodeConflicts(current.groupId(), nextItemCode, itemId) > 0) {
            throw new BizException("ADMIN_CONSTANT_ITEM_CODE_DUPLICATED", "常量项编码已存在");
        }
        boolean defaultFlag = boolValue(safe.get("defaultFlag"), current.defaultFlag());
        OffsetDateTime now = now();
        if (defaultFlag) {
            adminConstantMapper.clearOtherDefaultItems(current.groupId(), itemId, operator, now);
        }
        adminConstantMapper.updateItem(
                itemId,
                nextItemCode,
                valueOrDefault(trimToNull(str(safe.get("label"))), current.label()),
                nextValue,
                jsonValue(safe.containsKey("extra") ? safe.get("extra") : parseJson(current.extra()), "{}"),
                defaultFlag,
                normalizeStatus(valueOrDefault(trimToNull(str(safe.get("status"))), current.status()), true),
                intValue(safe.get("sortOrder"), current.sortOrder()),
                valueOrDefault(trimToNull(str(safe.get("remark"))), current.remark()),
                operator,
                now
        );
        return itemMap(requireItemById(itemId));
    }

    public Map<String, Object> deleteItem(String itemId, String operator) {
        ItemRow current = requireItemById(itemId);
        if (current.systemBuiltIn()) {
            throw new BizException("ADMIN_CONSTANT_ITEM_BUILT_IN_DELETE_FORBIDDEN", "系统内置常量项不能删除");
        }
        if (adminConstantMapper.countItemReferences(itemId) > 0) {
            throw new BizException("ADMIN_CONSTANT_ITEM_REFERENCED_DELETE_FORBIDDEN", "常量项已被业务引用，不能删除");
        }
        adminConstantMapper.softDeleteItem(itemId, operator, now());
        return Map.of("itemId", itemId, "deleted", true);
    }

    public Map<String, Object> resolve(String groupCode, String groupCodes, String sceneCode, boolean includeDisabled) {
        List<GroupRow> groups = resolveGroups(groupCode, groupCodes, sceneCode, includeDisabled);
        Map<String, Object> data = new LinkedHashMap<>();
        List<Map<String, Object>> groupRows = new ArrayList<>();
        Map<String, Object> groupMap = new LinkedHashMap<>();
        for (GroupRow group : groups) {
            if (!includeDisabled && !"ENABLED".equals(group.status())) {
                continue;
            }
            List<Map<String, Object>> items = adminConstantMapper.findItemsByGroupCode(group.groupCode(), includeDisabled)
                    .stream()
                    .map(this::itemMap)
                    .toList();
            Map<String, Object> row = groupMap(group);
            row.put("items", items);
            groupRows.add(row);
            groupMap.put(group.groupCode(), items);
            if (groups.size() == 1) {
                data.put("items", items);
            }
        }
        data.put("groups", groupRows);
        data.put("groupMap", groupMap);
        data.put("resolvedAt", formatTime(now()));
        return data;
    }

    public Map<String, Object> resolveReferences(Map<String, Object> request) {
        List<Map<String, Object>> references = references(request);
        List<Map<String, Object>> resolved = new ArrayList<>();
        for (Map<String, Object> reference : references) {
            resolved.add(resolveReference(reference));
        }
        return Map.of("references", resolved, "resolvedAt", formatTime(now()));
    }

    public PageResult<Map<String, Object>> itemReferences(String itemId) {
        ItemRow item = requireItemById(itemId);
        List<Map<String, Object>> rows = adminConstantMapper.findReferencesByItemId(itemId)
                .stream()
                .map(this::referenceMap)
                .toList();
        Map<String, Object> itemPayload = itemMap(item);
        return new PageResult<>(rows.size(), rows.stream().peek(row -> row.put("item", itemPayload)).toList());
    }

    private List<GroupRow> resolveGroups(String groupCode, String groupCodes, String sceneCode, boolean includeDisabled) {
        Set<String> codes = new LinkedHashSet<>();
        collectCodes(codes, groupCode);
        collectCodes(codes, groupCodes);
        if (!codes.isEmpty()) {
            List<GroupRow> rows = new ArrayList<>();
            for (String code : codes) {
                GroupRow row = adminConstantMapper.findGroupByCode(code);
                if (row != null && (includeDisabled || "ENABLED".equals(row.status()))) {
                    rows.add(row);
                }
            }
            return rows;
        }
        String normalizedSceneCode = trimToNull(sceneCode);
        if (normalizedSceneCode == null) {
            throw new BizException("ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "groupCode/groupCodes/sceneCode 至少传一个");
        }
        return adminConstantMapper.findGroups(
                null,
                null,
                normalizedSceneCode,
                null,
                includeDisabled ? null : "ENABLED",
                500,
                0
        );
    }

    private Map<String, Object> resolveReference(Map<String, Object> reference) {
        boolean linked = boolValue(reference.get("linked"), true);
        String groupCode = trimToNull(str(reference.get("groupCode")));
        String itemId = trimToNull(str(reference.get("itemId")));
        String itemCode = trimToNull(str(reference.get("itemCode")));
        ItemRow current = null;
        if (itemId != null) {
            current = adminConstantMapper.findItemById(itemId);
        }
        if (current == null && groupCode != null && itemCode != null) {
            current = adminConstantMapper.findItemByGroupCodeAndItemCode(groupCode, itemCode);
        }
        Map<String, Object> row = new LinkedHashMap<>(reference);
        if (linked && current != null) {
            row.put("itemId", current.itemId());
            row.put("groupCode", current.groupCode());
            row.put("itemCode", current.itemCode());
            row.put("label", current.label());
            row.put("value", current.value());
            row.put("extra", parseJson(current.extra()));
            row.put("status", current.status());
            row.put("statusCode", current.status());
            row.put("statusDisplay", AdminDisplayLabels.commonStatus(current.status()));
            row.put("resolvedFrom", "current");
            return row;
        }
        row.put("label", valueOrDefault(trimToNull(str(reference.get("labelSnapshot"))), trimToNull(str(reference.get("label")))));
        row.put("value", valueOrDefault(trimToNull(str(reference.get("valueSnapshot"))), trimToNull(str(reference.get("value")))));
        String status = current == null ? "MISSING" : current.status();
        row.put("status", status);
        row.put("statusCode", status);
        row.put("statusDisplay", AdminDisplayLabels.commonStatus(status));
        row.put("resolvedFrom", "snapshot");
        return row;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> references(Map<String, Object> request) {
        Object raw = safeMap(request).get("references");
        if (raw instanceof List<?> list) {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    rows.add((Map<String, Object>) map);
                }
            }
            return rows;
        }
        if (raw instanceof String text && StringUtils.hasText(text)) {
            try {
                return objectMapper.readValue(text, OBJECT_MAP_LIST_TYPE);
            } catch (JacksonException ex) {
                throw new BizException("ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "references 不是合法 JSON");
            }
        }
        throw new BizException("ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "references 不能为空");
    }

    private GroupRow requireGroup(Map<String, Object> request) {
        String groupId = trimToNull(str(request.get("groupId")));
        if (groupId != null) {
            return requireGroupById(groupId);
        }
        String groupCode = trimToNull(str(request.get("groupCode")));
        if (groupCode != null) {
            GroupRow group = adminConstantMapper.findGroupByCode(groupCode);
            if (group != null) {
                return group;
            }
        }
        throw new BizException("ADMIN_CONSTANT_GROUP_NOT_FOUND", "常量分组不存在");
    }

    private GroupRow requireGroupById(String groupId) {
        GroupRow row = adminConstantMapper.findGroupById(groupId);
        if (row == null) {
            throw new BizException("ADMIN_CONSTANT_GROUP_NOT_FOUND", "常量分组不存在");
        }
        return row;
    }

    private ItemRow requireItemById(String itemId) {
        ItemRow row = adminConstantMapper.findItemById(itemId);
        if (row == null) {
            throw new BizException("ADMIN_CONSTANT_ITEM_NOT_FOUND", "常量项不存在");
        }
        return row;
    }

    private Map<String, Object> groupMap(GroupRow row) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("groupId", row.groupId());
        data.put("groupCode", row.groupCode());
        data.put("groupName", row.groupName());
        data.put("bizDomain", row.bizDomain());
        data.put("sceneCode", row.sceneCode());
        data.put("configType", row.configType());
        data.put("controlType", row.controlType());
        AdminDisplayLabels.addDisplayFields(data, "configType", "controlType");
        data.put("allowCustomItem", row.allowCustomItem());
        data.put("allowDelete", row.allowDelete());
        data.put("linkable", row.linkable());
        data.put("defaultLinked", row.defaultLinked());
        data.put("systemBuiltIn", row.systemBuiltIn());
        data.put("status", row.status());
        data.put("statusCode", row.status());
        data.put("statusDisplay", AdminDisplayLabels.commonStatus(row.status()));
        data.put("sortOrder", row.sortOrder());
        data.put("remark", row.remark());
        data.put("itemCount", row.itemCount());
        data.put("referenceCount", row.referenceCount());
        data.put("operatorName", row.operatorName());
        data.put("createdAt", formatTime(row.createdAt()));
        data.put("updatedAt", formatTime(row.updatedAt()));
        return data;
    }

    private Map<String, Object> itemMap(ItemRow row) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("itemId", row.itemId());
        data.put("groupId", row.groupId());
        data.put("groupCode", row.groupCode());
        data.put("itemCode", row.itemCode());
        data.put("label", row.label());
        data.put("value", row.value());
        data.put("extra", parseJson(row.extra()));
        data.put("defaultFlag", row.defaultFlag());
        data.put("systemBuiltIn", row.systemBuiltIn());
        data.put("status", row.status());
        data.put("statusCode", row.status());
        data.put("statusDisplay", AdminDisplayLabels.commonStatus(row.status()));
        data.put("sortOrder", row.sortOrder());
        data.put("remark", row.remark());
        data.put("referenceCount", row.referenceCount());
        data.put("operatorName", row.operatorName());
        data.put("createdAt", formatTime(row.createdAt()));
        data.put("updatedAt", formatTime(row.updatedAt()));
        return data;
    }

    private Map<String, Object> referenceMap(ReferenceRow row) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("referenceId", row.referenceId());
        data.put("sourceType", row.sourceType());
        AdminDisplayLabels.addDisplayFields(data, "sourceType");
        data.put("sourceId", row.sourceId());
        data.put("sourceName", row.sourceName());
        data.put("groupCode", row.groupCode());
        data.put("itemId", row.itemId());
        data.put("itemCode", row.itemCode());
        data.put("labelSnapshot", row.labelSnapshot());
        data.put("valueSnapshot", row.valueSnapshot());
        data.put("linked", row.linked());
        data.put("createdAt", formatTime(row.createdAt()));
        data.put("updatedAt", formatTime(row.updatedAt()));
        return data;
    }

    private Object parseJson(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, OBJECT_MAP_TYPE);
        } catch (JacksonException ex) {
            return json;
        }
    }

    private String jsonValue(Object value, String defaultJson) {
        if (value == null) {
            return defaultJson;
        }
        if (value instanceof String text) {
            return StringUtils.hasText(text) ? text : defaultJson;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new BizException("ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "extra 不是合法 JSON");
        }
    }

    private void collectCodes(Set<String> codes, String raw) {
        String value = trimToNull(raw);
        if (value == null) {
            return;
        }
        for (String code : value.split(",")) {
            String trimmed = trimToNull(code);
            if (trimmed != null) {
                codes.add(trimmed);
            }
        }
    }

    private String normalizeConfigType(String value, boolean defaultWhenBlank) {
        String normalized = normalizeUpper(value);
        if (normalized == null && defaultWhenBlank) {
            normalized = "OPTION_LIST";
        }
        if (normalized != null && !CONFIG_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "configType 不合法");
        }
        return normalized;
    }

    private String normalizeStatus(String value, boolean defaultWhenBlank) {
        String normalized = normalizeUpper(value);
        if (normalized == null && defaultWhenBlank) {
            normalized = "ENABLED";
        }
        if (normalized != null && !STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED", "status 不合法");
        }
        return normalized;
    }

    private String requiredString(Map<String, Object> request, String key, String code, String message) {
        String value = trimToNull(str(request.get(key)));
        if (value == null) {
            throw new BizException(code, message);
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> safeMap(Map<String, Object> request) {
        return request == null ? Map.of() : (Map<String, Object>) request;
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

    private String compactUuid() {
        return UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    }

    private String normalizeUpper(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String valueOrDefault(String value, String fallback) {
        return value == null ? fallback : value;
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean boolValue(Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }

    private int intValue(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = trimToNull(str(value));
        if (text == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private record PageWindow(int page, int limit, int offset) {
    }
}
