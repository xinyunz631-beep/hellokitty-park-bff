package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * 老会员绑定结果。
 */
public record CrmLegacyMemberBindView(
        String memberNo,
        String legacyMemberNo,
        String phone,
        boolean bound,
        String message,
        OffsetDateTime updatedAt
) {
}
