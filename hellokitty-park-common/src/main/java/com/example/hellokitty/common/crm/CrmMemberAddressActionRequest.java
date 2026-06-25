package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * member-service 地址删除/设为默认请求。
 */
public record CrmMemberAddressActionRequest(
        @Valid
        @NotNull(message = "identity 不能为空")
        CrmMemberIdentity identity,

        @NotBlank(message = "addressNo 不能为空")
        String addressNo
) {
}
