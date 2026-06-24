package com.example.hellokitty.thirdparty.dto.zhiyoubao;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

/**
 * 智游宝券码核销请求。
 *
 * @param couponCode 待核销的电子券码
 * @param deviceNo   商米核销设备编号
 */
public record ZhiyoubaoVerifyCouponRequest(
        @NotBlank(message = "券码不能为空")
        @JsonAlias("couponNo")
        String couponCode,

        @NotBlank(message = "设备编号不能为空")
        @JsonAlias({"deviceCode", "terminalNo"})
        String deviceNo
) {
}
