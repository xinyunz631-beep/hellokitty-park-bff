package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.dto.PromotionQuoteItem;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Mock 规则引擎实现，先覆盖乐园门票、商城、餐饮常用促销。
 *
 * <p>后续接入 Drools 时，该类可以替换为 KieSession 执行规则文件的实现。</p>
 */
@Component
public class MockPromotionRuleEngine implements PromotionRuleEngine {

    @Override
    public List<PromotionCandidate> evaluate(PromotionQuoteRequest request, List<PromotionActivity> activities) {
        List<PromotionCandidate> candidates = new ArrayList<>();
        long itemAmount = itemAmount(request);
        for (PromotionActivity activity : activities) {
            if (activity.sceneType() == PromotionSceneType.TICKET) {
                addTicketCandidate(request, activity, candidates);
                continue;
            }
            if (activity.sceneType() == PromotionSceneType.MALL) {
                addMallCandidate(request, activity, itemAmount, candidates);
                continue;
            }
            if (activity.sceneType() == PromotionSceneType.DINING) {
                addDiningCandidate(request, activity, itemAmount, candidates);
                continue;
            }
            if (activity.sceneType() == PromotionSceneType.HOTEL) {
                addGenericOrderCandidate(request, activity, itemAmount, candidates);
            }
        }
        return candidates;
    }

    private void addTicketCandidate(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            List<PromotionCandidate> candidates
    ) {
        if ("ACT_TICKET_EARLY_BIRD".equals(activity.activityNo())) {
            List<String> lineNos = request.items().stream()
                    .filter(item -> item.itemType().name().equals(activity.targetId()))
                    .map(PromotionQuoteItem::lineNo)
                    .toList();
            long discount = request.items().stream()
                    .filter(item -> lineNos.contains(item.lineNo()))
                    .mapToLong(item -> percentDiscount(item.amountCent(), activity.discountPercent(), activity.maxDiscountCent()))
                    .sum();
            if (discount > 0) {
                candidates.add(toCandidate(activity, discount, false, lineNos));
            }
            return;
        }
        if ("ACT_TICKET_FAMILY_PACKAGE".equals(activity.activityNo())) {
            List<String> adultLines = linesByCategory(request, "ADULT_TICKET");
            List<String> childLines = linesByCategory(request, "CHILD_TICKET");
            if (!adultLines.isEmpty() && !childLines.isEmpty()) {
                candidates.add(toCandidate(activity, activity.discountAmountCent(), false, List.of(adultLines.getFirst(), childLines.getFirst())));
            }
            return;
        }
        addGenericOrderCandidate(request, activity, itemAmount(request), candidates);
    }

    private void addMallCandidate(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            long itemAmount,
            List<PromotionCandidate> candidates
    ) {
        if (matchesMallMemberDiscount(request, activity)) {
            long discount = percentDiscount(itemAmount, activity.discountPercent(), activity.maxDiscountCent());
            if (discount > 0) {
                candidates.add(toCandidate(activity, discount, false, allLineNos(request)));
            }
            return;
        }
        if ("ACT_MALL_ORDER_200_30".equals(activity.activityNo()) && itemAmount >= activity.thresholdAmountCent()) {
            candidates.add(toCandidate(activity, activity.discountAmountCent(), false, allLineNos(request)));
            return;
        }
        if ("ACT_MALL_FREE_FREIGHT".equals(activity.activityNo())
                && itemAmount >= activity.thresholdAmountCent()
                && request.freightAmountCent() >= 0) {
            candidates.add(toCandidate(activity, request.freightAmountCent(), true, List.of()));
            return;
        }
        addGenericOrderCandidate(request, activity, itemAmount, candidates);
    }

    private boolean matchesMallMemberDiscount(PromotionQuoteRequest request, PromotionActivity activity) {
        if (!StringUtils.hasText(request.memberLevel())
                || !StringUtils.hasText(activity.activityNo())
                || activity.discountPercent() <= 0
                || activity.discountPercent() >= 100) {
            return false;
        }
        String expectedPrefix = "ACT_MALL_MEMBER_" + request.memberLevel().trim().toUpperCase() + "_";
        return activity.activityNo().startsWith(expectedPrefix);
    }

    private void addDiningCandidate(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            long itemAmount,
            List<PromotionCandidate> candidates
    ) {
        if ("ACT_DINING_MAIN_5_OFF".equals(activity.activityNo())) {
            List<PromotionQuoteItem> mainItems = request.items().stream()
                    .filter(item -> activity.targetId().equals(item.categoryId()))
                    .toList();
            long discount = mainItems.stream()
                    .mapToLong(item -> activity.discountAmountCent() * item.quantity())
                    .sum();
            if (discount > 0) {
                candidates.add(toCandidate(activity, discount, false, mainItems.stream().map(PromotionQuoteItem::lineNo).toList()));
            }
            return;
        }
        if ("ACT_DINING_AB_10_OFF".equals(activity.activityNo())) {
            List<String> mainLines = linesByCategory(request, "MAIN");
            List<String> drinkLines = linesByCategory(request, "DRINK");
            if (!mainLines.isEmpty() && !drinkLines.isEmpty()) {
                candidates.add(toCandidate(activity, activity.discountAmountCent(), false, List.of(mainLines.getFirst(), drinkLines.getFirst())));
            }
            return;
        }
        if ("ACT_DINING_ORDER_100_10".equals(activity.activityNo()) && itemAmount >= activity.thresholdAmountCent()) {
            candidates.add(toCandidate(activity, activity.discountAmountCent(), false, allLineNos(request)));
            return;
        }
        if ("ACT_DINING_FREE_DELIVERY".equals(activity.activityNo()) && request.freightAmountCent() > 0) {
            candidates.add(toCandidate(activity, request.freightAmountCent(), true, List.of()));
            return;
        }
        addGenericOrderCandidate(request, activity, itemAmount, candidates);
    }

    private void addGenericOrderCandidate(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            long itemAmount,
            List<PromotionCandidate> candidates
    ) {
        if (isMemberLevelActivity(activity)) {
            if (matchesMemberDiscount(request, activity)) {
                long discount = percentDiscount(itemAmount, activity.discountPercent(), activity.maxDiscountCent());
                if (discount > 0) {
                    candidates.add(toCandidate(activity, discount, false, allLineNos(request)));
                }
            }
            return;
        }
        if ("ORDER_THRESHOLD_AMOUNT".equals(activity.discountType()) && itemAmount >= activity.thresholdAmountCent()) {
            long discount = Math.min(itemAmount, activity.discountAmountCent());
            if (discount > 0) {
                candidates.add(toCandidate(activity, discount, false, allLineNos(request)));
            }
            return;
        }
        if ("ORDER_PERCENT".equals(activity.discountType()) && itemAmount >= activity.thresholdAmountCent()) {
            long discount = percentDiscount(itemAmount, activity.discountPercent(), activity.maxDiscountCent());
            if (discount > 0) {
                candidates.add(toCandidate(activity, discount, false, allLineNos(request)));
            }
            return;
        }
        if ("FREIGHT_REDUCTION".equals(activity.discountType())
                && itemAmount >= activity.thresholdAmountCent()
                && request.freightAmountCent() > 0) {
            candidates.add(toCandidate(activity, request.freightAmountCent(), true, List.of()));
        }
    }

    private boolean isMemberLevelActivity(PromotionActivity activity) {
        return StringUtils.hasText(activity.activityNo()) && activity.activityNo().contains("_MEMBER_");
    }

    private boolean matchesMemberDiscount(PromotionQuoteRequest request, PromotionActivity activity) {
        if (!StringUtils.hasText(request.memberLevel())
                || !StringUtils.hasText(activity.activityNo())
                || activity.discountPercent() <= 0
                || activity.discountPercent() >= 100) {
            return false;
        }
        String expectedPart = "_MEMBER_" + request.memberLevel().trim().toUpperCase() + "_";
        return activity.activityNo().contains(expectedPart);
    }

    private PromotionCandidate toCandidate(
            PromotionActivity activity,
            long discountAmountCent,
            boolean freightDiscount,
            List<String> affectedLineNos
    ) {
        return new PromotionCandidate(
                activity.activityNo(),
                activity.activityName(),
                activity.discountType(),
                discountAmountCent,
                freightDiscount,
                false,
                "",
                activity.mutualGroupCode(),
                activity.stackable(),
                activity.itemOccupy(),
                activity.priority(),
                affectedLineNos
        );
    }

    private long itemAmount(PromotionQuoteRequest request) {
        return request.items().stream().mapToLong(PromotionQuoteItem::amountCent).sum();
    }

    private long percentDiscount(long amountCent, int discountPercent, long maxDiscountCent) {
        long discount = amountCent * (100 - discountPercent) / 100;
        if (maxDiscountCent > 0) {
            return Math.min(discount, maxDiscountCent);
        }
        return discount;
    }

    private List<String> linesByCategory(PromotionQuoteRequest request, String categoryId) {
        return request.items().stream()
                .filter(item -> StringUtils.hasText(item.categoryId()))
                .filter(item -> categoryId.equals(item.categoryId()))
                .map(PromotionQuoteItem::lineNo)
                .toList();
    }

    private List<String> allLineNos(PromotionQuoteRequest request) {
        return request.items().stream().map(PromotionQuoteItem::lineNo).toList();
    }
}
