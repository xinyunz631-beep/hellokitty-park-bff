package com.example.hellokitty.bff.ticket;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/**
 * 小程序票务只读和报价 DTO。
 */
public final class BffTicketRecords {

    private BffTicketRecords() {
    }

    public record ProductView(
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
            List<com.example.hellokitty.common.purchase.PackageItemDetailGroup> itemDetails
    ) {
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

    /**
     * 门票预订页 Tab 分区元数据；小程序按 key 去重、按 sortOrder 排序，Tab 文案读商品级 classifyName。
     * title 兼容旧版，必须与 classifyName 完全一致。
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

    public record InventoryDayView(
            String id,
            String productId,
            String skuId,
            String date,
            long price,
            int totalStock,
            int soldStock,
            int lockedStock,
            int availableStock,
            int safetyStock,
            String publishStatus,
            String timeSlot,
            String saleStatus,
            String restrictionReason,
            String operator,
            String updatedAt
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CalendarBatchRequest(
            String channel,
            List<String> productCodes,
            String startDate,
            String endDate,
            String visitDate,
            Boolean includeSkuInventory
    ) {
        public CalendarBatchRequest(
                String channel,
                List<String> productCodes,
                String startDate,
                String endDate,
                String visitDate
        ) {
            this(channel, productCodes, startDate, endDate, visitDate, null);
        }

        public List<String> safeProductCodes() {
            return productCodes == null ? List.of() : productCodes;
        }
    }

    public record CalendarBatchResponse(
            String traceId,
            List<ProductCalendar> calendars
    ) {
    }

    public record ProductCalendar(
            String productCode,
            String status,
            String message,
            List<CalendarDay> days
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CalendarDay(
            String date,
            long minPriceCent,
            int availableStock,
            String saleStatus,
            String restrictionReason,
            List<SkuInventory> skuInventories
    ) {
        public CalendarDay(
                String date,
                long minPriceCent,
                int availableStock,
                String saleStatus,
                String restrictionReason
        ) {
            this(date, minPriceCent, availableStock, saleStatus, restrictionReason, null);
        }
    }

    public record SkuInventory(
            String skuId,
            String variantCode,
            long priceCent,
            int totalStock,
            int soldStock,
            int lockedStock,
            int availableStock,
            String publishStatus,
            String saleStatus,
            String restrictionReason,
            String timeSlot
    ) {
    }

    public record QuoteRequest(
            List<QuoteItem> items,
            String channel,
            String visitDate,
            Map<String, Object> context
    ) {
        public List<QuoteItem> safeItems() {
            return items == null ? List.of() : items;
        }
    }

    public record QuoteItem(
            String productCode,
            String skuId,
            String variantCode,
            String visitDate,
            Integer quantity,
            Map<String, Object> attributes
    ) {
    }

    public record QuoteLine(
            String productCode,
            String title,
            String skuId,
            String variantCode,
            String skuName,
            String visitDate,
            int quantity,
            long unitPriceCent,
            long subtotalAmountCent,
            int availableStock
    ) {
    }

    public record QuoteResponse(
            String quoteNo,
            String sceneType,
            String channel,
            long originalAmountCent,
            long discountAmountCent,
            long payableAmountCent,
            List<QuoteLine> items,
            List<String> notices,
            Map<String, Object> context
    ) {
    }

    public record BookingWindowView(
            String today,
            String startDate,
            String endDate,
            int availableDays,
            String maxSaleableDate
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CheckoutAvailableDatesRequest(
            List<CheckoutAvailableDateItemRequest> items,
            String startDate,
            String endDate
    ) {
        public List<CheckoutAvailableDateItemRequest> safeItems() {
            return items == null ? List.of() : items;
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CheckoutAvailableDateItemRequest(
            String productCode,
            String skuId,
            String variantCode,
            Integer quantity
    ) {
        public CheckoutAvailableDateItemRequest(String productCode, String skuId, Integer quantity) {
            this(productCode, skuId, null, quantity);
        }
    }

    public record CheckoutAvailableDatesResponse(
            String today,
            String startDate,
            String endDate,
            List<CheckoutAvailableDateDay> days
    ) {
    }

    public record CheckoutAvailableDateDay(
            String date,
            boolean saleable,
            Long totalPriceCent,
            int minAvailableStock,
            String reason,
            List<CheckoutAvailableDateItem> items
    ) {
    }

    public record CheckoutAvailableDateItem(
            String productCode,
            String skuId,
            int quantity,
            Long priceCent,
            int availableStock,
            boolean saleable,
            String reason
    ) {
    }
}
