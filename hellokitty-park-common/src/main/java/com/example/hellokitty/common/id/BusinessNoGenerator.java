package com.example.hellokitty.common.id;

import com.example.hellokitty.common.order.OrderSceneType;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Centralized business number generator for externally visible order, coupon, and member numbers.
 */
public final class BusinessNoGenerator {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter ORDER_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private static final char[] HUMAN_BASE32 = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();

    private static final AtomicLong ORDER_SEQUENCE_STATE = new AtomicLong(-1L);

    private static final AtomicLong NUMERIC_SEQUENCE_STATE = new AtomicLong(-1L);

    private static final String NODE_CODE = resolveNodeCode();

    private static final char NODE_NUMERIC_CODE = resolveNodeNumericCode();

    private BusinessNoGenerator() {
    }

    public static String nextOrderNo(OrderSceneType sceneType) {
        return nextOrderNo(sceneType == null ? null : sceneType.name());
    }

    public static String nextOrderNo(String sceneType) {
        return nextSortableNo(orderPrefix(sceneType));
    }

    public static String nextOrderRelatedNo(String prefix) {
        return nextSortableNo(prefix);
    }

    public static String nextCouponNo() {
        return nextNumericNo('6');
    }

    public static String nextCouponTemplateNo() {
        return nextNumericNo('5');
    }

    public static String nextMemberNo() {
        return nextMemberNo(null);
    }

    public static String nextMemberNo(String channel) {
        return nextNumericNo(memberChannelDigit(channel));
    }

    public static String nextTimeRandomNo(String prefix) {
        return nextNumericNo(genericNumericDigit(prefix));
    }

    public static boolean hasValidCheckChar(String value) {
        if (value == null || value.length() < 2) {
            return false;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (normalized.matches("\\d{12,16}")) {
            return hasValidNumericCheckDigit(normalized);
        }
        String body = normalized.substring(0, normalized.length() - 1);
        return normalized.charAt(normalized.length() - 1) == checkChar(body);
    }

    public static boolean hasValidNumericCheckDigit(String value) {
        if (value == null || !value.trim().matches("\\d{12,16}")) {
            return false;
        }
        String normalized = value.trim();
        String body = normalized.substring(0, normalized.length() - 1);
        return normalized.charAt(normalized.length() - 1) == numericCheckDigit(body);
    }

    private static String nextSortableNo(String prefix) {
        String normalizedPrefix = normalizePrefix(prefix);
        long state = nextOrderSequenceState();
        long millis = state >>> 15;
        long sequence = state & 0x7FFFL;
        String timestamp = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), DEFAULT_ZONE).format(ORDER_TIME_FORMATTER);
        String body = normalizedPrefix + timestamp + NODE_CODE + encodeBase32(sequence, 3);
        return body + checkChar(body);
    }

    private static long nextOrderSequenceState() {
        while (true) {
            long now = System.currentTimeMillis();
            long current = ORDER_SEQUENCE_STATE.get();
            long currentMillis = current < 0 ? -1L : current >>> 15;
            long currentSequence = current < 0 ? -1L : current & 0x7FFFL;
            long nextMillis = Math.max(now, currentMillis);
            long nextSequence = nextMillis == currentMillis ? currentSequence + 1 : 0;
            if (nextSequence > 0x7FFFL) {
                Thread.yield();
                continue;
            }
            long next = (nextMillis << 15) | nextSequence;
            if (ORDER_SEQUENCE_STATE.compareAndSet(current, next)) {
                return next;
            }
        }
    }

    private static String nextNumericNo(char typeDigit) {
        LocalDateTime now = LocalDateTime.now(DEFAULT_ZONE);
        int dateNumber = Integer.parseInt(now.format(DateTimeFormatter.ofPattern("yyMMdd")));
        long minSequence = (now.toLocalTime().toNanoOfDay() / 1_000_000L) / 10L;
        long state = nextNumericSequenceState(dateNumber, minSequence);
        long sequence = state & 0xFFFF_FFFFL;
        String body = new StringBuilder(15)
                .append(typeDigit)
                .append(String.format(Locale.ROOT, "%06d", dateNumber))
                .append(NODE_NUMERIC_CODE)
                .append(String.format(Locale.ROOT, "%07d", sequence))
                .toString();
        return body + numericCheckDigit(body);
    }

    private static long nextNumericSequenceState(int dateNumber, long minSequence) {
        while (true) {
            long current = NUMERIC_SEQUENCE_STATE.get();
            int currentDate = current < 0 ? -1 : (int) (current >>> 32);
            long currentSequence = current < 0 ? -1L : current & 0xFFFF_FFFFL;
            long nextSequence = currentDate == dateNumber ? Math.max(minSequence, currentSequence + 1) : minSequence;
            if (nextSequence > 9_999_999L) {
                Thread.yield();
                continue;
            }
            long next = ((long) dateNumber << 32) | nextSequence;
            if (NUMERIC_SEQUENCE_STATE.compareAndSet(current, next)) {
                return next;
            }
        }
    }

    private static String orderPrefix(String sceneType) {
        if (sceneType == null) {
            return "ORD";
        }
        return switch (sceneType.trim().toUpperCase(Locale.ROOT)) {
            case "TICKET" -> "TKT";
            case "MALL" -> "MAL";
            case "HOTEL" -> "HTL";
            default -> "ORD";
        };
    }

    private static String normalizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "NO";
        }
        return prefix.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    private static char memberChannelDigit(String channel) {
        String normalized = normalizePrefix(channel);
        if (normalized.contains("WECHAT") || normalized.contains("WX") || normalized.contains("MINI")) {
            return '1';
        }
        if (normalized.contains("ALIPAY") || normalized.contains("ALI")) {
            return '2';
        }
        if (normalized.contains("POS") || normalized.contains("STORE") || normalized.contains("OFFLINE")) {
            return '3';
        }
        if (normalized.contains("ADMIN") || normalized.contains("MANUAL")) {
            return '4';
        }
        if (normalized.contains("LEGACY")) {
            return '8';
        }
        return '9';
    }

    private static char genericNumericDigit(String prefix) {
        String normalized = normalizePrefix(prefix);
        if (normalized.contains("CP") || normalized.contains("COUPON")) {
            return '6';
        }
        if (normalized.contains("PROMO") || normalized.contains("QUOTE")) {
            return '7';
        }
        return '9';
    }

    private static String encodeBase32(long value, int width) {
        char[] buffer = new char[width];
        long remaining = Math.max(0, value);
        for (int index = width - 1; index >= 0; index--) {
            buffer[index] = HUMAN_BASE32[(int) (remaining & 31L)];
            remaining >>>= 5;
        }
        return new String(buffer);
    }

    private static char checkChar(String body) {
        int sum = 0;
        for (int index = 0; index < body.length(); index++) {
            sum += body.charAt(index) * (index + 3);
        }
        return HUMAN_BASE32[sum % HUMAN_BASE32.length];
    }

    private static char numericCheckDigit(String body) {
        int sum = 0;
        boolean doubleDigit = true;
        for (int index = body.length() - 1; index >= 0; index--) {
            int digit = body.charAt(index) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return (char) ('0' + ((10 - (sum % 10)) % 10));
    }

    private static String resolveNodeCode() {
        String configured = firstNonBlank(
                System.getProperty("hkp.nodeCode"),
                System.getenv("HKP_NODE_CODE")
        );
        if (configured != null) {
            String normalized = configured.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
            if (normalized.matches("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{2,}")) {
                return normalized.substring(0, 2);
            }
            return encodeBase32(Math.abs((long) normalized.hashCode()), 2);
        }
        return encodeBase32(Math.abs((long) hostName().hashCode()), 2);
    }

    private static char resolveNodeNumericCode() {
        String configured = firstNonBlank(
                System.getProperty("hkp.nodeNumericCode"),
                System.getenv("HKP_NODE_NUMERIC_CODE")
        );
        if (configured != null) {
            String digits = configured.replaceAll("\\D", "");
            if (!digits.isEmpty()) {
                return digits.charAt(0);
            }
        }
        return (char) ('0' + Math.floorMod(hostName().hashCode(), 10));
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException exception) {
            return "localhost";
        }
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }
}
