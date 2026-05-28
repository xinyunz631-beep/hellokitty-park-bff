package com.example.hellokitty.member.repository;

import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.crm.CrmMemberProfileUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.redis.CrmRedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * CRM 会员中心仓库，查询顺序固定为 Redis -> PostgreSQL。
 */
@Repository
public class CrmMemberRepository {

    private static final Logger log = LoggerFactory.getLogger(CrmMemberRepository.class);

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private static final TypeReference<List<CrmMemberLevelRuleView>> LEVEL_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<CrmMemberBenefitView>> BENEFIT_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<CrmMemberAddressView>> ADDRESS_LIST_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public CrmMemberRepository(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public CrmMemberProfileView findOrCreateProfile(CrmMemberIdentity identity) {
        String platform = normalizePlatform(identity.platform());
        String appId = normalizeText(identity.appId(), "appId");
        String externalUserId = normalizeText(identity.externalUserId(), "externalUserId");
        String redisKey = CrmRedisKeys.memberProfile(platform, appId, externalUserId);

        Optional<CrmMemberProfileView> cached = readOne(redisKey, CrmMemberProfileView.class);
        if (cached.isPresent()) {
            return cached.get();
        }

        Optional<CrmMemberProfileView> loaded = loadProfile(platform, appId, externalUserId);
        if (loaded.isPresent()) {
            writeOne(redisKey, loaded.get());
            return loaded.get();
        }

        String memberNo = "MBR_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_profile (
                            member_no, platform, app_id, external_user_id, nick_name, avatar_url,
                            level_code, growth_value, status, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, '微信用户', '', 'L1', 0, 'ENABLED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, 0)
                        ON CONFLICT (platform, app_id, external_user_id) DO NOTHING
                        """,
                memberNo,
                platform,
                appId,
                externalUserId
        );
        CrmMemberProfileView profile = loadProfile(platform, appId, externalUserId)
                .orElseThrow(() -> new BizException("CRM_MEMBER_PROFILE_CREATE_FAILED", "创建会员档案失败"));
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_stat (member_no, favorite_count, coupon_count, distribution_amount_cent)
                        VALUES (?, 0, 5, 0)
                        ON CONFLICT (member_no) DO NOTHING
                        """,
                profile.memberNo()
        );
        profile = loadProfile(platform, appId, externalUserId)
                .orElseThrow(() -> new BizException("CRM_MEMBER_PROFILE_CREATE_FAILED", "创建会员档案失败"));
        writeOne(redisKey, profile);
        return profile;
    }

    public CrmMemberProfileView updateProfile(CrmMemberIdentity identity, CrmMemberProfileUpdateRequest request) {
        CrmMemberProfileView current = findOrCreateProfile(identity);
        jdbcTemplate.update(
                """
                        UPDATE crm_member_profile
                           SET nick_name = COALESCE(?, nick_name),
                               avatar_url = COALESCE(?, avatar_url),
                               phone = COALESCE(?, phone),
                               id_card_no = COALESCE(?, id_card_no),
                               birthday = COALESCE(?, birthday),
                               gender = COALESCE(?, gender),
                               region_code = COALESCE(?, region_code),
                               region_name = COALESCE(?, region_name),
                               car_plate_no = COALESCE(?, car_plate_no),
                               online_store_url = COALESCE(?, online_store_url),
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND deleted = FALSE
                        """,
                blankToNull(request.nickName()),
                blankToNull(request.avatarUrl()),
                blankToNull(request.phone()),
                blankToNull(request.idCardNo()),
                request.birthday(),
                normalizeNullableGender(request.gender()),
                blankToNull(request.regionCode()),
                blankToNull(request.regionName()),
                blankToNull(request.carPlateNo()),
                blankToNull(request.onlineStoreUrl()),
                current.memberNo()
        );
        evictProfile(identity);
        return findOrCreateProfile(identity);
    }

    public List<CrmMemberLevelRuleView> findActiveLevels() {
        String redisKey = CrmRedisKeys.levelActiveList();
        Optional<List<CrmMemberLevelRuleView>> cached = readList(redisKey, LEVEL_LIST_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<CrmMemberLevelRuleView> levels = jdbcTemplate.query(
                """
                        SELECT level_code, level_name, level_no, growth_threshold, badge_color, icon_url,
                               sort_order, status, description, created_at, updated_at
                          FROM crm_member_level_rule
                         WHERE status = 'ENABLED'
                           AND deleted = FALSE
                         ORDER BY level_no ASC
                        """,
                this::mapLevel
        );
        writeList(redisKey, levels);
        return levels;
    }

    public List<CrmMemberBenefitView> findActiveBenefits(String levelCode) {
        String normalizedLevelCode = normalizeCode(levelCode, "levelCode");
        String redisKey = CrmRedisKeys.benefitActiveList(normalizedLevelCode);
        Optional<List<CrmMemberBenefitView>> cached = readList(redisKey, BENEFIT_LIST_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<CrmMemberBenefitView> benefits = jdbcTemplate.query(
                """
                        SELECT benefit_no, level_code, benefit_type, benefit_title, benefit_summary, icon_url,
                               highlight_text, sort_order, status, start_at, end_at, description, created_at, updated_at
                          FROM crm_member_benefit
                         WHERE level_code = ?
                           AND status = 'ENABLED'
                           AND deleted = FALSE
                           AND (start_at IS NULL OR start_at <= CURRENT_TIMESTAMP)
                           AND (end_at IS NULL OR end_at > CURRENT_TIMESTAMP)
                         ORDER BY sort_order DESC, id DESC
                        """,
                this::mapBenefit,
                normalizedLevelCode
        );
        writeList(redisKey, benefits);
        return benefits;
    }

    public List<CrmMemberAddressView> findAddresses(CrmMemberIdentity identity) {
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        String redisKey = CrmRedisKeys.memberAddresses(profile.memberNo());
        Optional<List<CrmMemberAddressView>> cached = readList(redisKey, ADDRESS_LIST_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<CrmMemberAddressView> addresses = jdbcTemplate.query(
                """
                        SELECT address_no, member_no, contact_name, phone, province_code, province_name,
                               city_code, city_name, district_code, district_name, detail_address,
                               default_address, status, created_at, updated_at
                          FROM crm_member_address
                         WHERE member_no = ?
                           AND status = 'ENABLED'
                           AND deleted = FALSE
                         ORDER BY default_address DESC, id DESC
                        """,
                this::mapAddress,
                profile.memberNo()
        );
        writeList(redisKey, addresses);
        return addresses;
    }

    private Optional<CrmMemberProfileView> loadProfile(String platform, String appId, String externalUserId) {
        try {
            CrmMemberProfileView base = jdbcTemplate.queryForObject(
                    """
                            SELECT p.member_no, p.platform, p.app_id, p.external_user_id, p.nick_name, p.avatar_url,
                                   p.phone, p.id_card_no, p.birthday, p.gender, p.region_code, p.region_name,
                                   p.car_plate_no, p.online_store_url, p.level_code, p.growth_value, p.status,
                                   p.created_at, p.updated_at,
                                   COALESCE(s.favorite_count, 0) AS favorite_count,
                                   COALESCE(s.coupon_count, 0) AS coupon_count,
                                   COALESCE(s.distribution_amount_cent, 0) AS distribution_amount_cent
                              FROM crm_member_profile p
                              LEFT JOIN crm_member_stat s ON s.member_no = p.member_no
                             WHERE p.platform = ?
                               AND p.app_id = ?
                               AND p.external_user_id = ?
                               AND p.deleted = FALSE
                            """,
                    this::mapProfile,
                    platform,
                    appId,
                    externalUserId
            );
            return Optional.ofNullable(withLevelInfo(base));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private CrmMemberProfileView withLevelInfo(CrmMemberProfileView profile) {
        List<CrmMemberLevelRuleView> levels = findActiveLevels();
        CrmMemberLevelRuleView current = levels.stream()
                .filter(level -> profile.growthValue() >= level.growthThreshold())
                .reduce((first, second) -> second)
                .orElseGet(() -> levels.isEmpty()
                        ? new CrmMemberLevelRuleView("L1", "初级会员", 1, 0, "#FFC23D", "", 0, "ENABLED", "", null, null)
                        : levels.get(0));
        if (!current.levelCode().equals(profile.levelCode())) {
            jdbcTemplate.update(
                    """
                            UPDATE crm_member_profile
                               SET level_code = ?,
                                   updated_at = CURRENT_TIMESTAMP,
                                   version = version + 1
                             WHERE member_no = ?
                               AND deleted = FALSE
                            """,
                    current.levelCode(),
                    profile.memberNo()
            );
        }
        Optional<CrmMemberLevelRuleView> next = levels.stream()
                .filter(level -> level.growthThreshold() > profile.growthValue())
                .findFirst();
        return new CrmMemberProfileView(
                profile.memberNo(),
                profile.platform(),
                profile.appId(),
                profile.externalUserId(),
                profile.nickName(),
                profile.avatarUrl(),
                profile.phone(),
                profile.idCardNo(),
                profile.birthday(),
                profile.gender(),
                profile.regionCode(),
                profile.regionName(),
                profile.carPlateNo(),
                profile.onlineStoreUrl(),
                current.levelCode(),
                current.levelName(),
                current.levelNo(),
                current.badgeColor(),
                current.iconUrl(),
                profile.growthValue(),
                next.map(CrmMemberLevelRuleView::levelCode).orElse(null),
                next.map(CrmMemberLevelRuleView::levelName).orElse(null),
                next.map(CrmMemberLevelRuleView::growthThreshold).orElse(null),
                profile.couponCount(),
                profile.favoriteCount(),
                profile.distributionAmountCent(),
                profile.status(),
                profile.createdAt(),
                profile.updatedAt()
        );
    }

    private CrmMemberProfileView mapProfile(ResultSet rs, int rowNum) throws SQLException {
        return new CrmMemberProfileView(
                rs.getString("member_no"),
                rs.getString("platform"),
                rs.getString("app_id"),
                rs.getString("external_user_id"),
                rs.getString("nick_name"),
                rs.getString("avatar_url"),
                rs.getString("phone"),
                rs.getString("id_card_no"),
                rs.getObject("birthday", java.time.LocalDate.class),
                rs.getString("gender"),
                rs.getString("region_code"),
                rs.getString("region_name"),
                rs.getString("car_plate_no"),
                rs.getString("online_store_url"),
                rs.getString("level_code"),
                "",
                0,
                "",
                "",
                rs.getLong("growth_value"),
                null,
                null,
                null,
                rs.getInt("coupon_count"),
                rs.getInt("favorite_count"),
                rs.getLong("distribution_amount_cent"),
                rs.getString("status"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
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

    private CrmMemberAddressView mapAddress(ResultSet rs, int rowNum) throws SQLException {
        return new CrmMemberAddressView(
                rs.getString("address_no"),
                rs.getString("member_no"),
                rs.getString("contact_name"),
                rs.getString("phone"),
                rs.getString("province_code"),
                rs.getString("province_name"),
                rs.getString("city_code"),
                rs.getString("city_name"),
                rs.getString("district_code"),
                rs.getString("district_name"),
                rs.getString("detail_address"),
                rs.getBoolean("default_address"),
                rs.getString("status"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private <T> Optional<T> readOne(String redisKey, Class<T> type) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, type));
        } catch (Exception ex) {
            log.warn("读取 CRM 缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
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
            log.warn("读取 CRM 列表缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    private void writeOne(String redisKey, Object value) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(value), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入 CRM 缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
        }
    }

    private void writeList(String redisKey, Object value) {
        writeOne(redisKey, value);
    }

    private void evictProfile(CrmMemberIdentity identity) {
        redisTemplate.delete(CrmRedisKeys.memberProfile(
                normalizePlatform(identity.platform()),
                normalizeText(identity.appId(), "appId"),
                normalizeText(identity.externalUserId(), "externalUserId")
        ));
    }

    private String normalizePlatform(String value) {
        String normalized = normalizeText(value, "platform").toUpperCase();
        if (!"WECHAT".equals(normalized) && !"ALIPAY".equals(normalized)) {
            throw new BizException("CRM_MEMBER_IDENTITY_INVALID", "platform 只支持 WECHAT/ALIPAY");
        }
        return normalized;
    }

    private String normalizeCode(String value, String field) {
        return normalizeText(value, field).toUpperCase();
    }

    private String normalizeText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("CRM_MEMBER_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String normalizeNullableGender(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!"MALE".equals(normalized) && !"FEMALE".equals(normalized) && !"UNKNOWN".equals(normalized)) {
            throw new BizException("CRM_MEMBER_PROFILE_INVALID", "gender 只支持 MALE/FEMALE/UNKNOWN");
        }
        return normalized;
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
