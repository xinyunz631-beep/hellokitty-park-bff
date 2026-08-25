package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.repository.model.PurchaseMenuItemRecord;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import com.example.hellokitty.common.redis.PurchaseRedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 控制台购票列表配置仓库，查询顺序固定为 Redis -> 数据库。
 */
@Repository
public class PurchaseMenuConfigRepository {

    private static final Logger log = LoggerFactory.getLogger(PurchaseMenuConfigRepository.class);

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private static final TypeReference<List<PurchaseMenuItemView>> LIST_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public PurchaseMenuConfigRepository(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public List<PurchaseMenuItemView> findAll(String sceneType) {
        String normalizedSceneType = normalizeSceneType(sceneType);
        String redisKey = PurchaseRedisKeys.menuAllList(normalizedSceneType);
        Optional<List<PurchaseMenuItemView>> cached = readList(redisKey);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<PurchaseMenuItemView> menus = loadAllFromDb(normalizedSceneType);
        writeList(redisKey, menus);
        return menus;
    }

    public Optional<PurchaseMenuItemView> findByMenuNo(String menuNo) {
        String normalizedMenuNo = normalizeMenuNo(menuNo);
        String redisKey = PurchaseRedisKeys.menuConfigItem(normalizedMenuNo);
        Optional<PurchaseMenuItemView> cached = readOne(redisKey);
        if (cached.isPresent()) {
            return cached;
        }
        Optional<PurchaseMenuItemView> loaded = loadByMenuNoFromDb(normalizedMenuNo);
        loaded.ifPresent(view -> writeOne(redisKey, view));
        return loaded;
    }

    public PurchaseMenuItemView upsert(
            String menuNo,
            String sceneType,
            String menuName,
            String subtitle,
            String imageUrl,
            String linkType,
            String linkTarget,
            Long priceCent,
            Long originalPriceCent,
            String badgeText,
            Integer sortOrder,
            String status,
            Boolean holidayAvailable,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String description,
            String updatedBy
    ) {
        String normalizedMenuNo = normalizeMenuNo(menuNo);
        String normalizedSceneType = normalizeSceneType(sceneType);
        String finalStatus = normalizeStatus(status);
        long finalPriceCent = priceCent == null ? 0L : priceCent;
        int finalSortOrder = sortOrder == null ? 0 : sortOrder;
        boolean finalHolidayAvailable = holidayAvailable == null || holidayAvailable;
        OffsetDateTime now = OffsetDateTime.now();
        int affected = jdbcTemplate.update(
                """
                        INSERT INTO menu_purchase_item (
                            menu_no, scene_type, menu_name, subtitle, image_url, link_type, link_target,
                            price_cent, original_price_cent, badge_text, sort_order, status, holiday_available,
                            start_at, end_at, description, created_by, updated_by, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0)
                        ON CONFLICT (menu_no) DO UPDATE SET
                            scene_type = EXCLUDED.scene_type,
                            menu_name = EXCLUDED.menu_name,
                            subtitle = EXCLUDED.subtitle,
                            image_url = EXCLUDED.image_url,
                            link_type = EXCLUDED.link_type,
                            link_target = EXCLUDED.link_target,
                            price_cent = EXCLUDED.price_cent,
                            original_price_cent = EXCLUDED.original_price_cent,
                            badge_text = EXCLUDED.badge_text,
                            sort_order = EXCLUDED.sort_order,
                            status = EXCLUDED.status,
                            holiday_available = EXCLUDED.holiday_available,
                            start_at = EXCLUDED.start_at,
                            end_at = EXCLUDED.end_at,
                            description = EXCLUDED.description,
                            updated_by = EXCLUDED.updated_by,
                            updated_at = EXCLUDED.updated_at,
                            deleted = FALSE,
                            version = menu_purchase_item.version + 1
                        """,
                normalizedMenuNo,
                normalizedSceneType,
                menuName,
                subtitle,
                imageUrl,
                linkType,
                linkTarget,
                finalPriceCent,
                originalPriceCent,
                badgeText,
                finalSortOrder,
                finalStatus,
                finalHolidayAvailable,
                startAt,
                endAt,
                description,
                updatedBy,
                updatedBy,
                now,
                now
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存购票列表配置失败");
        }
        evict(normalizedSceneType, normalizedMenuNo);
        return loadByMenuNoFromDb(normalizedMenuNo)
                .orElseThrow(() -> new IllegalStateException("保存购票列表配置后无法读取"));
    }

    public void delete(String menuNo) {
        String normalizedMenuNo = normalizeMenuNo(menuNo);
        PurchaseMenuItemView current = loadByMenuNoFromDb(normalizedMenuNo)
                .orElseThrow(() -> new BizException("ADMIN_PURCHASE_MENU_NOT_FOUND", "购票列表配置不存在"));
        int affected = jdbcTemplate.update(
                """
                        UPDATE menu_purchase_item
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = ?,
                               version = version + 1
                         WHERE menu_no = ?
                           AND deleted = FALSE
                        """,
                OffsetDateTime.now(),
                normalizedMenuNo
        );
        if (affected <= 0) {
            throw new IllegalStateException("删除购票列表配置失败");
        }
        evict(current.sceneType(), current.menuNo());
    }

    private List<PurchaseMenuItemView> loadAllFromDb(String sceneType) {
        List<PurchaseMenuItemRecord> records = jdbcTemplate.query(
                """
                        SELECT menu_no, scene_type, menu_name, subtitle, image_url, link_type, link_target,
                               price_cent, original_price_cent, badge_text, sort_order, status,
                               holiday_available, start_at, end_at, description
                          FROM menu_purchase_item
                         WHERE scene_type = ?
                           AND deleted = FALSE
                         ORDER BY sort_order DESC, id DESC
                        """,
                new BeanPropertyRowMapper<>(PurchaseMenuItemRecord.class),
                sceneType
        );
        return records.stream().map(this::toView).toList();
    }

    private Optional<PurchaseMenuItemView> loadByMenuNoFromDb(String menuNo) {
        try {
            PurchaseMenuItemRecord record = jdbcTemplate.queryForObject(
                    """
                            SELECT menu_no, scene_type, menu_name, subtitle, image_url, link_type, link_target,
                                   price_cent, original_price_cent, badge_text, sort_order, status,
                                   holiday_available, start_at, end_at, description
                              FROM menu_purchase_item
                             WHERE menu_no = ?
                               AND deleted = FALSE
                            """,
                    new BeanPropertyRowMapper<>(PurchaseMenuItemRecord.class),
                    menuNo
            );
            if (record == null) {
                return Optional.empty();
            }
            return Optional.of(toView(record));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private Optional<List<PurchaseMenuItemView>> readList(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, LIST_TYPE));
        } catch (Exception ex) {
            log.warn("读取购票配置列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<PurchaseMenuItemView> readOne(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, PurchaseMenuItemView.class));
        } catch (Exception ex) {
            log.warn("读取购票配置缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private void writeList(String redisKey, List<PurchaseMenuItemView> menus) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(menus), CACHE_TTL);
            for (PurchaseMenuItemView menu : menus) {
                writeOne(PurchaseRedisKeys.menuConfigItem(menu.menuNo()), menu);
            }
        } catch (Exception ex) {
            log.warn("写入购票配置列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void writeOne(String redisKey, PurchaseMenuItemView menu) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(menu), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入购票配置缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void evict(String sceneType, String menuNo) {
        redisTemplate.delete(PurchaseRedisKeys.menuItem(menuNo));
        redisTemplate.delete(PurchaseRedisKeys.menuConfigItem(menuNo));
        redisTemplate.delete(PurchaseRedisKeys.menuList(sceneType));
        redisTemplate.delete(PurchaseRedisKeys.menuAllList(sceneType));
    }

    private PurchaseMenuItemView toView(PurchaseMenuItemRecord record) {
        return new PurchaseMenuItemView(
                record.getMenuNo(),
                record.getSceneType(),
                record.getMenuName(),
                record.getSubtitle(),
                record.getImageUrl(),
                record.getLinkType(),
                record.getLinkTarget(),
                value(record.getPriceCent()),
                record.getOriginalPriceCent(),
                record.getBadgeText(),
                value(record.getSortOrder()),
                record.getStatus(),
                Boolean.TRUE.equals(record.getHolidayAvailable()),
                record.getStartAt(),
                record.getEndAt(),
                record.getDescription(),
                null,
                null,
                null,
                java.util.List.of()
        );
    }

    private long value(Long value) {
        return value == null ? 0L : value;
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private String normalizeMenuNo(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_PURCHASE_MENU_PARAM_INVALID", "menuNo 不能为空");
        }
        return value.trim().toUpperCase();
    }

    private String normalizeSceneType(String value) {
        if (!StringUtils.hasText(value)) {
            return "TICKET";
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
