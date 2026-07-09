package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.content.ParkGuidePageView;
import com.example.hellokitty.common.content.ParkGuideSectionView;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class ParkGuideRuntimeViews {

    private static final String PAGE_TITLE = "乐园导览";

    private static final String DEFAULT_DESCRIPTION = "查看园区地图和服务分区。";

    private static final String PARK_GUIDE_ROUTE = "/pkg-ticket/pages/park-guide/index";

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private ParkGuideRuntimeViews() {
    }

    static ParkGuidePageView toPage(List<ConfigRow> rows, ObjectMapper objectMapper) {
        List<ResolvedRow> resolvedRows = (rows == null ? List.<ConfigRow>of() : rows)
                .stream()
                .map(row -> {
                    Map<String, Object> payload = parsePayload(row.payload(), objectMapper);
                    return new ResolvedRow(row, payload, toSection(row, payload));
                })
                .sorted(Comparator.comparingInt(row -> row.section().sortOrder()))
                .toList();

        ParkGuideSectionView pageMap = resolvedRows.stream()
                .filter(ParkGuideRuntimeViews::isPageMap)
                .map(ResolvedRow::section)
                .findFirst()
                .orElse(null);
        List<ParkGuideSectionView> sections = resolvedRows.stream()
                .filter(row -> !isPageMap(row))
                .map(ResolvedRow::section)
                .toList();

        String imageSrc = firstText(
                pageMap == null ? null : pageMap.imageSrc(),
                sections.stream()
                        .map(ParkGuideSectionView::imageSrc)
                        .filter(StringUtils::hasText)
                        .findFirst()
                        .orElse(null)
        );
        String description = firstText(
                pageMap == null ? null : pageMap.description(),
                sections.stream()
                        .map(ParkGuideSectionView::description)
                        .filter(StringUtils::hasText)
                        .findFirst()
                        .orElse(DEFAULT_DESCRIPTION)
        );
        return new ParkGuidePageView(PAGE_TITLE, imageSrc, description, sections);
    }

    private static boolean isPageMap(ResolvedRow row) {
        ParkGuideSectionView section = row.section();
        String placement = text(row.payload().get("placement"));
        String targetType = text(section.targetType());
        String targetValue = text(section.targetValue());
        return "导览地图".equals(placement)
                || ("miniProgramRoute".equalsIgnoreCase(targetType) && isParkGuideRootRoute(targetValue));
    }

    private static boolean isParkGuideRootRoute(String targetValue) {
        if (!StringUtils.hasText(targetValue)) {
            return true;
        }
        return PARK_GUIDE_ROUTE.equals(targetValue.trim());
    }

    private static ParkGuideSectionView toSection(ConfigRow row, Map<String, Object> payload) {
        return new ParkGuideSectionView(
                firstText(text(payload.get("id")), row.configId()),
                firstText(text(payload.get("title")), row.title()),
                firstText(text(payload.get("summary")), row.summary()),
                firstText(
                        text(payload.get("mobileImageUrl")),
                        text(payload.get("imageUrl")),
                        firstImageUrl(payload.get("coverImages")),
                        firstImageUrl(payload.get("galleryImages"))
                ),
                firstText(text(payload.get("targetType")), "parkGuideArea"),
                firstText(text(payload.get("targetValue")), text(payload.get("mapAreaCode"))),
                firstNumber(payload.get("sortOrder"), payload.get("priority"), row.sortOrder(), 999)
        );
    }

    private static Map<String, Object> parsePayload(String payloadText, ObjectMapper objectMapper) {
        if (!StringUtils.hasText(payloadText)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(payloadText, MAP_TYPE);
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private static String firstImageUrl(Object value) {
        if (!(value instanceof List<?> images)) {
            return null;
        }
        for (Object image : images) {
            if (image instanceof Map<?, ?> imageMap) {
                String url = text(imageMap.get("url"));
                if (StringUtils.hasText(url)) {
                    return url;
                }
            } else {
                String url = text(image);
                if (StringUtils.hasText(url)) {
                    return url;
                }
            }
        }
        return null;
    }

    private static String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static int firstNumber(Object... values) {
        for (Object value : values) {
            Integer number = number(value);
            if (number != null) {
                return number;
            }
        }
        return 999;
    }

    private static Integer number(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    record ConfigRow(
            String configId,
            String title,
            String summary,
            Integer sortOrder,
            String payload
    ) {
    }

    private record ResolvedRow(
            ConfigRow row,
            Map<String, Object> payload,
            ParkGuideSectionView section
    ) {
    }
}
