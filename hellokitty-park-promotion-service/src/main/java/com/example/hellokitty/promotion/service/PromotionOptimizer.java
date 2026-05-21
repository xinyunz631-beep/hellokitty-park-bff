package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.dto.PromotionDiscountLine;
import com.example.hellokitty.promotion.dto.PromotionItemAllocation;
import com.example.hellokitty.promotion.dto.PromotionQuoteItem;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 促销互斥过滤和最优折扣计算器。
 */
@Component
public class PromotionOptimizer {

    /**
     * 计算最优促销方案。
     */
    public PromotionPlan optimize(PromotionQuoteRequest request, List<PromotionCandidate> candidates) {
        long originalAmount = request.items().stream().mapToLong(PromotionQuoteItem::amountCent).sum();
        List<PromotionCandidate> best = new ArrayList<>();
        search(candidates, 0, new ArrayList<>(), best, originalAmount, request.freightAmountCent());

        long itemDiscount = best.stream()
                .filter(candidate -> !candidate.freightDiscount())
                .mapToLong(PromotionCandidate::discountAmountCent)
                .sum();
        long freightDiscount = best.stream()
                .filter(PromotionCandidate::freightDiscount)
                .mapToLong(PromotionCandidate::discountAmountCent)
                .sum();
        itemDiscount = Math.min(itemDiscount, originalAmount);
        freightDiscount = Math.min(freightDiscount, request.freightAmountCent());
        long discountAmount = itemDiscount + freightDiscount;
        long payableAmount = Math.max(0, originalAmount + request.freightAmountCent() - discountAmount);

        return new PromotionPlan(
                originalAmount,
                request.freightAmountCent(),
                discountAmount,
                freightDiscount,
                payableAmount,
                toDiscountLines(best),
                allocate(request.items(), best),
                mutualExclusionMessages(candidates, best)
        );
    }

    private void search(
            List<PromotionCandidate> candidates,
            int index,
            List<PromotionCandidate> current,
            List<PromotionCandidate> best,
            long originalAmount,
            long freightAmount
    ) {
        if (index >= candidates.size()) {
            if (better(current, best, originalAmount, freightAmount)) {
                best.clear();
                best.addAll(current);
            }
            return;
        }

        search(candidates, index + 1, current, best, originalAmount, freightAmount);
        PromotionCandidate candidate = candidates.get(index);
        if (compatible(current, candidate)) {
            current.add(candidate);
            search(candidates, index + 1, current, best, originalAmount, freightAmount);
            current.removeLast();
        }
    }

    private boolean compatible(List<PromotionCandidate> current, PromotionCandidate candidate) {
        for (PromotionCandidate selected : current) {
            if (!candidate.stackable() || !selected.stackable()) {
                return false;
            }
            if (StringUtils.hasText(candidate.mutualGroupCode())
                    && candidate.mutualGroupCode().equals(selected.mutualGroupCode())) {
                return false;
            }
            if (candidate.coupon() && selected.coupon()) {
                return false;
            }
            if (candidate.itemOccupy() && selected.itemOccupy() && intersects(candidate.affectedLineNos(), selected.affectedLineNos())) {
                return false;
            }
        }
        return true;
    }

    private boolean better(
            List<PromotionCandidate> current,
            List<PromotionCandidate> best,
            long originalAmount,
            long freightAmount
    ) {
        long currentDiscount = cappedDiscount(current, originalAmount, freightAmount);
        long bestDiscount = cappedDiscount(best, originalAmount, freightAmount);
        if (currentDiscount != bestDiscount) {
            return currentDiscount > bestDiscount;
        }
        int currentPriority = current.stream().mapToInt(PromotionCandidate::priority).sum();
        int bestPriority = best.stream().mapToInt(PromotionCandidate::priority).sum();
        if (currentPriority != bestPriority) {
            return currentPriority > bestPriority;
        }
        return current.stream().filter(PromotionCandidate::coupon).count() > best.stream().filter(PromotionCandidate::coupon).count();
    }

    private long cappedDiscount(List<PromotionCandidate> candidates, long originalAmount, long freightAmount) {
        long itemDiscount = candidates.stream()
                .filter(candidate -> !candidate.freightDiscount())
                .mapToLong(PromotionCandidate::discountAmountCent)
                .sum();
        long freightDiscount = candidates.stream()
                .filter(PromotionCandidate::freightDiscount)
                .mapToLong(PromotionCandidate::discountAmountCent)
                .sum();
        return Math.min(itemDiscount, originalAmount) + Math.min(freightDiscount, freightAmount);
    }

    private boolean intersects(List<String> left, List<String> right) {
        Set<String> values = new HashSet<>(left);
        return right.stream().anyMatch(values::contains);
    }

    private List<PromotionDiscountLine> toDiscountLines(List<PromotionCandidate> candidates) {
        return candidates.stream()
                .map(candidate -> new PromotionDiscountLine(
                        candidate.discountCode(),
                        candidate.discountName(),
                        candidate.discountType(),
                        candidate.couponNo(),
                        candidate.discountAmountCent(),
                        candidate.affectedLineNos()
                ))
                .toList();
    }

    private List<PromotionItemAllocation> allocate(List<PromotionQuoteItem> items, List<PromotionCandidate> candidates) {
        Map<String, Long> originalAmounts = new LinkedHashMap<>();
        Map<String, Long> discountAmounts = new LinkedHashMap<>();
        Map<String, List<String>> discountCodes = new LinkedHashMap<>();
        Map<String, PromotionQuoteItem> itemMap = new LinkedHashMap<>();
        for (PromotionQuoteItem item : items) {
            originalAmounts.put(item.lineNo(), item.amountCent());
            discountAmounts.put(item.lineNo(), 0L);
            discountCodes.put(item.lineNo(), new ArrayList<>());
            itemMap.put(item.lineNo(), item);
        }

        for (PromotionCandidate candidate : candidates) {
            if (candidate.freightDiscount()) {
                continue;
            }
            List<String> lineNos = candidate.affectedLineNos().isEmpty()
                    ? new ArrayList<>(originalAmounts.keySet())
                    : candidate.affectedLineNos();
            allocateCandidate(candidate, lineNos, originalAmounts, discountAmounts, discountCodes);
        }

        List<PromotionItemAllocation> allocations = new ArrayList<>();
        for (PromotionQuoteItem item : items) {
            long discount = Math.min(discountAmounts.get(item.lineNo()), item.amountCent());
            allocations.add(new PromotionItemAllocation(
                    item.lineNo(),
                    item.itemId(),
                    item.itemName(),
                    item.amountCent(),
                    discount,
                    Math.max(0, item.amountCent() - discount),
                    List.copyOf(discountCodes.get(item.lineNo()))
            ));
        }
        return allocations;
    }

    private void allocateCandidate(
            PromotionCandidate candidate,
            List<String> lineNos,
            Map<String, Long> originalAmounts,
            Map<String, Long> discountAmounts,
            Map<String, List<String>> discountCodes
    ) {
        long availableTotal = lineNos.stream()
                .mapToLong(lineNo -> Math.max(0, originalAmounts.get(lineNo) - discountAmounts.get(lineNo)))
                .sum();
        if (availableTotal <= 0) {
            return;
        }
        long amount = Math.min(candidate.discountAmountCent(), availableTotal);
        long allocated = 0;
        for (int i = 0; i < lineNos.size(); i++) {
            String lineNo = lineNos.get(i);
            long available = Math.max(0, originalAmounts.get(lineNo) - discountAmounts.get(lineNo));
            long lineDiscount = i == lineNos.size() - 1 ? amount - allocated : amount * available / availableTotal;
            lineDiscount = Math.min(lineDiscount, available);
            allocated += lineDiscount;
            discountAmounts.put(lineNo, discountAmounts.get(lineNo) + lineDiscount);
            if (lineDiscount > 0) {
                discountCodes.get(lineNo).add(candidate.discountCode());
            }
        }
    }

    private List<String> mutualExclusionMessages(List<PromotionCandidate> candidates, List<PromotionCandidate> selected) {
        Map<String, PromotionCandidate> selectedByGroup = new HashMap<>();
        for (PromotionCandidate candidate : selected) {
            if (StringUtils.hasText(candidate.mutualGroupCode())) {
                selectedByGroup.put(candidate.mutualGroupCode(), candidate);
            }
        }

        List<String> messages = new ArrayList<>();
        for (PromotionCandidate candidate : candidates) {
            PromotionCandidate selectedCandidate = selectedByGroup.get(candidate.mutualGroupCode());
            if (selectedCandidate != null && !selectedCandidate.discountCode().equals(candidate.discountCode())) {
                messages.add(candidate.discountName() + " 与 " + selectedCandidate.discountName() + " 互斥，已选择更优方案");
            }
            for (PromotionCandidate selectedCandidateByItem : selected) {
                if (!candidate.discountCode().equals(selectedCandidateByItem.discountCode())
                        && candidate.itemOccupy()
                        && selectedCandidateByItem.itemOccupy()
                        && intersects(candidate.affectedLineNos(), selectedCandidateByItem.affectedLineNos())) {
                    messages.add(candidate.discountName() + " 与 " + selectedCandidateByItem.discountName() + " 占用相同明细，已选择更优方案");
                }
            }
        }
        return messages.stream().distinct().toList();
    }
}
