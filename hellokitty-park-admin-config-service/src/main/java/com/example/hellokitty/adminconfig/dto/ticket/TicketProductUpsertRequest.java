package com.example.hellokitty.adminconfig.dto.ticket;

import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Map;

/**
 * 票务商品新增或编辑请求。
 */
public record TicketProductUpsertRequest(
        String productCode,
        @NotBlank(message = "title 不能为空")
        String title,
        String subtitle,
        @NotBlank(message = "productType 不能为空")
        String productType,
        @NotBlank(message = "categorySection 不能为空")
        String categorySection,
        String classifyName,
        @NotBlank(message = "admissionMode 不能为空")
        String admissionMode,
        @NotBlank(message = "capacityMode 不能为空")
        String capacityMode,
        String fulfillmentType,
        Boolean realNameRequired,
        List<String> requiredFields,
        String travelerSlotMode,
        List<String> verificationMethods,
        List<String> entryMethods,
        String usageInstructionHtml,
        Map<String, Object> cardRule,
        List<TicketProductView.ImageAsset> coverImages,
        List<String> tags,
        String badgeText,
        Long minPrice,
        Long maxPrice,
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
        Boolean offlineSaleEnabled,
        String offlineIssueMode,
        List<String> posTerminalScope,
        List<String> gateDeviceScope,
        List<String> verificationChannels,
        Boolean idCardVerificationRequired,
        Boolean memberCodeVerificationRequired,
        Boolean manualFallbackEnabled,
        List<TicketProductView.TicketAddon> addons,
        List<TicketProductView.SkuRule> skuRules,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator,
        List<TicketProductView.PackageItem> packageItems
) {
    public TicketProductUpsertRequest(
            String productCode,
            String title,
            String subtitle,
            String productType,
            String categorySection,
            String classifyName,
            String admissionMode,
            String capacityMode,
            String fulfillmentType,
            Boolean realNameRequired,
            List<String> requiredFields,
            String travelerSlotMode,
            List<String> verificationMethods,
            List<String> entryMethods,
            String usageInstructionHtml,
            Map<String, Object> cardRule,
            List<TicketProductView.ImageAsset> coverImages,
            List<String> tags,
            String badgeText,
            Long minPrice,
            Long maxPrice,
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
            Boolean offlineSaleEnabled,
            String offlineIssueMode,
            List<String> posTerminalScope,
            List<String> gateDeviceScope,
            List<String> verificationChannels,
            Boolean idCardVerificationRequired,
            Boolean memberCodeVerificationRequired,
            Boolean manualFallbackEnabled,
            List<TicketProductView.TicketAddon> addons,
            List<TicketProductView.SkuRule> skuRules,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator
    ) {
        this(
                productCode, title, subtitle, productType, categorySection, classifyName, admissionMode, capacityMode,
                fulfillmentType, realNameRequired, requiredFields, travelerSlotMode, verificationMethods, entryMethods,
                usageInstructionHtml, cardRule, coverImages, tags, badgeText, minPrice, maxPrice, stockMode, saleStartAt,
                saleEndAt, dailySaleStartTime, dailySaleEndTime, visitStartAt, visitEndAt, blackoutDates, entryTimeText,
                entryAddress, servicePhone, notice, refundRule, offlineSaleEnabled, offlineIssueMode, posTerminalScope,
                gateDeviceScope, verificationChannels, idCardVerificationRequired, memberCodeVerificationRequired,
                manualFallbackEnabled, addons, skuRules, publishStatus, channels, effectiveAt, expiredAt, operator,
                List.of()
        );
    }
}
