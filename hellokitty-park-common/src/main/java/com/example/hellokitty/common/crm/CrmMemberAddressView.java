package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * CRM 会员地址展示模型。
 */
public record CrmMemberAddressView(
        String addressNo,
        String memberNo,
        String contactName,
        String phone,
        String provinceCode,
        String provinceName,
        String cityCode,
        String cityName,
        String districtCode,
        String districtName,
        String detailAddress,
        boolean defaultAddress,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
