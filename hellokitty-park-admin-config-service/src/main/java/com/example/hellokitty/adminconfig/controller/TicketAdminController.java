package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductAuditActionRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductAuditView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductSortRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductSortResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductUpsertRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.TicketAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理平台票务中心接口。
 */
@Tag(name = "后台票务中心")
@RestController
@RequestMapping("/api/admin-config/ticket")
public class TicketAdminController {

    private static final Logger log = LoggerFactory.getLogger(TicketAdminController.class);

    private final TicketAdminService ticketAdminService;

    public TicketAdminController(TicketAdminService ticketAdminService) {
        this.ticketAdminService = ticketAdminService;
    }

    @GetMapping("/products")
    @Operation(summary = "分页查询票务商品", description = "返回门票、年卡、套票、渠道票完整配置。")
    @RateLimited(resource = "admin-config-http-ticket-product-list")
    public ApiResponse<PageResult<TicketProductView>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String categorySection,
            @RequestParam(required = false) String channel,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询票务商品 keyword={} publishStatus={} productType={} categorySection={} channel={} page={} size={}",
                keyword, publishStatus, productType, categorySection, channel, resolvedPage, resolvedSize);
        return ApiResponse.ok(ticketAdminService.products(
                keyword,
                publishStatus,
                productType,
                categorySection,
                channel,
                resolvedPage,
                resolvedSize
        ));
    }

    @GetMapping("/products/{id}")
    @Operation(summary = "查询票务商品详情", description = "id 支持 productCode 或数据库 id。")
    @RateLimited(resource = "admin-config-http-ticket-product-detail")
    public ApiResponse<TicketProductView> product(@PathVariable String id) {
        log.info("查询票务商品详情 id={}", id);
        return ApiResponse.ok(ticketAdminService.product(id));
    }

    @PostMapping("/products/sort")
    @Operation(
            summary = "批量调整门票商品展示排序",
            description = "orderedIds 必须覆盖全部未删除门票商品数据库 ID；排序属于展示编排，允许已发布商品调整且不触发正文写保护。"
    )
    @RateLimited(resource = "admin-config-http-ticket-product-sort")
    public ApiResponse<TicketProductSortResponse> sortProducts(
            @Valid @RequestBody TicketProductSortRequest request,
            @AuthenticationPrincipal AdminConsoleUser user
    ) {
        int count = request == null || request.orderedIds() == null ? 0 : request.orderedIds().size();
        log.info("调整门票商品排序 count={} operator={}", count, operator(user));
        return ApiResponse.ok(ticketAdminService.sortProducts(request, operator(user)));
    }

    @PostMapping("/products")
    @Operation(summary = "新增票务商品", description = "保存商品基础、票种实名、渠道、核验和发布字段。")
    @RateLimited(resource = "admin-config-http-ticket-product-create")
    public ApiResponse<TicketProductView> createProduct(@Valid @RequestBody TicketProductUpsertRequest request) {
        log.info("新增票务商品 productCode={} title={}", request.productCode(), request.title());
        return ApiResponse.ok(ticketAdminService.createProduct(request));
    }

    @PutMapping("/products/{id}")
    @Operation(summary = "编辑票务商品", description = "id 支持 productCode；请求体 productCode 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-ticket-product-update")
    public ApiResponse<TicketProductView> updateProduct(
            @PathVariable String id,
            @Valid @RequestBody TicketProductUpsertRequest request
    ) {
        log.info("编辑票务商品 pathId={} requestProductCode={}", id, request.productCode());
        return ApiResponse.ok(ticketAdminService.updateProduct(id, request));
    }

    @PatchMapping("/products/{id}/status")
    @Operation(summary = "变更票务商品发布状态", description = "支持 draft/pendingReview/published/offline/archived。")
    @RateLimited(resource = "admin-config-http-ticket-product-status")
    public ApiResponse<TicketProductView> updateProductStatus(
            @PathVariable String id,
            @Valid @RequestBody TicketProductStatusUpdateRequest request
    ) {
        log.info("变更票务商品状态 id={} publishStatus={}", id, request.publishStatus());
        return ApiResponse.ok(ticketAdminService.updateProductStatus(id, request));
    }

    @PostMapping("/products/{id}/submit-review")
    @Operation(summary = "提交票务商品发布审核", description = "将商品推进到 pendingReview，并写入审核流水。")
    @RateLimited(resource = "admin-config-http-ticket-product-submit-review")
    public ApiResponse<TicketProductView> submitProductReview(
            @PathVariable String id,
            @RequestBody(required = false) TicketProductAuditActionRequest request
    ) {
        log.info("提交票务商品审核 id={}", id);
        return ApiResponse.ok(ticketAdminService.submitProductReview(id, request));
    }

    @GetMapping("/audits")
    @Operation(summary = "分页查询票务商品审核队列", description = "从商品发布状态和审核流水派生审核队列。")
    @RateLimited(resource = "admin-config-http-ticket-audit-list")
    public ApiResponse<PageResult<TicketProductAuditView>> audits(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String auditStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询票务审核队列 keyword={} auditStatus={} page={} size={}",
                keyword, auditStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(ticketAdminService.audits(keyword, auditStatus, resolvedPage, resolvedSize));
    }

    @GetMapping("/audits/{auditId}")
    @Operation(summary = "查询票务商品审核详情", description = "auditId 支持审核队列返回值，也兼容 productCode。")
    @RateLimited(resource = "admin-config-http-ticket-audit-detail")
    public ApiResponse<TicketProductAuditView> audit(@PathVariable String auditId) {
        log.info("查询票务审核详情 auditId={}", auditId);
        return ApiResponse.ok(ticketAdminService.audit(auditId));
    }

    @PostMapping("/audits/{auditId}/approve")
    @Operation(summary = "通过票务商品发布审核", description = "审核通过后商品进入 published，并写入审核流水。")
    @RateLimited(resource = "admin-config-http-ticket-audit-approve")
    public ApiResponse<TicketProductView> approveAudit(
            @PathVariable String auditId,
            @RequestBody(required = false) TicketProductAuditActionRequest request
    ) {
        log.info("通过票务审核 auditId={}", auditId);
        return ApiResponse.ok(ticketAdminService.approveAudit(auditId, request));
    }

    @PostMapping("/audits/{auditId}/reject")
    @Operation(summary = "驳回票务商品发布审核", description = "审核驳回后商品回到 draft，并写入驳回原因。")
    @RateLimited(resource = "admin-config-http-ticket-audit-reject")
    public ApiResponse<TicketProductView> rejectAudit(
            @PathVariable String auditId,
            @RequestBody(required = false) TicketProductAuditActionRequest request
    ) {
        log.info("驳回票务审核 auditId={}", auditId);
        return ApiResponse.ok(ticketAdminService.rejectAudit(auditId, request));
    }

    @GetMapping("/inventory")
    @Operation(summary = "查询票务库存和价格日历", description = "按商品、票种、日期、发布状态和售卖状态查询；忽略 page/current/size/pageSize，按 startDate/endDate 返回整段日历。")
    @RateLimited(resource = "admin-config-http-ticket-inventory-list")
    public ApiResponse<PageResult<TicketInventoryDayView>> inventoryDays(
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) String skuId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(required = false) String saleStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询票务库存日历 productId={} skuId={} startDate={} endDate={} ignorePage={} ignoreSize={}",
                productId, skuId, startDate, endDate, resolvedPage, resolvedSize);
        return ApiResponse.ok(ticketAdminService.inventoryDays(
                productId,
                skuId,
                startDate,
                endDate,
                publishStatus,
                saleStatus,
                resolvedPage,
                resolvedSize
        ));
    }

    @PutMapping("/inventory/{id}")
    @Operation(summary = "编辑单日票务库存和价格", description = "id 使用库存日历返回的 id。")
    @RateLimited(resource = "admin-config-http-ticket-inventory-update")
    public ApiResponse<TicketInventoryDayView> updateInventoryDay(
            @PathVariable String id,
            @Valid @RequestBody TicketInventoryDayUpdateRequest request
    ) {
        log.info("编辑票务库存日历 id={} publishStatus={} saleStatus={}", id, request.publishStatus(), request.saleStatus());
        return ApiResponse.ok(ticketAdminService.updateInventoryDay(id, request));
    }

    @PostMapping("/inventory/batch")
    @Operation(
            summary = "批量更新票务库存和价格",
            description = "优先按 productId + startDate/endDate 覆盖整段已生成库存，不使用列表分页；未传日期范围时仍按 items[] 逐条更新。"
    )
    @RateLimited(resource = "admin-config-http-ticket-inventory-batch-update")
    public ApiResponse<TicketInventoryBatchUpdateResponse> updateInventoryBatch(
            @Valid @RequestBody TicketInventoryBatchUpdateRequest request
    ) {
        log.info("批量更新票务库存 productId={} startDate={} endDate={} itemCount={}",
                request == null ? null : (request.productId() != null ? request.productId() : request.productCode()),
                request == null ? null : request.startDate(),
                request == null ? null : request.endDate(),
                request == null ? 0 : request.safeItems().size());
        return ApiResponse.ok(ticketAdminService.updateInventoryBatch(request));
    }

    @GetMapping("/annual-cards")
    @Operation(summary = "分页查询会员年卡资产", description = "用于年卡激活工作台，支持手机号、身份证、订单号、会员号和年卡号筛选。")
    @RateLimited(resource = "admin-config-http-ticket-annual-card-list")
    public ApiResponse<PageResult<Map<String, Object>>> annualCards(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String mobile,
            @RequestParam(required = false) String idCard,
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String cardNo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String productCode,
            @RequestParam(required = false) String createdAtStart,
            @RequestParam(required = false) String createdAtEnd,
            @RequestParam(required = false) String activatedAtStart,
            @RequestParam(required = false) String activatedAtEnd,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询会员年卡 keyword={} status={} productCode={} page={} size={}",
                keyword, status, productCode, resolvedPage, resolvedSize);
        return ApiResponse.ok(ticketAdminService.annualCards(
                keyword,
                mobile,
                idCard,
                orderNo,
                memberNo,
                null,
                cardNo,
                status,
                productCode,
                createdAtStart,
                createdAtEnd,
                activatedAtStart,
                activatedAtEnd,
                resolvedPage,
                resolvedSize
        ));
    }

    @GetMapping("/annual-cards/{cardId}")
    @Operation(summary = "查询会员年卡详情", description = "返回年卡规则快照、来源订单快照、会员快照和状态日志。")
    @RateLimited(resource = "admin-config-http-ticket-annual-card-detail")
    public ApiResponse<Map<String, Object>> annualCard(@PathVariable String cardId) {
        log.info("查询会员年卡详情 cardId={}", cardId);
        return ApiResponse.ok(ticketAdminService.annualCard(cardId));
    }

    @PostMapping("/annual-cards/{cardId}/activate")
    @Operation(summary = "激活会员年卡", description = "仅待激活年卡可激活，必须确认线下录脸已完成。")
    @RateLimited(resource = "admin-config-http-ticket-annual-card-activate")
    public ApiResponse<Map<String, Object>> activateAnnualCard(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String cardId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("激活会员年卡 cardId={}", cardId);
        return ApiResponse.ok(ticketAdminService.activateAnnualCard(cardId, request, operator(user)));
    }

    @GetMapping("/instances")
    @Operation(summary = "分页查询票码实例", description = "读取 admin_ticket_instance，支持票码、订单、商品和状态筛选。")
    @RateLimited(resource = "admin-config-http-ticket-instance-list")
    public ApiResponse<PageResult<Map<String, Object>>> instances(
            @RequestParam(required = false) String ticketNo,
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询票码实例 ticketNo={} orderNo={} productId={} status={}", ticketNo, orderNo, productId, status);
        return ApiResponse.ok(ticketAdminService.instances(ticketNo, orderNo, productId, status, resolvedPage, resolvedSize));
    }

    @GetMapping("/instances/{ticketNo}")
    @Operation(summary = "查询票码实例详情", description = "读取票码实例详情和操作流水。")
    @RateLimited(resource = "admin-config-http-ticket-instance-detail")
    public ApiResponse<Map<String, Object>> instance(@PathVariable String ticketNo) {
        log.info("查询票码实例详情 ticketNo={}", ticketNo);
        return ApiResponse.ok(ticketAdminService.instance(ticketNo));
    }

    @PostMapping("/instances/{ticketNo}/void")
    @Operation(summary = "作废票码实例", description = "更新票码为 voided，清零剩余次数，并写入票码操作流水。")
    @RateLimited(resource = "admin-config-http-ticket-instance-void")
    public ApiResponse<Map<String, Object>> voidInstance(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String ticketNo,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("作废票码实例 ticketNo={}", ticketNo);
        return ApiResponse.ok(ticketAdminService.voidInstance(ticketNo, request, operator(user)));
    }

    @PostMapping("/instances/{ticketNo}/resend")
    @Operation(summary = "补发票码实例", description = "记录补发时间和次数，并写入票码操作流水；不伪造三方文件或核销结果。")
    @RateLimited(resource = "admin-config-http-ticket-instance-resend")
    public ApiResponse<Map<String, Object>> resendInstance(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String ticketNo
    ) {
        log.info("补发票码实例 ticketNo={}", ticketNo);
        return ApiResponse.ok(ticketAdminService.resendInstance(ticketNo, operator(user)));
    }

    @GetMapping("/verifications")
    @Operation(summary = "分页查询票码核销流水", description = "读取票码 verify 操作流水，支持票码、订单、门票类型、核销时间和状态筛选。")
    @RateLimited(resource = "admin-config-http-ticket-verification-list")
    public ApiResponse<PageResult<Map<String, Object>>> verifications(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询票码核销流水 keyword={} status={} productType={} startAt={} endAt={} page={} size={}",
                keyword, status, productType, startAt, endAt, resolvedPage, resolvedSize);
        return ApiResponse.ok(ticketAdminService.verifications(
                keyword, status, productType, startAt, endAt, resolvedPage, resolvedSize));
    }

    @PostMapping("/verifications/manual")
    @Operation(summary = "后台人工核销票码", description = "扣减票码剩余次数，更新票码状态，并写入 verify 操作流水。")
    @RateLimited(resource = "admin-config-http-ticket-verification-manual")
    public ApiResponse<Map<String, Object>> manualVerify(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody Map<String, Object> request
    ) {
        log.info("后台人工核销票码 ticketNo={} couponCode={}",
                request == null ? null : request.get("ticketNo"),
                request == null ? null : request.get("couponCode"));
        return ApiResponse.ok(ticketAdminService.manualVerify(request, operator(user)));
    }

    private String operator(AdminConsoleUser user) {
        return AdminConsoleOperators.operatorName(user);
    }
}
