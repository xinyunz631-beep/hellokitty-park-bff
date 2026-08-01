package com.example.hellokitty.promotion.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PromotionRuleEvaluatorTest {

    private final PromotionRuleEvaluator evaluator = new PromotionRuleEvaluator();

    @Test
    void displayDiscountNameMapsMemberLevelCodes() {
        assertThat(evaluator.displayDiscountName("会员权益-酒店折扣-L1")).isEqualTo("会员权益-酒店折扣-初级会员");
        assertThat(evaluator.displayDiscountName("会员权益-酒店折扣-L2")).isEqualTo("会员权益-酒店折扣-中级会员");
        assertThat(evaluator.displayDiscountName("会员权益-酒店折扣-L3")).isEqualTo("会员权益-酒店折扣-高级会员");
        assertThat(evaluator.displayDiscountName("会员权益-酒店折扣-高级会员")).isEqualTo("会员权益-酒店折扣-高级会员");
        assertThat(evaluator.displayDiscountName("满减活动")).isEqualTo("满减活动");
    }
}
