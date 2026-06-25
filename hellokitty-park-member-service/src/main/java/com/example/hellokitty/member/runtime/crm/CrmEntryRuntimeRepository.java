package com.example.hellokitty.member.runtime.crm;

import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.redis.CrmRedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * CRM 后台配置仓库，查询顺序固定为 Redis -> PostgreSQL。
 */
@Repository
public class CrmEntryRuntimeRepository {

    private static final Logger log = LoggerFactory.getLogger(CrmEntryRuntimeRepository.class);

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private static final TypeReference<List<CrmMemberLevelRuleView>> LEVEL_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<CrmMemberBenefitView>> BENEFIT_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<CrmEntryConfigItemView>> ENTRY_CONFIG_LIST_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public CrmEntryRuntimeRepository(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public List<CrmMemberLevelRuleView> findLevels(boolean activeOnly) {
        String redisKey = activeOnly ? CrmRedisKeys.levelActiveList() : CrmRedisKeys.levelAllList();
        Optional<List<CrmMemberLevelRuleView>> cached = readList(redisKey, LEVEL_LIST_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        String sql = """
                SELECT level_code, level_name, level_no, growth_threshold, badge_color, icon_url,
                       sort_order, status, description, created_at, updated_at
                  FROM crm_member_level_rule
                 WHERE deleted = FALSE
                """;
        if (activeOnly) {
            sql += " AND status = 'ENABLED'";
        }
        sql += " ORDER BY level_no ASC";
        List<CrmMemberLevelRuleView> levels = jdbcTemplate.query(sql, this::mapLevel);
        writeList(redisKey, levels);
        return levels;
    }

    public Optional<CrmMemberLevelRuleView> findLevel(String levelCode) {
        String normalizedLevelCode = normalizeCode(levelCode, "levelCode");
        String redisKey = CrmRedisKeys.levelItem(normalizedLevelCode);
        Optional<CrmMemberLevelRuleView> cached = readOne(redisKey, CrmMemberLevelRuleView.class);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<CrmMemberLevelRuleView> loaded = loadLevel(normalizedLevelCode);
        loaded.ifPresent(level -> writeOne(redisKey, level));
        return loaded;
    }

    public CrmMemberLevelRuleView upsertLevel(
            String levelCode,
            String levelName,
            Integer levelNo,
            Long growthThreshold,
            String badgeColor,
            String iconUrl,
            Integer sortOrder,
            String status,
            String description,
            String updatedBy
    ) {
        String normalizedLevelCode = normalizeCode(levelCode, "levelCode");
        int finalLevelNo = levelNo == null ? 1 : levelNo;
        long finalGrowthThreshold = growthThreshold == null ? 0L : growthThreshold;
        int finalSortOrder = sortOrder == null ? 0 : sortOrder;
        String finalStatus = normalizeStatus(status);
        OffsetDateTime now = OffsetDateTime.now();
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_level_rule (
                            level_code, level_name, level_no, growth_threshold, badge_color, icon_url,
                            sort_order, status, description, created_by, updated_by, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0)
                        ON CONFLICT (level_code) DO UPDATE SET
                            level_name = EXCLUDED.level_name,
                            level_no = EXCLUDED.level_no,
                            growth_threshold = EXCLUDED.growth_threshold,
                            badge_color = EXCLUDED.badge_color,
                            icon_url = EXCLUDED.icon_url,
                            sort_order = EXCLUDED.sort_order,
                            status = EXCLUDED.status,
                            description = EXCLUDED.description,
                            updated_by = EXCLUDED.updated_by,
                            updated_at = EXCLUDED.updated_at,
                            deleted = FALSE,
                            version = crm_member_level_rule.version + 1
                        """,
                normalizedLevelCode,
                levelName,
                finalLevelNo,
                finalGrowthThreshold,
                badgeColor,
                iconUrl,
                finalSortOrder,
                finalStatus,
                description,
                updatedBy,
                updatedBy,
                now,
                now
        );
        evictLevels(normalizedLevelCode);
        return loadLevel(normalizedLevelCode)
                .orElseThrow(() -> new IllegalStateException("保存 CRM 会员等级后无法读取"));
    }

    public void deleteLevel(String levelCode) {
        String normalizedLevelCode = normalizeCode(levelCode, "levelCode");
        int affected = jdbcTemplate.update(
                """
                        UPDATE crm_member_level_rule
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE level_code = ?
                           AND deleted = FALSE
                        """,
                normalizedLevelCode
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_CRM_LEVEL_NOT_FOUND", "CRM 会员等级不存在");
        }
        evictLevels(normalizedLevelCode);
    }

    public List<CrmMemberBenefitView> findBenefits(String levelCode, boolean activeOnly) {
        String normalizedLevelCode = normalizeCode(levelCode, "levelCode");
        String redisKey = activeOnly
                ? CrmRedisKeys.benefitActiveList(normalizedLevelCode)
                : CrmRedisKeys.benefitAllList(normalizedLevelCode);
        Optional<List<CrmMemberBenefitView>> cached = readList(redisKey, BENEFIT_LIST_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        String sql = """
                SELECT benefit_no, level_code, benefit_type, benefit_title, benefit_summary, icon_url,
                       highlight_text, sort_order, status, start_at, end_at, description, created_at, updated_at
                  FROM crm_member_benefit
                 WHERE level_code = ?
                   AND deleted = FALSE
                """;
        if (activeOnly) {
            sql += """
                   AND status = 'ENABLED'
                   AND (start_at IS NULL OR start_at <= CURRENT_TIMESTAMP)
                   AND (end_at IS NULL OR end_at > CURRENT_TIMESTAMP)
                """;
        }
        sql += " ORDER BY sort_order DESC, id DESC";
        List<CrmMemberBenefitView> benefits = jdbcTemplate.query(sql, this::mapBenefit, normalizedLevelCode);
        writeList(redisKey, benefits);
        return benefits;
    }

    public Optional<CrmMemberBenefitView> findBenefit(String benefitNo) {
        String normalizedBenefitNo = normalizeCode(benefitNo, "benefitNo");
        String redisKey = CrmRedisKeys.benefitItem(normalizedBenefitNo);
        Optional<CrmMemberBenefitView> cached = readOne(redisKey, CrmMemberBenefitView.class);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<CrmMemberBenefitView> loaded = loadBenefit(normalizedBenefitNo);
        loaded.ifPresent(benefit -> writeOne(redisKey, benefit));
        return loaded;
    }

    public CrmMemberBenefitView upsertBenefit(
            String benefitNo,
            String levelCode,
            String benefitType,
            String benefitTitle,
            String benefitSummary,
            String iconUrl,
            String highlightText,
            Integer sortOrder,
            String status,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String description,
            String updatedBy
    ) {
        String normalizedBenefitNo = normalizeCode(benefitNo, "benefitNo");
        String normalizedLevelCode = normalizeCode(levelCode, "levelCode");
        String normalizedBenefitType = normalizeCode(benefitType, "benefitType");
        int finalSortOrder = sortOrder == null ? 0 : sortOrder;
        String finalStatus = normalizeStatus(status);
        OffsetDateTime now = OffsetDateTime.now();
        Optional<CrmMemberBenefitView> existing = loadBenefit(normalizedBenefitNo);
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_benefit (
                            benefit_no, level_code, benefit_type, benefit_title, benefit_summary, icon_url,
                            highlight_text, sort_order, status, start_at, end_at, description,
                            created_by, updated_by, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0)
                        ON CONFLICT (benefit_no) DO UPDATE SET
                            level_code = EXCLUDED.level_code,
                            benefit_type = EXCLUDED.benefit_type,
                            benefit_title = EXCLUDED.benefit_title,
                            benefit_summary = EXCLUDED.benefit_summary,
                            icon_url = EXCLUDED.icon_url,
                            highlight_text = EXCLUDED.highlight_text,
                            sort_order = EXCLUDED.sort_order,
                            status = EXCLUDED.status,
                            start_at = EXCLUDED.start_at,
                            end_at = EXCLUDED.end_at,
                            description = EXCLUDED.description,
                            updated_by = EXCLUDED.updated_by,
                            updated_at = EXCLUDED.updated_at,
                            deleted = FALSE,
                            version = crm_member_benefit.version + 1
                        """,
                normalizedBenefitNo,
                normalizedLevelCode,
                normalizedBenefitType,
                benefitTitle,
                benefitSummary,
                iconUrl,
                highlightText,
                finalSortOrder,
                finalStatus,
                startAt,
                endAt,
                description,
                updatedBy,
                updatedBy,
                now,
                now
        );
        evictBenefits(normalizedLevelCode, normalizedBenefitNo);
        existing
                .filter(benefit -> !benefit.levelCode().equals(normalizedLevelCode))
                .ifPresent(benefit -> evictBenefits(benefit.levelCode(), normalizedBenefitNo));
        return loadBenefit(normalizedBenefitNo)
                .orElseThrow(() -> new IllegalStateException("保存 CRM 会员权益后无法读取"));
    }

    public void deleteBenefit(String benefitNo) {
        String normalizedBenefitNo = normalizeCode(benefitNo, "benefitNo");
        CrmMemberBenefitView current = loadBenefit(normalizedBenefitNo)
                .orElseThrow(() -> new BizException("ADMIN_CRM_BENEFIT_NOT_FOUND", "CRM 会员权益不存在"));
        jdbcTemplate.update(
                """
                        UPDATE crm_member_benefit
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE benefit_no = ?
                           AND deleted = FALSE
                        """,
                normalizedBenefitNo
        );
        evictBenefits(current.levelCode(), normalizedBenefitNo);
    }

    public List<CrmEntryConfigItemView> findEntryConfigItems(String itemType, boolean activeOnly) {
        String normalizedItemType = normalizeCode(itemType, "itemType");
        String redisKey = activeOnly
                ? CrmRedisKeys.entryConfigActiveList(normalizedItemType)
                : CrmRedisKeys.entryConfigAllList(normalizedItemType);
        Optional<List<CrmEntryConfigItemView>> cached = readList(redisKey, ENTRY_CONFIG_LIST_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        String sql = """
                SELECT item_no, item_type, item_name, subtitle, image_url, link_type, link_target,
                       price_cent, original_price_cent, points_cost, stock_total, stock_available,
                       badge_text, tag_text, sort_order, status, start_at, end_at, extra_payload,
                       description, created_at, updated_at
                  FROM crm_entry_config_item
                 WHERE item_type = ?
                   AND deleted = FALSE
                """;
        if (activeOnly) {
            sql += """
                   AND status = 'ENABLED'
                   AND (start_at IS NULL OR start_at <= CURRENT_TIMESTAMP)
                   AND (end_at IS NULL OR end_at > CURRENT_TIMESTAMP)
                """;
        }
        sql += " ORDER BY sort_order DESC, id DESC";
        List<CrmEntryConfigItemView> items = jdbcTemplate.query(sql, this::mapEntryConfigItem, normalizedItemType);
        writeList(redisKey, items);
        return items;
    }

    public Optional<CrmEntryConfigItemView> findEntryConfigItem(String itemNo) {
        String normalizedItemNo = normalizeCode(itemNo, "itemNo");
        String redisKey = CrmRedisKeys.entryConfigItem(normalizedItemNo);
        Optional<CrmEntryConfigItemView> cached = readOne(redisKey, CrmEntryConfigItemView.class);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<CrmEntryConfigItemView> loaded = loadEntryConfigItem(normalizedItemNo);
        loaded.ifPresent(item -> writeOne(redisKey, item));
        return loaded;
    }

    public CrmEntryConfigItemView upsertEntryConfigItem(
            String itemNo,
            String itemType,
            String itemName,
            String subtitle,
            String imageUrl,
            String linkType,
            String linkTarget,
            Long priceCent,
            Long originalPriceCent,
            Integer pointsCost,
            Integer stockTotal,
            Integer stockAvailable,
            String badgeText,
            String tagText,
            Integer sortOrder,
            String status,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String extraPayload,
            String description,
            String updatedBy
    ) {
        String normalizedItemNo = normalizeCode(itemNo, "itemNo");
        String normalizedItemType = normalizeCode(itemType, "itemType");
        String finalLinkType = StringUtils.hasText(linkType) ? linkType.trim().toUpperCase() : "PAGE";
        int finalSortOrder = sortOrder == null ? 0 : sortOrder;
        String finalStatus = normalizeStatus(status);
        Integer finalStockAvailable = stockAvailable == null ? stockTotal : stockAvailable;
        OffsetDateTime now = OffsetDateTime.now();
        Optional<CrmEntryConfigItemView> existing = loadEntryConfigItem(normalizedItemNo);
        jdbcTemplate.update(
                """
                        INSERT INTO crm_entry_config_item (
                            item_no, item_type, item_name, subtitle, image_url, link_type, link_target,
                            price_cent, original_price_cent, points_cost, stock_total, stock_available,
                            badge_text, tag_text, sort_order, status, start_at, end_at, extra_payload,
                            description, created_by, updated_by, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0)
                        ON CONFLICT (item_no) DO UPDATE SET
                            item_type = EXCLUDED.item_type,
                            item_name = EXCLUDED.item_name,
                            subtitle = EXCLUDED.subtitle,
                            image_url = EXCLUDED.image_url,
                            link_type = EXCLUDED.link_type,
                            link_target = EXCLUDED.link_target,
                            price_cent = EXCLUDED.price_cent,
                            original_price_cent = EXCLUDED.original_price_cent,
                            points_cost = EXCLUDED.points_cost,
                            stock_total = EXCLUDED.stock_total,
                            stock_available = EXCLUDED.stock_available,
                            badge_text = EXCLUDED.badge_text,
                            tag_text = EXCLUDED.tag_text,
                            sort_order = EXCLUDED.sort_order,
                            status = EXCLUDED.status,
                            start_at = EXCLUDED.start_at,
                            end_at = EXCLUDED.end_at,
                            extra_payload = EXCLUDED.extra_payload,
                            description = EXCLUDED.description,
                            updated_by = EXCLUDED.updated_by,
                            updated_at = EXCLUDED.updated_at,
                            deleted = FALSE,
                            version = crm_entry_config_item.version + 1
                        """,
                normalizedItemNo,
                normalizedItemType,
                itemName,
                subtitle,
                imageUrl,
                finalLinkType,
                linkTarget,
                priceCent,
                originalPriceCent,
                pointsCost,
                stockTotal,
                finalStockAvailable,
                badgeText,
                tagText,
                finalSortOrder,
                finalStatus,
                startAt,
                endAt,
                extraPayload,
                description,
                updatedBy,
                updatedBy,
                now,
                now
        );
        evictEntryConfig(normalizedItemType, normalizedItemNo);
        existing
                .filter(item -> !item.itemType().equals(normalizedItemType))
                .ifPresent(item -> evictEntryConfig(item.itemType(), normalizedItemNo));
        return loadEntryConfigItem(normalizedItemNo)
                .orElseThrow(() -> new IllegalStateException("保存 CRM 会员功能入口配置后无法读取"));
    }

    public void deleteEntryConfigItem(String itemNo) {
        String normalizedItemNo = normalizeCode(itemNo, "itemNo");
        CrmEntryConfigItemView current = loadEntryConfigItem(normalizedItemNo)
                .orElseThrow(() -> new BizException("ADMIN_CRM_ENTRY_ITEM_NOT_FOUND", "CRM 会员功能入口配置不存在"));
        int affected = jdbcTemplate.update(
                """
                        UPDATE crm_entry_config_item
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE item_no = ?
                           AND deleted = FALSE
                        """,
                normalizedItemNo
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_CRM_ENTRY_ITEM_NOT_FOUND", "CRM 会员功能入口配置不存在");
        }
        evictEntryConfig(current.itemType(), normalizedItemNo);
    }

    private Optional<CrmMemberLevelRuleView> loadLevel(String levelCode) {
        try {
            CrmMemberLevelRuleView level = jdbcTemplate.queryForObject(
                    """
                            SELECT level_code, level_name, level_no, growth_threshold, badge_color, icon_url,
                                   sort_order, status, description, created_at, updated_at
                              FROM crm_member_level_rule
                             WHERE level_code = ?
                               AND deleted = FALSE
                            """,
                    this::mapLevel,
                    levelCode
            );
            return Optional.ofNullable(level);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private Optional<CrmEntryConfigItemView> loadEntryConfigItem(String itemNo) {
        try {
            CrmEntryConfigItemView item = jdbcTemplate.queryForObject(
                    """
                            SELECT item_no, item_type, item_name, subtitle, image_url, link_type, link_target,
                                   price_cent, original_price_cent, points_cost, stock_total, stock_available,
                                   badge_text, tag_text, sort_order, status, start_at, end_at, extra_payload,
                                   description, created_at, updated_at
                              FROM crm_entry_config_item
                             WHERE item_no = ?
                               AND deleted = FALSE
                            """,
                    this::mapEntryConfigItem,
                    itemNo
            );
            return Optional.ofNullable(item);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private Optional<CrmMemberBenefitView> loadBenefit(String benefitNo) {
        try {
            CrmMemberBenefitView benefit = jdbcTemplate.queryForObject(
                    """
                            SELECT benefit_no, level_code, benefit_type, benefit_title, benefit_summary, icon_url,
                                   highlight_text, sort_order, status, start_at, end_at, description, created_at, updated_at
                              FROM crm_member_benefit
                             WHERE benefit_no = ?
                               AND deleted = FALSE
                            """,
                    this::mapBenefit,
                    benefitNo
            );
            return Optional.ofNullable(benefit);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private CrmMemberLevelRuleView mapLevel(ResultSet rs, int rowNum) throws SQLException {
        return new CrmMemberLevelRuleView(
                rs.getString("level_code"),
                rs.getString("level_name"),
                rs.getInt("level_no"),
                rs.getLong("growth_threshold"),
                rs.getString("badge_color"),
                rs.getString("icon_url"),
                rs.getInt("sort_order"),
                rs.getString("status"),
                rs.getString("description"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private CrmMemberBenefitView mapBenefit(ResultSet rs, int rowNum) throws SQLException {
        return new CrmMemberBenefitView(
                rs.getString("benefit_no"),
                rs.getString("level_code"),
                rs.getString("benefit_type"),
                rs.getString("benefit_title"),
                rs.getString("benefit_summary"),
                rs.getString("icon_url"),
                rs.getString("highlight_text"),
                rs.getInt("sort_order"),
                rs.getString("status"),
                rs.getObject("start_at", OffsetDateTime.class),
                rs.getObject("end_at", OffsetDateTime.class),
                rs.getString("description"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private CrmEntryConfigItemView mapEntryConfigItem(ResultSet rs, int rowNum) throws SQLException {
        String extraPayloadText = rs.getString("extra_payload");
        Map<String, Object> extraPayload = readExtraPayload(extraPayloadText);
        String couponTemplateId = firstText(
                stringValue(extraPayload.get("couponTemplateId")),
                stringValue(extraPayload.get("exchangeCouponTemplateId"))
        );
        String templateNo = firstText(
                stringValue(extraPayload.get("templateNo")),
                couponTemplateId
        );
        String exchangeCode = firstText(stringValue(extraPayload.get("exchangeCode")));
        Integer couponQuantity = positiveInteger(firstNonNull(
                extraPayload.get("couponQuantity"),
                extraPayload.get("exchangeCouponQuantity")
        ));
        return new CrmEntryConfigItemView(
                rs.getString("item_no"),
                rs.getString("item_type"),
                rs.getString("item_name"),
                rs.getString("subtitle"),
                rs.getString("image_url"),
                rs.getString("link_type"),
                rs.getString("link_target"),
                nullableLong(rs, "price_cent"),
                nullableLong(rs, "original_price_cent"),
                nullableInteger(rs, "points_cost"),
                nullableInteger(rs, "stock_total"),
                nullableInteger(rs, "stock_available"),
                rs.getString("badge_text"),
                rs.getString("tag_text"),
                rs.getInt("sort_order"),
                rs.getString("status"),
                rs.getObject("start_at", OffsetDateTime.class),
                rs.getObject("end_at", OffsetDateTime.class),
                extraPayloadText,
                templateNo,
                couponTemplateId,
                exchangeCode,
                couponQuantity,
                rs.getString("description"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private Map<String, Object> readExtraPayload(String payload) {
        if (!StringUtils.hasText(payload)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(payload, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (JacksonException exception) {
            log.warn("解析 CRM 入口 extraPayload 失败 message={}", exception.getMessage());
            return Map.of();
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

    private Integer positiveInteger(Object value) {
        if (value == null) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(String.valueOf(value));
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String stringValue(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private Integer nullableInteger(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private <T> Optional<T> readOne(String redisKey, Class<T> type) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, type));
        } catch (Exception ex) {
            log.warn("读取 CRM 配置缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private <T> Optional<List<T>> readList(String redisKey, TypeReference<List<T>> type) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, type));
        } catch (Exception ex) {
            log.warn("读取 CRM 配置列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private void writeOne(String redisKey, Object value) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(value), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入 CRM 配置缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void writeList(String redisKey, Object value) {
        writeOne(redisKey, value);
    }

    private void evictLevels(String levelCode) {
        redisTemplate.delete(CrmRedisKeys.levelItem(levelCode));
        redisTemplate.delete(CrmRedisKeys.levelActiveList());
        redisTemplate.delete(CrmRedisKeys.levelAllList());
    }

    private void evictBenefits(String levelCode, String benefitNo) {
        redisTemplate.delete(CrmRedisKeys.benefitItem(benefitNo));
        redisTemplate.delete(CrmRedisKeys.benefitActiveList(levelCode));
        redisTemplate.delete(CrmRedisKeys.benefitAllList(levelCode));
    }

    private void evictEntryConfig(String itemType, String itemNo) {
        redisTemplate.delete(CrmRedisKeys.entryConfigItem(itemNo));
        redisTemplate.delete(CrmRedisKeys.entryConfigActiveList(itemType));
        redisTemplate.delete(CrmRedisKeys.entryConfigAllList(itemType));
    }

    private String normalizeCode(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_CRM_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim().toUpperCase();
    }

    private String normalizeStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return "ENABLED";
        }
        return value.trim().toUpperCase();
    }
}
