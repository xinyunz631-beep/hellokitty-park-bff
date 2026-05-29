package com.example.hellokitty.common.crm;

import jakarta.validation.constraints.NotBlank;

/**
 * 小程序会员地址新增/编辑请求。
 */
public record CrmMemberAddressUpdateRequest(
        String addressNo,

        @NotBlank(message = "收货人姓名不能为空")
        String contactName,

        @NotBlank(message = "收货人手机号不能为空")
        String phone,

        String provinceCode,

        String provinceName,

        String cityCode,

        String cityName,

        String districtCode,

        String districtName,

        @NotBlank(message = "详细地址不能为空")
        String detailAddress,

        boolean defaultAddress
) {
}
