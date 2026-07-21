package com.example.hellokitty.thirdparty.dto.zhiyoubao;

/**
 * 智游宝实名游玩人证件。
 */
public record ZhiyoubaoCredential(
        String name,
        String idType,
        String id
) {
}
