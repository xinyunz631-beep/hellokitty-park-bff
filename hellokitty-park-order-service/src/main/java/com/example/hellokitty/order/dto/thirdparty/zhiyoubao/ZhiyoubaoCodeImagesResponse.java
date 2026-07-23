package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

import java.util.List;

/**
 * 智游宝短链/长链展示页解析出的全部入园码图片。
 */
public record ZhiyoubaoCodeImagesResponse(
        String orderCode,
        String shortUrl,
        String pageUrl,
        List<ZhiyoubaoCodeImageItem> items
) {
}
