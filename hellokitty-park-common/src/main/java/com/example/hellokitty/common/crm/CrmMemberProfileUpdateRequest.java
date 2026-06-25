package com.example.hellokitty.common.crm;

import java.time.LocalDate;

/**
 * 小程序会员资料更新请求。
 */
public record CrmMemberProfileUpdateRequest(
        String nickName,

        String avatarUrl,

        String phone,

        String idCardNo,

        LocalDate birthday,

        String gender,

        String regionCode,

        String regionName,

        String carPlateNo,

        String onlineStoreUrl
) {
}
