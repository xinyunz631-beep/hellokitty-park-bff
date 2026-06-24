package com.example.hellokitty.bff.crm;

import java.time.OffsetDateTime;

/**
 * Front-facing member address without internal member identifiers.
 */
public record BffCrmMemberAddressView(
        String addressNo,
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
