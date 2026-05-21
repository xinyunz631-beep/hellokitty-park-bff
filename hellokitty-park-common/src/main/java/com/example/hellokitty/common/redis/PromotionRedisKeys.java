package com.example.hellokitty.common.redis;

/**
 * 促销配置在 Redis 中使用的统一 key 规范。
 */
public final class PromotionRedisKeys {

    private static final String PREFIX = "hellokitty:promotion";

    private PromotionRedisKeys() {
    }

    /**
     * 节假日配置缓存 key。
     */
    public static String holiday(String sceneType, String holidayDate) {
        return PREFIX + ":holiday:" + sceneType + ":" + holidayDate;
    }

    /**
     * 控制台增量发布后的目标配置缓存 key。
     */
    public static String config(String publishType, String sceneType, String targetNo) {
        return PREFIX + ":config:" + publishType + ":" + sceneType + ":" + targetNo;
    }

    /**
     * 控制台增量发布事件队列 key。
     */
    public static String incrementalQueue() {
        return PREFIX + ":sync:incremental";
    }
}
