package com.example.hellokitty.adminconfig.service;

import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Adds viewport-safe inline styles for WeChat mini-program rich-text rendering.
 */
public final class MiniProgramRichTextAdapter {

    private static final String WRAPPER_MARKER = "data-hkp-mini-program-fit";

    private static final Pattern FITTABLE_TAG = Pattern.compile(
            "(?i)<\\s*(img|image|video|iframe|table|td|th|p|div|section|article|ul|ol|li|h[1-6]|span)\\b([^>]*)>"
    );

    private static final Pattern STYLE_ATTRIBUTE = Pattern.compile(
            "(?i)\\sstyle\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"
    );

    private static final Map<String, String> WRAPPER_STYLE = styleMap(
            "width", "100%",
            "max-width", "100%",
            "box-sizing", "border-box",
            "overflow-x", "hidden",
            "overflow-wrap", "break-word",
            "word-break", "break-word",
            "white-space", "normal"
    );

    private static final Map<String, String> TEXT_STYLE = styleMap(
            "max-width", "100%",
            "box-sizing", "border-box",
            "overflow-wrap", "break-word",
            "word-break", "break-word",
            "white-space", "normal"
    );

    private static final Map<String, String> MEDIA_STYLE = styleMap(
            "max-width", "100%",
            "height", "auto",
            "display", "block",
            "box-sizing", "border-box"
    );

    private static final Map<String, String> TABLE_STYLE = styleMap(
            "width", "100%",
            "max-width", "100%",
            "table-layout", "fixed",
            "border-collapse", "collapse",
            "box-sizing", "border-box"
    );

    private static final Map<String, String> TABLE_CELL_STYLE = styleMap(
            "max-width", "100%",
            "box-sizing", "border-box",
            "overflow-wrap", "break-word",
            "word-break", "break-word",
            "white-space", "normal"
    );

    private MiniProgramRichTextAdapter() {
    }

    public static String adapt(String html) {
        if (!StringUtils.hasText(html)) {
            return null;
        }
        String trimmed = html.trim();
        String adapted = adaptTags(trimmed);
        if (adapted.contains(WRAPPER_MARKER)) {
            return adapted;
        }
        return "<div " + WRAPPER_MARKER + "=\"true\" style=\"" + serializeStyle(WRAPPER_STYLE) + "\">"
                + adapted
                + "</div>";
    }

    private static String adaptTags(String html) {
        Matcher matcher = FITTABLE_TAG.matcher(html);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String tagName = matcher.group(1).toLowerCase(Locale.ROOT);
            matcher.appendReplacement(result, Matcher.quoteReplacement(adaptTag(matcher.group(), tagName)));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String adaptTag(String tag, String tagName) {
        return mergeStyleAttribute(tag, styleFor(tagName));
    }

    private static Map<String, String> styleFor(String tagName) {
        return switch (tagName) {
            case "img", "image", "video", "iframe" -> MEDIA_STYLE;
            case "table" -> TABLE_STYLE;
            case "td", "th" -> TABLE_CELL_STYLE;
            default -> TEXT_STYLE;
        };
    }

    private static String mergeStyleAttribute(String tag, Map<String, String> requiredStyle) {
        Matcher matcher = STYLE_ATTRIBUTE.matcher(tag);
        if (matcher.find()) {
            String originalStyle = firstNonNull(matcher.group(2), matcher.group(3), matcher.group(4));
            String quote = matcher.group(1).startsWith("'") ? "'" : "\"";
            String mergedStyle = mergeStyle(originalStyle, requiredStyle);
            return tag.substring(0, matcher.start(1))
                    + quote
                    + mergedStyle
                    + quote
                    + tag.substring(matcher.end(1));
        }
        int insertAt = tag.lastIndexOf('>');
        if (insertAt < 0) {
            return tag;
        }
        while (insertAt > 0 && Character.isWhitespace(tag.charAt(insertAt - 1))) {
            insertAt--;
        }
        if (insertAt > 0 && tag.charAt(insertAt - 1) == '/') {
            insertAt--;
            while (insertAt > 0 && Character.isWhitespace(tag.charAt(insertAt - 1))) {
                insertAt--;
            }
        }
        return tag.substring(0, insertAt)
                + " style=\""
                + serializeStyle(requiredStyle)
                + "\""
                + tag.substring(insertAt);
    }

    private static String mergeStyle(String originalStyle, Map<String, String> requiredStyle) {
        LinkedHashMap<String, String> styles = new LinkedHashMap<>();
        if (StringUtils.hasText(originalStyle)) {
            String[] declarations = originalStyle.split(";");
            for (String declaration : declarations) {
                int separator = declaration.indexOf(':');
                if (separator <= 0) {
                    continue;
                }
                String property = declaration.substring(0, separator).trim().toLowerCase(Locale.ROOT);
                String value = declaration.substring(separator + 1).trim();
                if (StringUtils.hasText(property) && StringUtils.hasText(value)) {
                    styles.put(property, value);
                }
            }
        }
        requiredStyle.forEach(styles::put);
        return serializeStyle(styles);
    }

    private static String serializeStyle(Map<String, String> styles) {
        return styles.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining("; "));
    }

    private static String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return "";
    }

    private static Map<String, String> styleMap(String... values) {
        LinkedHashMap<String, String> style = new LinkedHashMap<>();
        for (int i = 0; i + 1 < values.length; i += 2) {
            style.put(values[i], values[i + 1]);
        }
        return Collections.unmodifiableMap(style);
    }
}
