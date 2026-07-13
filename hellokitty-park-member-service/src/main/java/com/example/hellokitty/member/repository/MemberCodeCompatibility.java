package com.example.hellokitty.member.repository;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 动态会员码格式与兼容规则，兼容旧 POS 将二维码转大写并截断为 50 字符的既有行为。
 */
final class MemberCodeCompatibility {

    static final String TOKEN_PREFIX = "MEMBER_CODE_TOKEN:";

    static final String SHORT_TOKEN_PREFIX = "H:";

    static final int SHORT_TOKEN_LENGTH = 12;

    static final int LEGACY_POS_TOKEN_LENGTH = 50;

    private static final int SHORT_TOKEN_BODY_LENGTH = SHORT_TOKEN_LENGTH - SHORT_TOKEN_PREFIX.length();

    private static final Pattern SHORT_TOKEN_PATTERN = Pattern.compile(
            "^" + SHORT_TOKEN_PREFIX + "[0-9A-Z]{" + SHORT_TOKEN_BODY_LENGTH + "}$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DASHED_TOKEN_PATTERN = Pattern.compile(
            "^" + TOKEN_PREFIX + "([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMPACT_TOKEN_PATTERN = Pattern.compile(
            "^" + TOKEN_PREFIX + "([0-9a-f]{32})$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LEGACY_POS_TOKEN_PATTERN = Pattern.compile(
            "^" + TOKEN_PREFIX + "([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{8})$",
            Pattern.CASE_INSENSITIVE
    );

    private MemberCodeCompatibility() {
    }

    static List<String> issuedAliases(String canonicalToken) {
        if (SHORT_TOKEN_PATTERN.matcher(canonicalToken).matches()) {
            return List.of(canonicalToken.toUpperCase(Locale.ROOT));
        }
        if (!isStandardToken(canonicalToken)) {
            throw new IllegalArgumentException("会员码不是标准动态令牌");
        }
        return List.of(canonicalToken, legacyPosAlias(canonicalToken));
    }

    static List<String> lookupCandidates(String receivedToken) {
        Set<String> candidates = new LinkedHashSet<>();
        candidates.add(receivedToken);

        if (SHORT_TOKEN_PATTERN.matcher(receivedToken).matches()) {
            candidates.add(receivedToken.toUpperCase(Locale.ROOT));
        }

        Matcher dashedMatcher = DASHED_TOKEN_PATTERN.matcher(receivedToken);
        if (dashedMatcher.matches()) {
            candidates.add(TOKEN_PREFIX + dashedMatcher.group(1).toLowerCase(Locale.ROOT));
        }

        Matcher compactMatcher = COMPACT_TOKEN_PATTERN.matcher(receivedToken);
        if (compactMatcher.matches()) {
            candidates.add(TOKEN_PREFIX + compactMatcher.group(1).toLowerCase(Locale.ROOT));
            candidates.add(TOKEN_PREFIX + compactMatcher.group(1).toUpperCase(Locale.ROOT));
        }

        Matcher legacyMatcher = LEGACY_POS_TOKEN_PATTERN.matcher(receivedToken);
        if (legacyMatcher.matches()) {
            candidates.add(TOKEN_PREFIX + legacyMatcher.group(1).toUpperCase(Locale.ROOT));
        }
        return new ArrayList<>(candidates);
    }

    static boolean isDynamicToken(String value) {
        return SHORT_TOKEN_PATTERN.matcher(value).matches()
                || value.regionMatches(true, 0, TOKEN_PREFIX, 0, TOKEN_PREFIX.length());
    }

    static String shortToken(UUID uuid) {
        String base36 = new BigInteger(uuid.toString().replace("-", ""), 16)
                .toString(36)
                .toUpperCase(Locale.ROOT);
        String padded = "0".repeat(SHORT_TOKEN_BODY_LENGTH) + base36;
        return SHORT_TOKEN_PREFIX + padded.substring(padded.length() - SHORT_TOKEN_BODY_LENGTH);
    }

    static String legacyPosAlias(String canonicalToken) {
        Matcher dashedMatcher = DASHED_TOKEN_PATTERN.matcher(canonicalToken);
        Matcher compactMatcher = COMPACT_TOKEN_PATTERN.matcher(canonicalToken);
        String tokenBody;
        if (dashedMatcher.matches()) {
            tokenBody = dashedMatcher.group(1);
        } else if (compactMatcher.matches()) {
            tokenBody = compactMatcher.group(1);
        } else {
            throw new IllegalArgumentException("会员码不是标准动态令牌");
        }
        String upperToken = TOKEN_PREFIX + tokenBody.toUpperCase(Locale.ROOT);
        return upperToken.substring(0, LEGACY_POS_TOKEN_LENGTH);
    }

    private static boolean isStandardToken(String token) {
        return DASHED_TOKEN_PATTERN.matcher(token).matches()
                || COMPACT_TOKEN_PATTERN.matcher(token).matches();
    }
}
