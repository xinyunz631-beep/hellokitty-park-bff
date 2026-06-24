package com.example.hellokitty.adminconfig.dto.ticket;

import java.util.List;

/**
 * 票务商品发布审核视图。
 */
public record TicketProductAuditView(
        String auditId,
        String productId,
        String productCode,
        String title,
        String productType,
        String categorySection,
        String auditStatus,
        String publishStatus,
        String submitter,
        String submittedAt,
        String reviewer,
        String reviewedAt,
        String rejectReason,
        List<CheckItem> checks,
        List<String> channels,
        String updatedAt,
        TicketProductView product
) {

    public record CheckItem(
            String code,
            String name,
            String status,
            String severity,
            String message
    ) {
    }
}
