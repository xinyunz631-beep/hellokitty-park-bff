package com.example.hellokitty.bff.order;

import java.util.List;

/**
 * 小程序订单售后 BFF 契约。
 */
public final class BffOrderAftersaleRecords {

    private BffOrderAftersaleRecords() {
    }

    public record ImageAsset(
            String src,
            String alt
    ) {
    }

    public record OrderProduct(
            String id,
            String title,
            String subtitle,
            ImageAsset image,
            String skuText,
            double price,
            int quantity
    ) {
    }

    public record OrderSummary(
            String id,
            String statusText,
            String merchantName,
            List<OrderProduct> products,
            double totalAmount,
            String countText,
            String primaryActionText,
            String secondaryActionText
    ) {
    }

    public record FilterTab(
            String key,
            String text,
            Integer count
    ) {
    }

    public record AftersaleTypeOptionData(
            String key,
            String title,
            String desc,
            String amountText,
            String tagText
    ) {
    }

    public record AftersaleTypeData(
            OrderSummary order,
            String tipText,
            List<AftersaleTypeOptionData> types
    ) {
    }

    public record AftersaleDraftData(
            OrderSummary order,
            String selectedTypeText,
            List<String> reasons,
            String defaultReason,
            String refundAmountText,
            String contactName,
            String contactMobile,
            String placeholderText,
            String uploadHintText,
            String serviceTipText,
            String submitButtonText
    ) {
    }

    /**
     * 小程序商城售后提交请求。
     */
    public record AftersaleSubmitRequest(
            String typeText,
            String reasonText,
            String remarkText,
            List<String> imageUrls
    ) {
    }

    public record AftersaleRecordData(
            String id,
            String tabKey,
            String serviceNo,
            String typeText,
            String statusText,
            String statusDesc,
            String amountText,
            String createdAt,
            String buttonText,
            OrderSummary order
    ) {
    }

    public record AftersaleListData(
            List<FilterTab> tabs,
            List<AftersaleRecordData> records,
            String unavailableReason
    ) {
    }

    public record AftersaleProgressStepData(
            String id,
            String title,
            String timeText,
            String detailText
    ) {
    }

    public record AftersaleFieldData(
            String label,
            String value
    ) {
    }

    public record AftersaleProgressData(
            OrderSummary order,
            String serviceNo,
            String typeText,
            String statusText,
            String statusDesc,
            String refundAmountText,
            String reasonText,
            List<AftersaleFieldData> fields,
            List<AftersaleProgressStepData> progress,
            String primaryButtonText,
            String unavailableReason
    ) {
    }
}
