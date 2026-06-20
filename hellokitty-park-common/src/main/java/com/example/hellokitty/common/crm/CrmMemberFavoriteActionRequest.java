package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * member-service 收藏删除请求。
 */
public record CrmMemberFavoriteActionRequest(
        @Valid
        @NotNull(message = "identity 不能为空")
        CrmMemberIdentity identity,

        @NotBlank(message = "productId 不能为空")
        String productId
) {
}
