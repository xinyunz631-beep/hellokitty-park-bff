package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

/**
 * 智游宝短链展示页解析出的单张入园码。
 */
public record ZhiyoubaoCodeImageItem(
        String title,
        String orderDetailId,
        String orderAuthId,
        String assistCheckNo,
        String checkStatus,
        String checkStatusStr,
        String codeImage
) {
}
