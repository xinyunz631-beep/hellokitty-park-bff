package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * member-service 收藏新增请求。
 */
public record CrmMemberFavoriteSaveRequest(
        @Valid
        @NotNull(message = "identity 不能为空")
        CrmMemberIdentity identity,

        @NotBlank(message = "productId 不能为空")
        String productId,

        @NotBlank(message = "productTitle 不能为空")
        String productTitle,

        String productImageUrl
) {
}
