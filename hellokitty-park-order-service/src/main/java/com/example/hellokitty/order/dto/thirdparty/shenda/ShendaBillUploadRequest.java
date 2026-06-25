package com.example.hellokitty.order.dto.thirdparty.shenda;

import java.util.List;
import java.util.Map;

/**
 * 深大零售消费单据上报请求。
 */
public record ShendaBillUploadRequest(
        String timeStamp,
        String billNo,
        String tradeDate,
        String locationCode,
        String storageCode,
        List<Map<String, Object>> goodsInfo,
        List<Map<String, Object>> payInfo
) {
}
