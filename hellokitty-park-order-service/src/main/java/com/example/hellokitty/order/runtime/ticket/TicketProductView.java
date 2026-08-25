package com.example.hellokitty.order.runtime.ticket;

import java.util.List;
import java.util.Map;

import com.example.hellokitty.common.purchase.PackageItemDetailGroup;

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
        String updatedAt,
        List<PackageItem> packageItems,
        PackageInfo packageInfo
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

    public record PackageItem(
            String itemNo,
            String itemType,
            String itemTypeText,
            String itemName,
            int quantity,
            Long unitOriginalPriceCent,
            Long unitSettlePriceCent,
            String audienceText,
            String location,
            String description,
            List<String> includes,
            String bookingRule,
            String usageRule,
            String usageRuleNote,
            String fulfillmentType,
            String fulfillmentTypeText,
            String refProductCode,
            String couponTemplateId,
            Boolean gift,
            String giftText,
            List<PackageItemDetailGroup> itemDetails
    ) {
        public PackageItem(
                String itemNo,
                String itemType,
                String itemTypeText,
                String itemName,
                int quantity,
                Long unitOriginalPriceCent,
                Long unitSettlePriceCent,
                String audienceText,
                String location,
                String description,
                List<String> includes,
                String bookingRule,
                String usageRule,
                String usageRuleNote,
                String fulfillmentType,
                String fulfillmentTypeText,
                String refProductCode,
                String couponTemplateId,
                Boolean gift
        ) {
            this(
                    itemNo,
                    itemType,
                    itemTypeText,
                    itemName,
                    quantity,
                    unitOriginalPriceCent,
                    unitSettlePriceCent,
                    audienceText,
                    location,
                    description,
                    includes,
                    bookingRule,
                    usageRule,
                    usageRuleNote,
                    fulfillmentType,
                    fulfillmentTypeText,
                    refProductCode,
                    couponTemplateId,
                    gift,
                    Boolean.TRUE.equals(gift) ? "赠品" : "",
                    List.of()
            );
        }

        public PackageItem {
            boolean markedGift = Boolean.TRUE.equals(gift);
            gift = markedGift;
            giftText = markedGift
                    ? (giftText == null || giftText.isBlank() ? "赠品" : giftText.trim())
                    : "";
            includes = includes == null ? List.of() : List.copyOf(includes);
            itemDetails = itemDetails == null ? List.of() : List.copyOf(itemDetails);
        }
    }

    public record PackageInfo(
            long salePriceCent,
            long originalPriceCent,
            String saleChannel,
            String saleChannelText,
            String saleEndDate,
            int advancePurchaseDays,
            String advancePurchaseText,
            String refundRule,
            String refundRuleCode,
            int itemCount,
            boolean soldOut,
            String soldOutItemName,
            List<PackageItem> items
    ) {
    }

    public static PackageInfo buildPackageInfo(
            String productType,
            long minPrice,
            String saleEndAt,
            String refundRule,
            List<String> channels,
            List<PackageItem> packageItems,
            String soldOutItemName
    ) {
        if (!"package".equalsIgnoreCase(productType)) {
            return null;
        }
        List<PackageItem> items = packageItems == null ? List.of() : packageItems;
        long originalPriceCent = items.stream()
                .mapToLong(item -> Math.max(item.unitOriginalPriceCent() == null ? 0L : item.unitOriginalPriceCent(), 0L)
                        * Math.max(item.quantity(), 1))
                .sum();
        if (originalPriceCent <= 0L) {
            originalPriceCent = minPrice;
        }
        String saleChannel = (channels == null || channels.isEmpty() || channels.contains("miniProgram"))
                ? "miniProgram"
                : channels.get(0);
        return new PackageInfo(
                minPrice,
                originalPriceCent,
                saleChannel,
                "miniProgram".equals(saleChannel) ? "会员小程序" : saleChannel,
                extractDate(saleEndAt),
                1,
                "需提前一天购买",
                firstText(refundRule, "入园后不可部分退款"),
                "NO_PARTIAL_REFUND_AFTER_ENTRY",
                items.size(),
                StringUtilsHasText(soldOutItemName),
                soldOutItemName,
                items
        );
    }

    private static boolean StringUtilsHasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String firstText(String value, String fallback) {
        return StringUtilsHasText(value) ? value.trim() : fallback;
    }

    private static String extractDate(String dateTime) {
        if (!StringUtilsHasText(dateTime)) {
            return null;
        }
        String text = dateTime.trim();
        return text.length() >= 10 ? text.substring(0, 10) : text;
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
        public SkuRule withName(String nextName) {
            return new SkuRule(
                    id,
                    productId,
                    variantCode,
                    nextName,
                    audience,
                    basePrice,
                    marketPrice,
                    minQuantity,
                    maxQuantity,
                    travelerSlotMode,
                    travelerRoles,
                    requiredFields,
                    mobileRequired,
                    certificateRequired,
                    qualificationRule,
                    verificationMethod,
                    zhiyoubaoGoodsCode,
                    offlineIdentityRequired,
                    refundRule,
                    packagePersonCount,
                    packageComposition,
                    dayMode
            );
        }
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
            case "package" -> 15;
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
        if ("package".equalsIgnoreCase(type) || "package".equalsIgnoreCase(section)) {
            return "package";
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
