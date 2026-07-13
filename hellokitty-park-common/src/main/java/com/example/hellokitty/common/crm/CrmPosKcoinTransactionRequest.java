package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * POS K 币扣款或退款请求。
 */
public record CrmPosKcoinTransactionRequest(
        @Valid @NotNull CrmMemberIdentity identity,
        @NotBlank String orderNo,
        @NotBlank String transactionNo,
        @Positive long amountCent
) {
}
