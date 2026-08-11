package com.example.hellokitty.order.runtime.ticket;

import java.util.List;
import java.util.Map;

/**
 * 管理后台票务商品完整视图。
 */
public record TicketProductView(
        String id,
        String productCode,
        String title,
        String subtitle,
        String productType,
        String categorySection,
        String classifyName,
        DisplaySection displaySection,
        String admissionMode,
        String capacityMode,
        String fulfillmentType,
        boolean realNameRequired,
        List<String> requiredFields,
        String travelerSlotMode,
        List<String> verificationMethods,
        List<String> entryMethods,
        String usageInstructionHtml,
        Map<String, Object> cardRule,
        List<ImageAsset> coverImages,
        List<String> tags,
        String badgeText,
        long minPrice,
        long maxPrice,
        String stockMode,
        String saleStartAt,
        String saleEndAt,
        String dailySaleStartTime,
        String dailySaleEndTime,
        String visitStartAt,
        String visitEndAt,
        List<String> blackoutDates,
        String entryTimeText,
        String entryAddress,
        String servicePhone,
        String notice,
        String refundRule,
        boolean offlineSaleEnabled,
        String offlineIssueMode,
        List<String> posTerminalScope,
        List<String> gateDeviceScope,
        List<String> verificationChannels,
        boolean idCardVerificationRequired,
        boolean memberCodeVerificationRequired,
        boolean manualFallbackEnabled,
        List<TicketAddon> addons,
        List<AuditRecord> auditRecords,
        List<SkuRule> skuRules,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator,
        String updatedAt
) {

    /**
     * 小程序门票预订 Tab 分区元数据；同一 key 在列表内必须归一。
     */
    public record DisplaySection(
            String key,
            String title,
            int sortOrder,
            Badge badge
    ) {
        public record Badge(
                String text,
                String color
        ) {
        }
    }

    public record ImageAsset(
            String id,
            String url,
            String alt,
            int sortOrder
    ) {
    }

    public record SkuRule(
            String id,
            String productId,
            String variantCode,
            String name,
            String audience,
            long basePrice,
            Long marketPrice,
            int minQuantity,
            int maxQuantity,
            String travelerSlotMode,
            List<String> travelerRoles,
            List<String> requiredFields,
            boolean mobileRequired,
            boolean certificateRequired,
            String qualificationRule,
            String verificationMethod,
            String zhiyoubaoGoodsCode,
            boolean offlineIdentityRequired,
            String refundRule,
            Integer packagePersonCount,
            String packageComposition,
            String dayMode
    ) {
    }

    public record TicketAddon(
            String id,
            String addonType,
            String addonObjectId,
            String addonObjectName,
            int defaultQuantity,
            int minQuantity,
            int maxQuantity,
            boolean requiresBaseTicket,
            List<String> displayScenes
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

    /**
     * 组装分区元数据：key/sortOrder 仅做分区编码与顺序，title 必须直接复制持久化 classifyName。
     */
    public static DisplaySection resolveDisplaySection(String productType, String categorySection, String classifyName) {
        String name = classifyName == null ? "" : classifyName.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("classifyName must be non-blank persisted classification name");
        }
        String key = normalizeDisplaySectionKey(productType, categorySection);
        // 套餐分区优先展示（业务要求暑期套餐 Tab 在标准门票前）。
        int sortOrder = switch (key) {
            case "combo" -> 10;
            case "ticket" -> 20;
            case "annualPass" -> 30;
            case "fastPass" -> 40;
            case "mascot" -> 50;
            default -> 900;
        };
        return new DisplaySection(key, name, sortOrder, null);
    }

    static String normalizeDisplaySectionKey(String productType, String categorySection) {
        String type = productType == null ? "" : productType.trim();
        String section = categorySection == null ? "" : categorySection.trim();
        if ("combo".equalsIgnoreCase(type) || "combo".equalsIgnoreCase(section)) {
            return "combo";
        }
        if ("fastPass".equalsIgnoreCase(type) || "fastPass".equalsIgnoreCase(section)) {
            return "fastPass";
        }
        if ("mascot".equalsIgnoreCase(type) || "mascot".equalsIgnoreCase(section)) {
            return "mascot";
        }
        if ("annualPass".equalsIgnoreCase(type)
                || "annualCard".equalsIgnoreCase(type)
                || "annualPass".equalsIgnoreCase(section)
                || "annualCard".equalsIgnoreCase(section)) {
            return "annualPass";
        }
        if (!section.isEmpty()
                && !isTicketLikeSection(section)) {
            return section;
        }
        return "ticket";
    }

    private static boolean isTicketLikeSection(String section) {
        return "ticket".equalsIgnoreCase(section)
                || "sameDay".equalsIgnoreCase(section)
                || "doubleDay".equalsIgnoreCase(section)
                || "singleDay".equalsIgnoreCase(section)
                || "night".equalsIgnoreCase(section)
                || "channel".equalsIgnoreCase(section)
                || "monthPass".equalsIgnoreCase(section)
                || "activityPass".equalsIgnoreCase(section)
                || "multiUseCard".equalsIgnoreCase(section)
                || "parentChild".equalsIgnoreCase(section)
                || "limitedOffer".equalsIgnoreCase(section);
    }
}
