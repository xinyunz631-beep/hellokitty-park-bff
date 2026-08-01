package com.example.hellokitty.adminconfig.service;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * AI 调价目标名称的归一化与相似度匹配。
 */
final class AdminAiNameMatcher {

    private static final Pattern STRIP_PATTERN = Pattern.compile("[\\s\\p{P}\\p{S}]+");

    private AdminAiNameMatcher() {
    }

    /**
     * 去空白、去全半角括号/书名号/标点并转小写。
     */
    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return STRIP_PATTERN.matcher(value.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    /**
     * 归一化后互为子串返回 1.0，否则按字符二元组 Dice 系数计算 0~1 分值。
     */
    static double similarity(String left, String right) {
        String a = normalize(left);
        String b = normalize(right);
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        if (a.equals(b) || a.contains(b) || b.contains(a)) {
            return 1.0;
        }
        if (a.length() < 2 || b.length() < 2) {
            return 0.0;
        }
        Map<String, Integer> bigrams = new HashMap<>();
        for (int index = 0; index < a.length() - 1; index++) {
            bigrams.merge(a.substring(index, index + 2), 1, Integer::sum);
        }
        int shared = 0;
        for (int index = 0; index < b.length() - 1; index++) {
            String bigram = b.substring(index, index + 2);
            Integer count = bigrams.get(bigram);
            if (count != null && count > 0) {
                shared++;
                bigrams.put(bigram, count - 1);
            }
        }
        return 2.0 * shared / (a.length() - 1 + b.length() - 1);
    }
}
