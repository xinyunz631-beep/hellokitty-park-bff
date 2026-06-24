package com.example.hellokitty.adminconfig.dto.hotel;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * 酒店入住和取消规则新增或编辑请求。
 */
public record HotelBookingRuleUpsertRequest(
        @NotBlank(message = "ruleId 不能为空")
        String ruleId,
        Integer maxRooms,
        Integer maxNights,
        Integer maxAdultsPerRoom,
        Integer maxChildrenPerRoom,
        String childAgeRange,
        Integer childAgeMin,
        Integer childAgeMax,
        Boolean guestNameRequired,
        Boolean guestCertificateRequired,
        Boolean contactMobileRequired,
        String invoiceText,
        String cancelPolicyType,
        Integer cancelDeadlineHours,
        String cancelRule,
        Boolean frontDeskSaleEnabled,
        List<String> posTerminalScope,
        List<String> verificationMethods,
        Boolean memberCodeVerificationEnabled,
        Boolean idCardVerificationEnabled,
        Boolean manualFallbackEnabled,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator
) {
}
