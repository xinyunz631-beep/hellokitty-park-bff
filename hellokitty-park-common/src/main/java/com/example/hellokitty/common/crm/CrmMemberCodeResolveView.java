package com.example.hellokitty.common.crm;

/**
 * 会员码反解后的会员身份摘要。
 */
public record CrmMemberCodeResolveView(
        String memberNo,
        String platform,
        String appId,
        String externalUserId,
        String memberName,
        String phone,
        String idCardNo,
        String levelCode,
        String levelName
) {
}
