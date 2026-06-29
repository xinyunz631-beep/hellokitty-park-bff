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

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private ParkGuideRuntimeViews() {
    }

    static ParkGuidePageView toPage(List<ConfigRow> rows, ObjectMapper objectMapper) {
        List<ParkGuideSectionView> sections = (rows == null ? List.<ConfigRow>of() : rows)
                .stream()
                .map(row -> toSection(row, objectMapper))
                .sorted(Comparator.comparingInt(ParkGuideSectionView::sortOrder))
                .toList();
        String imageSrc = sections.stream()
                .map(ParkGuideSectionView::imageSrc)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(null);
        String description = sections.stream()
                .map(ParkGuideSectionView::description)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(DEFAULT_DESCRIPTION);
        return new ParkGuidePageView(PAGE_TITLE, imageSrc, description, sections);
    }

    private static ParkGuideSectionView toSection(ConfigRow row, ObjectMapper objectMapper) {
        Map<String, Object> payload = parsePayload(row.payload(), objectMapper);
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
}
