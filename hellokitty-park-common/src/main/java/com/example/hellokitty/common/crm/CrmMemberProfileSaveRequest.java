package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * member-service 保存会员资料请求。
 */
public record CrmMemberProfileSaveRequest(
        @Valid
        @NotNull(message = "identity 不能为空")
        CrmMemberIdentity identity,

        @Valid
        @NotNull(message = "profile 不能为空")
        CrmMemberProfileUpdateRequest profile
) {
}
