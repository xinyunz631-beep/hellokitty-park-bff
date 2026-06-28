package com.example.hellokitty.common.id;

import com.example.hellokitty.common.order.OrderSceneType;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.security.SecureRandom;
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

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final AtomicLong ORDER_SEQUENCE_STATE = new AtomicLong(-1L);

    private static final String NODE_CODE = resolveNodeCode();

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
        String body = "CP" + encodeBase32(System.currentTimeMillis(), 9) + randomBase32(12);
        return body + checkChar(body);
    }

    public static String nextMemberNo() {
        String body = "MBR" + randomBase32(16);
        return body + checkChar(body);
    }

    public static String nextTimeRandomNo(String prefix) {
        String normalizedPrefix = normalizePrefix(prefix);
        String body = normalizedPrefix + encodeBase32(System.currentTimeMillis(), 9) + randomBase32(10);
        return body + checkChar(body);
    }

    public static boolean hasValidCheckChar(String value) {
        if (value == null || value.length() < 2) {
            return false;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        String body = normalized.substring(0, normalized.length() - 1);
        return normalized.charAt(normalized.length() - 1) == checkChar(body);
    }

    private static String nextSortableNo(String prefix) {
        String normalizedPrefix = normalizePrefix(prefix);
        long state = nextOrderSequenceState();
        long sequence = state & 0x7FFFL;
        String timestamp = LocalDateTime.now(DEFAULT_ZONE).format(ORDER_TIME_FORMATTER);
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

    private static String randomBase32(int length) {
        StringBuilder builder = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            builder.append(HUMAN_BASE32[SECURE_RANDOM.nextInt(HUMAN_BASE32.length)]);
        }
        return builder.toString();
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
