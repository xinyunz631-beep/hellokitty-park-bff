package com.example.hellokitty.member.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.member.runtime.crm.CrmEntryRuntimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 会员入口运行态只读接口。
 */
@Tag(name = "会员运行态 CRM 入口接口")
@RestController
@RequestMapping("/api/member/runtime/crm/entries/items")
public class CrmEntryRuntimeController {

    private static final Logger log = LoggerFactory.getLogger(CrmEntryRuntimeController.class);

    private final CrmEntryRuntimeService crmEntryRuntimeService;

    public CrmEntryRuntimeController(CrmEntryRuntimeService crmEntryRuntimeService) {
        this.crmEntryRuntimeService = crmEntryRuntimeService;
    }

    @GetMapping("/active")
    @Operation(summary = "查询 CRM 会员功能入口启用配置", description = "BFF 使用，只返回启用入口配置。")
    public ApiResponse<List<CrmEntryConfigItemView>> active(@RequestParam String itemType) {
        log.info("member.runtime.crm.entries.active itemType={}", itemType);
        return ApiResponse.ok(crmEntryRuntimeService.activeItems(itemType));
    }

    @GetMapping("/{itemNo}")
    @Operation(summary = "查询单个 CRM 会员功能入口配置", description = "BFF 使用，按入口编号读取运行态配置。")
    public ApiResponse<CrmEntryConfigItemView> detail(@PathVariable String itemNo) {
        log.info("member.runtime.crm.entries.detail itemNo={}", itemNo);
        return ApiResponse.ok(crmEntryRuntimeService.item(itemNo));
    }
}
