package com.example.hellokitty.bff.auth;

import java.time.LocalDate;

/**
 * 小程序前端可见的会员基础信息，不暴露会员号、openId 或支付宝 userId。
 */
public record MiniProgramMemberInfoView(
        String nickName,
        String avatarUrl,
        String phone,
        LocalDate birthday,
        String gender,
        String levelCode,
        String levelName,
        int levelNo,
        String badgeColor,
        String iconUrl,
        long growthValue,
        String status
) {
}
