package com.example.hellokitty.adminconfig.dto.hotel;

import java.util.List;

/**
 * 管理后台酒店入住和取消规则视图。
 */
public record HotelBookingRuleView(
        String id,
        String ruleId,
        int maxRooms,
        int maxNights,
        int maxAdultsPerRoom,
        int maxChildrenPerRoom,
        String childAgeRange,
        Integer childAgeMin,
        Integer childAgeMax,
        boolean guestNameRequired,
        boolean guestCertificateRequired,
        boolean contactMobileRequired,
        String invoiceText,
        String cancelPolicyType,
        Integer cancelDeadlineHours,
        String cancelRule,
        boolean frontDeskSaleEnabled,
        List<String> posTerminalScope,
        List<String> verificationMethods,
        boolean memberCodeVerificationEnabled,
        boolean idCardVerificationEnabled,
        boolean manualFallbackEnabled,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator,
        String updatedAt
) {
}
