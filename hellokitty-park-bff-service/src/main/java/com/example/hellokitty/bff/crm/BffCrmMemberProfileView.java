package com.example.hellokitty.bff.crm;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Front-facing member profile. Platform openId/userId is kept inside the BFF login context.
 */
public record BffCrmMemberProfileView(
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
