package com.example.hellokitty.bff.cms;

import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.miniapp.MiniProgramPageSlotAdsView;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 小程序广告 BFF 视图转换。
 */
public final class BffMiniProgramAdViews {

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private BffMiniProgramAdViews() {
    }

    public static Map<String, List<BffMiniProgramAdConfigView>> toSlotMap(
            MiniProgramAdPageAdsResponse payload,
            ObjectMapper objectMapper
    ) {
        LinkedHashMap<String, List<BffMiniProgramAdConfigView>> slotMap = new LinkedHashMap<>();
        if (payload == null || payload.slots() == null) {
            return slotMap;
        }
        for (MiniProgramPageSlotAdsView slot : payload.slots()) {
            if (slot == null || !StringUtils.hasText(slot.slotCode())) {
                continue;
            }
            List<BffMiniProgramAdConfigView> ads = (slot.ads() == null ? List.<MiniProgramAdView>of() : slot.ads())
                    .stream()
                    .map(ad -> toConfigView(ad, objectMapper))
                    .sorted((left, right) -> Integer.compare(
                            left.sortOrder() == null ? 0 : left.sortOrder(),
                            right.sortOrder() == null ? 0 : right.sortOrder()
                    ))
                    .toList();
            slotMap.put(slot.slotCode(), ads);
        }
        return slotMap;
    }

    public static Map<String, List<BffMiniProgramAdConfigView>> toSlotMap(
            String slotCode,
            List<MiniProgramAdView> ads,
            ObjectMapper objectMapper
    ) {
        LinkedHashMap<String, List<BffMiniProgramAdConfigView>> slotMap = new LinkedHashMap<>();
        if (!StringUtils.hasText(slotCode)) {
            return slotMap;
        }
        List<BffMiniProgramAdConfigView> values = (ads == null ? List.<MiniProgramAdView>of() : ads)
                .stream()
                .map(ad -> toConfigView(ad, objectMapper))
                .sorted((left, right) -> Integer.compare(
                        left.sortOrder() == null ? 0 : left.sortOrder(),
                        right.sortOrder() == null ? 0 : right.sortOrder()
                ))
                .toList();
        slotMap.put(slotCode, values);
        return slotMap;
    }

    public static BffMiniProgramAdConfigDetailView toDetailView(MiniProgramAdView ad, ObjectMapper objectMapper) {
        BffMiniProgramAdConfigView config = toConfigView(ad, objectMapper);
        return new BffMiniProgramAdConfigDetailView(
                config.id(),
                config.adNo(),
                config.slotCode(),
                config.slotName(),
                config.adName(),
                config.title(),
                config.subTitle(),
                config.subtitle(),
                config.content(),
                config.badgeText(),
                config.imageUrl(),
                config.imageUrls(),
                config.backgroundImage(),
                config.materialImage(),
                config.iconImage(),
                config.jumpType(),
                config.jumpTarget(),
                config.jumpPath(),
                config.jumpMiniProgramAppId(),
                config.jumpAppId(),
                config.jumpUrl(),
                config.jumpCustomValue(),
                config.jumpParams(),
                config.detailAdNo(),
                config.sortOrder(),
                config.richText(),
                config.richTextHtml(),
                config.extraPayload()
        );
    }

    private static BffMiniProgramAdConfigView toConfigView(MiniProgramAdView ad, ObjectMapper objectMapper) {
        String miniProgramPath = normalizeMiniProgramPath(ad == null ? null : ad.jumpPath());
        String resolvedJumpUrl = firstText(
                extractPath(miniProgramPath),
                trimToNull(ad == null ? null : ad.jumpUrl())
        );
        return new BffMiniProgramAdConfigView(
                ad == null ? null : ad.id(),
                ad == null ? null : ad.adNo(),
                ad == null ? null : ad.slotCode(),
                ad == null ? null : ad.slotName(),
                ad == null ? null : ad.adName(),
                ad == null ? null : ad.title(),
                ad == null ? null : ad.subtitle(),
                ad == null ? null : ad.subtitle(),
                ad == null ? null : ad.content(),
                ad == null ? null : ad.badgeText(),
                firstText(
                        ad == null ? null : ad.backgroundImage(),
                        ad == null ? null : ad.imageUrl(),
                        ad == null ? null : ad.materialImage(),
                        ad == null ? null : ad.mobileImageUrl(),
                        ad == null ? null : ad.iconImage()
                ),
                collectImageUrls(ad),
                ad == null ? null : ad.backgroundImage(),
                ad == null ? null : ad.materialImage(),
                ad == null ? null : ad.iconImage(),
                ad == null ? null : ad.jumpType(),
                ad == null ? null : ad.jumpTarget(),
                miniProgramPath,
                ad == null ? null : ad.jumpMiniProgramAppId(),
                ad == null ? null : ad.jumpAppId(),
                resolvedJumpUrl,
                ad == null ? null : ad.jumpCustomValue(),
                resolveJumpParams(ad, objectMapper),
                ad == null ? null : ad.adNo(),
                ad == null ? null : ad.sortOrder(),
                ad == null ? null : ad.richText(),
                ad == null ? null : ad.richTextHtml(),
                parseJsonObject(ad == null ? null : ad.jumpCustomValue(), objectMapper)
        );
    }

    private static List<String> collectImageUrls(MiniProgramAdView ad) {
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        addIfText(urls, ad == null ? null : ad.backgroundImage());
        addIfText(urls, ad == null ? null : ad.imageUrl());
        addIfText(urls, ad == null ? null : ad.materialImage());
        addIfText(urls, ad == null ? null : ad.mobileImageUrl());
        addIfText(urls, ad == null ? null : ad.iconImage());
        return urls.isEmpty() ? null : new ArrayList<>(urls);
    }

    private static Map<String, Object> resolveJumpParams(MiniProgramAdView ad, ObjectMapper objectMapper) {
        Map<String, Object> params = parseQueryParams(ad == null ? null : ad.jumpPath());
        if (params != null && !params.isEmpty()) {
            return params;
        }
        params = parseQueryParams(ad == null ? null : ad.jumpUrl());
        if (params != null && !params.isEmpty()) {
            return params;
        }
        return parseJsonObject(ad == null ? null : ad.jumpCustomValue(), objectMapper);
    }

    private static Map<String, Object> parseQueryParams(String urlOrPath) {
        String queryText = extractQuery(urlOrPath);
        if (!StringUtils.hasText(queryText)) {
            return null;
        }
        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        for (String item : queryText.split("&")) {
            if (!StringUtils.hasText(item)) {
                continue;
            }
            int index = item.indexOf('=');
            if (index < 0) {
                result.put(item, "");
                continue;
            }
            String key = item.substring(0, index);
            String value = item.substring(index + 1);
            if (StringUtils.hasText(key)) {
                result.put(key, value);
            }
        }
        return result.isEmpty() ? null : result;
    }

    private static Map<String, Object> parseJsonObject(String value, ObjectMapper objectMapper) {
        String normalized = trimToNull(value);
        if (!StringUtils.hasText(normalized) || !normalized.startsWith("{")) {
            return null;
        }
        try {
            return objectMapper.readValue(normalized, JSON_MAP_TYPE);
        } catch (JacksonException exception) {
            return null;
        }
    }

    private static String normalizeMiniProgramPath(String value) {
        String normalized = trimToNull(value);
        if (!StringUtils.hasText(normalized)) {
            return null;
        }
        return normalized.startsWith("/") ? normalized : "/" + normalized;
    }

    private static String extractPath(String value) {
        String normalized = trimToNull(value);
        if (!StringUtils.hasText(normalized)) {
            return null;
        }
        int queryIndex = normalized.indexOf('?');
        return queryIndex >= 0 ? normalized.substring(0, queryIndex) : normalized;
    }

    private static String extractQuery(String value) {
        String normalized = trimToNull(value);
        if (!StringUtils.hasText(normalized)) {
            return null;
        }
        int queryIndex = normalized.indexOf('?');
        if (queryIndex < 0 || queryIndex >= normalized.length() - 1) {
            return null;
        }
        return normalized.substring(queryIndex + 1);
    }

    private static void addIfText(LinkedHashSet<String> target, String value) {
        String normalized = trimToNull(value);
        if (StringUtils.hasText(normalized)) {
            target.add(normalized);
        }
    }

    private static String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
