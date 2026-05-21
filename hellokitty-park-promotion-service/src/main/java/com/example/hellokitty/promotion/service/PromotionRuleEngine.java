package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;

import java.util.List;

/**
 * 促销规则引擎入口。
 */
public interface PromotionRuleEngine {

    /**
     * 根据订单上下文和活动配置返回自动促销候选。
     */
    List<PromotionCandidate> evaluate(PromotionQuoteRequest request, List<PromotionActivity> activities);
}
