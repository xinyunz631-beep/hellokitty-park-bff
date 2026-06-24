package com.example.hellokitty.adminconfig.dto.hotel;

import java.util.List;

/**
 * 酒店后台接口共享嵌套结构。
 */
public final class HotelSharedRecords {

    private HotelSharedRecords() {
    }

    public record ImageAsset(
            String id,
            String url,
            String alt,
            int sortOrder
    ) {
    }

    public record AuditRecord(
            String id,
            String action,
            String operator,
            String operatedAt,
            String remark
    ) {
    }

    public record BenefitItem(
            String benefitId,
            String title,
            String benefitType,
            String linkedObjectId,
            int quantity
    ) {
    }

    public record RatePlan(
            String ratePlanId,
            String roomTypeId,
            String title,
            String ratePlanType,
            String pricingMode,
            String breakfastText,
            String bedText,
            String cancelRule,
            String cancelPolicyType,
            String policyText,
            String policyHtml,
            long basePrice,
            Long marketPrice,
            int baseStock,
            List<String> includedTicketIds,
            String includedTicketRule,
            String includedMealRule,
            List<BenefitItem> benefitItems,
            String applicableDateRange,
            Integer bookingLeadTimeHours,
            Integer minLos,
            Integer maxLos,
            List<String> filterKeys,
            List<String> channels,
            String status
    ) {
    }
}
