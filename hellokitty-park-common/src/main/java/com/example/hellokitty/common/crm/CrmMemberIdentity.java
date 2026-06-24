package com.example.hellokitty.common.crm;

import jakarta.validation.constraints.NotBlank;

/**
 * BFF 到 member-service 的当前会员身份参数。
 */
public record CrmMemberIdentity(
        @NotBlank(message = "platform 不能为空")
        String platform,

        @NotBlank(message = "appId 不能为空")
        String appId,

        @NotBlank(message = "externalUserId 不能为空")
        String externalUserId
) {
}
