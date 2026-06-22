package com.example.hellokitty.common.crm;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * 小程序会员中心个人资料和顶部汇总。
 */
public record CrmMemberProfileView(
        String memberNo,
        String platform,
        String appId,
        String externalUserId,
        String nickName,
        String avatarUrl,
        String phone,
        String idCardNo,
        LocalDate birthday,
        String gender,
        String regionCode,
        String regionName,
        String carPlateNo,
        String onlineStoreUrl,
        String memberSchemeId,
        String memberSchemeName,
        String levelCode,
        String levelName,
        int levelNo,
        String badgeColor,
        String iconUrl,
        long growthValue,
        String nextLevelCode,
        String nextLevelName,
        Long nextLevelGrowth,
        long pointsBalance,
        int couponCount,
        int favoriteCount,
        long distributionAmountCent,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
