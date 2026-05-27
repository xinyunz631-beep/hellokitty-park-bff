package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.repository.model.CmsResourceSlotRecord;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.error.BizException;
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
import java.util.UUID;

/**
 * CMS 资源位仓库，查询顺序固定为 Redis -> 数据库。
 */
@Repository
public class CmsResourceSlotRepository {

    private static final Logger log = LoggerFactory.getLogger(CmsResourceSlotRepository.class);

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private static final TypeReference<List<CmsResourceSlotView>> LIST_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public CmsResourceSlotRepository(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public List<CmsResourceSlotView> findAll(String sceneType, String pageCode) {
        String normalizedSceneType = normalizeSceneType(sceneType);
        String normalizedPageCode = normalizePageCode(pageCode);
        String redisKey = PurchaseRedisKeys.cmsResourceAllList(normalizedSceneType, normalizedPageCode);
        Optional<List<CmsResourceSlotView>> cached = readList(redisKey);
        if (cached.isPresent()) {
            return cached.get();
        }

        List<CmsResourceSlotView> resources = loadAllFromDb(normalizedSceneType, normalizedPageCode);
        writeList(redisKey, resources);
        return resources;
    }

    public List<CmsResourceSlotView> findActive(String sceneType, String pageCode) {
        String normalizedSceneType = normalizeSceneType(sceneType);
        String normalizedPageCode = normalizePageCode(pageCode);
        String redisKey = PurchaseRedisKeys.cmsResourceList(normalizedSceneType, normalizedPageCode);
        Optional<List<CmsResourceSlotView>> cached = readList(redisKey);
        if (cached.isPresent()) {
            return cached.get();
        }

        List<CmsResourceSlotView> resources = loadActiveFromDb(normalizedSceneType, normalizedPageCode);
        writeList(redisKey, resources);
        return resources;
    }

    public Optional<CmsResourceSlotView> findBySlotCode(String slotCode) {
        String normalizedSlotCode = normalizeCode(slotCode);
        String redisKey = PurchaseRedisKeys.cmsResource(normalizedSlotCode);

        Optional<CmsResourceSlotView> cached = readOne(redisKey);
        if (cached.isPresent()) {
            return cached;
        }

        try {
            CmsResourceSlotRecord record = jdbcTemplate.queryForObject(
                    """
                            SELECT slot_no, scene_type, page_code, slot_code, slot_name, image_url,
                                   mobile_image_url, link_type, link_target, sort_order, status,
                                   holiday_available, start_at, end_at, description
                              FROM admin_cms_resource_slot
                             WHERE slot_code = ?
                               AND deleted = FALSE
                            """,
                    new BeanPropertyRowMapper<>(CmsResourceSlotRecord.class),
                    normalizedSlotCode
            );
            if (record == null) {
                return Optional.empty();
            }
            CmsResourceSlotView view = toView(record);
            writeOne(redisKey, view);
            return Optional.of(view);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    public CmsResourceSlotView upsert(
            String sceneType,
            String pageCode,
            String slotCode,
            String slotName,
            String imageUrl,
            String mobileImageUrl,
            String linkType,
            String linkTarget,
            Integer sortOrder,
            String status,
            Boolean holidayAvailable,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String description,
            String updatedBy
    ) {
        String normalizedSceneType = normalizeSceneType(sceneType);
        String normalizedPageCode = normalizePageCode(pageCode);
        String normalizedSlotCode = normalizeCode(slotCode);
        String slotNo = generateSlotNo(normalizedSceneType, normalizedPageCode);
        int finalSortOrder = sortOrder == null ? 0 : sortOrder;
        String finalStatus = normalizeStatus(status);
        boolean finalHolidayAvailable = holidayAvailable == null || holidayAvailable;
        OffsetDateTime now = OffsetDateTime.now();
        int affected = jdbcTemplate.update(
                """
                        INSERT INTO admin_cms_resource_slot (
                            slot_no, scene_type, page_code, slot_code, slot_name, image_url, mobile_image_url,
                            link_type, link_target, sort_order, status, holiday_available, start_at, end_at,
                            description, created_by, updated_by, created_at, updated_at, deleted, version
                        )
                        VALUES (
                            ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, 0
                        )
                        ON CONFLICT (scene_type, page_code, slot_code) DO UPDATE SET
                            slot_name = EXCLUDED.slot_name,
                            image_url = EXCLUDED.image_url,
                            mobile_image_url = EXCLUDED.mobile_image_url,
                            link_type = EXCLUDED.link_type,
                            link_target = EXCLUDED.link_target,
                            sort_order = EXCLUDED.sort_order,
                            status = EXCLUDED.status,
                            holiday_available = EXCLUDED.holiday_available,
                            start_at = EXCLUDED.start_at,
                            end_at = EXCLUDED.end_at,
                            description = EXCLUDED.description,
                            updated_by = EXCLUDED.updated_by,
                            updated_at = EXCLUDED.updated_at,
                            deleted = FALSE,
                            version = admin_cms_resource_slot.version + 1
                        """,
                slotNo,
                normalizedSceneType,
                normalizedPageCode,
                normalizedSlotCode,
                slotName,
                imageUrl,
                mobileImageUrl,
                linkType,
                linkTarget,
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
            throw new IllegalStateException("保存 CMS 资源位失败");
        }
        evict(normalizedSceneType, normalizedPageCode, normalizedSlotCode);
        return loadBySlotCodeFromDb(normalizedSlotCode)
                .orElseThrow(() -> new IllegalStateException("保存 CMS 资源位后无法读取"));
    }

    public void delete(String slotCode) {
        String normalizedSlotCode = normalizeCode(slotCode);
        CmsResourceSlotView current = loadBySlotCodeFromDb(normalizedSlotCode)
                .orElseThrow(() -> new BizException("ADMIN_CMS_RESOURCE_NOT_FOUND", "CMS 资源位不存在"));
        int affected = jdbcTemplate.update(
                """
                        UPDATE admin_cms_resource_slot
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = ?,
                               version = version + 1
                         WHERE slot_code = ?
                           AND deleted = FALSE
                        """,
                OffsetDateTime.now(),
                normalizedSlotCode
        );
        if (affected <= 0) {
            throw new IllegalStateException("删除 CMS 资源位失败");
        }
        evict(current.sceneType(), current.pageCode(), current.slotCode());
    }

    private Optional<CmsResourceSlotView> loadBySlotCodeFromDb(String slotCode) {
        try {
            CmsResourceSlotRecord record = jdbcTemplate.queryForObject(
                    """
                            SELECT slot_no, scene_type, page_code, slot_code, slot_name, image_url,
                                   mobile_image_url, link_type, link_target, sort_order, status,
                                   holiday_available, start_at, end_at, description
                              FROM admin_cms_resource_slot
                             WHERE slot_code = ?
                               AND deleted = FALSE
                            """,
                    new BeanPropertyRowMapper<>(CmsResourceSlotRecord.class),
                    slotCode
            );
            if (record == null) {
                return Optional.empty();
            }
            return Optional.of(toView(record));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private List<CmsResourceSlotView> loadAllFromDb(String sceneType, String pageCode) {
        return load(sceneType, pageCode, false);
    }

    private List<CmsResourceSlotView> loadActiveFromDb(String sceneType, String pageCode) {
        return load(sceneType, pageCode, true);
    }

    private List<CmsResourceSlotView> load(String sceneType, String pageCode, boolean activeOnly) {
        String sql = """
                SELECT slot_no, scene_type, page_code, slot_code, slot_name, image_url,
                       mobile_image_url, link_type, link_target, sort_order, status,
                       holiday_available, start_at, end_at, description
                  FROM admin_cms_resource_slot
                 WHERE scene_type = ?
                   AND page_code = ?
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

        List<CmsResourceSlotRecord> records = jdbcTemplate.query(
                sql,
                new BeanPropertyRowMapper<>(CmsResourceSlotRecord.class),
                sceneType,
                pageCode
        );
        return records.stream().map(this::toView).toList();
    }

    private Optional<List<CmsResourceSlotView>> readList(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, LIST_TYPE));
        } catch (Exception ex) {
            log.warn("读取 CMS 资源位缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<CmsResourceSlotView> readOne(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, CmsResourceSlotView.class));
        } catch (Exception ex) {
            log.warn("读取 CMS 资源位缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private void writeList(String redisKey, List<CmsResourceSlotView> resources) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(resources), CACHE_TTL);
            for (CmsResourceSlotView resource : resources) {
                writeOne(PurchaseRedisKeys.cmsResource(resource.slotCode()), resource);
            }
        } catch (Exception ex) {
            log.warn("写入 CMS 资源位列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void writeOne(String redisKey, CmsResourceSlotView resource) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(resource), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入 CMS 资源位缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void evict(String sceneType, String pageCode, String slotCode) {
        redisTemplate.delete(PurchaseRedisKeys.cmsResource(slotCode));
        redisTemplate.delete(PurchaseRedisKeys.cmsResourceList(sceneType, pageCode));
        redisTemplate.delete(PurchaseRedisKeys.cmsResourceAllList(sceneType, pageCode));
    }

    private CmsResourceSlotView toView(CmsResourceSlotRecord record) {
        return new CmsResourceSlotView(
                record.getSlotNo(),
                record.getSceneType(),
                record.getPageCode(),
                record.getSlotCode(),
                record.getSlotName(),
                record.getImageUrl(),
                record.getMobileImageUrl(),
                record.getLinkType(),
                record.getLinkTarget(),
                value(record.getSortOrder()),
                record.getStatus(),
                Boolean.TRUE.equals(record.getHolidayAvailable()),
                record.getStartAt(),
                record.getEndAt(),
                record.getDescription()
        );
    }

    private String generateSlotNo(String sceneType, String pageCode) {
        return "CMS_" + sceneType + "_" + pageCode + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private String normalizeSceneType(String value) {
        if (!StringUtils.hasText(value)) {
            return "TICKET";
        }
        return value.trim().toUpperCase();
    }

    private String normalizePageCode(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_CMS_RESOURCE_PARAM_INVALID", "pageCode 不能为空");
        }
        return value.trim().toUpperCase();
    }

    private String normalizeCode(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_CMS_RESOURCE_PARAM_INVALID", "slotCode 不能为空");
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
