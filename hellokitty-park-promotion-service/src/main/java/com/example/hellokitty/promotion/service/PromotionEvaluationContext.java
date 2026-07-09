package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;

import java.util.ArrayList;
import java.util.List;

/**
 * Drools 规则执行上下文，避免在 DRL 中直接匹配 {@link List} 类型。
 */
public class PromotionEvaluationContext {

    private final PromotionQuoteRequest request;

    private final List<PromotionActivity> activities;

    private final List<PromotionCandidate> candidates = new ArrayList<>();

    public PromotionEvaluationContext(PromotionQuoteRequest request, List<PromotionActivity> activities) {
        this.request = request;
        this.activities = activities == null ? List.of() : List.copyOf(activities);
    }

    public PromotionQuoteRequest getRequest() {
        return request;
    }

    public List<PromotionActivity> getActivities() {
        return activities;
    }

    public List<PromotionCandidate> getCandidates() {
        return candidates;
    }
}
