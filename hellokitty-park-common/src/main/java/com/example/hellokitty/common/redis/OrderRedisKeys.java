package com.example.hellokitty.common.redis;

/**
 * 订单在 Redis 中使用的统一 key 规范。
 */
public final class OrderRedisKeys {

    private static final String PREFIX = "hellokitty:order";

    private OrderRedisKeys() {
    }

    public static String detail(String userId, String orderNo) {
        return PREFIX + ":detail:" + userId + ":" + orderNo;
    }

    public static String userList(String userId, String sceneType) {
        return PREFIX + ":list:" + userId + ":" + sceneType;
    }
}
