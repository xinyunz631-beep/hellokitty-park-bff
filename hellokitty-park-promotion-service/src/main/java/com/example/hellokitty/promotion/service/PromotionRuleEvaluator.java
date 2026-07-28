package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.dto.PromotionQuoteItem;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 促销规则评估器，封装各业务场景的优惠命中逻辑，供 Drools 规则与 Mock 引擎复用。
 */
@Component
public class PromotionRuleEvaluator {

    private static final Map<String, String> MEMBER_LEVEL_DISPLAY_NAMES = Map.of(
            "L1", "初级会员",
            "L2", "中级会员",
            "L3", "高级会员"
    );

    public void evaluateAll(PromotionEvaluationContext context) {
        for (PromotionActivity activity : context.getActivities()) {
            evaluate(context.getRequest(), activity, context.getCandidates());
        }
    }

    public void evaluate(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            List<PromotionCandidate> candidates
    ) {
        if (activity.sceneType() == PromotionSceneType.TICKET) {
            evaluateTicket(request, activity, candidates);
            return;
        }
        if (activity.sceneType() == PromotionSceneType.MALL) {
            evaluateMall(request, activity, candidates);
            return;
        }
        if (activity.sceneType() == PromotionSceneType.DINING) {
            evaluateDining(request, activity, candidates);
            return;
        }
        if (activity.sceneType() == PromotionSceneType.HOTEL) {
            evaluateHotel(request, activity, candidates);
        }
    }

    public void evaluateTicket(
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
                candidates.add(toCandidate(activity, activity.discountAmountCent(), false,
                        List.of(adultLines.getFirst(), childLines.getFirst())));
            }
            return;
        }
        evaluateGenericOrder(request, activity, itemAmount(request), candidates);
    }

    public void evaluateMall(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            List<PromotionCandidate> candidates
    ) {
        long itemAmount = itemAmount(request);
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
        evaluateGenericOrder(request, activity, itemAmount, candidates);
    }

    public void evaluateDining(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            List<PromotionCandidate> candidates
    ) {
        long itemAmount = itemAmount(request);
        if ("ACT_DINING_MAIN_5_OFF".equals(activity.activityNo())) {
            List<PromotionQuoteItem> mainItems = request.items().stream()
                    .filter(item -> activity.targetId().equals(item.categoryId()))
                    .toList();
            long discount = mainItems.stream()
                    .mapToLong(item -> activity.discountAmountCent() * item.quantity())
                    .sum();
            if (discount > 0) {
                candidates.add(toCandidate(activity, discount, false,
                        mainItems.stream().map(PromotionQuoteItem::lineNo).toList()));
            }
            return;
        }
        if ("ACT_DINING_AB_10_OFF".equals(activity.activityNo())) {
            List<String> mainLines = linesByCategory(request, "MAIN");
            List<String> drinkLines = linesByCategory(request, "DRINK");
            if (!mainLines.isEmpty() && !drinkLines.isEmpty()) {
                candidates.add(toCandidate(activity, activity.discountAmountCent(), false,
                        List.of(mainLines.getFirst(), drinkLines.getFirst())));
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
        evaluateGenericOrder(request, activity, itemAmount, candidates);
    }

    public void evaluateHotel(
            PromotionQuoteRequest request,
            PromotionActivity activity,
            List<PromotionCandidate> candidates
    ) {
        evaluateGenericOrder(request, activity, itemAmount(request), candidates);
    }

    public void evaluateGenericOrder(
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
                displayDiscountName(activity.activityName()),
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

    /**
     * 会员等级优惠展示名：历史运行态可能以 -L1/-L2/-L3 结尾，对客展示转为初级/中级/高级会员。
     */
    String displayDiscountName(String activityName) {
        if (!StringUtils.hasText(activityName)) {
            return activityName;
        }
        int separator = activityName.lastIndexOf('-');
        if (separator < 0 || separator >= activityName.length() - 1) {
            return activityName;
        }
        String suffix = activityName.substring(separator + 1).trim().toUpperCase(Locale.ROOT);
        String displayLevel = MEMBER_LEVEL_DISPLAY_NAMES.get(suffix);
        if (displayLevel == null) {
            return activityName;
        }
        return activityName.substring(0, separator + 1) + displayLevel;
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
