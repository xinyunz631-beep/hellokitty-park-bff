package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于 Drools 的促销规则引擎，DRL 规则按场景委托 {@link PromotionRuleEvaluator} 执行评估。
 */
@Primary
@Component
public class DroolsPromotionRuleEngine implements PromotionRuleEngine {

    private static final String PROMOTION_KBASE = "promotionKB";

    private final KieContainer kieContainer;

    private final PromotionRuleEvaluator evaluator;

    public DroolsPromotionRuleEngine(KieContainer kieContainer, PromotionRuleEvaluator evaluator) {
        this.kieContainer = kieContainer;
        this.evaluator = evaluator;
    }

    @Override
    public List<PromotionCandidate> evaluate(PromotionQuoteRequest request, List<PromotionActivity> activities) {
        PromotionEvaluationContext context = new PromotionEvaluationContext(request, activities);
        KieSession session = kieContainer.getKieBase(PROMOTION_KBASE).newKieSession();
        try {
            session.setGlobal("evaluator", evaluator);
            session.insert(context);
            session.fireAllRules();
        } finally {
            session.dispose();
        }
        return context.getCandidates();
    }
}
