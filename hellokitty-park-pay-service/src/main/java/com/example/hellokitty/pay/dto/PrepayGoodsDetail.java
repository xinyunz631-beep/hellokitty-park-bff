package com.example.hellokitty.pay.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 微信 JSAPI 下单商品明细。
 */
public record PrepayGoodsDetail(
        @NotBlank
        @Size(max = 32)
        @Pattern(regexp = "[A-Za-z0-9_-]+")
        String merchantGoodsId,

        @NotBlank
        @Size(max = 256)
        String goodsName,

        @Min(1)
        int quantity,

        @Min(0)
        long unitPriceCent
) {
}
