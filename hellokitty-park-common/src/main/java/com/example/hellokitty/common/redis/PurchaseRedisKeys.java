package com.example.hellokitty.common.redis;

/**
 * 购票与 CMS 资源在 Redis 中使用的统一 key 规范。
 */
public final class PurchaseRedisKeys {

    private static final String PREFIX = "hellokitty:purchase";

    private PurchaseRedisKeys() {
    }

    /**
     * 购票列表缓存 key。
     */
    public static String menuList(String sceneType) {
        return PREFIX + ":menu:list:" + sceneType;
    }

    /**
     * 购票列表全量配置缓存 key。
     */
    public static String menuAllList(String sceneType) {
        return PREFIX + ":menu:list:ALL:" + sceneType;
    }

    /**
     * 单个购票菜单项缓存 key。
     */
    public static String menuItem(String menuNo) {
        return PREFIX + ":menu:item:" + menuNo;
    }

    /**
     * 后台购票列表配置详情缓存 key。
     */
    public static String menuConfigItem(String menuNo) {
        return PREFIX + ":menu:config:item:" + menuNo;
    }

    /**
     * CMS 资源位列表缓存 key。
     */
    public static String cmsResourceList(String sceneType, String pageCode) {
        return cmsResourceList(sceneType, pageCode, "ACTIVE");
    }

    /**
     * CMS 资源位全量列表缓存 key。
     */
    public static String cmsResourceAllList(String sceneType, String pageCode) {
        return cmsResourceList(sceneType, pageCode, "ALL");
    }

    private static String cmsResourceList(String sceneType, String pageCode, String mode) {
        return PREFIX + ":cms:list:" + mode + ":" + sceneType + ":" + pageCode;
    }

    /**
     * 单个 CMS 资源位缓存 key。
     */
    public static String cmsResource(String slotCode) {
        return PREFIX + ":cms:item:" + slotCode;
    }
}
