package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * 小程序会员码展示模型。
 */
public record CrmMemberCodeView(
        String memberNo,
        String qrContent,
        boolean legacyBound,
        String legacyMemberNo,
        OffsetDateTime updatedAt
) {
}
