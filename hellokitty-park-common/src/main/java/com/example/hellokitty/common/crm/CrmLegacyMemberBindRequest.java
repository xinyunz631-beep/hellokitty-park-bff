package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * member-service 老会员绑定请求。
 */
public record CrmLegacyMemberBindRequest(
        @Valid
        @NotNull(message = "identity 不能为空")
        CrmMemberIdentity identity,

        @NotBlank(message = "手机号不能为空")
        String phone
) {
}
