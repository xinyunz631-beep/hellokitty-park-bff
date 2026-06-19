package com.example.hellokitty.common.redis;

/**
 * CRM 会员中心在 Redis 中使用的统一 key 规范。
 */
public final class CrmRedisKeys {

    private static final String PREFIX = "hellokitty:crm";

    private CrmRedisKeys() {
    }

    public static String memberProfile(String platform, String appId, String externalUserId) {
        return PREFIX + ":member:profile:" + platform + ":" + appId + ":" + externalUserId;
    }

    public static String memberAddresses(String memberNo) {
        return PREFIX + ":member:addresses:" + memberNo;
    }

    public static String memberFavorites(String memberNo) {
        return PREFIX + ":member:favorites:" + memberNo;
    }

    public static String memberCode(String memberNo) {
        return PREFIX + ":member:code:" + memberNo;
    }

    public static String legacyBind(String memberNo) {
        return PREFIX + ":member:legacy-bind:" + memberNo;
    }

    public static String levelActiveList() {
        return PREFIX + ":level:list:ACTIVE";
    }

    public static String levelAllList() {
        return PREFIX + ":level:list:ALL";
    }

    public static String levelItem(String levelCode) {
        return PREFIX + ":level:item:" + levelCode;
    }

    public static String benefitActiveList(String levelCode) {
        return PREFIX + ":benefit:list:ACTIVE:" + levelCode;
    }

    public static String benefitAllList(String levelCode) {
        return PREFIX + ":benefit:list:ALL:" + levelCode;
    }

    public static String benefitItem(String benefitNo) {
        return PREFIX + ":benefit:item:" + benefitNo;
    }

    public static String entryConfigActiveList(String itemType) {
        return PREFIX + ":entry:config:list:ACTIVE:" + itemType;
    }

    public static String entryConfigAllList(String itemType) {
        return PREFIX + ":entry:config:list:ALL:" + itemType;
    }

    public static String entryConfigItem(String itemNo) {
        return PREFIX + ":entry:config:item:" + itemNo;
    }
}
