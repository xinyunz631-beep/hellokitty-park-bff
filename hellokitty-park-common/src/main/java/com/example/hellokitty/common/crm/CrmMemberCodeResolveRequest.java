package com.example.hellokitty.common.crm;

import jakarta.validation.constraints.NotBlank;

/**
 * 会员码反解请求。
 */
public record CrmMemberCodeResolveRequest(
        @NotBlank(message = "会员码不能为空")
        String qrContent
) {
}
