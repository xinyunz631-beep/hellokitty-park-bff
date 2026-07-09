package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionItemType;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.dto.PromotionQuoteItem;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import com.example.hellokitty.promotion.config.PromotionKieContainerFactory;
import org.junit.jupiter.api.Test;
import org.kie.api.KieServices;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DroolsPromotionRuleEngineTest {

    @Test
    void evaluateShouldApplyTicketFamilyPackageViaDrools() {
        DroolsPromotionRuleEngine engine = new DroolsPromotionRuleEngine(
                PromotionKieContainerFactory.create(KieServices.Factory.get()),
                new PromotionRuleEvaluator()
        );

        PromotionActivity familyPackage = new PromotionActivity(
                "ACT_TICKET_FAMILY_PACKAGE",
                PromotionSceneType.TICKET,
                "亲子套票",
                "ORDER_THRESHOLD_AMOUNT",
                "ORDER",
                "",
                0,
                5000,
                0,
                0,
                "",
                true,
                true,
                false,
                10
        );
        List<PromotionCandidate> candidates = engine.evaluate(
                new PromotionQuoteRequest(
                        PromotionSceneType.TICKET,
                        "USER10001",
                        "VIP",
                        "WECHAT",
                        List.of(
                                new PromotionQuoteItem("L1", "T1", PromotionItemType.TICKET, "成人票", "ADULT_TICKET", null, 19900, 1, Map.of()),
                                new PromotionQuoteItem("L2", "T2", PromotionItemType.TICKET, "儿童票", "CHILD_TICKET", null, 9900, 1, Map.of())
                        ),
                        0,
                        List.of(),
                        Map.of()
                ),
                List.of(familyPackage)
        );

        assertThat(candidates)
                .hasSize(1)
                .first()
                .extracting(PromotionCandidate::discountCode, PromotionCandidate::discountAmountCent)
                .containsExactly("ACT_TICKET_FAMILY_PACKAGE", 5000L);
    }
}
