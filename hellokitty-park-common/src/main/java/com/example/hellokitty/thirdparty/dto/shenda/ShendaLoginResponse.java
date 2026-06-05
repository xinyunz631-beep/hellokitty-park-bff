package com.example.hellokitty.thirdparty.dto.shenda;

import java.util.Map;

/**
 * 深大登录响应。
 */
public record ShendaLoginResponse(
        String token,
        String externalLoginKey,
        Map<String, Object> raw
) {
}
