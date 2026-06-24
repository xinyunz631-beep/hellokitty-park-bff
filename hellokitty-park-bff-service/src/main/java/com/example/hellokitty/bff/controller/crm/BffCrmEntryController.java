package com.example.hellokitty.bff.controller.crm;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序 CRM 会员功能入口聚合接口。
 */
@Tag(name = "BFF CRM 会员功能入口接口", description = "商城、领券、兑换、酒店和服务入口")
@RestController
@RequestMapping("/api/bff/crm/entries")
public class BffCrmEntryController {

    private static final Logger log = LoggerFactory.getLogger(BffCrmEntryController.class);

    private final AdminConfigClient adminConfigClient;

    public BffCrmEntryController(AdminConfigClient adminConfigClient) {
        this.adminConfigClient = adminConfigClient;
    }

    @GetMapping("/mall")
    @Operation(summary = "查询官方商城入口", description = "小程序 CRM 页面 onlineStore 使用，底层 Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-crm-entry-mall")
    public ApiResponse<List<CrmEntryConfigItemView>> mall() {
        log.info("bff.crm.entries.mall");
        return adminConfigClient.activeCrmEntryItems("MALL");
    }

    @GetMapping("/coupons")
    @Operation(summary = "查询领券中心列表", description = "小程序优惠券入口使用，底层 Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-crm-entry-coupons")
    public ApiResponse<List<CrmEntryConfigItemView>> coupons() {
        log.info("bff.crm.entries.coupons");
        return adminConfigClient.activeCrmEntryItems("COUPON");
    }

    @GetMapping("/exchanges")
    @Operation(summary = "查询兑换专区列表", description = "小程序 K 币/成长值兑换入口使用，底层 Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-crm-entry-exchanges")
    public ApiResponse<List<CrmEntryConfigItemView>> exchanges() {
        log.info("bff.crm.entries.exchanges");
        return adminConfigClient.activeCrmEntryItems("EXCHANGE");
    }

    @GetMapping("/hotels")
    @Operation(summary = "查询酒店服务列表", description = "小程序酒店入口使用，底层 Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-crm-entry-hotels")
    public ApiResponse<List<CrmEntryConfigItemView>> hotels() {
        log.info("bff.crm.entries.hotels");
        return adminConfigClient.activeCrmEntryItems("HOTEL");
    }

    @GetMapping("/services")
    @Operation(summary = "查询服务工具入口", description = "小程序服务与工具区域使用，底层 Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-crm-entry-services")
    public ApiResponse<List<CrmEntryConfigItemView>> services() {
        log.info("bff.crm.entries.services");
        return adminConfigClient.activeCrmEntryItems("SERVICE");
    }

    @GetMapping("/items/{itemNo}")
    @Operation(summary = "查询会员功能入口详情", description = "小程序按配置编号读取单个商城、领券、兑换、酒店或服务入口。")
    @RateLimited(resource = "bff-crm-entry-item-detail")
    public ApiResponse<CrmEntryConfigItemView> item(@PathVariable String itemNo) {
        log.info("bff.crm.entries.item itemNo={}", itemNo);
        return adminConfigClient.crmEntryItem(itemNo);
    }
}
