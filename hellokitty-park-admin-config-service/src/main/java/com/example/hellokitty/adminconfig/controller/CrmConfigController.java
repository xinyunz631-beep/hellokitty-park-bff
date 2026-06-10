package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.CrmBenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.CrmEntryConfigItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.CrmLevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.service.CrmConfigService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.common.crm.CrmMemberBenefitView;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 后台配置接口。
 */
@Tag(name = "后台 CRM 配置")
@RestController
@RequestMapping("/api/admin-config/crm")
public class CrmConfigController {

    private static final Logger log = LoggerFactory.getLogger(CrmConfigController.class);

    private final CrmConfigService crmConfigService;

    public CrmConfigController(CrmConfigService crmConfigService) {
        this.crmConfigService = crmConfigService;
    }

    @GetMapping("/levels")
    @Operation(summary = "查询会员等级配置", description = "后台配置使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-level-list")
    public ApiResponse<List<CrmMemberLevelRuleView>> levels() {
        log.info("查询 CRM 会员等级全量配置");
        return ApiResponse.ok(crmConfigService.listLevels(false));
    }

    @GetMapping("/levels/active")
    @Operation(summary = "查询启用会员等级", description = "前台展示使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-level-active-list")
    public ApiResponse<List<CrmMemberLevelRuleView>> activeLevels() {
        log.info("查询 CRM 启用会员等级");
        return ApiResponse.ok(crmConfigService.listLevels(true));
    }

    @GetMapping("/levels/{levelCode}")
    @Operation(summary = "查询会员等级详情", description = "后台编辑使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-level-detail")
    public ApiResponse<CrmMemberLevelRuleView> level(@PathVariable String levelCode) {
        log.info("查询 CRM 会员等级详情 levelCode={}", levelCode);
        return ApiResponse.ok(crmConfigService.level(levelCode));
    }

    @PostMapping("/levels")
    @Operation(summary = "保存会员等级配置", description = "新增或更新会员等级，保存后刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-crm-level-upsert")
    public ApiResponse<CrmMemberLevelRuleView> upsertLevel(@Valid @RequestBody CrmLevelRuleUpsertRequest request) {
        log.info("保存 CRM 会员等级 levelCode={}", request.levelCode());
        return ApiResponse.ok(crmConfigService.upsertLevel(request));
    }

    @DeleteMapping("/levels/{levelCode}")
    @Operation(summary = "删除会员等级配置", description = "软删除会员等级并刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-crm-level-delete")
    public ApiResponse<Void> deleteLevel(@PathVariable String levelCode) {
        log.info("删除 CRM 会员等级 levelCode={}", levelCode);
        crmConfigService.deleteLevel(levelCode);
        return ApiResponse.ok(null);
    }

    @GetMapping("/benefits")
    @Operation(summary = "查询会员权益配置", description = "后台配置使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-benefit-list")
    public ApiResponse<List<CrmMemberBenefitView>> benefits(
            @RequestParam(defaultValue = "L1") String levelCode
    ) {
        log.info("查询 CRM 会员权益全量配置 levelCode={}", levelCode);
        return ApiResponse.ok(crmConfigService.listBenefits(levelCode, false));
    }

    @GetMapping("/benefits/active")
    @Operation(summary = "查询启用会员权益", description = "前台展示使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-benefit-active-list")
    public ApiResponse<List<CrmMemberBenefitView>> activeBenefits(
            @RequestParam(defaultValue = "L1") String levelCode
    ) {
        log.info("查询 CRM 启用会员权益 levelCode={}", levelCode);
        return ApiResponse.ok(crmConfigService.listBenefits(levelCode, true));
    }

    @GetMapping("/benefits/{benefitNo}")
    @Operation(summary = "查询会员权益详情", description = "后台编辑使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-benefit-detail")
    public ApiResponse<CrmMemberBenefitView> benefit(@PathVariable String benefitNo) {
        log.info("查询 CRM 会员权益详情 benefitNo={}", benefitNo);
        return ApiResponse.ok(crmConfigService.benefit(benefitNo));
    }

    @PostMapping("/benefits")
    @Operation(summary = "保存会员权益配置", description = "新增或更新会员权益，保存后刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-crm-benefit-upsert")
    public ApiResponse<CrmMemberBenefitView> upsertBenefit(@Valid @RequestBody CrmBenefitUpsertRequest request) {
        log.info("保存 CRM 会员权益 benefitNo={} levelCode={}", request.benefitNo(), request.levelCode());
        return ApiResponse.ok(crmConfigService.upsertBenefit(request));
    }

    @DeleteMapping("/benefits/{benefitNo}")
    @Operation(summary = "删除会员权益配置", description = "软删除会员权益并刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-crm-benefit-delete")
    public ApiResponse<Void> deleteBenefit(@PathVariable String benefitNo) {
        log.info("删除 CRM 会员权益 benefitNo={}", benefitNo);
        crmConfigService.deleteBenefit(benefitNo);
        return ApiResponse.ok(null);
    }

    @GetMapping({"/entries/items", "/p1/items"})
    @Operation(summary = "查询会员功能入口配置", description = "后台配置使用，包含商城、领券、兑换、酒店、服务入口，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-entry-item-list")
    public ApiResponse<List<CrmEntryConfigItemView>> entryItems(
            @RequestParam(defaultValue = "SERVICE") String itemType
    ) {
        log.info("查询 CRM 会员功能入口全量配置 itemType={}", itemType);
        return ApiResponse.ok(crmConfigService.listEntryConfigItems(itemType, false));
    }

    @GetMapping({"/entries/items/active", "/p1/items/active"})
    @Operation(summary = "查询启用会员功能入口配置", description = "小程序展示使用，包含商城、领券、兑换、酒店、服务入口，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-entry-item-active-list")
    public ApiResponse<List<CrmEntryConfigItemView>> activeEntryItems(
            @RequestParam(defaultValue = "SERVICE") String itemType
    ) {
        log.info("查询 CRM 会员功能入口启用配置 itemType={}", itemType);
        return ApiResponse.ok(crmConfigService.listEntryConfigItems(itemType, true));
    }

    @GetMapping({"/entries/items/{itemNo}", "/p1/items/{itemNo}"})
    @Operation(summary = "查询会员功能入口配置详情", description = "后台编辑使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-crm-entry-item-detail")
    public ApiResponse<CrmEntryConfigItemView> entryItem(@PathVariable String itemNo) {
        log.info("查询 CRM 会员功能入口配置详情 itemNo={}", itemNo);
        return ApiResponse.ok(crmConfigService.entryConfigItem(itemNo));
    }

    @PostMapping({"/entries/items", "/p1/items"})
    @Operation(summary = "保存会员功能入口配置", description = "新增或更新商城、领券、兑换、酒店、服务入口配置，保存后刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-crm-entry-item-upsert")
    public ApiResponse<CrmEntryConfigItemView> upsertEntryItem(@Valid @RequestBody CrmEntryConfigItemUpsertRequest request) {
        log.info("保存 CRM 会员功能入口配置 itemNo={} itemType={}", request.itemNo(), request.itemType());
        return ApiResponse.ok(crmConfigService.upsertEntryConfigItem(request));
    }

    @DeleteMapping({"/entries/items/{itemNo}", "/p1/items/{itemNo}"})
    @Operation(summary = "删除会员功能入口配置", description = "软删除会员功能入口配置并刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-crm-entry-item-delete")
    public ApiResponse<Void> deleteEntryItem(@PathVariable String itemNo) {
        log.info("删除 CRM 会员功能入口配置 itemNo={}", itemNo);
        crmConfigService.deleteEntryConfigItem(itemNo);
        return ApiResponse.ok(null);
    }
}
