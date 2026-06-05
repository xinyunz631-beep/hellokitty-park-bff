package com.example.hellokitty.thirdparty.dto.shenda;

import java.util.List;

/**
 * 深大退货试算/确认请求。
 */
public record ShendaReturnGoodsRequest(
        String orderId,
        List<ShendaReturnLine> productLines
) {
}
