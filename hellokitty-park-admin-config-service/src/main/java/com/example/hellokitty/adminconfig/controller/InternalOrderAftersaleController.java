package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.service.OrderAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * 内部订单售后接口，供 BFF 将小程序退款申请登记到后台审核流。
 */
@RestController
@RequestMapping("/api/admin-config/internal/orders")
public class InternalOrderAftersaleController {

    private final OrderAdminService orderAdminService;
    private final String bffInternalToken;

    public InternalOrderAftersaleController(
            OrderAdminService orderAdminService,
            @Value("${hellokitty.internal.bff-token:HKP_BFF_INTERNAL_REFUND_20260715}") String bffInternalToken
    ) {
        this.orderAdminService = orderAdminService;
        this.bffInternalToken = bffInternalToken;
    }

    @PostMapping("/{id}/refund-applications")
    public ApiResponse<Map<String, Object>> createRefundApplication(
            @PathVariable String id,
            @RequestHeader(value = "X-HKP-Internal-Token", required = false) String internalToken,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        requireInternalToken(internalToken);
        return ApiResponse.ok(orderAdminService.manualRefund(id, request));
    }

    private void requireInternalToken(String internalToken) {
        if (!StringUtils.hasText(internalToken) || !StringUtils.hasText(bffInternalToken)
                || !MessageDigest.isEqual(
                internalToken.getBytes(StandardCharsets.UTF_8),
                bffInternalToken.getBytes(StandardCharsets.UTF_8))) {
            throw new BizException("ADMIN_INTERNAL_TOKEN_INVALID", "内部调用鉴权失败");
        }
    }
}
