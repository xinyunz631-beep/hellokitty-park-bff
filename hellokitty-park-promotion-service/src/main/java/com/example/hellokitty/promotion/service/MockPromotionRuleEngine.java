package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;

import java.util.ArrayList;
import java.util.List;

/**
 * Mock 规则引擎实现，先覆盖乐园门票、商城、餐饮常用促销。
 *
 * <p>保留供单元测试直接构造使用；生产环境由 {@link DroolsPromotionRuleEngine} 接管。</p>
 */
public class MockPromotionRuleEngine implements PromotionRuleEngine {

    private final PromotionRuleEvaluator evaluator;

    public MockPromotionRuleEngine() {
        this(new PromotionRuleEvaluator());
    }

    MockPromotionRuleEngine(PromotionRuleEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    @Override
    public List<PromotionCandidate> evaluate(PromotionQuoteRequest request, List<PromotionActivity> activities) {
        List<PromotionCandidate> candidates = new ArrayList<>();
        for (PromotionActivity activity : activities) {
            if (activity.sceneType() == PromotionSceneType.TICKET) {
                evaluator.evaluateTicket(request, activity, candidates);
                continue;
            }
            if (activity.sceneType() == PromotionSceneType.MALL) {
                evaluator.evaluateMall(request, activity, candidates);
                continue;
            }
            if (activity.sceneType() == PromotionSceneType.DINING) {
                evaluator.evaluateDining(request, activity, candidates);
                continue;
            }
            if (activity.sceneType() == PromotionSceneType.HOTEL) {
                evaluator.evaluateHotel(request, activity, candidates);
            }
        }
        return candidates;
    }
}
