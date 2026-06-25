package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * member-service 保存会员地址请求。
 */
public record CrmMemberAddressSaveRequest(
        @Valid
        @NotNull(message = "identity 不能为空")
        CrmMemberIdentity identity,

        @Valid
        @NotNull(message = "address 不能为空")
        CrmMemberAddressUpdateRequest address
) {
}
