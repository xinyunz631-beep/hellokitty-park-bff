package com.example.hellokitty.common.crm;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * BFF 到 member-service 的订阅消息次数累加请求。
 */
public record CrmMemberSubscribeQuotaIncrementRequest(
        @Valid
        @NotNull(message = "identity 不能为空")
        CrmMemberIdentity identity,

        @NotEmpty(message = "templateIds 不能为空")
        List<@NotBlank(message = "templateId 不能为空") String> templateIds,

        Integer delta
) {
}
