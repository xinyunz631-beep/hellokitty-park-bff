package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.menu.mapper.MiniProgramAdRuntimeMapper;
import com.example.hellokitty.menu.mapper.MiniProgramAdRuntimeMapper.AdRow;
import com.example.hellokitty.menu.mapper.MiniProgramAdRuntimeMapper.PageRow;
import com.example.hellokitty.menu.mapper.MiniProgramAdRuntimeMapper.SlotRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.miniapp.MiniProgramAdFieldConfigView;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeRequest;
import com.example.hellokitty.common.miniapp.MiniProgramAdLikeStateView;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageView;
import com.example.hellokitty.common.miniapp.MiniProgramAdSlotView;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.miniapp.MiniProgramPageSlotAdsView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 小程序广告配置仓库。
 */
@Repository
public class MiniProgramAdRuntimeRepository {

    private static final Logger log = LoggerFactory.getLogger(MiniProgramAdRuntimeRepository.class);

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final Set<String> ENABLED_STATUS = Set.of("ENABLED", "DISABLED");

    private static final Set<String> JUMP_TYPES = Set.of("currentMiniProgram", "otherMiniProgram", "h5", "custom");

    private static final MiniProgramAdFieldConfigView DEFAULT_FIELD_CONFIG = new MiniProgramAdFieldConfigView(
            List.of("title", "backgroundImage", "jumpConfig"),
            Map.of(
                    "backgroundImage", Map.of("showName", "背景图", "width", 750, "height", 320, "maxSizeKb", 600, "required", false),
                    "materialImage", Map.of("showName", "内容图", "width", 520, "height", 360, "maxSizeKb", 600, "required", false),
                    "iconImage", Map.of("showName", "图标", "width", 160, "height", 160, "maxSizeKb", 300, "required", false)
            )
    );

    private final MiniProgramAdRuntimeMapper miniProgramAdMapper;

    private final ObjectMapper objectMapper;

    public MiniProgramAdRuntimeRepository(MiniProgramAdRuntimeMapper miniProgramAdMapper, ObjectMapper objectMapper) {
        this.miniProgramAdMapper = miniProgramAdMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<MiniProgramAdPageView> findPages(String keyword, String pageCode, String status, int page, int size) {
        PageWindow window = pageWindow(page, size);
        long total = miniProgramAdMapper.countPages(trimToNull(keyword), trimToNull(pageCode), normalizeOptionalStatus(status));
        List<MiniProgramAdPageView> list = miniProgramAdMapper.findPageRows(
                        trimToNull(keyword),
                        trimToNull(pageCode),
                        normalizeOptionalStatus(status),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toPageView)
                .toList();
        return new PageResult<>(total, list);
    }

    public Optional<MiniProgramAdPageView> findPage(String identity) {
        return Optional.ofNullable(miniProgramAdMapper.findPageRowByIdentity(normalizeCode(identity, "pageId")))
                .map(this::toPageView);
    }

    public MiniProgramAdPageView upsertPage(
            String pageCode,
            String pageName,
            MiniProgramAdFieldConfigView fieldConfig,
            Integer sortOrder,
            String status,
            String description,
            String updatedBy
    ) {
        String normalizedPageCode = normalizeCode(pageCode, "pageCode");
        String operator = normalizeOperator(updatedBy);
        OffsetDateTime now = OffsetDateTime.now();
        miniProgramAdMapper.upsertPage(
                "MP_PAGE_" + normalizedPageCode,
                normalizedPageCode,
                requireText(pageName, "pageName"),
                serializeFieldConfig(fieldConfig),
                sortValue(sortOrder),
                normalizeStatus(status),
                trimToNull(description),
                operator,
                operator,
                now
        );
        return findPage(normalizedPageCode)
                .orElseThrow(() -> new IllegalStateException("保存小程序广告页面后无法读取"));
    }

    public void updatePageStatus(String identity, String status, String updatedBy) {
        PageRow page = resolvePage(identity, null);
        int affected = miniProgramAdMapper.updatePageStatus(
                page.pageCode(),
                normalizeStatus(status),
                normalizeOperator(updatedBy)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND", "小程序广告页面不存在");
        }
    }

    public void deletePage(String identity, String updatedBy) {
        PageRow page = resolvePage(identity, null);
        int affected = miniProgramAdMapper.deletePage(page.pageCode(), normalizeOperator(updatedBy));
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND", "小程序广告页面不存在");
        }
    }

    public PageResult<MiniProgramAdSlotView> findSlots(
            String keyword,
            String pageId,
            String pageCode,
            String status,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        long total = miniProgramAdMapper.countSlots(
                trimToNull(keyword),
                trimToNull(pageId),
                trimToNull(pageCode),
                normalizeOptionalStatus(status)
        );
        List<MiniProgramAdSlotView> list = miniProgramAdMapper.findSlotRows(
                        trimToNull(keyword),
                        trimToNull(pageId),
                        trimToNull(pageCode),
                        normalizeOptionalStatus(status),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toSlotView)
                .toList();
        return new PageResult<>(total, list);
    }

    public Optional<MiniProgramAdSlotView> findSlot(String identity) {
        return Optional.ofNullable(miniProgramAdMapper.findSlotRowByIdentity(normalizeCode(identity, "slotId")))
                .map(this::toSlotView);
    }

    public MiniProgramAdSlotView upsertSlot(
            String pageId,
            String pageCode,
            String slotCode,
            String slotName,
            MiniProgramAdFieldConfigView fieldConfig,
            Integer sortOrder,
            String status,
            String description,
            String updatedBy
    ) {
        PageRow page = resolvePage(pageId, pageCode);
        String normalizedSlotCode = normalizeCode(slotCode, "slotCode");
        String operator = normalizeOperator(updatedBy);
        OffsetDateTime now = OffsetDateTime.now();
        miniProgramAdMapper.upsertSlot(
                "MP_SLOT_" + normalizedSlotCode,
                page.pageCode(),
                normalizedSlotCode,
                requireText(slotName, "slotName"),
                serializeFieldConfig(fieldConfig),
                sortValue(sortOrder),
                normalizeStatus(status),
                trimToNull(description),
                operator,
                operator,
                now
        );
        return findSlot(normalizedSlotCode)
                .orElseThrow(() -> new IllegalStateException("保存小程序广告资源位后无法读取"));
    }

    public void updateSlotStatus(String identity, String status, String updatedBy) {
        SlotRow slot = resolveSlot(identity, null, null);
        int affected = miniProgramAdMapper.updateSlotStatus(
                slot.slotCode(),
                normalizeStatus(status),
                normalizeOperator(updatedBy)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND", "小程序广告资源位不存在");
        }
    }

    public void deleteSlot(String identity, String updatedBy) {
        SlotRow slot = resolveSlot(identity, null, null);
        int affected = miniProgramAdMapper.deleteSlot(
                slot.pageCode(),
                slot.slotCode(),
                normalizeOperator(updatedBy)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND", "小程序广告资源位不存在");
        }
    }

    public PageResult<MiniProgramAdView> findAds(
            String keyword,
            String pageId,
            String pageCode,
            String slotId,
            String status,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        long total = miniProgramAdMapper.countAds(
                trimToNull(keyword),
                trimToNull(pageId),
                trimToNull(pageCode),
                trimToNull(slotId),
                normalizeOptionalStatus(status)
        );
        List<MiniProgramAdView> list = miniProgramAdMapper.findAdRows(
                        trimToNull(keyword),
                        trimToNull(pageId),
                        trimToNull(pageCode),
                        trimToNull(slotId),
                        normalizeOptionalStatus(status),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toAdView)
                .toList();
        return new PageResult<>(total, list);
    }

    public MiniProgramAdPageAdsResponse findPageAds(String pageCode, boolean visibleOnly) {
        String normalizedPageCode = normalizeCode(pageCode, "pageCode");
        PageRow page = visibleOnly
                ? miniProgramAdMapper.findVisiblePageRow(normalizedPageCode)
                : miniProgramAdMapper.findPageRow(normalizedPageCode);
        if (page == null) {
            throw new BizException("ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND", "小程序广告页面不存在或不可见");
        }

        List<SlotRow> slots = visibleOnly
                ? miniProgramAdMapper.findVisibleSlotsByPageCode(normalizedPageCode)
                : miniProgramAdMapper.findSlotsByPageCode(normalizedPageCode);
        List<AdRow> ads = visibleOnly
                ? miniProgramAdMapper.findVisibleAdRowsByPageCode(normalizedPageCode)
                : miniProgramAdMapper.findAdRowsByPageCode(normalizedPageCode);
        Map<String, List<MiniProgramAdView>> adsBySlot = new LinkedHashMap<>();
        for (AdRow ad : ads) {
            MiniProgramAdView adView = visibleOnly ? toRuntimeAdView(ad) : toAdView(ad);
            adsBySlot.computeIfAbsent(ad.slotCode(), ignored -> new ArrayList<>()).add(adView);
        }
        List<MiniProgramPageSlotAdsView> slotViews = slots.stream()
                .map(slot -> new MiniProgramPageSlotAdsView(
                        slot.id(),
                        slot.slotNo(),
                        slot.slotCode(),
                        slot.slotName(),
                        page.id(),
                        slot.pageCode(),
                        slot.pageName(),
                        responseStatus(slot.status()),
                        slot.sortOrder(),
                        parseFieldConfig(slot.fieldConfig()),
                        responseOperator(slot.updatedBy(), slot.createdBy()),
                        slot.description(),
                        adsBySlot.getOrDefault(slot.slotCode(), List.of())
                ))
                .toList();
        return new MiniProgramAdPageAdsResponse(toPageView(page), slotViews);
    }

    public Optional<MiniProgramAdView> findAd(String identity) {
        return Optional.ofNullable(miniProgramAdMapper.findAdRowByIdentity(normalizeCode(identity, "adId")))
                .map(this::toAdDetailView);
    }

    public List<MiniProgramAdView> findVisibleSlotAds(String slotCode) {
        String normalizedSlotCode = normalizeCode(slotCode, "slotCode");
        SlotRow slot = miniProgramAdMapper.findVisibleSlotRow(normalizedSlotCode);
        if (slot == null) {
            throw new BizException("MINI_PROGRAM_AD_SLOT_NOT_VISIBLE", "小程序广告资源位不存在或不可见");
        }
        return miniProgramAdMapper.findVisibleAdRowsBySlotCode(normalizedSlotCode)
                .stream()
                .map(this::toRuntimeAdView)
                .toList();
    }

    public Optional<MiniProgramAdView> findVisibleAd(String identity) {
        return Optional.ofNullable(miniProgramAdMapper.findVisibleAdRowByIdentity(normalizeCode(identity, "adId")))
                .map(this::toRuntimeAdDetailView);
    }

    public MiniProgramAdLikeStateView findAdLikeState(String identity, String userKey) {
        AdRow ad = resolveVisibleAd(identity);
        return toAdLikeState(ad, trimToNull(userKey));
    }

    @Transactional
    public MiniProgramAdLikeStateView updateAdLike(String identity, MiniProgramAdLikeRequest request) {
        AdRow ad = resolveVisibleAd(identity);
        String userKey = requireText(request == null ? null : request.userKey(), "userKey");
        boolean liked = request.liked() == null || request.liked();
        OffsetDateTime now = OffsetDateTime.now();
        miniProgramAdMapper.upsertAdLike(
                "MP_AD_LIKE_" + UUID.randomUUID().toString().replace("-", ""),
                ad.adNo(),
                userKey,
                liked,
                now
        );
        return toAdLikeState(ad, userKey);
    }

    public MiniProgramAdView upsertAd(
            String identity,
            String requestAdNo,
            String adCode,
            String adName,
            String pageCode,
            String slotId,
            String slotCode,
            String title,
            String subtitle,
            String content,
            String badgeText,
            String richText,
            String richTextHtml,
            String imageUrl,
            String mobileImageUrl,
            String backgroundImage,
            String materialImage,
            String iconImage,
            String jumpType,
            String jumpTarget,
            String jumpPath,
            String jumpMiniProgramAppId,
            String jumpAppId,
            String jumpUrl,
            String jumpCustomValue,
            Integer sortOrder,
            String status,
            String effectiveAt,
            String expiredAt,
            String description,
            String updatedBy
    ) {
        SlotRow slot = resolveSlot(slotId, pageCode, slotCode);
        String requested = firstText(identity, requestAdNo, adCode);
        AdRow existingAd = StringUtils.hasText(requested) ? miniProgramAdMapper.findAdRowByIdentity(requested.trim()) : null;
        String resolvedAdNo = resolveAdNo(existingAd, requested, slot.pageCode(), slot.slotCode());
        String operator = normalizeOperator(updatedBy);
        OffsetDateTime now = OffsetDateTime.now();
        String resolvedBackgroundImage = resolveAdImage(slot, existingAd, "backgroundImage", firstText(backgroundImage, imageUrl), existingAd == null ? null : existingAd.backgroundImage());
        String resolvedMaterialImage = resolveAdImage(slot, existingAd, "materialImage", firstText(materialImage, mobileImageUrl), existingAd == null ? null : existingAd.materialImage());
        String resolvedIconImage = resolveAdImage(slot, existingAd, "iconImage", firstText(iconImage, imageUrl), existingAd == null ? null : existingAd.iconImage());
        String resolvedImageUrl = trimToNull(firstText(resolvedMaterialImage, resolvedIconImage, resolvedBackgroundImage, imageUrl));
        String resolvedMobileImageUrl = trimToNull(firstText(mobileImageUrl, resolvedMaterialImage, resolvedImageUrl));
        miniProgramAdMapper.upsertAd(
                resolvedAdNo,
                slot.pageCode(),
                slot.slotCode(),
                requireText(trimToNull(adName), "adName"),
                trimToNull(title),
                trimToNull(subtitle),
                trimToNull(firstText(content, badgeText)),
                trimToNull(firstText(richText, richTextHtml)),
                resolvedImageUrl,
                resolvedMobileImageUrl,
                resolvedBackgroundImage,
                resolvedMaterialImage,
                resolvedIconImage,
                normalizeJumpType(jumpType),
                trimToNull(resolveJumpTarget(jumpType, jumpTarget, jumpPath, jumpUrl, jumpCustomValue)),
                trimToNull(firstText(jumpMiniProgramAppId, jumpAppId)),
                sortValue(sortOrder),
                normalizeStatus(status),
                parseApiTime(effectiveAt, "effectiveAt"),
                parseApiTime(expiredAt, "expiredAt"),
                trimToNull(description),
                operator,
                operator,
                now
        );
        return findAd(resolvedAdNo)
                .orElseThrow(() -> new IllegalStateException("保存小程序广告后无法读取"));
    }

    public void updateAdStatus(String identity, String status, String updatedBy) {
        AdRow ad = resolveAd(identity);
        int affected = miniProgramAdMapper.updateAdStatus(
                ad.adNo(),
                normalizeStatus(status),
                normalizeOperator(updatedBy)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "小程序广告不存在");
        }
    }

    public void deleteAd(String identity, String updatedBy) {
        AdRow ad = resolveAd(identity);
        int affected = miniProgramAdMapper.deleteAd(ad.adNo(), normalizeOperator(updatedBy));
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "小程序广告不存在");
        }
    }

    @Transactional
    public List<MiniProgramAdView> sortAds(String pageId, String pageCode, String slotId, String slotCode, List<String> orderedIds, String updatedBy) {
        List<String> identities = normalizeAdNos(orderedIds);
        SlotRow expectedSlot = StringUtils.hasText(slotId) || StringUtils.hasText(slotCode)
                ? resolveSlot(slotId, pageCode, slotCode)
                : null;
        PageRow expectedPage = expectedSlot == null && (StringUtils.hasText(pageId) || StringUtils.hasText(pageCode))
                ? resolvePage(pageId, pageCode)
                : null;
        List<AdRow> rows = miniProgramAdMapper.findAdRowsByAdNos(identities);
        if (rows.size() != identities.size()) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "存在未找到或已删除的广告");
        }
        for (AdRow row : rows) {
            if (expectedSlot != null && (!expectedSlot.pageCode().equals(row.pageCode()) || !expectedSlot.slotCode().equals(row.slotCode()))) {
                throw new BizException("ADMIN_MINI_PROGRAM_AD_PAGE_SLOT_MISMATCH", "广告不属于指定资源位");
            }
            if (expectedPage != null && !expectedPage.pageCode().equals(row.pageCode())) {
                throw new BizException("ADMIN_MINI_PROGRAM_AD_PAGE_SLOT_MISMATCH", "广告不属于指定页面");
            }
        }
        int sortOrder = 1;
        String operator = normalizeOperator(updatedBy);
        for (String identity : identities) {
            miniProgramAdMapper.updateAdSort(identity, sortOrder, operator);
            sortOrder++;
        }
        return identities.stream()
                .map(identity -> findAd(identity).orElseThrow(() -> new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "广告不存在")))
                .toList();
    }

    private MiniProgramAdPageView toPageView(PageRow row) {
        return new MiniProgramAdPageView(
                row.id(),
                row.pageCode(),
                row.pageName(),
                responseStatus(row.status()),
                row.sortOrder(),
                responseOperator(row.updatedBy(), row.createdBy()),
                parseFieldConfig(row.fieldConfig()),
                row.createdBy(),
                row.updatedBy(),
                row.description(),
                formatApiTime(row.createdAt()),
                formatApiTime(row.updatedAt())
        );
    }

    private MiniProgramAdSlotView toSlotView(SlotRow row) {
        return new MiniProgramAdSlotView(
                row.id(),
                row.slotNo(),
                row.slotCode(),
                row.slotName(),
                row.pageCode(),
                row.pageCode(),
                row.pageName(),
                responseStatus(row.status()),
                row.sortOrder(),
                parseFieldConfig(row.fieldConfig()),
                responseOperator(row.updatedBy(), row.createdBy()),
                row.description(),
                formatApiTime(row.createdAt()),
                formatApiTime(row.updatedAt())
        );
    }

    private MiniProgramAdView toAdView(AdRow row) {
        return toAdView(row, null, null);
    }

    private MiniProgramAdView toRuntimeAdView(AdRow row) {
        return toAdView(row, null, null, true);
    }

    private MiniProgramAdView toAdDetailView(AdRow row) {
        MiniProgramAdPageView page = findPage(row.pageCode()).orElse(null);
        MiniProgramAdSlotView slot = findSlot(row.slotCode()).orElse(null);
        return toAdView(row, page, slot);
    }

    private MiniProgramAdView toRuntimeAdDetailView(AdRow row) {
        MiniProgramAdPageView page = findPage(row.pageCode()).orElse(null);
        MiniProgramAdSlotView slot = findSlot(row.slotCode()).orElse(null);
        return toAdView(row, page, slot, true);
    }

    private MiniProgramAdView toAdView(AdRow row, MiniProgramAdPageView page, MiniProgramAdSlotView slot) {
        return toAdView(row, page, slot, false);
    }

    private MiniProgramAdView toAdView(AdRow row, MiniProgramAdPageView page, MiniProgramAdSlotView slot, boolean exposeLiveLikeCount) {
        String jumpTarget = exposeLiveLikeCount ? exposeLiveLikeCount(row) : row.jumpTarget();
        String jumpPath = switch (row.jumpType() == null ? "" : row.jumpType()) {
            case "currentMiniProgram", "otherMiniProgram" -> jumpTarget;
            default -> null;
        };
        String jumpUrl = "h5".equals(row.jumpType()) ? jumpTarget : null;
        String jumpCustomValue = "custom".equals(row.jumpType()) ? jumpTarget : null;
        return new MiniProgramAdView(
                row.id(),
                row.adNo(),
                row.adNo(),
                row.adName(),
                row.pageId(),
                row.pageCode(),
                row.pageName(),
                row.slotId(),
                row.slotCode(),
                row.slotName(),
                row.title(),
                row.subtitle(),
                row.content(),
                row.content(),
                row.richText(),
                row.richText(),
                row.imageUrl(),
                row.mobileImageUrl(),
                row.backgroundImage(),
                row.materialImage(),
                row.iconImage(),
                row.jumpType(),
                jumpTarget,
                jumpPath,
                row.jumpMiniProgramAppId(),
                row.jumpMiniProgramAppId(),
                jumpUrl,
                jumpCustomValue,
                responseStatus(row.status()),
                row.sortOrder(),
                formatApiTime(row.effectiveAt()),
                formatApiTime(row.expiredAt()),
                responseOperator(row.updatedBy(), row.createdBy()),
                row.description(),
                formatApiTime(row.createdAt()),
                formatApiTime(row.updatedAt()),
                page,
                slot
        );
    }

    private MiniProgramAdFieldConfigView parseFieldConfig(String value) {
        if (!StringUtils.hasText(value)) {
            return DEFAULT_FIELD_CONFIG;
        }
        try {
            MiniProgramAdFieldConfigView fieldConfig = objectMapper.readValue(value, MiniProgramAdFieldConfigView.class);
            return fieldConfig == null ? DEFAULT_FIELD_CONFIG : fieldConfig;
        } catch (JacksonException exception) {
            log.warn("解析小程序广告字段配置失败 message={}", exception.getMessage());
            return DEFAULT_FIELD_CONFIG;
        }
    }

    private boolean isAdFieldEnabled(SlotRow slot, String field) {
        List<String> enabledFields = parseFieldConfig(slot.fieldConfig()).enabledFields();
        return enabledFields == null || enabledFields.isEmpty() || enabledFields.contains(field);
    }

    private String resolveAdImage(SlotRow slot, AdRow existingAd, String field, String submittedValue, String existingValue) {
        if (isAdFieldEnabled(slot, field)) {
            return trimToNull(submittedValue);
        }
        return existingAd == null ? null : trimToNull(existingValue);
    }

    private String serializeFieldConfig(MiniProgramAdFieldConfigView value) {
        try {
            return objectMapper.writeValueAsString(value == null ? DEFAULT_FIELD_CONFIG : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_MINI_PROGRAM_FIELD_CONFIG_INVALID", "fieldConfig 格式不正确");
        }
    }

    private PageRow resolvePage(String pageId, String pageCode) {
        String identity = firstText(pageId, pageCode);
        PageRow page = miniProgramAdMapper.findPageRowByIdentity(normalizeCode(identity, "pageId"));
        if (page == null) {
            throw new BizException("ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND", "小程序广告页面不存在");
        }
        return page;
    }

    private SlotRow resolveSlot(String slotId, String pageCode, String slotCode) {
        String identity = firstText(slotId, slotCode);
        SlotRow slot = miniProgramAdMapper.findSlotRowByIdentity(normalizeCode(identity, "slotId"));
        if (slot == null) {
            throw new BizException("ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND", "小程序广告资源位不存在");
        }
        if (StringUtils.hasText(pageCode) && !slot.pageCode().equals(pageCode.trim())) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_PAGE_SLOT_MISMATCH", "资源位不属于指定页面");
        }
        return slot;
    }

    private AdRow resolveAd(String identity) {
        AdRow ad = miniProgramAdMapper.findAdRowByIdentity(normalizeCode(identity, "adId"));
        if (ad == null) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "小程序广告不存在");
        }
        return ad;
    }

    private AdRow resolveVisibleAd(String identity) {
        AdRow ad = miniProgramAdMapper.findVisibleAdRowByIdentity(normalizeCode(identity, "adId"));
        if (ad == null) {
            throw new BizException("MINI_PROGRAM_AD_NOT_VISIBLE", "小程序广告不存在或不可见");
        }
        return ad;
    }

    private MiniProgramAdLikeStateView toAdLikeState(AdRow ad, String userKey) {
        boolean liked = StringUtils.hasText(userKey) && miniProgramAdMapper.countAdLikeByUser(ad.adNo(), userKey) > 0;
        return new MiniProgramAdLikeStateView(
                ad.id(),
                ad.adNo(),
                liked,
                resolveLiveLikeCount(ad)
        );
    }

    private String exposeLiveLikeCount(AdRow ad) {
        if (readQueryParam(ad.jumpTarget(), "likeCount") == null) {
            return ad.jumpTarget();
        }
        return replaceQueryParam(ad.jumpTarget(), "likeCount", String.valueOf(resolveLiveLikeCount(ad)));
    }

    private int resolveLiveLikeCount(AdRow ad) {
        long realLikeCount = miniProgramAdMapper.countAdLikes(ad.adNo());
        long total = (long) resolveJumpNumberParam(ad.jumpTarget(), "likeCount") + realLikeCount;
        return total > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) total;
    }

    private int resolveJumpNumberParam(String value, String key) {
        String rawValue = readQueryParam(value, key);
        if (!StringUtils.hasText(rawValue)) {
            return 0;
        }
        try {
            int parsed = Integer.parseInt(rawValue.trim());
            return Math.max(parsed, 0);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private String readQueryParam(String value, String key) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String queryText = value;
        int queryStart = value.indexOf('?');
        if (queryStart >= 0) {
            queryText = value.substring(queryStart + 1);
        }
        for (String pair : queryText.split("&")) {
            int separator = pair.indexOf('=');
            String rawKey = separator >= 0 ? pair.substring(0, separator) : pair;
            if (!key.equals(decodeQueryParam(rawKey))) {
                continue;
            }
            return separator >= 0 ? decodeQueryParam(pair.substring(separator + 1)) : "";
        }
        return null;
    }

    private String replaceQueryParam(String value, String key, String replacement) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        int queryStart = value.indexOf('?');
        String prefix = queryStart >= 0 ? value.substring(0, queryStart + 1) : "";
        String queryText = queryStart >= 0 ? value.substring(queryStart + 1) : value;
        String[] pairs = queryText.split("&", -1);
        boolean replaced = false;
        for (int index = 0; index < pairs.length; index++) {
            String pair = pairs[index];
            int separator = pair.indexOf('=');
            String rawKey = separator >= 0 ? pair.substring(0, separator) : pair;
            if (!key.equals(decodeQueryParam(rawKey))) {
                continue;
            }
            pairs[index] = rawKey + "=" + replacement;
            replaced = true;
        }
        return replaced ? prefix + String.join("&", pairs) : value;
    }

    private String decodeQueryParam(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            return value;
        }
    }

    private String resolveAdNo(AdRow existingAd, String requested, String pageCode, String slotCode) {
        if (StringUtils.hasText(requested)) {
            return existingAd == null ? requested.trim() : existingAd.adNo();
        }
        return generateAdNo(pageCode, slotCode);
    }

    private String resolveJumpTarget(String jumpType, String jumpTarget, String jumpPath, String jumpUrl, String jumpCustomValue) {
        if (StringUtils.hasText(jumpTarget)) {
            return jumpTarget;
        }
        return switch (StringUtils.hasText(jumpType) ? jumpType.trim() : "") {
            case "h5" -> jumpUrl;
            case "custom" -> jumpCustomValue;
            default -> jumpPath;
        };
    }

    private String responseStatus(String status) {
        return switch (status == null ? "" : status) {
            case "ENABLED" -> "enabled";
            case "DISABLED" -> "disabled";
            default -> status;
        };
    }

    private String normalizeStatus(String status) {
        String normalized = StringUtils.hasText(status) ? status.trim().toUpperCase() : "ENABLED";
        if (!ENABLED_STATUS.contains(normalized)) {
            throw new BizException("ADMIN_MINI_PROGRAM_STATUS_INVALID", "status 仅支持 enabled/disabled");
        }
        return normalized;
    }

    private String normalizeOptionalStatus(String status) {
        if (!StringUtils.hasText(status) || "all".equalsIgnoreCase(status.trim())) {
            return null;
        }
        return normalizeStatus(status);
    }

    private String normalizeJumpType(String jumpType) {
        String normalized = StringUtils.hasText(jumpType) ? jumpType.trim() : "currentMiniProgram";
        if (!JUMP_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_MINI_PROGRAM_JUMP_TYPE_INVALID", "jumpType 不合法");
        }
        return normalized;
    }

    private String normalizeCode(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_MINI_PROGRAM_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_MINI_PROGRAM_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String normalizeOperator(String value) {
        return StringUtils.hasText(value) ? value.trim() : "system";
    }

    private String responseOperator(String updatedBy, String createdBy) {
        return firstText(updatedBy, createdBy, "system");
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private int sortValue(Integer value) {
        return value == null ? 0 : value;
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private OffsetDateTime parseApiTime(String value, String field) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
            } catch (DateTimeParseException exception) {
                throw new BizException("ADMIN_MINI_PROGRAM_TIME_INVALID", field + " 时间格式必须为 YYYY-MM-DD HH:mm:ss");
            }
        }
    }

    private String formatApiTime(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(API_TIME_FORMATTER);
    }

    private List<String> normalizeAdNos(List<String> adNos) {
        if (adNos == null || adNos.isEmpty()) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_PARAM_INVALID", "orderedIds 不能为空");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String adNo : adNos) {
            normalized.add(normalizeCode(adNo, "adId"));
        }
        if (normalized.size() != adNos.size()) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_PARAM_INVALID", "orderedIds 存在重复元素");
        }
        return List.copyOf(normalized);
    }

    private String generateAdNo(String pageCode, String slotCode) {
        return "MP_AD_" + pageCode + "_" + slotCode + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private record PageWindow(int limit, int offset) {
    }
}
