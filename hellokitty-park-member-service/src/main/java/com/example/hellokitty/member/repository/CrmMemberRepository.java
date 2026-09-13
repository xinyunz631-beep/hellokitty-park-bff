package com.example.hellokitty.member.repository;

import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberAddressView;
import com.example.hellokitty.common.crm.CrmMemberAddressActionRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberAddressUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmMemberCodeView;
import com.example.hellokitty.common.crm.CrmMemberFavoriteActionRequest;
import com.example.hellokitty.common.crm.CrmMemberFavoriteSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberFavoriteView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberGrowthLevelView;
import com.example.hellokitty.common.crm.CrmMemberGrowthMemberView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRecordView;
import com.example.hellokitty.common.crm.CrmMemberGrowthRuleSectionView;
import com.example.hellokitty.common.crm.CrmMemberGrowthView;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.crm.CrmMemberProfileUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmLegacyMemberBindView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import com.example.hellokitty.common.redis.CrmRedisKeys;
import com.example.hellokitty.member.mapper.CrmMemberLevelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * CRM 会员中心仓库，查询顺序固定为 Redis -> PostgreSQL。
 */
@Repository
public class CrmMemberRepository {

    private static final Logger log = LoggerFactory.getLogger(CrmMemberRepository.class);

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private static final Duration ADDRESS_CACHE_TTL = Duration.ofMinutes(5);

    private static final Duration MEMBER_CODE_REFRESH_INTERVAL = Duration.ofSeconds(30);

    // 二维码仍每 30 秒轮换，但首次 POS 扫码允许在 30 分钟内反查。
    // POS 解析成功后会改用稳定会员号完成后续试算、确认和退货，不再依赖动态码。
    private static final Duration MEMBER_CODE_RESOLVE_TTL = Duration.ofMinutes(30);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final String DEFAULT_PHONE_COUNTRY_CODE = "86";

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter API_SECOND_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final TypeReference<List<CrmMemberLevelRuleView>> LEVEL_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<CrmMemberBenefitView>> BENEFIT_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<CrmMemberAddressView>> ADDRESS_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<CrmMemberFavoriteView>> FAVORITE_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    private final CrmMemberLevelMapper memberLevelMapper;

    public CrmMemberRepository(
            JdbcTemplate jdbcTemplate,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            CrmMemberLevelMapper memberLevelMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.memberLevelMapper = memberLevelMapper;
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

        String memberNo = BusinessNoGenerator.nextMemberNo(platform);
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_profile (
                            member_no, platform, app_id, external_user_id, nick_name, avatar_url,
                            level_code, growth_value, status, registered_at, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, '微信用户', '', 'L1', 0, 'ENABLED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, 0)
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

    public Optional<CrmMemberProfileView> findProfile(CrmMemberIdentity identity) {
        String platform = normalizePlatform(identity.platform());
        String appId = normalizeText(identity.appId(), "appId");
        String externalUserId = normalizeText(identity.externalUserId(), "externalUserId");
        String redisKey = CrmRedisKeys.memberProfile(platform, appId, externalUserId);

        Optional<CrmMemberProfileView> cached = readOne(redisKey, CrmMemberProfileView.class);
        if (cached.isPresent()) {
            return cached;
        }

        Optional<CrmMemberProfileView> loaded = loadProfile(platform, appId, externalUserId);
        loaded.ifPresent(profile -> writeOne(redisKey, profile));
        return loaded;
    }

    public CrmMemberProfileView updateProfile(CrmMemberIdentity identity, CrmMemberProfileUpdateRequest request) {
        CrmMemberProfileView current = findOrCreateProfile(identity);
        String phone = blankToNull(request.phone());
        if (phone != null) {
            Optional<CrmMemberProfileView> boundProfile = loadProfileByPhone(DEFAULT_PHONE_COUNTRY_CODE, phone);
            if (boundProfile.isPresent() && !boundProfile.get().memberNo().equals(current.memberNo())) {
                CrmMemberProfileView profileWithPhone = boundProfile.get();
                return switchIdentityToPhoneProfile(
                        identity,
                        request,
                        current,
                        profileWithPhone,
                        phone,
                        isLegacyImportProfile(profileWithPhone)
                );
            }
            String currentPhone = blankToNull(current.phone());
            if (boundProfile.isEmpty() && currentPhone != null && !currentPhone.equals(phone)) {
                return createProfileForAuthorizedPhone(identity, request, current, phone);
            }
        }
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
                phone,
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

    private CrmMemberProfileView createProfileForAuthorizedPhone(
            CrmMemberIdentity identity,
            CrmMemberProfileUpdateRequest request,
            CrmMemberProfileView current,
            String phone
    ) {
        String platform = normalizePlatform(identity.platform());
        String appId = normalizeText(identity.appId(), "appId");
        String externalUserId = normalizeText(identity.externalUserId(), "externalUserId");

        detachCurrentIdentity(current);
        String memberNo = BusinessNoGenerator.nextMemberNo(platform);
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_profile (
                            member_no, platform, app_id, external_user_id, nick_name, avatar_url,
                            phone_country_code, phone, id_card_no, birthday, gender, region_code, region_name,
                            car_plate_no, online_store_url, level_code, growth_value, status,
                            registered_at, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, COALESCE(?, '微信用户'), COALESCE(?, ''), ?, ?, ?, ?, ?, ?, ?, ?, ?,
                                'L1', 0, 'ENABLED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, 0)
                        ON CONFLICT (platform, app_id, external_user_id) DO NOTHING
                        """,
                memberNo,
                platform,
                appId,
                externalUserId,
                blankToNull(request.nickName()),
                blankToNull(request.avatarUrl()),
                DEFAULT_PHONE_COUNTRY_CODE,
                phone,
                blankToNull(request.idCardNo()),
                request.birthday(),
                firstText(normalizeNullableGender(request.gender()), "UNKNOWN"),
                blankToNull(request.regionCode()),
                blankToNull(request.regionName()),
                blankToNull(request.carPlateNo()),
                blankToNull(request.onlineStoreUrl())
        );
        evictProfile(identity);
        evictProfile(current.platform(), current.appId(), current.externalUserId());
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        ensureMemberStat(profile.memberNo());
        return profile;
    }

    private CrmMemberProfileView switchIdentityToPhoneProfile(
            CrmMemberIdentity identity,
            CrmMemberProfileUpdateRequest request,
            CrmMemberProfileView current,
            CrmMemberProfileView targetProfile,
            String phone,
            boolean upsertLegacyBind
    ) {
        if (StringUtils.hasText(current.phone())) {
            detachCurrentIdentity(current);
        } else {
            retireCurrentProfileForMerge(current);
        }
        CrmMemberProfileView profile = assignIdentityToProfile(identity, request, targetProfile, phone);
        if (upsertLegacyBind) {
            upsertLegacyBind(targetProfile.memberNo(), phone, resolveLegacyMemberNo(targetProfile));
        }
        ensureMemberStat(targetProfile.memberNo());
        evictProfile(identity);
        evictProfile(current.platform(), current.appId(), current.externalUserId());
        evictProfile(targetProfile.platform(), targetProfile.appId(), targetProfile.externalUserId());
        redisTemplate.delete(CrmRedisKeys.memberCode(current.memberNo()));
        redisTemplate.delete(CrmRedisKeys.memberCode(targetProfile.memberNo()));
        redisTemplate.delete(CrmRedisKeys.legacyBind(current.memberNo()));
        redisTemplate.delete(CrmRedisKeys.legacyBind(targetProfile.memberNo()));
        return profile;
    }

    private CrmMemberProfileView autoBindLegacyProfile(
            CrmMemberIdentity identity,
            CrmMemberProfileUpdateRequest request,
            CrmMemberProfileView current,
            CrmMemberProfileView legacyProfile,
            String phone
    ) {
        return switchIdentityToPhoneProfile(identity, request, current, legacyProfile, phone, true);
    }

    private void detachCurrentIdentity(CrmMemberProfileView current) {
        int detached = jdbcTemplate.update(
                """
                        UPDATE crm_member_profile
                           SET app_id = 'UNBOUND',
                               external_user_id = CONCAT('UNBOUND:', member_no, ':', md5(app_id || ':' || external_user_id)),
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND deleted = FALSE
                        """,
                current.memberNo()
        );
        if (detached == 0) {
            throw new BizException("CRM_MEMBER_PROFILE_UNBIND_FAILED", "会员身份切换失败，请稍后重试");
        }
    }

    private void retireCurrentProfileForMerge(CrmMemberProfileView current) {
        int retired = jdbcTemplate.update(
                """
                        UPDATE crm_member_profile
                           SET app_id = 'MERGED',
                               external_user_id = CONCAT('MERGED:', member_no, ':', md5(app_id || ':' || external_user_id)),
                               deleted = TRUE,
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND deleted = FALSE
                        """,
                current.memberNo()
        );
        if (retired == 0) {
            throw new BizException("CRM_MEMBER_PROFILE_MERGE_FAILED", "会员档案绑定失败，请稍后重试");
        }
    }

    private CrmMemberProfileView assignIdentityToProfile(
            CrmMemberIdentity identity,
            CrmMemberProfileUpdateRequest request,
            CrmMemberProfileView targetProfile,
            String phone
    ) {
        String platform = normalizePlatform(identity.platform());
        String appId = normalizeText(identity.appId(), "appId");
        String externalUserId = normalizeText(identity.externalUserId(), "externalUserId");
        int assigned = jdbcTemplate.update(
                """
                        UPDATE crm_member_profile
                           SET platform = ?,
                               app_id = ?,
                               external_user_id = ?,
                               nick_name = COALESCE(?, nick_name),
                               avatar_url = COALESCE(?, avatar_url),
                               phone_country_code = ?,
                               phone = ?,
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
                platform,
                appId,
                externalUserId,
                blankToNull(request.nickName()),
                blankToNull(request.avatarUrl()),
                DEFAULT_PHONE_COUNTRY_CODE,
                phone,
                blankToNull(request.idCardNo()),
                request.birthday(),
                normalizeNullableGender(request.gender()),
                blankToNull(request.regionCode()),
                blankToNull(request.regionName()),
                blankToNull(request.carPlateNo()),
                blankToNull(request.onlineStoreUrl()),
                targetProfile.memberNo()
        );
        if (assigned == 0) {
            throw new BizException("CRM_MEMBER_PROFILE_MERGE_FAILED", "会员档案绑定失败，请稍后重试");
        }

        return loadProfileByMemberNo(targetProfile.memberNo())
                .orElseThrow(() -> new BizException("CRM_MEMBER_PROFILE_MERGE_FAILED", "会员档案绑定失败，请稍后重试"));
    }

    private boolean isLegacyImportProfile(CrmMemberProfileView profile) {
        return "LEGACY_IMPORT".equalsIgnoreCase(blankToNull(profile.appId()))
                || Optional.ofNullable(blankToNull(profile.externalUserId()))
                .map(value -> value.toUpperCase(Locale.ROOT).startsWith("LEGACY:"))
                .orElse(false);
    }

    private void upsertLegacyBind(String memberNo, String phone, String legacyMemberNo) {
        jdbcTemplate.update(
                """
                        INSERT INTO crm_legacy_member_bind (
                            member_no, phone, legacy_member_no, bind_status, created_at, updated_at, version
                        )
                        VALUES (?, ?, ?, 'BOUND', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
                        ON CONFLICT (member_no) DO UPDATE
                           SET phone = EXCLUDED.phone,
                               legacy_member_no = EXCLUDED.legacy_member_no,
                               bind_status = 'BOUND',
                               updated_at = CURRENT_TIMESTAMP,
                               version = crm_legacy_member_bind.version + 1
                        """,
                memberNo,
                phone,
                legacyMemberNo
        );
    }

    private void ensureMemberStat(String memberNo) {
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_stat (member_no, favorite_count, coupon_count, distribution_amount_cent)
                        VALUES (?, 0, 5, 0)
                        ON CONFLICT (member_no) DO NOTHING
                        """,
                memberNo
        );
    }

    private String resolveLegacyMemberNo(CrmMemberProfileView legacyProfile) {
        String externalUserId = blankToNull(legacyProfile.externalUserId());
        if (externalUserId != null && externalUserId.regionMatches(true, 0, "LEGACY:", 0, "LEGACY:".length())) {
            return externalUserId.substring("LEGACY:".length());
        }
        String memberNo = blankToNull(legacyProfile.memberNo());
        if (memberNo != null && memberNo.regionMatches(true, 0, "LEGACY_", 0, "LEGACY_".length())) {
            return memberNo.substring("LEGACY_".length());
        }
        return memberNo;
    }

    public List<CrmMemberLevelRuleView> findActiveLevels() {
        return findActiveLevels(null, null);
    }

    public List<CrmMemberLevelRuleView> findActiveLevels(String memberSchemeId, String fallbackLevelCode) {
        List<CrmMemberLevelRuleView> levels = loadAllActiveLevels();
        Set<String> schemeLevelCodes = schemeLevelCodes(memberSchemeId, fallbackLevelCode);
        if (schemeLevelCodes.isEmpty()) {
            return levels;
        }
        return levels.stream()
                .filter(level -> schemeLevelCodes.contains(level.levelCode()))
                .toList();
    }

    private List<CrmMemberLevelRuleView> loadAllActiveLevels() {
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
        return findActiveBenefits(null, levelCode);
    }

    public List<CrmMemberBenefitView> findActiveBenefits(String memberSchemeId, String levelCode) {
        String normalizedLevelCode = normalizeCode(levelCode, "levelCode");
        Set<String> schemeLevelCodes = schemeLevelCodes(memberSchemeId, normalizedLevelCode);
        if (!schemeLevelCodes.isEmpty() && !schemeLevelCodes.contains(normalizedLevelCode)) {
            return List.of();
        }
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

    public CrmMemberGrowthView growth(CrmMemberIdentity identity) {
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        List<CrmMemberLevelRuleView> levels = findActiveLevels(profile.memberSchemeId(), profile.levelCode());
        List<CrmMemberGrowthRecordView> growthRecords = growthRecords(profile.memberNo(), 20);
        return new CrmMemberGrowthView(
                "",
                blankToNull(profile.avatarUrl()),
                new CrmMemberGrowthMemberView(profile.levelCode(), profile.growthValue()),
                mapGrowthLevels(levels),
                buildGrowthRuleIntro(profile, levels),
                buildGrowthRuleSections(levels),
                growthRecords
        );
    }

    public List<CrmMemberGrowthRecordView> growthRecords(CrmMemberIdentity identity) {
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        return growthRecords(profile.memberNo(), 100);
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
        writeOne(redisKey, addresses, ADDRESS_CACHE_TTL);
        return addresses;
    }

    public List<CrmMemberFavoriteView> findFavorites(CrmMemberIdentity identity) {
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        String redisKey = CrmRedisKeys.memberFavorites(profile.memberNo());
        Optional<List<CrmMemberFavoriteView>> cached = readList(redisKey, FAVORITE_LIST_TYPE);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<CrmMemberFavoriteView> favorites = jdbcTemplate.query(
                """
                        SELECT favorite_no, member_no, product_id, product_title, product_image_url,
                               status, created_at, updated_at
                          FROM crm_member_favorite_product
                         WHERE member_no = ?
                           AND status = 'ENABLED'
                           AND deleted = FALSE
                         ORDER BY updated_at DESC, id DESC
                        """,
                this::mapFavorite,
                profile.memberNo()
        );
        writeList(redisKey, favorites);
        return favorites;
    }

    public CrmMemberAddressView saveAddress(CrmMemberAddressSaveRequest request) {
        CrmMemberProfileView profile = findOrCreateProfile(request.identity());
        CrmMemberAddressUpdateRequest address = request.address();
        String addressNo = StringUtils.hasText(address.addressNo())
                ? address.addressNo().trim()
                : "ADDR_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        boolean shouldDefault = address.defaultAddress() || findAddresses(request.identity()).isEmpty();

        if (shouldDefault) {
            clearDefaultAddress(profile.memberNo());
        }

        if (StringUtils.hasText(address.addressNo())) {
            ensureAddressBelongs(profile.memberNo(), addressNo);
            jdbcTemplate.update(
                    """
                            UPDATE crm_member_address
                               SET contact_name = ?,
                                   phone = ?,
                                   province_code = ?,
                                   province_name = ?,
                                   city_code = ?,
                                   city_name = ?,
                                   district_code = ?,
                                   district_name = ?,
                                   detail_address = ?,
                                   default_address = ?,
                                   status = 'ENABLED',
                                   updated_at = CURRENT_TIMESTAMP,
                                   version = version + 1
                             WHERE member_no = ?
                               AND address_no = ?
                               AND deleted = FALSE
                            """,
                    normalizeText(address.contactName(), "contactName"),
                    normalizeText(address.phone(), "phone"),
                    blankToNull(address.provinceCode()),
                    blankToNull(address.provinceName()),
                    blankToNull(address.cityCode()),
                    blankToNull(address.cityName()),
                    blankToNull(address.districtCode()),
                    blankToNull(address.districtName()),
                    normalizeText(address.detailAddress(), "detailAddress"),
                    shouldDefault,
                    profile.memberNo(),
                    addressNo
            );
        } else {
            jdbcTemplate.update(
                    """
                            INSERT INTO crm_member_address (
                                address_no, member_no, contact_name, phone, province_code, province_name,
                                city_code, city_name, district_code, district_name, detail_address,
                                default_address, status, created_at, updated_at, deleted, version
                            )
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ENABLED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, 0)
                            """,
                    addressNo,
                    profile.memberNo(),
                    normalizeText(address.contactName(), "contactName"),
                    normalizeText(address.phone(), "phone"),
                    blankToNull(address.provinceCode()),
                    blankToNull(address.provinceName()),
                    blankToNull(address.cityCode()),
                    blankToNull(address.cityName()),
                    blankToNull(address.districtCode()),
                    blankToNull(address.districtName()),
                    normalizeText(address.detailAddress(), "detailAddress"),
                    shouldDefault
            );
        }

        evictAddresses(profile.memberNo());
        return loadAddress(profile.memberNo(), addressNo)
                .orElseThrow(() -> new BizException("CRM_MEMBER_ADDRESS_SAVE_FAILED", "保存地址失败"));
    }

    public CrmMemberFavoriteView saveFavorite(CrmMemberFavoriteSaveRequest request) {
        CrmMemberProfileView profile = findOrCreateProfile(request.identity());
        String memberNo = profile.memberNo();
        String productId = normalizeText(request.productId(), "productId");
        String productTitle = normalizeText(request.productTitle(), "productTitle");
        String productImageUrl = blankToNull(request.productImageUrl());
        String favoriteNo = "FAV_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_favorite_product (
                            favorite_no, member_no, product_id, product_title, product_image_url,
                            status, created_at, updated_at, deleted, version
                        )
                        VALUES (?, ?, ?, ?, ?, 'ENABLED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, 0)
                        ON CONFLICT (member_no, product_id) DO UPDATE
                           SET product_title = EXCLUDED.product_title,
                               product_image_url = EXCLUDED.product_image_url,
                               status = 'ENABLED',
                               deleted = FALSE,
                               updated_at = CURRENT_TIMESTAMP,
                               version = crm_member_favorite_product.version + 1
                        """,
                favoriteNo,
                memberNo,
                productId,
                productTitle,
                productImageUrl
        );
        refreshFavoriteCount(memberNo);
        evictFavorites(memberNo);
        evictProfile(request.identity());
        return loadFavorite(memberNo, productId)
                .orElseThrow(() -> new BizException("CRM_MEMBER_FAVORITE_SAVE_FAILED", "保存收藏失败"));
    }

    public void deleteAddress(CrmMemberAddressActionRequest request) {
        CrmMemberProfileView profile = findOrCreateProfile(request.identity());
        ensureAddressBelongs(profile.memberNo(), request.addressNo());
        jdbcTemplate.update(
                """
                        UPDATE crm_member_address
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND address_no = ?
                           AND deleted = FALSE
                        """,
                profile.memberNo(),
                request.addressNo().trim()
        );
        evictAddresses(profile.memberNo());
    }

    public void deleteFavorite(CrmMemberFavoriteActionRequest request) {
        CrmMemberProfileView profile = findOrCreateProfile(request.identity());
        String memberNo = profile.memberNo();
        jdbcTemplate.update(
                """
                        UPDATE crm_member_favorite_product
                           SET deleted = TRUE,
                               status = 'DISABLED',
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND product_id = ?
                           AND deleted = FALSE
                           AND status = 'ENABLED'
                        """,
                memberNo,
                normalizeText(request.productId(), "productId")
        );
        refreshFavoriteCount(memberNo);
        evictFavorites(memberNo);
        evictProfile(request.identity());
    }

    public CrmMemberAddressView setDefaultAddress(CrmMemberAddressActionRequest request) {
        CrmMemberProfileView profile = findOrCreateProfile(request.identity());
        String addressNo = request.addressNo().trim();
        ensureAddressBelongs(profile.memberNo(), addressNo);
        clearDefaultAddress(profile.memberNo());
        jdbcTemplate.update(
                """
                        UPDATE crm_member_address
                           SET default_address = TRUE,
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND address_no = ?
                           AND deleted = FALSE
                        """,
                profile.memberNo(),
                addressNo
        );
        evictAddresses(profile.memberNo());
        return loadAddress(profile.memberNo(), addressNo)
                .orElseThrow(() -> new BizException("CRM_MEMBER_ADDRESS_NOT_FOUND", "地址不存在"));
    }

    public CrmMemberCodeView memberCode(CrmMemberIdentity identity) {
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE).withNano(0);
        OffsetDateTime slotStart = resolveMemberCodeSlotStart(now);
        String expectedQrContent = buildMemberCodeToken(profile.memberNo(), slotStart);
        String redisKey = CrmRedisKeys.memberCode(profile.memberNo());
        Duration ttl = resolveMemberCodeCacheTtl(now, slotStart);
        Optional<CrmMemberCodeView> cached = readOne(redisKey, CrmMemberCodeView.class);
        if (cached.isPresent()
                && expectedQrContent.equals(cached.get().qrContent())
                && cached.get().updatedAt() != null
                && !cached.get().updatedAt().isBefore(slotStart)) {
            writeMemberCodeReverseAliases(expectedQrContent, toResolveView(profile));
            return cached.get();
        }

        Optional<LegacyBindRow> legacyBind = loadLegacyBind(profile.memberNo());
        CrmMemberCodeView view = new CrmMemberCodeView(
                profile.memberNo(),
                expectedQrContent,
                legacyBind.isPresent(),
                legacyBind.map(LegacyBindRow::legacyMemberNo).orElse(null),
                slotStart
        );
        writeOne(redisKey, view, ttl);
        writeMemberCodeReverseAliases(expectedQrContent, toResolveView(profile));
        return view;
    }

    public CrmMemberCodeResolveView resolveMemberCode(String qrContent) {
        String normalized = normalizeText(qrContent, "qrContent");
        for (String candidate : MemberCodeCompatibility.lookupCandidates(normalized)) {
            Optional<CrmMemberCodeResolveView> cached = readOne(
                    CrmRedisKeys.memberCodeReverse(candidate),
                    CrmMemberCodeResolveView.class
            );
            if (cached.isPresent()) {
                return cached.get();
            }
        }
        if (MemberCodeCompatibility.isDynamicToken(normalized)) {
            throw new BizException("CRM_MEMBER_CODE_EXPIRED", "会员码已过期，请刷新会员码后重试");
        }
        CrmMemberProfileView profile = loadProfileByMemberNo(normalized)
                .or(() -> loadProfileByLegacyMemberNo(normalized))
                .orElseThrow(() -> new BizException("CRM_MEMBER_CODE_NOT_FOUND", "会员不存在或会员码无效"));
        CrmMemberCodeResolveView resolved = toResolveView(profile);
        writeOne(CrmRedisKeys.memberCodeReverse(normalized), resolved);
        return resolved;
    }

    public CrmLegacyMemberBindView bindLegacyMember(CrmLegacyMemberBindRequest request) {
        String phone = normalizeText(request.phone(), "phone");
        CrmMemberProfileView targetProfile = loadProfileByPhone(DEFAULT_PHONE_COUNTRY_CODE, phone)
                .orElseThrow(() -> new BizException("CRM_LEGACY_MEMBER_NOT_FOUND", "未查询到会员信息"));
        CrmMemberProfileView current = findOrCreateProfile(request.identity());
        if (current.memberNo().equals(targetProfile.memberNo())) {
            return new CrmLegacyMemberBindView(
                    current.memberNo(),
                    resolveLegacyMemberNo(current),
                    phone,
                    true,
                    "已绑定当前会员",
                    OffsetDateTime.now()
            );
        }
        CrmMemberProfileView profile = autoBindLegacyProfile(
                request.identity(),
                new CrmMemberProfileUpdateRequest(null, null, phone, null, null, null, null, null, null, null),
                current,
                targetProfile,
                phone
        );
        String legacyMemberNo = resolveLegacyMemberNo(targetProfile);
        return new CrmLegacyMemberBindView(
                profile.memberNo(),
                legacyMemberNo,
                phone,
                true,
                "绑定成功",
                OffsetDateTime.now()
        );
    }

    public Map<String, Object> kcoinBalance(CrmMemberIdentity identity) {
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        KcoinBalanceRow balance = loadKcoinBalanceForUpdate(profile.memberNo(), false);
        long availableCardCoinCent = Math.max(0L, balance.cardCoinBalanceCent());
        long activityCoinBalanceCent = Math.max(0L, balance.activityCoinBalanceCent());
        long frozenActivityCoinCent = Math.max(0L, balance.frozenBalanceCent());
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("memberNo", profile.memberNo());
        view.put("pointsBalance", yuanAmount(availableCardCoinCent));
        view.put("availablePoints", yuanAmount(availableCardCoinCent));
        view.put("frozenPoints", BigDecimal.ZERO);
        view.put("cardCoinBalanceCent", balance.cardCoinBalanceCent());
        view.put("availableCardCoinCent", availableCardCoinCent);
        view.put("activityCoinBalanceCent", activityCoinBalanceCent);
        view.put("availableActivityCoinCent", activityCoinBalanceCent);
        view.put("frozenActivityCoinCent", frozenActivityCoinCent);
        view.put("totalCoinBalanceCent", availableCardCoinCent + activityCoinBalanceCent + frozenActivityCoinCent);
        view.put("updatedAt", balance.updatedAt());
        return view;
    }

    public PageResult<Map<String, Object>> kcoinLedgers(Map<String, Object> request) {
        Map<String, Object> payload = request == null ? Map.of() : request;
        CrmMemberProfileView profile = findOrCreateProfile(identityFrom(payload.get("identity")));
        int page = Math.max(1, intValue(payload.get("page"), 1));
        int pageSize = Math.min(Math.max(1, intValue(payload.get("pageSize"), 20)), 200);
        String bizType = blankToNull(stringValue(payload.get("bizType")));
        long total = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                          FROM admin_member_growth_record
                         WHERE member_no = ?
                           AND deleted = FALSE
                           AND (? IS NULL OR biz_type = ?)
                        """,
                Long.class,
                profile.memberNo(),
                bizType,
                bizType
        );
        List<Map<String, Object>> list = jdbcTemplate.query(
                """
                        SELECT record_id, biz_type, biz_no, title, COALESCE(points_value, 0) AS points_value,
                               change_type, COALESCE(balance_after, 0) AS balance_after,
                               occurred_at, remark
                          FROM admin_member_growth_record
                         WHERE member_no = ?
                           AND deleted = FALSE
                           AND (? IS NULL OR biz_type = ?)
                         ORDER BY occurred_at DESC, id DESC
                         LIMIT ? OFFSET ?
                        """,
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    long pointsDelta = rs.getLong("points_value");
                    row.put("ledgerNo", rs.getString("record_id"));
                    row.put("bizType", rs.getString("biz_type"));
                    row.put("pointsDelta", pointsDelta);
                    row.put("beforeBalance", rs.getLong("balance_after") - pointsDelta);
                    row.put("afterBalance", rs.getLong("balance_after"));
                    row.put("relatedNo", rs.getString("biz_no"));
                    row.put("title", rs.getString("title"));
                    row.put("changeType", rs.getString("change_type"));
                    row.put("remark", rs.getString("remark"));
                    row.put("createdAt", rs.getObject("occurred_at", OffsetDateTime.class));
                    return row;
                },
                profile.memberNo(),
                bizType,
                bizType,
                pageSize,
                (page - 1) * pageSize
        );
        return new PageResult<>(total, list, page, pageSize);
    }

    public Map<String, Object> kcoinExchange(Map<String, Object> request) {
        Map<String, Object> payload = request == null ? Map.of() : request;
        CrmMemberIdentity identity = identityFrom(payload.get("identity"));
        CrmMemberProfileView profile = findOrCreateProfile(identity);
        String memberNo = profile.memberNo();
        String itemNo = normalizeText(stringValue(payload.get("itemNo")), "itemNo");
        int quantity = Math.max(1, intValue(payload.get("quantity"), 1));
        String idempotencyKey = blankToNull(stringValue(payload.get("idempotencyKey")));
        Optional<Map<String, Object>> idempotent = findKcoinExchange(memberNo, idempotencyKey);
        if (idempotent.isPresent()) {
            return idempotent.get();
        }

        KcoinItemRow item = lockKcoinItem(itemNo);
        Map<String, Object> extraPayload = readExtraPayload(item.extraPayload());
        String couponTemplateId = firstText(
                stringValue(payload.get("couponTemplateId")),
                stringValue(extraPayload.get("couponTemplateId")),
                stringValue(extraPayload.get("exchangeCouponTemplateId"))
        );
        if (!StringUtils.hasText(couponTemplateId)) {
            throw new BizException("COUPON_EXCHANGE_CODE_INVALID", "兑换商品未配置发放券模板");
        }
        int couponQuantity = Math.max(1, intValue(firstNonNull(
                payload.get("couponQuantity"),
                extraPayload.get("couponQuantity"),
                extraPayload.get("exchangeCouponQuantity")
        ), 1));
        long pointsCost = Math.max(0L, item.pointsCost()) * quantity;
        long kcoinCostCent = pointsCost * 100L;
        KcoinBalanceRow balance = loadKcoinBalanceForUpdate(memberNo, true);
        long beforeBalanceCent = balance.cardCoinBalanceCent();
        if (beforeBalanceCent < kcoinCostCent) {
            throw new BizException("POINTS_BALANCE_NOT_ENOUGH", "K 币余额不足");
        }
        if (item.stockAvailable() != null && item.stockAvailable() < quantity) {
            throw new BizException("COUPON_STOCK_NOT_ENOUGH", "兑换商品库存不足");
        }

        String exchangeNo = "KEX_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
        String bizNo = firstText(idempotencyKey, exchangeNo);
        int updatedBalance = jdbcTemplate.update(
                """
                        UPDATE crm_member_profile
                           SET card_coin_balance_cent = COALESCE(card_coin_balance_cent, 0) - ?,
                               card_balance_cent = GREATEST(COALESCE(card_balance_cent, 0) - ?, 0),
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND deleted = FALSE
                           AND COALESCE(card_coin_balance_cent, 0) >= ?
                        """,
                kcoinCostCent,
                kcoinCostCent,
                memberNo,
                kcoinCostCent
        );
        if (updatedBalance <= 0) {
            throw new BizException("POINTS_BALANCE_NOT_ENOUGH", "K 币余额不足");
        }
        if (item.stockAvailable() != null) {
            int updatedStock = jdbcTemplate.update(
                    """
                            UPDATE crm_entry_config_item
                               SET stock_available = stock_available - ?,
                                   exchanged_count = COALESCE(exchanged_count, 0) + ?,
                                   updated_at = CURRENT_TIMESTAMP,
                                   version = version + 1
                             WHERE item_no = ?
                               AND deleted = FALSE
                               AND stock_available >= ?
                            """,
                    quantity,
                    quantity,
                    itemNo,
                    quantity
            );
            if (updatedStock <= 0) {
                throw new BizException("COUPON_STOCK_NOT_ENOUGH", "兑换商品库存不足");
            }
        }

        long afterBalanceCent = beforeBalanceCent - kcoinCostCent;
        String sceneType = promotionSceneTypeForWrite(firstText(
                stringValue(payload.get("sceneType")),
                stringValue(payload.get("businessType")),
                stringValue(extraPayload.get("sceneType")),
                stringValue(extraPayload.get("businessType"))
        ));
        OffsetDateTime expiredAt = parseOptionalTime(firstText(
                stringValue(payload.get("expiredAt")),
                stringValue(payload.get("validEndAt")),
                stringValue(payload.get("endAt")),
                stringValue(extraPayload.get("expiredAt")),
                stringValue(extraPayload.get("validEndAt")),
                stringValue(extraPayload.get("endAt"))
        ));
        List<String> couponNos = issueKcoinCoupons(
                memberNo,
                identity.externalUserId(),
                item,
                couponTemplateId,
                sceneType,
                expiredAt,
                quantity * couponQuantity,
                exchangeNo,
                idempotencyKey,
                extraPayload
        );
        jdbcTemplate.update(
                """
                        INSERT INTO admin_member_growth_record (
                            record_id, member_no, biz_type, biz_no, title, growth_value, points_value,
                            change_type, points_status, balance_after, occurred_at, remark,
                            deleted, created_at, updated_at, version
                        )
                        VALUES (?, ?, 'coupon_exchange', ?, ?, 0, ?, 'decrease', 'COMPLETED', ?,
                                CURRENT_TIMESTAMP, ?, FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
                        """,
                exchangeNo,
                memberNo,
                bizNo,
                "K 币兑换-" + item.itemName(),
                -pointsCost,
                afterBalanceCent / 100L,
                itemNo
        );
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_stat (member_no, favorite_count, coupon_count, distribution_amount_cent)
                        VALUES (?, 0, ?, 0)
                        ON CONFLICT (member_no) DO UPDATE
                           SET coupon_count = crm_member_stat.coupon_count + EXCLUDED.coupon_count
                        """,
                memberNo,
                couponNos.size()
        );
        evictProfile(identity);
        return kcoinExchangeResponse(exchangeNo, itemNo, quantity, couponNos, pointsCost, kcoinCostCent, beforeBalanceCent, afterBalanceCent);
    }

    private Optional<CrmMemberProfileView> loadProfile(String platform, String appId, String externalUserId) {
        try {
            CrmMemberProfileView base = jdbcTemplate.queryForObject(
                    """
                            SELECT p.member_no, p.platform, p.app_id, p.external_user_id, p.nick_name, p.avatar_url,
                                   p.phone, p.id_card_no, p.birthday, p.gender, p.region_code, p.region_name,
                                   p.car_plate_no, p.online_store_url, p.member_scheme_id, p.member_scheme_name,
                                   p.level_code, p.growth_value, COALESCE(p.points_balance, 0) AS points_balance, p.status,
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

    private Optional<CrmMemberProfileView> loadProfileByPhone(String phoneCountryCode, String phone) {
        try {
            CrmMemberProfileView base = jdbcTemplate.queryForObject(
                    """
                            SELECT p.member_no, p.platform, p.app_id, p.external_user_id, p.nick_name, p.avatar_url,
                                   p.phone, p.id_card_no, p.birthday, p.gender, p.region_code, p.region_name,
                                   p.car_plate_no, p.online_store_url, p.member_scheme_id, p.member_scheme_name,
                                   p.level_code, p.growth_value, COALESCE(p.points_balance, 0) AS points_balance, p.status,
                                   p.created_at, p.updated_at,
                                   COALESCE(s.favorite_count, 0) AS favorite_count,
                                   COALESCE(s.coupon_count, 0) AS coupon_count,
                                   COALESCE(s.distribution_amount_cent, 0) AS distribution_amount_cent
                              FROM crm_member_profile p
                              LEFT JOIN crm_member_stat s ON s.member_no = p.member_no
                             WHERE p.phone_country_code = ?
                               AND p.phone = ?
                               AND p.deleted = FALSE
                             ORDER BY p.updated_at DESC
                             LIMIT 1
                            """,
                    this::mapProfile,
                    phoneCountryCode,
                    phone
            );
            return Optional.ofNullable(withLevelInfo(base));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private Optional<CrmMemberProfileView> loadProfileByMemberNo(String memberNo) {
        return loadProfileByMemberNo(memberNo, 1);
    }

    private Optional<CrmMemberProfileView> loadProfileByMemberNo(String memberNo, int levelUpdateRetries) {
        try {
            CrmMemberProfileView base = jdbcTemplate.queryForObject(
                    """
                            SELECT p.member_no, p.platform, p.app_id, p.external_user_id, p.nick_name, p.avatar_url,
                                   p.phone, p.id_card_no, p.birthday, p.gender, p.region_code, p.region_name,
                                   p.car_plate_no, p.online_store_url, p.member_scheme_id, p.member_scheme_name,
                                   p.level_code, p.growth_value, COALESCE(p.points_balance, 0) AS points_balance, p.status,
                                   p.created_at, p.updated_at,
                                   COALESCE(s.favorite_count, 0) AS favorite_count,
                                   COALESCE(s.coupon_count, 0) AS coupon_count,
                                   COALESCE(s.distribution_amount_cent, 0) AS distribution_amount_cent
                              FROM crm_member_profile p
                              LEFT JOIN crm_member_stat s ON s.member_no = p.member_no
                             WHERE p.member_no = ?
                               AND p.deleted = FALSE
                            """,
                    this::mapProfile,
                    memberNo
            );
            return Optional.ofNullable(withLevelInfo(base, levelUpdateRetries));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private Optional<CrmMemberProfileView> loadProfileByLegacyMemberNo(String legacyMemberNo) {
        try {
            String memberNo = jdbcTemplate.queryForObject(
                    """
                            SELECT member_no
                              FROM crm_legacy_member_bind
                             WHERE legacy_member_no = ?
                               AND bind_status = 'BOUND'
                             ORDER BY updated_at DESC
                             LIMIT 1
                            """,
                    String.class,
                    legacyMemberNo
            );
            return StringUtils.hasText(memberNo) ? loadProfileByMemberNo(memberNo) : Optional.empty();
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private CrmMemberCodeResolveView toResolveView(CrmMemberProfileView profile) {
        return new CrmMemberCodeResolveView(
                profile.memberNo(),
                profile.platform(),
                profile.appId(),
                profile.externalUserId(),
                profile.nickName(),
                profile.phone(),
                profile.idCardNo(),
                profile.levelCode(),
                profile.levelName()
        );
    }

    private CrmMemberProfileView withLevelInfo(CrmMemberProfileView profile) {
        return withLevelInfo(profile, 1);
    }

    private CrmMemberProfileView withLevelInfo(CrmMemberProfileView profile, int levelUpdateRetries) {
        List<CrmMemberLevelRuleView> levels = findActiveLevels(profile.memberSchemeId(), profile.levelCode());
        boolean legacyMember = isLegacyMemberNo(profile.memberNo());
        Optional<CrmMemberLevelRuleView> persistedLegacyLevel = legacyMember
                ? levels.stream()
                        .filter(level -> level.levelCode().equalsIgnoreCase(profile.levelCode()))
                        .findFirst()
                : Optional.empty();
        CrmMemberLevelRuleView current;
        if (legacyMember) {
            current = persistedLegacyLevel.orElseGet(() -> persistedLevelFallback(profile));
        } else {
            CrmMemberLevelRuleView growthLevel = levels.stream()
                    .filter(level -> profile.growthValue() >= level.growthThreshold())
                    .reduce((first, second) -> second)
                    .orElseGet(() -> levels.isEmpty()
                            ? new CrmMemberLevelRuleView("L1", "初级会员", 1, 0, "#FFC23D", "", 0, "ENABLED", "", null, null)
                            : levels.get(0));
            // 最新人工调级作为等级下限，保留成长值正常升级和非人工会员的降级。
            String manualLevelCode = memberLevelMapper.findLatestManualLevelCode(profile.memberNo());
            current = levels.stream()
                    .filter(level -> level.levelCode().equalsIgnoreCase(manualLevelCode))
                    .filter(level -> level.levelNo() > growthLevel.levelNo())
                    .findFirst()
                    .orElse(growthLevel);
        }
        if (!legacyMember && !current.levelCode().equals(profile.levelCode())) {
            int updated = memberLevelMapper.updateLevelIfUnchanged(
                    profile.memberNo(), current.levelCode(), profile.levelCode(),
                    profile.growthValue(), profile.updatedAt()
            );
            if (updated == 0) {
                // 避免旧查询覆盖同时发生的后台调级或成长值变更，也不缓存旧等级。
                if (levelUpdateRetries <= 0) {
                    throw new BizException("CRM_MEMBER_LEVEL_CONCURRENT_UPDATE", "会员等级正在更新，请重试");
                }
                return loadProfileByMemberNo(profile.memberNo(), levelUpdateRetries - 1)
                        .orElseThrow(() -> new BizException("CRM_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在"));
            }
        }
        Optional<CrmMemberLevelRuleView> next = legacyMember && persistedLegacyLevel.isEmpty()
                ? Optional.empty()
                : levels.stream()
                        .filter(level -> level.levelNo() > current.levelNo())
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
                profile.memberSchemeId(),
                profile.memberSchemeName(),
                current.levelCode(),
                current.levelName(),
                current.levelNo(),
                current.badgeColor(),
                current.iconUrl(),
                profile.growthValue(),
                next.map(CrmMemberLevelRuleView::levelCode).orElse(null),
                next.map(CrmMemberLevelRuleView::levelName).orElse(null),
                next.map(CrmMemberLevelRuleView::growthThreshold).orElse(null),
                profile.pointsBalance(),
                profile.couponCount(),
                profile.favoriteCount(),
                profile.distributionAmountCent(),
                profile.status(),
                profile.createdAt(),
                profile.updatedAt()
        );
    }

    private boolean isLegacyMemberNo(String memberNo) {
        String normalizedMemberNo = blankToNull(memberNo);
        return normalizedMemberNo != null
                && normalizedMemberNo.regionMatches(true, 0, "LEGACY_", 0, "LEGACY_".length());
    }

    private CrmMemberLevelRuleView persistedLevelFallback(CrmMemberProfileView profile) {
        return new CrmMemberLevelRuleView(
                profile.levelCode(),
                StringUtils.hasText(profile.levelName()) ? profile.levelName() : profile.levelCode(),
                profile.levelNo(),
                0,
                profile.badgeColor(),
                profile.iconUrl(),
                profile.levelNo(),
                "ENABLED",
                "",
                null,
                null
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
                rs.getString("member_scheme_id"),
                rs.getString("member_scheme_name"),
                rs.getString("level_code"),
                "",
                0,
                "",
                "",
                rs.getLong("growth_value"),
                null,
                null,
                null,
                rs.getLong("points_balance"),
                rs.getInt("coupon_count"),
                rs.getInt("favorite_count"),
                rs.getLong("distribution_amount_cent"),
                rs.getString("status"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private Set<String> schemeLevelCodes(String memberSchemeId, String fallbackLevelCode) {
        String normalizedSchemeId = blankToNull(memberSchemeId);
        if (!StringUtils.hasText(normalizedSchemeId)) {
            return Set.of();
        }
        List<String> rows = jdbcTemplate.queryForList(
                """
                        SELECT DISTINCT level_code
                          FROM (
                                SELECT jsonb_array_elements_text(COALESCE(gs.level_codes, '[]'::jsonb)) AS level_code
                                  FROM admin_member_growth_scheme gs
                                 WHERE gs.deleted = FALSE
                                   AND gs.member_scheme_id = ?
                                UNION
                                SELECT jsonb_array_elements_text(COALESCE(gs.level_codes, '[]'::jsonb)) AS level_code
                                  FROM admin_member_scheme ms
                                  JOIN admin_member_growth_scheme gs
                                    ON gs.scheme_id = NULLIF(ms.growth_policy ->> 'linkedGrowthSchemeId', '')
                                   AND gs.deleted = FALSE
                                 WHERE ms.scheme_id = ?
                                   AND ms.deleted = FALSE
                               ) scheme_levels
                         WHERE level_code IS NOT NULL
                        """,
                String.class,
                normalizedSchemeId,
                normalizedSchemeId
        );
        LinkedHashSet<String> levelCodes = new LinkedHashSet<>();
        for (String row : rows) {
            String code = blankToNull(row);
            if (code != null) {
                levelCodes.add(code);
            }
        }
        String fallbackCode = blankToNull(fallbackLevelCode);
        if (levelCodes.isEmpty() && fallbackCode != null) {
            levelCodes.add(fallbackCode);
        }
        return levelCodes;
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

    private List<CrmMemberGrowthLevelView> mapGrowthLevels(List<CrmMemberLevelRuleView> levels) {
        return levels.stream()
                .map(level -> new CrmMemberGrowthLevelView(
                        level.levelCode(),
                        level.levelNo(),
                        level.levelName(),
                        level.growthThreshold(),
                        blankToNull(level.badgeColor())
                ))
                .toList();
    }

    private List<String> buildGrowthRuleIntro(CrmMemberProfileView profile, List<CrmMemberLevelRuleView> levels) {
        List<String> intro = new ArrayList<>();
        intro.add("成长值达到对应等级门槛后立即升级，等级门槛以当前会员等级配置为准。");
        levels.stream()
                .filter(level -> level.levelNo() > profile.levelNo())
                .filter(level -> level.growthThreshold() > profile.growthValue())
                .findFirst()
                .ifPresentOrElse(
                        nextLevel -> intro.add("当前成长值 " + profile.growthValue()
                                + "，距离" + nextLevel.levelName()
                                + "还差 " + Math.max(0L, nextLevel.growthThreshold() - profile.growthValue()) + "。"),
                        () -> intro.add("当前已为最高会员等级。")
                );
        return intro;
    }

    private List<CrmMemberGrowthRuleSectionView> buildGrowthRuleSections(List<CrmMemberLevelRuleView> levels) {
        return levels.stream()
                .map(level -> new CrmMemberGrowthRuleSectionView(
                        level.levelCode(),
                        level.levelName(),
                        growthRuleContent(level)
                ))
                .toList();
    }

    private String growthRuleContent(CrmMemberLevelRuleView level) {
        StringBuilder content = new StringBuilder("成长值达到 ")
                .append(level.growthThreshold())
                .append(" 可升级为")
                .append(level.levelName())
                .append("。");
        if (StringUtils.hasText(level.description())) {
            content.append(level.description().trim());
        }
        return content.toString();
    }

    private List<CrmMemberGrowthRecordView> growthRecords(String memberNo, int limit) {
        return jdbcTemplate.query(
                """
                        SELECT record_id, title, biz_type, COALESCE(growth_value, 0) AS growth_value, occurred_at
                          FROM admin_member_growth_record
                         WHERE member_no = ?
                           AND deleted = FALSE
                           AND COALESCE(growth_value, 0) <> 0
                         ORDER BY occurred_at DESC, id DESC
                         LIMIT ?
                        """,
                (rs, rowNum) -> new CrmMemberGrowthRecordView(
                        rs.getString("record_id"),
                        firstText(rs.getString("title"), rs.getString("biz_type"), "成长值变动"),
                        rs.getLong("growth_value"),
                        rs.getObject("occurred_at", OffsetDateTime.class)
                ),
                memberNo,
                limit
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

    private CrmMemberFavoriteView mapFavorite(ResultSet rs, int rowNum) throws SQLException {
        return new CrmMemberFavoriteView(
                rs.getString("favorite_no"),
                rs.getString("member_no"),
                rs.getString("product_id"),
                rs.getString("product_title"),
                rs.getString("product_image_url"),
                rs.getString("status"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private Optional<CrmMemberAddressView> loadAddress(String memberNo, String addressNo) {
        try {
            CrmMemberAddressView address = jdbcTemplate.queryForObject(
                    """
                            SELECT address_no, member_no, contact_name, phone, province_code, province_name,
                                   city_code, city_name, district_code, district_name, detail_address,
                                   default_address, status, created_at, updated_at
                              FROM crm_member_address
                             WHERE member_no = ?
                               AND address_no = ?
                               AND deleted = FALSE
                            """,
                    this::mapAddress,
                    memberNo,
                    addressNo
            );
            return Optional.ofNullable(address);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private Optional<CrmMemberFavoriteView> loadFavorite(String memberNo, String productId) {
        try {
            CrmMemberFavoriteView favorite = jdbcTemplate.queryForObject(
                    """
                            SELECT favorite_no, member_no, product_id, product_title, product_image_url,
                                   status, created_at, updated_at
                              FROM crm_member_favorite_product
                             WHERE member_no = ?
                               AND product_id = ?
                               AND status = 'ENABLED'
                               AND deleted = FALSE
                            """,
                    this::mapFavorite,
                    memberNo,
                    productId
            );
            return Optional.ofNullable(favorite);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private void ensureAddressBelongs(String memberNo, String addressNo) {
        if (loadAddress(memberNo, addressNo.trim()).isEmpty()) {
            throw new BizException("CRM_MEMBER_ADDRESS_NOT_FOUND", "地址不存在");
        }
    }

    private void clearDefaultAddress(String memberNo) {
        jdbcTemplate.update(
                """
                        UPDATE crm_member_address
                           SET default_address = FALSE,
                               updated_at = CURRENT_TIMESTAMP,
                               version = version + 1
                         WHERE member_no = ?
                           AND default_address = TRUE
                           AND deleted = FALSE
                        """,
                memberNo
        );
    }

    private void refreshFavoriteCount(String memberNo) {
        jdbcTemplate.update(
                """
                        INSERT INTO crm_member_stat (member_no, favorite_count, coupon_count, distribution_amount_cent)
                        VALUES (
                            ?,
                            (
                                SELECT COUNT(*)
                                  FROM crm_member_favorite_product
                                 WHERE member_no = ?
                                   AND status = 'ENABLED'
                                   AND deleted = FALSE
                            ),
                            0,
                            0
                        )
                        ON CONFLICT (member_no) DO UPDATE
                           SET favorite_count = EXCLUDED.favorite_count,
                               updated_at = CURRENT_TIMESTAMP,
                               version = crm_member_stat.version + 1
                        """,
                memberNo,
                memberNo
        );
    }

    private KcoinBalanceRow loadKcoinBalanceForUpdate(String memberNo, boolean forUpdate) {
        String sql = """
                SELECT COALESCE(card_coin_balance_cent, 0) AS card_coin_balance_cent,
                       COALESCE(activity_balance_cent, gift_balance_cent, 0) AS activity_coin_balance_cent,
                       COALESCE(frozen_balance_cent, 0) AS frozen_balance_cent,
                       updated_at
                  FROM crm_member_profile
                 WHERE member_no = ?
                   AND deleted = FALSE
                """ + (forUpdate ? " FOR UPDATE" : "");
        return jdbcTemplate.queryForObject(
                sql,
                (rs, rowNum) -> new KcoinBalanceRow(
                        rs.getLong("card_coin_balance_cent"),
                        rs.getLong("activity_coin_balance_cent"),
                        rs.getLong("frozen_balance_cent"),
                        rs.getObject("updated_at", OffsetDateTime.class)
                ),
                memberNo
        );
    }

    private KcoinItemRow lockKcoinItem(String itemNo) {
        try {
            return jdbcTemplate.queryForObject(
                    """
                            SELECT item_no, item_name, item_type, COALESCE(points_cost, 0) AS points_cost,
                                   stock_available, extra_payload
                              FROM crm_entry_config_item
                             WHERE item_no = ?
                               AND item_type = 'EXCHANGE'
                               AND status = 'ENABLED'
                               AND deleted = FALSE
                               AND (start_at IS NULL OR start_at <= CURRENT_TIMESTAMP)
                               AND (end_at IS NULL OR end_at > CURRENT_TIMESTAMP)
                             FOR UPDATE
                            """,
                    (rs, rowNum) -> new KcoinItemRow(
                            rs.getString("item_no"),
                            rs.getString("item_name"),
                            rs.getString("item_type"),
                            rs.getLong("points_cost"),
                            nullableInteger(rs, "stock_available"),
                            rs.getString("extra_payload")
                    ),
                    itemNo
            );
        } catch (EmptyResultDataAccessException ex) {
            throw new BizException("COUPON_EXCHANGE_CODE_INVALID", "兑换商品不存在或未启用");
        }
    }

    private Optional<Map<String, Object>> findKcoinExchange(String memberNo, String idempotencyKey) {
        if (!StringUtils.hasText(idempotencyKey)) {
            return Optional.empty();
        }
        try {
            ExchangeLedgerRow ledger = jdbcTemplate.queryForObject(
                    """
                            SELECT record_id, ABS(COALESCE(points_value, 0)) AS points_cost,
                                   COALESCE(balance_after, 0) AS after_balance
                              FROM admin_member_growth_record
                             WHERE member_no = ?
                               AND biz_type = 'coupon_exchange'
                               AND biz_no = ?
                               AND deleted = FALSE
                             ORDER BY id DESC
                             LIMIT 1
                            """,
                    (rs, rowNum) -> new ExchangeLedgerRow(
                            rs.getString("record_id"),
                            rs.getLong("points_cost"),
                            rs.getLong("after_balance")
                    ),
                    memberNo,
                    idempotencyKey
            );
            if (ledger == null) {
                return Optional.empty();
            }
            long kcoinCostCent = ledger.pointsCost() * 100L;
            long afterBalanceCent = ledger.afterBalance() * 100L;
            List<String> couponNos = jdbcTemplate.queryForList(
                    """
                            SELECT coupon_instance_no
                              FROM crm_member_coupon_instance
                             WHERE source_task_no = ?
                               AND member_no = ?
                               AND deleted = FALSE
                             ORDER BY id ASC
                            """,
                    String.class,
                    ledger.exchangeNo(),
                    memberNo
            );
            Map<String, Object> response = kcoinExchangeResponse(
                    ledger.exchangeNo(),
                    null,
                    0,
                    couponNos,
                    ledger.pointsCost(),
                    kcoinCostCent,
                    afterBalanceCent + kcoinCostCent,
                    afterBalanceCent
            );
            response.put("idempotent", true);
            return Optional.of(response);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    private List<String> issueKcoinCoupons(
            String memberNo,
            String userId,
            KcoinItemRow item,
            String couponTemplateId,
            String sceneType,
            OffsetDateTime expiredAt,
            int totalCoupons,
            String exchangeNo,
            String idempotencyKey,
            Map<String, Object> extraPayload
    ) {
        List<String> couponNos = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();
        for (int index = 0; index < totalCoupons; index++) {
            String couponNo = BusinessNoGenerator.nextCouponNo();
            String couponIdempotencyKey = exchangeNo + "_" + (index + 1);
            Map<String, Object> payload = new LinkedHashMap<>(extraPayload);
            payload.put("source", "exchange");
            payload.put("sourceId", exchangeNo);
            payload.put("sourceName", "K 币兑换");
            payload.put("itemNo", item.itemNo());
            payload.put("itemName", item.itemName());
            payload.put("exchangeNo", exchangeNo);
            payload.put("idempotencyKey", idempotencyKey);
            payload.put("couponTemplateId", couponTemplateId);
            payload.put("sceneType", sceneType);
            payload.put("operationRecords", List.of(Map.of(
                    "operationType", "exchange",
                    "operationName", "K 币兑换发券",
                    "operatedAt", now.toString()
            )));
            int inserted = jdbcTemplate.update(
                    """
                            INSERT INTO crm_member_coupon_instance (
                                coupon_instance_no, idempotency_key, source_task_no, source_recipient_no,
                                member_no, template_no, coupon_code, scene_type, issue_channel,
                                coupon_status, issued_at, extra_payload, created_at, updated_at, deleted, version
                            )
                            VALUES (?, ?, ?, ?, ?, ?, '', ?, 'EXCHANGE',
                                    'AVAILABLE', CURRENT_TIMESTAMP, CAST(? AS jsonb),
                                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, 0)
                            ON CONFLICT (idempotency_key) DO NOTHING
                            """,
                    couponNo,
                    couponIdempotencyKey,
                    exchangeNo,
                    memberNo + "_" + (index + 1),
                    memberNo,
                    couponTemplateId,
                    sceneType,
                    writeJson(payload)
            );
            if (inserted > 0) {
                couponNos.add(couponNo);
                syncPromotionMemberCoupon(couponNo, couponTemplateId, userId, sceneType, expiredAt, now);
            }
        }
        if (couponNos.isEmpty()) {
            throw new BizException("COUPON_EXCHANGE_REPEATED", "兑换请求已处理，请刷新券包");
        }
        return couponNos;
    }

    private void syncPromotionMemberCoupon(
            String couponNo,
            String templateNo,
            String userId,
            String sceneType,
            OffsetDateTime expiredAt,
            OffsetDateTime now
    ) {
        if (!StringUtils.hasText(userId)) {
            return;
        }
        jdbcTemplate.update(
                """
                        INSERT INTO promotion_member_coupon (
                            coupon_no, template_no, user_id, scene_type, coupon_status,
                            issued_at, expired_at, source, source_name, package_no, refund_return_status,
                            created_at, updated_at, version
                        )
                        VALUES (?, ?, ?, ?, 'AVAILABLE', ?, ?, 'kcoin', 'K 币兑换', NULL, 'none', ?, ?, 0)
                        ON CONFLICT (coupon_no) DO UPDATE
                           SET template_no = EXCLUDED.template_no,
                               user_id = EXCLUDED.user_id,
                               scene_type = EXCLUDED.scene_type,
                               source = EXCLUDED.source,
                               source_name = EXCLUDED.source_name,
                               package_no = EXCLUDED.package_no,
                               refund_return_status = COALESCE(EXCLUDED.refund_return_status, promotion_member_coupon.refund_return_status),
                               coupon_status = CASE
                                   WHEN promotion_member_coupon.coupon_status IN ('LOCKED', 'USED')
                                       THEN promotion_member_coupon.coupon_status
                                   ELSE EXCLUDED.coupon_status
                               END,
                               expired_at = COALESCE(EXCLUDED.expired_at, promotion_member_coupon.expired_at),
                               updated_at = EXCLUDED.updated_at,
                               version = promotion_member_coupon.version + 1
                        """,
                couponNo,
                templateNo,
                userId.trim(),
                promotionSceneTypeForWrite(sceneType),
                now,
                expiredAt,
                now,
                now
        );
    }

    private Map<String, Object> kcoinExchangeResponse(
            String exchangeNo,
            String itemNo,
            int quantity,
            List<String> couponNos,
            long pointsCost,
            long kcoinCostCent,
            long beforeBalanceCent,
            long afterBalanceCent
    ) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("exchangeNo", exchangeNo);
        response.put("itemNo", itemNo);
        response.put("quantity", quantity);
        response.put("couponNos", couponNos);
        response.put("packageNos", List.of());
        response.put("pointsCost", pointsCost);
        response.put("kcoinCostCent", kcoinCostCent);
        response.put("beforeBalance", yuanAmount(beforeBalanceCent));
        response.put("afterBalance", yuanAmount(afterBalanceCent));
        response.put("pointsBalance", yuanAmount(afterBalanceCent));
        response.put("beforeCardCoinBalanceCent", beforeBalanceCent);
        response.put("afterCardCoinBalanceCent", afterBalanceCent);
        return response;
    }

    private BigDecimal yuanAmount(long cent) {
        return BigDecimal.valueOf(Math.max(0L, cent), 2).setScale(2, RoundingMode.HALF_UP);
    }

    private CrmMemberIdentity identityFrom(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            throw new BizException("CRM_MEMBER_IDENTITY_INVALID", "缺少会员身份");
        }
        return new CrmMemberIdentity(
                stringValue(map.get("platform")),
                stringValue(map.get("appId")),
                stringValue(map.get("externalUserId"))
        );
    }

    private Map<String, Object> readExtraPayload(String value) {
        if (!StringUtils.hasText(value)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(value, MAP_TYPE);
        } catch (Exception ex) {
            throw new BizException("CRM_ENTRY_EXTRA_PAYLOAD_INVALID", "兑换商品扩展配置不是合法 JSON");
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (Exception ex) {
            throw new BizException("CRM_MEMBER_JSON_INVALID", "会员 JSON 序列化失败");
        }
    }

    private Optional<LegacyBindRow> loadLegacyBind(String memberNo) {
        String redisKey = CrmRedisKeys.legacyBind(memberNo);
        Optional<LegacyBindRow> cached = readOne(redisKey, LegacyBindRow.class);
        if (cached.isPresent()) {
            return cached;
        }
        try {
            LegacyBindRow loaded = jdbcTemplate.queryForObject(
                    """
                            SELECT member_no, phone, legacy_member_no, bind_status, updated_at
                              FROM crm_legacy_member_bind
                             WHERE member_no = ?
                               AND bind_status = 'BOUND'
                            """,
                    (rs, rowNum) -> new LegacyBindRow(
                            rs.getString("member_no"),
                            rs.getString("phone"),
                            rs.getString("legacy_member_no"),
                            rs.getString("bind_status"),
                            rs.getObject("updated_at", OffsetDateTime.class)
                    ),
                    memberNo
            );
            if (loaded != null) {
                writeOne(redisKey, loaded);
            }
            return Optional.ofNullable(loaded);
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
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
        writeOne(redisKey, value, CACHE_TTL);
    }

    private void writeOne(String redisKey, Object value, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(value), ttl);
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

    private void evictProfile(String platform, String appId, String externalUserId) {
        if (!StringUtils.hasText(platform) || !StringUtils.hasText(appId) || !StringUtils.hasText(externalUserId)) {
            return;
        }
        redisTemplate.delete(CrmRedisKeys.memberProfile(
                platform.trim().toUpperCase(Locale.ROOT),
                appId.trim(),
                externalUserId.trim()
        ));
    }

    private void evictAddresses(String memberNo) {
        redisTemplate.delete(CrmRedisKeys.memberAddresses(memberNo));
    }

    private OffsetDateTime resolveMemberCodeSlotStart(OffsetDateTime now) {
        long slotOffset = Math.floorMod(now.toEpochSecond(), MEMBER_CODE_REFRESH_INTERVAL.getSeconds());
        return now.minusSeconds(slotOffset).withNano(0);
    }

    private Duration resolveMemberCodeCacheTtl(OffsetDateTime now, OffsetDateTime slotStart) {
        Duration ttl = Duration.between(now, slotStart.plus(MEMBER_CODE_REFRESH_INTERVAL));
        if (ttl.isNegative() || ttl.isZero()) {
            return Duration.ofSeconds(1);
        }
        return ttl.plusSeconds(1);
    }

    private void writeMemberCodeReverseAliases(String canonicalToken, CrmMemberCodeResolveView view) {
        for (String alias : MemberCodeCompatibility.issuedAliases(canonicalToken)) {
            writeOne(CrmRedisKeys.memberCodeReverse(alias), view, MEMBER_CODE_RESOLVE_TTL);
        }
    }

    private String buildMemberCodeToken(String memberNo, OffsetDateTime slotStart) {
        String tokenSeed = memberNo + ":" + slotStart.toEpochSecond();
        UUID tokenUuid = UUID.nameUUIDFromBytes(tokenSeed.getBytes(StandardCharsets.UTF_8));
        return MemberCodeCompatibility.shortToken(tokenUuid);
    }

    private void evictFavorites(String memberNo) {
        redisTemplate.delete(CrmRedisKeys.memberFavorites(memberNo));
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

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String firstText(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String promotionSceneTypeForWrite(String value) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            return "ALL";
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "ticket", "ticketing", "门票", "票务" -> "TICKET";
            case "mall", "shop", "retail", "商城", "零售" -> "MALL";
            case "hotel", "酒店" -> "HOTEL";
            case "dining", "restaurant", "餐饮" -> "DINING";
            case "all", "全部", "全场景" -> "ALL";
            default -> {
                String upper = normalized.toUpperCase(Locale.ROOT);
                if ("TICKET".equals(upper)
                        || "MALL".equals(upper)
                        || "HOTEL".equals(upper)
                        || "DINING".equals(upper)
                        || "ALL".equals(upper)) {
                    yield upper;
                }
                yield "ALL";
            }
        };
    }

    private OffsetDateTime parseOptionalTime(String value) {
        String text = blankToNull(value);
        if (text == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(text, API_SECOND_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(text, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private Object firstNonNull(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private int intValue(Object value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private Integer nullableInteger(ResultSet rs, String columnName) throws SQLException {
        int value = rs.getInt(columnName);
        return rs.wasNull() ? null : value;
    }

    private record LegacyBindRow(
            String memberNo,
            String phone,
            String legacyMemberNo,
            String bindStatus,
            OffsetDateTime updatedAt
    ) {
    }

    private record KcoinBalanceRow(
            long cardCoinBalanceCent,
            long activityCoinBalanceCent,
            long frozenBalanceCent,
            OffsetDateTime updatedAt
    ) {
    }

    private record KcoinItemRow(
            String itemNo,
            String itemName,
            String itemType,
            long pointsCost,
            Integer stockAvailable,
            String extraPayload
    ) {
    }

    private record ExchangeLedgerRow(String exchangeNo, long pointsCost, long afterBalance) {
    }
}
