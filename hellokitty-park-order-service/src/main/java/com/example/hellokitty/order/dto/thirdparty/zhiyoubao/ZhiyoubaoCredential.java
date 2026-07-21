package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

/**
 * 智游宝实名游玩人证件。
 */
public record ZhiyoubaoCredential(
        String name,
        String idType,
        String id
) {
}
