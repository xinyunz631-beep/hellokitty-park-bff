package com.example.hellokitty.order.controller;

import com.example.hellokitty.order.service.OrderService;
import com.example.hellokitty.order.service.OrderAutoRefundService;
import com.example.hellokitty.order.service.UnifiedOrderService;
import com.example.hellokitty.order.service.ZhiyoubaoStatusSyncService;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.order.OrderAggregateCountsView;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.common.order.OrderCancelRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderCreateResult;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderPaymentStartedRequest;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.common.order.OrderStatusCountsView;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

/**
 * 订单服务对 BFF 暴露的内部接口。
 */
@Tag(name = "Order 订单接口", description = "订单创建、订单详情和订单列表")
@RestController
@RequestMapping("/api/order")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    private final UnifiedOrderService unifiedOrderService;

    private final OrderAutoRefundService orderAutoRefundService;

    private final ZhiyoubaoStatusSyncService zhiyoubaoStatusSyncService;

    public OrderController(
            OrderService orderService,
            UnifiedOrderService unifiedOrderService,
            OrderAutoRefundService orderAutoRefundService,
            ZhiyoubaoStatusSyncService zhiyoubaoStatusSyncService
    ) {
        this.orderService = orderService;
        this.unifiedOrderService = unifiedOrderService;
        this.orderAutoRefundService = orderAutoRefundService;
        this.zhiyoubaoStatusSyncService = zhiyoubaoStatusSyncService;
    }

    @GetMapping("/status")
    @Operation(summary = "查询订单服务状态", description = "BFF 聚合模块状态时调用。")
    public ApiResponse<ModuleStatus> status() {
        log.info("order.http.status");
        return ApiResponse.ok(orderService.status());
    }

    /**
     * 创建待支付订单。
     */
    @PostMapping("/orders")
    @Operation(summary = "创建订单", description = "创建 park_order 和 park_order_item，并清理订单缓存。")
    public ApiResponse<OrderView> create(@Valid @RequestBody OrderCreateRequest request) {
        log.info("order.create orderNo={} sceneType={} paymentChannel={}",
                request.orderNo(), request.sceneType(), request.paymentChannel());
        return ApiResponse.ok(orderService.create(request));
    }

    @PostMapping("/orders/confirm")
    @Operation(summary = "统一订单确认", description = "按酒店、商城或票务场景读取后台配置，完成价格、库存和优惠试算。")
    public ApiResponse<OrderConfirmResponse> confirm(
            @RequestParam String userId,
            @Valid @RequestBody OrderUnifiedRequest request
    ) {
        log.info("order.unified.confirm userId={} sceneType={}", userId, request.sceneType());
        return ApiResponse.ok(unifiedOrderService.confirm(userId, request));
    }

    @PostMapping("/orders/unified")
    @Operation(summary = "统一创建订单", description = "创建统一主单、业务快照、库存锁和优惠锁。")
    public ApiResponse<OrderCreateResult> createUnified(
            @RequestParam String userId,
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String appId,
            @RequestParam(required = false) String externalUserId,
            @Valid @RequestBody OrderUnifiedRequest request
    ) {
        log.info("order.unified.create userId={} sceneType={} itemCount={}",
                userId, request.sceneType(), request.items().size());
        return ApiResponse.ok(unifiedOrderService.create(userId, platform, appId, externalUserId, request));
    }

    @PostMapping("/orders/{orderNo}/payment-started")
    @Operation(summary = "回写支付流水", description = "BFF 创建预支付后回写 payNo，支付成功由 MQ 推进后续履约。")
    public ApiResponse<OrderView> paymentStarted(
            @PathVariable String orderNo,
            @RequestParam String userId,
            @Valid @RequestBody OrderPaymentStartedRequest request
    ) {
        log.info("order.payment.started orderNo={} payNo={}", orderNo, request.payNo());
        return ApiResponse.ok(unifiedOrderService.markPaymentStarted(userId, orderNo, request));
    }

    @PostMapping("/orders/{orderNo}/cancel")
    @Operation(summary = "取消订单", description = "释放未支付订单的库存锁和优惠锁。")
    public ApiResponse<OrderOperationResponse> cancel(
            @PathVariable String orderNo,
            @RequestParam String userId,
            @RequestBody(required = false) OrderCancelRequest request
    ) {
        log.info("order.cancel orderNo={}", orderNo);
        return ApiResponse.ok(unifiedOrderService.cancel(
                userId,
                orderNo,
                request == null ? new OrderCancelRequest(null) : request
        ));
    }

    @PostMapping("/orders/{orderNo}/refunds")
    @Operation(summary = "订单退款", description = "统一处理支付退款、票务退票和库存释放。")
    public ApiResponse<OrderOperationResponse> refund(
            @PathVariable String orderNo,
            @RequestParam String userId,
            @RequestParam(required = false, defaultValue = "USER") String operatorType,
            @RequestParam(required = false) String operatorId,
            @RequestBody(required = false) OrderRefundRequest request
    ) {
        log.info("order.refund orderNo={}", orderNo);
        return ApiResponse.ok(unifiedOrderService.refund(
                userId,
                orderNo,
                request == null ? new OrderRefundRequest(null, null, null) : request,
                operatorType,
                operatorId
        ));
    }

    @PostMapping("/orders/{orderNo}/refund-applications")
    @Operation(summary = "提交退款申请", description = "登记后台待审核退款申请，不执行支付退款。")
    public ApiResponse<OrderOperationResponse> createRefundApplication(
            @PathVariable String orderNo,
            @RequestParam String userId,
            @RequestParam(required = false, defaultValue = "mini-program-order-refund") String source,
            @RequestBody(required = false) OrderRefundRequest request
    ) {
        log.info("order.refund.application orderNo={} source={}", orderNo, source);
        return ApiResponse.ok(unifiedOrderService.createRefundApplication(
                userId,
                orderNo,
                request == null ? new OrderRefundRequest(null, null, null) : request,
                source
        ));
    }

    @PostMapping("/orders/{orderNo}/refund-applications/{recordId}/reject")
    @Operation(summary = "驳回退款申请", description = "驳回待审退款申请，恢复套餐子项与申请时作废的券。")
    public ApiResponse<OrderOperationResponse> rejectRefundApplication(
            @PathVariable String orderNo,
            @PathVariable String recordId,
            @RequestParam String userId,
            @RequestParam(required = false) String remark
    ) {
        log.info("order.refund.application.reject orderNo={} recordId={}", orderNo, recordId);
        return ApiResponse.ok(unifiedOrderService.rejectRefundApplication(userId, orderNo, recordId, remark));
    }

    /**
     * 自动退款指定游玩日未核销的门票和快速通订单。
     */
    @PostMapping("/jobs/tickets/no-show-refunds")
    @Operation(summary = "自动退款未核销票务订单", description = "XXL-JOB 每天 02:00 调用，默认处理上一自然日未核销门票和快速通。")
    public ApiResponse<OrderAutoRefundResult> autoRefundNoShowTickets(
            @RequestParam(required = false) LocalDate targetDate,
            @RequestParam(defaultValue = "200") int limit
    ) {
        log.info("order.job.ticket.no-show-refunds targetDate={} limit={}", targetDate, limit);
        return ApiResponse.ok(orderAutoRefundService.autoRefundUnverifiedTickets(targetDate, limit));
    }

    /**
     * 按游玩日期主动查询智游宝订单详情，补偿同步回调遗漏的核销状态。
     */
    @PostMapping("/jobs/tickets/zhiyoubao-status-sync")
    @Operation(summary = "同步智游宝票务核销状态", description = "按游玩日期查询待核销票务订单详情并同步本地状态，默认处理上一自然日。")
    public ApiResponse<ZhiyoubaoStatusSyncResult> syncZhiyoubaoTicketStatus(
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(defaultValue = "100") int limit
    ) {
        log.info("order.job.ticket.zhiyoubao-status-sync startDate={} endDate={} limit={}",
                startDate, endDate, limit);
        return ApiResponse.ok(zhiyoubaoStatusSyncService.syncPendingOrders(startDate, endDate, limit));
    }

    @PostMapping("/orders/{orderNo}/confirm-receive")
    @Operation(summary = "确认收货", description = "商城订单会员确认收货后进入完成/待评价状态。")
    public ApiResponse<OrderConfirmReceiveResponse> confirmReceive(
            @PathVariable String orderNo,
            @RequestParam String userId,
            @RequestBody(required = false) OrderConfirmReceiveRequest request
    ) {
        log.info("order.confirm.receive orderNo={}", orderNo);
        return ApiResponse.ok(unifiedOrderService.confirmReceive(userId, orderNo, request));
    }

    /**
     * 查询单个订单详情。
     */
    @GetMapping("/orders/{orderNo}")
    @Operation(summary = "查询订单详情", description = "先查 Redis 缓存，未命中再查 PostgreSQL 并回填缓存。")
    public ApiResponse<OrderView> detail(
            @PathVariable String orderNo,
            @RequestParam String userId,
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String idCard,
            @RequestParam(required = false) Boolean includeNonMemberOrders
    ) {
        log.info("order.detail orderNo={} sceneTypeSource=detail", orderNo);
        if (hasOrderScope(memberNo, phone, includeNonMemberOrders)) {
            return ApiResponse.ok(unifiedOrderService.detailForScope(userId, memberNo, phone, idCard, Boolean.TRUE.equals(includeNonMemberOrders), orderNo));
        }
        return ApiResponse.ok(unifiedOrderService.detail(userId, orderNo));
    }

    @GetMapping("/orders/{orderNo}/package-items/{itemNo}")
    @Operation(summary = "查询套餐伪子单详情", description = "订单明细点击套餐子项：返回二维码、状态和商品快照，不创建真实子订单。")
    public ApiResponse<Map<String, Object>> packageItemDetail(
            @PathVariable String orderNo,
            @PathVariable String itemNo,
            @RequestParam String userId,
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String idCard,
            @RequestParam(required = false) Boolean includeNonMemberOrders
    ) {
        log.info("order.package.item.detail orderNo={} itemNo={}", orderNo, itemNo);
        return ApiResponse.ok(unifiedOrderService.packageItemDetail(
                userId,
                memberNo,
                phone,
                idCard,
                Boolean.TRUE.equals(includeNonMemberOrders),
                orderNo,
                itemNo
        ));
    }

    @GetMapping("/orders/{orderNo}/status-snapshot")
    @Operation(summary = "查询订单状态轻量快照", description = "供小程序订单详情页静默轮询是否需要重刷完整详情。")
    public ApiResponse<OrderStatusSnapshotView> statusSnapshot(
            @PathVariable String orderNo,
            @RequestParam String userId
    ) {
        log.info("order.status.snapshot orderNo={}", orderNo);
        return ApiResponse.ok(unifiedOrderService.statusSnapshot(userId, orderNo));
    }

    /**
     * 查询当前用户订单列表。
     */
    @GetMapping("/orders")
    @Operation(summary = "查询订单列表", description = "按用户、场景和创建时间查询订单列表，支持 page/current 与 size/pageSize 分页；默认最近 1 年，最大跨度 1 年。")
    public ApiResponse<OrderPageResult<OrderView>> list(
            @RequestParam String userId,
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String idCard,
            @RequestParam(required = false) Boolean includeNonMemberOrders,
            @RequestParam(required = false) String sceneType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("order.list sceneType={} startAt={} endAt={} page={} size={}", sceneType, startAt, endAt, page, size);
        if (hasOrderScope(memberNo, phone, includeNonMemberOrders)) {
            return ApiResponse.ok(unifiedOrderService.listForScope(
                    userId,
                    memberNo,
                    phone,
                    idCard,
                    Boolean.TRUE.equals(includeNonMemberOrders),
                    sceneType,
                    status,
                    startAt,
                    endAt,
                    page,
                    size
            ));
        }
        return ApiResponse.ok(unifiedOrderService.list(userId, sceneType, startAt, endAt, page, size));
    }

    @GetMapping("/orders/aggregate-counts")
    @Operation(summary = "聚合订单中心计数", description = "按用户、会员范围、场景和时间窗聚合订单状态、Tab 和业态计数。")
    public ApiResponse<OrderAggregateCountsView> aggregateCounts(
            @RequestParam String userId,
            @RequestParam(required = false) String memberNo,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String idCard,
            @RequestParam(required = false) Boolean includeNonMemberOrders,
            @RequestParam(required = false) String sceneType,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt
    ) {
        log.info("order.aggregate.counts sceneType={} startAt={} endAt={}", sceneType, startAt, endAt);
        return ApiResponse.ok(unifiedOrderService.aggregateCountsForScope(
                userId,
                memberNo,
                phone,
                idCard,
                Boolean.TRUE.equals(includeNonMemberOrders),
                sceneType,
                startAt,
                endAt
        ));
    }

    @GetMapping("/orders/status-counts")
    @Operation(summary = "查询我的订单状态角标", description = "返回小程序我的订单页待支付、待使用、待评价和退款售后角标。")
    public ApiResponse<OrderStatusCountsView> statusCounts(@RequestParam String userId) {
        log.info("order.status.counts");
        return ApiResponse.ok(unifiedOrderService.statusCounts(userId));
    }

    private boolean hasOrderScope(String memberNo, String phone, Boolean includeNonMemberOrders) {
        return org.springframework.util.StringUtils.hasText(memberNo)
                || org.springframework.util.StringUtils.hasText(phone)
                || includeNonMemberOrders != null;
    }
}
