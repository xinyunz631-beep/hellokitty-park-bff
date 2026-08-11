package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.order.AdminOrderPageResult;
import com.example.hellokitty.adminconfig.dto.order.AdminReconciliationPageResult;
import com.example.hellokitty.adminconfig.dto.order.OrderSensitiveInfoRevealView;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.repository.OrderAdminRepository.ExportFileDownload;
import com.example.hellokitty.adminconfig.service.OrderAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 管理平台订单中心和数据分析接口。
 */
@Tag(name = "后台订单中心和数据分析")
@RestController
@RequestMapping("/api/admin-config")
public class OrderAdminController {

    private static final Logger log = LoggerFactory.getLogger(OrderAdminController.class);

    private final OrderAdminService orderAdminService;

    public OrderAdminController(OrderAdminService orderAdminService) {
        this.orderAdminService = orderAdminService;
    }

    @GetMapping("/orders")
    @Operation(summary = "分页查询跨业态订单", description = "返回前端 OrderRecord 字段形状，订单主数据来自 park_order；"
            + "productType 可选 singleDay/sameDay/doubleDay/annualPass/monthPass/activityPass/multiUseCard/fastPass/mascot/combo/night/channel，"
            + "仅筛选票务商品，fastPass 同时兼容商品快照类别和本地速通券履约记录；"
            + "不传 startAt/endAt 默认最近 7 天，订单列表时间跨度最大 1 年。")
    @RateLimited(resource = "admin-config-http-order-list")
    public ApiResponse<AdminOrderPageResult<Map<String, Object>>> orders(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String orderStatus,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台订单 keyword={} businessType={} productType={} orderStatus={} channel={} startAt={} endAt={} page={} size={}",
                keyword, businessType, productType, orderStatus, channel, startAt, endAt, resolvedPage, resolvedSize);
        return ApiResponse.ok(orderAdminService.orders(
                user,
                keyword,
                businessType,
                productType,
                orderStatus,
                channel,
                startAt,
                endAt,
                resolvedPage,
                resolvedSize
        ));
    }

    @GetMapping("/orders/aftersales")
    @Operation(summary = "分页查询售后记录", description = "返回前端 AftersaleRecord 字段形状。")
    @RateLimited(resource = "admin-config-http-order-aftersale-list")
    public ApiResponse<PageResult<Map<String, Object>>> aftersales(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String aftersaleType,
            @RequestParam(required = false) String aftersaleStatus,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台售后 keyword={} businessType={} type={} status={}", keyword, businessType, aftersaleType, aftersaleStatus);
        return ApiResponse.ok(orderAdminService.aftersales(
                keyword,
                businessType,
                aftersaleType,
                aftersaleStatus,
                startAt,
                endAt,
                resolvedPage,
                resolvedSize
        ));
    }

    @PatchMapping("/orders/aftersales/{id}/audit")
    @Operation(summary = "审核售后记录", description = "更新售后状态、核准金额、退款方式和处理进度。")
    @RateLimited(resource = "admin-config-http-order-aftersale-audit")
    public ApiResponse<Map<String, Object>> auditAftersale(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("审核后台售后 id={}", id);
        return ApiResponse.ok(orderAdminService.auditAftersale(user, id, request));
    }

    @GetMapping("/orders/logistics")
    @Operation(summary = "分页查询物流处理记录", description = "返回前端 OrderLogisticsRecord 字段形状。")
    @RateLimited(resource = "admin-config-http-order-logistics-list")
    public ApiResponse<PageResult<Map<String, Object>>> logistics(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String statusText,
            @RequestParam(required = false) String logisticsStatus,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台物流 keyword={} businessType={} statusText={} logisticsStatus={}",
                keyword, businessType, statusText, logisticsStatus);
        return ApiResponse.ok(orderAdminService.logistics(
                keyword,
                businessType,
                statusText,
                logisticsStatus,
                startAt,
                endAt,
                resolvedPage,
                resolvedSize
        ));
    }

    @PatchMapping("/orders/logistics/{id}")
    @Operation(summary = "处理物流记录", description = "更新承运商、运单、物流状态、签收时间和异常备注。")
    @RateLimited(resource = "admin-config-http-order-logistics-update")
    public ApiResponse<Map<String, Object>> updateLogistics(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("处理后台物流 id={}", id);
        return ApiResponse.ok(orderAdminService.updateLogistics(id, request));
    }

    @GetMapping("/orders/reviews")
    @Operation(summary = "分页查询评价审核记录", description = "返回前端 OrderReviewRecord 字段形状。")
    @RateLimited(resource = "admin-config-http-order-review-list")
    public ApiResponse<PageResult<Map<String, Object>>> reviews(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询后台评价 keyword={} businessType={} reviewStatus={}", keyword, businessType, reviewStatus);
        return ApiResponse.ok(orderAdminService.reviews(keyword, businessType, reviewStatus, startAt, endAt, resolvedPage, resolvedSize));
    }

    @PatchMapping("/orders/reviews/{id}/status")
    @Operation(summary = "更新评价展示状态", description = "支持展示、屏蔽和待审核状态。")
    @RateLimited(resource = "admin-config-http-order-review-status")
    public ApiResponse<Map<String, Object>> updateReview(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("更新后台评价状态 id={}", id);
        return ApiResponse.ok(orderAdminService.updateReview(id, request));
    }

    @GetMapping("/orders/workbench")
    @Operation(summary = "查询订单处理工作台", description = "按时间窗口聚合待支付、售后、履约、评价和风险待办。")
    @RateLimited(resource = "admin-config-http-order-workbench")
    public ApiResponse<Map<String, Object>> workbench(
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String channel
    ) {
        log.info("查询订单工作台 startAt={} endAt={} businessType={} channel={}", startAt, endAt, businessType, channel);
        return ApiResponse.ok(orderAdminService.workbench(startAt, endAt, businessType, channel));
    }

    @GetMapping("/orders/{id}/timeline")
    @Operation(summary = "查询订单统一时间线", description = "聚合订单状态、支付、退款、售后、物流、评价和履约事件。")
    @RateLimited(resource = "admin-config-http-order-timeline")
    public ApiResponse<Map<String, Object>> timeline(@PathVariable String id) {
        log.info("查询订单时间线 id={}", id);
        return ApiResponse.ok(orderAdminService.timeline(id));
    }

    @PostMapping("/orders/{id}/remark")
    @Operation(summary = "新增订单运营备注", description = "写入 park_order.remark 最新备注，并持久化备注历史、可见范围和标签。")
    @RateLimited(resource = "admin-config-http-order-remark")
    public ApiResponse<Map<String, Object>> addRemark(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("新增订单备注 id={}", id);
        return ApiResponse.ok(orderAdminService.addRemark(id, request));
    }

    @PostMapping("/orders/{id}/system-remark")
    @Operation(summary = "更新订单系统备注", description = "写入 park_order.system_remark，并保留订单原 remark 不变。")
    @RateLimited(resource = "admin-config-http-order-system-remark")
    public ApiResponse<Map<String, Object>> updateSystemRemark(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("更新订单系统备注 id={}", id);
        return ApiResponse.ok(orderAdminService.updateSystemRemark(user, id, request));
    }

    @PostMapping("/orders/{id}/room-notice/actions")
    @Operation(summary = "记录客房通知单操作", description = "记录酒店订单客房通知单下载或打印动作到订单时间线。")
    @RateLimited(resource = "admin-config-http-order-room-notice-action")
    public ApiResponse<Map<String, Object>> recordRoomNoticeAction(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("记录客房通知单操作 id={}", id);
        return ApiResponse.ok(orderAdminService.recordRoomNoticeAction(user, id, request));
    }

    @PostMapping("/orders/{id}/cancel")
    @Operation(summary = "后台取消或关闭订单", description = "仅允许未支付或待支付订单直接关闭，已支付订单需走售后退款。")
    @RateLimited(resource = "admin-config-http-order-cancel")
    public ApiResponse<Map<String, Object>> cancelOrder(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("后台取消订单 id={}", id);
        return ApiResponse.ok(orderAdminService.cancelOrder(id, request));
    }

    @PostMapping("/orders/{id}/manual-refund")
    @Operation(summary = "后台发起人工退款申请", description = "登记 admin_order_aftersale 待审核退款记录，不伪造支付网关退款成功。")
    @RateLimited(resource = "admin-config-http-order-manual-refund")
    public ApiResponse<Map<String, Object>> manualRefund(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("后台人工退款申请 id={}", id);
        return ApiResponse.ok(orderAdminService.manualRefund(id, request));
    }

    @GetMapping("/orders/{id}/coupons")
    @Operation(summary = "查询订单优惠券追溯", description = "按订单 selectedCouponNos 追溯 promotion_member_coupon 和券模板。")
    @RateLimited(resource = "admin-config-http-order-coupons")
    public ApiResponse<Map<String, Object>> orderCoupons(@PathVariable String id) {
        log.info("查询订单优惠券追溯 id={}", id);
        return ApiResponse.ok(orderAdminService.orderCoupons(id));
    }

    @GetMapping("/orders/{id}/payment-events")
    @Operation(summary = "查询订单支付和退款流水", description = "聚合支付状态、退款记录和支付/退款相关订单状态事件。")
    @RateLimited(resource = "admin-config-http-order-payment-events")
    public ApiResponse<Map<String, Object>> paymentEvents(@PathVariable String id) {
        log.info("查询订单支付事件 id={}", id);
        return ApiResponse.ok(orderAdminService.paymentEvents(id));
    }

    @PatchMapping("/orders/{id}/risk")
    @Operation(summary = "处理订单风险", description = "当前无订单风险落库表，接口返回明确业务错误避免伪造处理成功。")
    @RateLimited(resource = "admin-config-http-order-risk")
    public ApiResponse<Map<String, Object>> updateRisk(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("处理订单风险 id={}", id);
        return ApiResponse.ok(orderAdminService.updateRisk(id, request));
    }

    @GetMapping("/orders/risks")
    @Operation(summary = "分页查询订单风险记录", description = "读取 admin_order_risk，支持风险等级、处理状态和时间范围筛选。")
    @RateLimited(resource = "admin-config-http-order-risk-list")
    public ApiResponse<PageResult<Map<String, Object>>> risks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(required = false) String riskStatus,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询订单风险 keyword={} businessType={} riskLevel={} riskStatus={}",
                keyword, businessType, riskLevel, riskStatus);
        return ApiResponse.ok(orderAdminService.risks(
                keyword,
                businessType,
                riskLevel,
                riskStatus,
                startAt,
                endAt,
                resolvedPage,
                resolvedSize
        ));
    }

    @PatchMapping("/orders/risks/{riskId}")
    @Operation(summary = "处理订单风险记录", description = "更新 admin_order_risk 的处理状态、处理人和处理说明，并返回更新后记录。")
    @RateLimited(resource = "admin-config-http-order-risk-update")
    public ApiResponse<Map<String, Object>> updateRiskRecord(
            @PathVariable String riskId,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("处理订单风险记录 riskId={}", riskId);
        return ApiResponse.ok(orderAdminService.updateRiskRecord(riskId, request));
    }

    @GetMapping("/orders/reconciliation")
    @Operation(summary = "分页查询订单对账", description = "基于订单主表和退款表返回收退款对账行，并附带同筛选条件的支付/退款金额汇总。支持支付时间与退款时间筛选；两者同时传入时按 OR 命中。")
    @RateLimited(resource = "admin-config-http-order-reconciliation-list")
    public ApiResponse<AdminReconciliationPageResult<Map<String, Object>>> reconciliation(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String businessType,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String refundStatus,
            @RequestParam(required = false) String reconciliationStatus,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(required = false) String refundStartAt,
            @RequestParam(required = false) String refundEndAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询订单对账 keyword={} businessType={} channel={} startAt={} endAt={} refundStartAt={} refundEndAt={}",
                keyword, businessType, channel, startAt, endAt, refundStartAt, refundEndAt);
        return ApiResponse.ok(orderAdminService.reconciliation(
                keyword,
                businessType,
                channel,
                paymentStatus,
                refundStatus,
                reconciliationStatus,
                startAt,
                endAt,
                refundStartAt,
                refundEndAt,
                resolvedPage,
                resolvedSize
        ));
    }

    @PostMapping("/orders/reconciliation/export")
    @Operation(summary = "创建订单中心导出任务", description = "接收 exportType、filters、columns 和 exportFormat；exportType=orders 导出订单明细，reconciliation 导出财务对账。")
    @RateLimited(resource = "admin-config-http-order-reconciliation-export")
    public ApiResponse<Map<String, Object>> createReconciliationExport(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("创建订单中心导出任务");
        return ApiResponse.ok(orderAdminService.createReconciliationExport(user, request));
    }

    @GetMapping("/orders/reconciliation/export-tasks")
    @Operation(summary = "分页查询订单中心导出任务", description = "读取 admin_order_export_task，支持订单明细和财务对账任务。")
    @RateLimited(resource = "admin-config-http-order-reconciliation-export-task-list")
    public ApiResponse<PageResult<Map<String, Object>>> reconciliationExportTasks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询订单中心导出任务 keyword={} status={}", keyword, status);
        return ApiResponse.ok(orderAdminService.reconciliationExportTasks(keyword, status, startAt, endAt, resolvedPage, resolvedSize));
    }

    @GetMapping("/orders/reconciliation/export-tasks/{taskId}/download")
    @Operation(summary = "获取订单中心导出任务下载地址", description = "查询导出任务下载地址；任务未生成下载地址时返回可读业务错误。")
    @RateLimited(resource = "admin-config-http-order-reconciliation-export-task-download")
    public ApiResponse<Map<String, Object>> downloadReconciliationExportTask(@PathVariable String taskId) {
        log.info("获取订单中心导出任务下载地址 taskId={}", taskId);
        return ApiResponse.ok(orderAdminService.downloadReconciliationExportTask(taskId));
    }

    @GetMapping("/orders/reconciliation/export-tasks/{taskId}/file")
    @Operation(summary = "下载订单中心导出文件", description = "返回订单中心导出任务生成的 CSV/XLSX 文件流。")
    @RateLimited(resource = "admin-config-http-order-reconciliation-export-task-file")
    public ResponseEntity<byte[]> reconciliationExportTaskFile(@PathVariable String taskId) {
        log.info("下载订单中心导出文件 taskId={}", taskId);
        ExportFileDownload file = orderAdminService.reconciliationExportTaskFile(taskId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(file.fileName()))
                .body(file.content());
    }

    @GetMapping("/orders/fulfillment/ticket-verifications")
    @Operation(summary = "分页查询票务履约核销记录", description = "基于 park_order_fulfillment 返回票务履约状态和券码。")
    @RateLimited(resource = "admin-config-http-order-ticket-verification-list")
    public ApiResponse<PageResult<Map<String, Object>>> ticketVerifications(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询票务履约核销 keyword={} status={} startAt={} endAt={}", keyword, status, startAt, endAt);
        return ApiResponse.ok(orderAdminService.ticketVerifications(keyword, status, startAt, endAt, resolvedPage, resolvedSize));
    }

    @GetMapping("/orders/fulfillment/hotel-stays")
    @Operation(summary = "分页查询酒店入住履约", description = "基于酒店订单明细属性返回住离店履约记录。")
    @RateLimited(resource = "admin-config-http-order-hotel-stay-list")
    public ApiResponse<PageResult<Map<String, Object>>> hotelStays(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String stayStatus,
            @RequestParam(required = false) String checkInDate,
            @RequestParam(required = false) String checkOutDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询酒店入住履约 keyword={} stayStatus={} checkInDate={} checkOutDate={}",
                keyword, stayStatus, checkInDate, checkOutDate);
        return ApiResponse.ok(orderAdminService.hotelStays(
                keyword,
                stayStatus,
                checkInDate,
                checkOutDate,
                resolvedPage,
                resolvedSize
        ));
    }

    @GetMapping("/orders/{id}")
    @Operation(summary = "查询订单详情", description = "id 支持 orderNo 或数据库 id。")
    @RateLimited(resource = "admin-config-http-order-detail")
    public ApiResponse<Map<String, Object>> order(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String id
    ) {
        log.info("查询后台订单详情 id={}", id);
        return ApiResponse.ok(orderAdminService.order(user, id));
    }

    @PostMapping("/orders/{id}/sensitive-info/{field}/reveal")
    @Operation(
            summary = "查看订单单个敏感字段明文",
            description = "登录账号可在其订单业态数据域内查看 memberPhone/contactPhone，ticketIdCard 仅限票务订单；接口写入敏感查看审计。"
    )
    @RateLimited(resource = "admin-config-http-order-sensitive-info-reveal")
    public ResponseEntity<ApiResponse<OrderSensitiveInfoRevealView>> revealSensitiveInfo(
            @AuthenticationPrincipal AdminConsoleUser user,
            @PathVariable String id,
            @PathVariable String field
    ) {
        log.info("查看后台订单敏感字段 id={} field={}", id, field);
        OrderSensitiveInfoRevealView result = orderAdminService.revealSensitiveInfo(user, id, field);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(ApiResponse.ok(result));
    }

    @GetMapping("/analytics/insights")
    @Operation(summary = "查询数据分析洞察", description = "返回实时分析、转化漏斗和会员洞察字段形状。")
    @RateLimited(resource = "admin-config-http-analytics-insight-list")
    public ApiResponse<PageResult<Map<String, Object>>> analyticsInsights(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status
    ) {
        log.info("查询数据分析洞察 keyword={} category={} status={}", keyword, category, status);
        return ApiResponse.ok(orderAdminService.analyticsInsights(keyword, category, status));
    }

    private String contentDisposition(String fileName) {
        String safeName = fileName == null ? "export" : fileName.replace("\"", "");
        String encoded = java.net.URLEncoder.encode(safeName, StandardCharsets.UTF_8).replace("+", "%20");
        return "attachment; filename=\"" + safeName + "\"; filename*=UTF-8''" + encoded;
    }
}
