package com.example.hellokitty.bff.verifier;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 商米核销设备提交的券码核销请求。
 */
public record BffVerifyCouponRequest(
        @NotBlank(message = "券码不能为空")
        @Size(max = 256, message = "券码长度不能超过 256")
        @JsonAlias("couponNo")
        String couponCode,

        @NotBlank(message = "设备编号不能为空")
        @Size(max = 128, message = "设备编号长度不能超过 128")
        @JsonAlias({"deviceCode", "terminalNo"})
        String deviceNo,

        @Size(max = 128, message = "操作员名称长度不能超过 128")
        String operatorName
) {
}
