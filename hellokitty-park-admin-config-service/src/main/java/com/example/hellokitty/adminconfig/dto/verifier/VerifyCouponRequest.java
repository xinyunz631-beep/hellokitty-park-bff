package com.example.hellokitty.adminconfig.dto.verifier;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 核销应用券码核销请求。
 */
public record VerifyCouponRequest(
        @NotBlank(message = "券码不能为空")
        @Size(max = 256, message = "券码长度不能超过 256")
        String couponCode,

        @NotBlank(message = "设备编号不能为空")
        @Size(max = 128, message = "设备编号长度不能超过 128")
        String deviceNo
) {
}
