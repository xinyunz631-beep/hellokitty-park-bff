package com.example.hellokitty.menu.repository;

import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import com.example.hellokitty.common.redis.PurchaseRedisKeys;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.menu.repository.model.PurchaseMenuRecord;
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
import java.util.List;
import java.util.Optional;

/**
 * 购票列表仓库，查询顺序固定为 Redis -> 数据库。
 */
@Repository
public class PurchaseMenuRepository {

    private static final Logger log = LoggerFactory.getLogger(PurchaseMenuRepository.class);

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private static final TypeReference<List<PurchaseMenuItemView>> LIST_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public PurchaseMenuRepository(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public List<PurchaseMenuItemView> findActiveMenus(String sceneType) {
        String normalizedSceneType = normalizeSceneType(sceneType);
        String redisKey = PurchaseRedisKeys.menuList(normalizedSceneType);

        Optional<List<PurchaseMenuItemView>> cached = readList(redisKey);
        if (cached.isPresent()) {
            return cached.get();
        }

        List<PurchaseMenuItemView> menus = loadMenusFromDb(normalizedSceneType);
        writeList(redisKey, menus);
        return menus;
    }

    public Optional<PurchaseMenuItemView> findMenu(String menuNo) {
        String normalizedMenuNo = normalize(menuNo);
        String redisKey = PurchaseRedisKeys.menuItem(normalizedMenuNo);

        Optional<PurchaseMenuItemView> cached = readOne(redisKey);
        if (cached.isPresent()) {
            return cached.filter(this::isVisible);
        }

        try {
            PurchaseMenuRecord record = jdbcTemplate.queryForObject(
                    """
                            SELECT menu_no, scene_type, menu_name, subtitle, image_url, link_type, link_target,
                                   price_cent, original_price_cent, badge_text, sort_order, status,
                                   holiday_available, start_at, end_at, description
                             FROM menu_purchase_item
                             WHERE menu_no = ?
                               AND status = 'ENABLED'
                               AND deleted = FALSE
                               AND (start_at IS NULL OR start_at <= CURRENT_TIMESTAMP)
                               AND (end_at IS NULL OR end_at > CURRENT_TIMESTAMP)
                            """,
                    new BeanPropertyRowMapper<>(PurchaseMenuRecord.class),
                    normalizedMenuNo
            );
            if (record == null) {
                return Optional.empty();
            }
            PurchaseMenuItemView view = toView(record);
            writeOne(redisKey, view);
            return Optional.of(view);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private List<PurchaseMenuItemView> loadMenusFromDb(String sceneType) {
        List<PurchaseMenuRecord> records = jdbcTemplate.query(
                """
                        SELECT menu_no, scene_type, menu_name, subtitle, image_url, link_type, link_target,
                               price_cent, original_price_cent, badge_text, sort_order, status,
                               holiday_available, start_at, end_at, description
                          FROM menu_purchase_item
                         WHERE scene_type = ?
                           AND status = 'ENABLED'
                           AND deleted = FALSE
                           AND (start_at IS NULL OR start_at <= CURRENT_TIMESTAMP)
                           AND (end_at IS NULL OR end_at > CURRENT_TIMESTAMP)
                         ORDER BY sort_order DESC, id DESC
                        """,
                new BeanPropertyRowMapper<>(PurchaseMenuRecord.class),
                sceneType
        );
        return records.stream().map(this::toView).toList();
    }

    private Optional<List<PurchaseMenuItemView>> readList(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, LIST_TYPE));
        } catch (Exception ex) {
            log.warn("读取购票列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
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
            log.warn("读取购票菜单缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private void writeList(String redisKey, List<PurchaseMenuItemView> menus) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(menus), CACHE_TTL);
            for (PurchaseMenuItemView menu : menus) {
                writeOne(PurchaseRedisKeys.menuItem(menu.menuNo()), menu);
            }
        } catch (Exception ex) {
            log.warn("写入购票列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void writeOne(String redisKey, PurchaseMenuItemView menu) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(menu), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入购票菜单缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private PurchaseMenuItemView toView(PurchaseMenuRecord record) {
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
                List.of()
        );
    }

    private boolean isVisible(PurchaseMenuItemView view) {
        return "ENABLED".equalsIgnoreCase(view.status());
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private long value(Long value) {
        return value == null ? 0L : value;
    }

    private String normalizeSceneType(String sceneType) {
        return StringUtils.hasText(sceneType) ? sceneType.trim().toUpperCase() : "TICKET";
    }

    private String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("MENU_PURCHASE_PARAM_INVALID", "menuNo 不能为空");
        }
        return value.trim().toUpperCase();
    }
}
