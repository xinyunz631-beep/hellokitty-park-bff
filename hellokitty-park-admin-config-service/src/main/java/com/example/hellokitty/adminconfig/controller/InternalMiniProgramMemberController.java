package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.service.TicketAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * BFF 调用的小程序会员资产只读接口。
 */
@Tag(name = "小程序会员资产内部接口")
@RestController
@RequestMapping("/api/admin-config/mini-program/members")
public class InternalMiniProgramMemberController {

    private static final Logger log = LoggerFactory.getLogger(InternalMiniProgramMemberController.class);

    private final TicketAdminService ticketAdminService;

    public InternalMiniProgramMemberController(TicketAdminService ticketAdminService) {
        this.ticketAdminService = ticketAdminService;
    }

    @GetMapping("/annual-cards")
    @Operation(summary = "查询当前会员年卡列表", description = "BFF 内部按登录态推导会员身份，不接受前端直接传任意会员身份。")
    public ApiResponse<Map<String, Object>> annualCards(
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String externalUserId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("内部查询会员年卡 memberNo={} externalUserId={} status={} page={} size={}",
                memberNo, externalUserId, status, page, size);
        return ApiResponse.ok(ticketAdminService.miniProgramAnnualCards(memberNo, externalUserId, status, page, size));
    }

    @GetMapping("/annual-cards/{cardId}")
    @Operation(summary = "查询会员年卡详情", description = "BFF 内部读取年卡详情。")
    public ApiResponse<Map<String, Object>> annualCard(
            @PathVariable String cardId,
            @RequestParam(required = false) String externalUserId
    ) {
        log.info("内部查询会员年卡详情 cardId={} externalUserId={}", cardId, externalUserId);
        Map<String, Object> card = ticketAdminService.annualCard(cardId);
        if (externalUserId != null && !externalUserId.isBlank() && !externalUserId.equals(String.valueOf(card.get("externalUserId")))) {
            throw new BizException("BFF_MEMBER_ANNUAL_CARD_NOT_FOUND", "年卡资产不存在");
        }
        return ApiResponse.ok(card);
    }
}
