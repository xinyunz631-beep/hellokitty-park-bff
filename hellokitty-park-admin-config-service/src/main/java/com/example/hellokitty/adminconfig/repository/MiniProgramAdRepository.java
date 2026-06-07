package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.MiniProgramAdMapper;
import com.example.hellokitty.adminconfig.mapper.MiniProgramAdMapper.AdRow;
import com.example.hellokitty.adminconfig.mapper.MiniProgramAdMapper.PageRow;
import com.example.hellokitty.adminconfig.mapper.MiniProgramAdMapper.SlotRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.miniapp.MiniProgramAdFieldConfigView;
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
public class MiniProgramAdRepository {

    private static final Logger log = LoggerFactory.getLogger(MiniProgramAdRepository.class);

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final Set<String> ENABLED_STATUS = Set.of("ENABLED", "DISABLED");

    private static final Set<String> JUMP_TYPES = Set.of("currentMiniProgram", "otherMiniProgram", "h5", "custom");

    private static final MiniProgramAdFieldConfigView DEFAULT_FIELD_CONFIG = new MiniProgramAdFieldConfigView(
            List.of(),
            ""
    );

    private final MiniProgramAdMapper miniProgramAdMapper;

    private final ObjectMapper objectMapper;

    public MiniProgramAdRepository(MiniProgramAdMapper miniProgramAdMapper, ObjectMapper objectMapper) {
        this.miniProgramAdMapper = miniProgramAdMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<MiniProgramAdPageView> findPages(int page, int size) {
        PageWindow window = pageWindow(page, size);
        long total = miniProgramAdMapper.countPages();
        List<MiniProgramAdPageView> list = miniProgramAdMapper.findPageRows(window.limit(), window.offset())
                .stream()
                .map(this::toPageView)
                .toList();
        return new PageResult<>(total, list);
    }

    public Optional<MiniProgramAdPageView> findPage(String pageCode) {
        return Optional.ofNullable(miniProgramAdMapper.findPageRow(normalizeCode(pageCode, "pageCode")))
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
        OffsetDateTime now = OffsetDateTime.now();
        miniProgramAdMapper.upsertPage(
                "MP_PAGE_" + normalizedPageCode,
                normalizedPageCode,
                requireText(pageName, "pageName"),
                serializeFieldConfig(fieldConfig),
                sortValue(sortOrder),
                normalizeStatus(status),
                trimToNull(description),
                trimToNull(updatedBy),
                trimToNull(updatedBy),
                now
        );
        return findPage(normalizedPageCode)
                .orElseThrow(() -> new IllegalStateException("保存小程序广告页面后无法读取"));
    }

    public void updatePageStatus(String pageCode, String status, String updatedBy) {
        int affected = miniProgramAdMapper.updatePageStatus(
                normalizeCode(pageCode, "pageCode"),
                normalizeStatus(status),
                trimToNull(updatedBy)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND", "小程序广告页面不存在");
        }
    }

    public PageResult<MiniProgramAdSlotView> findSlots(String pageCode, int page, int size) {
        String normalizedPageCode = StringUtils.hasText(pageCode) ? normalizeCode(pageCode, "pageCode") : null;
        PageWindow window = pageWindow(page, size);
        long total = miniProgramAdMapper.countSlots(normalizedPageCode);
        List<MiniProgramAdSlotView> list = miniProgramAdMapper.findSlotRows(
                        normalizedPageCode,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toSlotView)
                .toList();
        return new PageResult<>(total, list);
    }

    public Optional<MiniProgramAdSlotView> findSlot(String slotCode) {
        return Optional.ofNullable(miniProgramAdMapper.findSlotRow(normalizeCode(slotCode, "slotCode")))
                .map(this::toSlotView);
    }

    public MiniProgramAdSlotView upsertSlot(
            String pageCode,
            String slotCode,
            String slotName,
            Integer sortOrder,
            String status,
            String description,
            String updatedBy
    ) {
        String normalizedPageCode = normalizeCode(pageCode, "pageCode");
        assertPageExists(normalizedPageCode);
        String normalizedSlotCode = normalizeCode(slotCode, "slotCode");
        OffsetDateTime now = OffsetDateTime.now();
        miniProgramAdMapper.upsertSlot(
                "MP_SLOT_" + normalizedSlotCode,
                normalizedPageCode,
                normalizedSlotCode,
                requireText(slotName, "slotName"),
                sortValue(sortOrder),
                normalizeStatus(status),
                trimToNull(description),
                trimToNull(updatedBy),
                trimToNull(updatedBy),
                now
        );
        return findSlot(normalizedSlotCode)
                .orElseThrow(() -> new IllegalStateException("保存小程序广告资源位后无法读取"));
    }

    public void updateSlotStatus(String slotCode, String status, String updatedBy) {
        int affected = miniProgramAdMapper.updateSlotStatus(
                normalizeCode(slotCode, "slotCode"),
                normalizeStatus(status),
                trimToNull(updatedBy)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND", "小程序广告资源位不存在");
        }
    }

    public PageResult<MiniProgramAdView> findAds(int page, int size) {
        PageWindow window = pageWindow(page, size);
        long total = miniProgramAdMapper.countAds();
        List<MiniProgramAdView> list = miniProgramAdMapper.findAdRows(window.limit(), window.offset())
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
            adsBySlot.computeIfAbsent(ad.slotCode(), ignored -> new ArrayList<>()).add(toAdView(ad));
        }
        List<MiniProgramPageSlotAdsView> slotViews = slots.stream()
                .map(slot -> new MiniProgramPageSlotAdsView(
                        slot.slotNo(),
                        slot.pageCode(),
                        slot.slotCode(),
                        slot.slotName(),
                        responseStatus(slot.status()),
                        slot.sortOrder(),
                        slot.description(),
                        adsBySlot.getOrDefault(slot.slotCode(), List.of())
                ))
                .toList();
        return new MiniProgramAdPageAdsResponse(toPageView(page), slotViews);
    }

    public Optional<MiniProgramAdView> findAd(String adNo) {
        return Optional.ofNullable(miniProgramAdMapper.findAdRow(normalizeCode(adNo, "adNo")))
                .map(this::toAdView);
    }

    public Optional<MiniProgramAdView> findVisibleAd(String adNo) {
        return Optional.ofNullable(miniProgramAdMapper.findVisibleAdRow(normalizeCode(adNo, "adNo")))
                .map(this::toAdView);
    }

    public MiniProgramAdView upsertAd(
            String adNo,
            String pageCode,
            String slotCode,
            String title,
            String subtitle,
            String content,
            String richText,
            String imageUrl,
            String mobileImageUrl,
            String jumpType,
            String jumpTarget,
            String jumpMiniProgramAppId,
            Integer sortOrder,
            String status,
            String effectiveAt,
            String expiredAt,
            String description,
            String updatedBy
    ) {
        String normalizedPageCode = normalizeCode(pageCode, "pageCode");
        String normalizedSlotCode = normalizeCode(slotCode, "slotCode");
        assertPageExists(normalizedPageCode);
        assertSlotExists(normalizedPageCode, normalizedSlotCode);
        String normalizedAdNo = StringUtils.hasText(adNo)
                ? normalizeCode(adNo, "adNo")
                : generateAdNo(normalizedPageCode, normalizedSlotCode);
        OffsetDateTime now = OffsetDateTime.now();
        miniProgramAdMapper.upsertAd(
                normalizedAdNo,
                normalizedPageCode,
                normalizedSlotCode,
                requireText(title, "title"),
                trimToNull(subtitle),
                trimToNull(content),
                trimToNull(richText),
                trimToNull(imageUrl),
                trimToNull(mobileImageUrl),
                normalizeJumpType(jumpType),
                trimToNull(jumpTarget),
                trimToNull(jumpMiniProgramAppId),
                sortValue(sortOrder),
                normalizeStatus(status),
                parseApiTime(effectiveAt, "effectiveAt"),
                parseApiTime(expiredAt, "expiredAt"),
                trimToNull(description),
                trimToNull(updatedBy),
                trimToNull(updatedBy),
                now
        );
        return findAd(normalizedAdNo)
                .orElseThrow(() -> new IllegalStateException("保存小程序广告后无法读取"));
    }

    public void updateAdStatus(String adNo, String status, String updatedBy) {
        int affected = miniProgramAdMapper.updateAdStatus(
                normalizeCode(adNo, "adNo"),
                normalizeStatus(status),
                trimToNull(updatedBy)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "小程序广告不存在");
        }
    }

    @Transactional
    public void sortAds(String pageCode, String slotCode, List<String> adNos, String updatedBy) {
        String normalizedPageCode = normalizeCode(pageCode, "pageCode");
        String normalizedSlotCode = normalizeCode(slotCode, "slotCode");
        List<String> normalizedAdNos = normalizeAdNos(adNos);
        List<AdRow> rows = miniProgramAdMapper.findAdRowsByAdNos(normalizedAdNos);
        if (rows.size() != normalizedAdNos.size()) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_NOT_FOUND", "存在未找到或已删除的广告");
        }
        for (AdRow row : rows) {
            if (!normalizedPageCode.equals(row.pageCode()) || !normalizedSlotCode.equals(row.slotCode())) {
                throw new BizException("ADMIN_MINI_PROGRAM_AD_PAGE_SLOT_MISMATCH", "广告不属于指定页面和资源位");
            }
        }
        int sortOrder = normalizedAdNos.size();
        for (String adNo : normalizedAdNos) {
            miniProgramAdMapper.updateAdSort(adNo, sortOrder, trimToNull(updatedBy));
            sortOrder--;
        }
    }

    private MiniProgramAdPageView toPageView(PageRow row) {
        return new MiniProgramAdPageView(
                row.pageCode(),
                row.pageName(),
                responseStatus(row.status()),
                row.sortOrder(),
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
                row.slotNo(),
                row.pageCode(),
                row.slotCode(),
                row.slotName(),
                responseStatus(row.status()),
                row.sortOrder(),
                row.description(),
                formatApiTime(row.createdAt()),
                formatApiTime(row.updatedAt())
        );
    }

    private MiniProgramAdView toAdView(AdRow row) {
        return new MiniProgramAdView(
                row.adNo(),
                row.pageCode(),
                row.slotCode(),
                row.title(),
                row.subtitle(),
                row.content(),
                row.richText(),
                row.imageUrl(),
                row.mobileImageUrl(),
                row.jumpType(),
                row.jumpTarget(),
                row.jumpMiniProgramAppId(),
                responseStatus(row.status()),
                row.sortOrder(),
                formatApiTime(row.effectiveAt()),
                formatApiTime(row.expiredAt()),
                row.description(),
                formatApiTime(row.createdAt()),
                formatApiTime(row.updatedAt())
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

    private String serializeFieldConfig(MiniProgramAdFieldConfigView value) {
        try {
            return objectMapper.writeValueAsString(value == null ? DEFAULT_FIELD_CONFIG : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_MINI_PROGRAM_FIELD_CONFIG_INVALID", "fieldConfig 格式不正确");
        }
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

    private String normalizeJumpType(String jumpType) {
        if (!StringUtils.hasText(jumpType) || !JUMP_TYPES.contains(jumpType.trim())) {
            throw new BizException("ADMIN_MINI_PROGRAM_JUMP_TYPE_INVALID", "jumpType 不合法");
        }
        return jumpType.trim();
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

    private void assertPageExists(String pageCode) {
        if (miniProgramAdMapper.countPage(pageCode) <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND", "小程序广告页面不存在");
        }
    }

    private void assertSlotExists(String pageCode, String slotCode) {
        if (miniProgramAdMapper.countSlot(pageCode, slotCode) <= 0) {
            throw new BizException("ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND", "小程序广告资源位不存在");
        }
    }

    private List<String> normalizeAdNos(List<String> adNos) {
        if (adNos == null || adNos.isEmpty()) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_PARAM_INVALID", "adNos 不能为空");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String adNo : adNos) {
            normalized.add(normalizeCode(adNo, "adNo"));
        }
        if (normalized.size() != adNos.size()) {
            throw new BizException("ADMIN_MINI_PROGRAM_AD_PARAM_INVALID", "adNos 存在重复元素");
        }
        return List.copyOf(normalized);
    }

    private String generateAdNo(String pageCode, String slotCode) {
        return "MP_AD_" + pageCode + "_" + slotCode + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private record PageWindow(int limit, int offset) {
    }
}
