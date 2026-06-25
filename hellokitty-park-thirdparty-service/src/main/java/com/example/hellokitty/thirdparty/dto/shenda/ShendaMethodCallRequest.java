package com.example.hellokitty.thirdparty.dto.shenda;

import java.util.Map;

/**
 * 深大 METHODNAME/INPARAMS 通用调用请求。
 */
public record ShendaMethodCallRequest(
        String methodName,
        Map<String, Object> params
) {
}
