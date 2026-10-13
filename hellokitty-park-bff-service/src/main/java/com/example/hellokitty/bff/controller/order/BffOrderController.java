package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.order.BffOrderView;
import com.example.hellokitty.bff.order.BffOrderViews;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderCancelRequest;
import com.example.hellokitty.common.order.OrderAggregateCountsView;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderCreateResult;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderPaymentRequest;
import com.example.hellokitty.common.order.OrderPaymentStartedRequest;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderSceneType;
import com.example.hellokitty.common.order.OrderSelectionItem;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderTabCountView;
import com.example.hellokitty.common.order.OrderSubmitRequest;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.promotion.PromotionOrderCouponFactsView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * BFF 订单接口，负责小程序下单链路编排。
 */
@Tag(name = "BFF 订单接口", description = "小程序下单、订单列表和订单详情")
@RestController
@RequestMapping("/api/bff/orders")
public class BffOrderController {

    private static final Logger log = LoggerFactory.getLogger(BffOrderController.class);

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private static final List<String> ORDER_SCENES = List.of("TICKET", "MALL", "HOTEL");

    private static final String WECHAT_TICKET_PARK_SUFFIX = "-安吉Hello Kitty乐园";

    private static final int WECHAT_DESCRIPTION_MAX_CODE_POINTS = 127;

    /** 微信 attach 上限是 128 个 UTF-8 字节，省略号「…」占 3 字节。 */
    private static final int WECHAT_ATTACH_MAX_BYTES = 128;

    private static final int WECHAT_ATTACH_ELLIPSIS_BYTES = "…".getBytes(StandardCharsets.UTF_8).length;

    private static final java.time.ZoneId DEFAULT_ZONE = java.time.ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter ORDER_LIST_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final List<String> ORDER_TAB_KEYS = List.of("all", "pendingPay", "pendingReceive", "pendingReview", "aftersale");

    /** 智游宝状态同步最小间隔，避免详情/轮询每次都卡在外部网关。 */
    private static final long ZHIYOUBAO_SYNC_MIN_INTERVAL_MS = 15_000L;

    private final ConcurrentHashMap<String, Long> zhiyoubaoSyncAttemptAt = new ConcurrentHashMap<>();

    private static final Map<String, String> ORDER_TAB_TEXTS = Map.of(
            "all", "全部",
            "pendingPay", "待付款",
            "pendingReceive", "待使用",
            "pendingReview", "待评价",
            "aftersale", "退款/售后"
    );

    private static final Set<String> PENDING_PAY_STATUSES = Set.of("PENDING_PAYMENT", "PAYING");

    /** 退换/售后角标：仅退款中，不含已退款成功。 */
    private static final Set<String> AFTERSALE_STATUSES = Set.of(
            "REFUND_REQUESTED",
            "REFUNDING",
            "PART_REFUNDED",
            "AFTER_SALE"
    );

    private static final Set<String> PENDING_RECEIVE_STATUSES = Set.of(
            "PAID",
            "FULFILLING",
            "WAIT_USE",
            "PART_USED",
            "PARTIALLY_USED",
            "PARTIALLYUSED"
    );

    private static final Set<String> REVIEW_STATUSES = Set.of("FULFILLED", "USED", "COMPLETED");

    private static final int REVIEW_LOOKUP_SIZE = 500;

    private final OrderClient orderClient;

    private final PromotionClient promotionClient;

    private final PayClient payClient;

    private final MemberClient memberClient;

    private final MiniProgramAuthService miniProgramAuthService;

    private final ObjectMapper objectMapper;

    @Autowired
    public BffOrderController(
            OrderClient orderClient,
            PromotionClient promotionClient,
            PayClient payClient,
            MemberClient memberClient,
            MiniProgramAuthService miniProgramAuthService,
            ObjectMapper objectMapper
    ) {
        this.orderClient = orderClient;
        this.promotionClient = promotionClient;
        this.payClient = payClient;
        this.memberClient = memberClient;
        this.miniProgramAuthService = miniProgramAuthService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/submit")
    @Operation(summary = "提交订单", description = "BFF 编排促销试算、优惠锁定、订单落库和预支付创建。")
    @RateLimited(resource = "bff-order-submit")
    public ApiResponse<BffOrderSubmitResponse> submit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody OrderSubmitRequest request
    ) {
        OrderSubmitRequest effectiveRequest = withResolvedMemberLevel(user, request);
        log.info("bff.order.submit sceneType={} paymentChannel={} itemCount={} createPayment={}",
                effectiveRequest.sceneType(), effectiveRequest.paymentChannel(), effectiveRequest.items().size(), effectiveRequest.createPayment());
        String channel = normalizeUpperDefault(effectiveRequest.channel(), user.platform().name());
        String paymentChannel = normalizeUpperDefault(effectiveRequest.paymentChannel(), "WECHAT");
        return submitUnified(user, effectiveRequest, channel, paymentChannel);
    }

    private ApiResponse<BffOrderSubmitResponse> submitUnified(
            AuthenticatedUser user,
            OrderSubmitRequest request,
            String channel,
            String paymentChannel
    ) {
        OrderUnifiedRequest unifiedRequest = toUnifiedRequest(request, channel, paymentChannel);
        try {
            OrderCreateResult result = requireOk(orderClient.createUnified(
                    user.externalUserId(),
                    user.platform().name(),
                    user.appId(),
                    user.externalUserId(),
                    unifiedRequest
            ), "ORDER_CREATE_FAILED");
            OrderView order = result.order();
            Map<String, Object> prepay = null;
            if (!Boolean.FALSE.equals(request.createPayment()) && order.payableAmountCent() > 0) {
                prepay = requireOk(payClient.prepay(prepayRequest(order, user, paymentChannel, user.appId())), "PAY_PREPAY_FAILED");
                String payNo = text(prepay, "payNo");
                order = requireOk(orderClient.paymentStarted(
                        order.orderNo(),
                        user.externalUserId(),
                        new OrderPaymentStartedRequest(payNo, paymentChannel, order.payableAmountCent())
                ), "ORDER_PAYMENT_STARTED_FAILED");
            }
            return ApiResponse.ok(new BffOrderSubmitResponse(
                    BffOrderViews.order(order),
                    result.confirmation().promotionQuote(),
                    result.promotionLock(),
                    prepay
            ));
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_CREATE_FAILED", "订单创建失败");
        }
    }

    private OrderUnifiedRequest toUnifiedRequest(OrderSubmitRequest request, String channel, String paymentChannel) {
        OrderSceneType sceneType = OrderSceneType.valueOf(normalizeUpperDefault(request.sceneType(), "TICKET"));
        return new OrderUnifiedRequest(
                sceneType,
                request.memberLevel(),
                channel,
                paymentChannel,
                request.items().stream().map(this::toSelectionItem).toList(),
                request.freightAmountCent(),
                request.selectedCouponNos(),
                request.context(),
                request.contactName(),
                request.contactPhone(),
                request.remark()
        );
    }

    private OrderSelectionItem toSelectionItem(OrderSubmitItem item) {
        Map<String, String> attributes = new LinkedHashMap<>(item.attributes() == null ? Map.of() : item.attributes());
        String skuId = firstText(attributes.get("skuId"), attributes.get("variantCode"));
        return new OrderSelectionItem(
                item.lineNo(),
                item.itemId(),
                skuId,
                item.itemType(),
                item.quantity(),
                attributes
        );
    }

    @PostMapping("/confirm")
    @Operation(summary = "统一订单确认", description = "酒店、商城和票务下单前统一确认价格、库存和优惠。")
    @RateLimited(resource = "bff-order-confirm")
    public ApiResponse<OrderConfirmResponse> confirm(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody OrderUnifiedRequest request
    ) {
        OrderUnifiedRequest effectiveRequest = withResolvedMemberLevel(user, request);
        log.info("bff.order.confirm sceneType={} itemCount={}", effectiveRequest.sceneType(), effectiveRequest.items().size());
        return orderResponse(
                () -> orderClient.confirm(user.externalUserId(), effectiveRequest),
                "ORDER_CONFIRM_FAILED",
                "订单确认失败"
        );
    }

    @PostMapping
    @Operation(summary = "统一创建订单", description = "创建酒店、商城或票务统一订单，返回业务前缀订单号和优惠锁定结果。")
    @RateLimited(resource = "bff-order-create")
    public ApiResponse<BffOrderCreateResponse> createUnified(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody OrderUnifiedRequest request
    ) {
        OrderUnifiedRequest effectiveRequest = withResolvedMemberLevel(user, request);
        log.info("bff.order.create.unified sceneType={} itemCount={}", effectiveRequest.sceneType(), effectiveRequest.items().size());
        try {
            OrderCreateResult result = requireOk(orderClient.createUnified(
                    user.externalUserId(),
                    user.platform().name(),
                    user.appId(),
                    user.externalUserId(),
                    effectiveRequest
            ), "ORDER_CREATE_FAILED");
            return ApiResponse.ok(new BffOrderCreateResponse(
                    BffOrderViews.order(result.order()),
                    result.confirmation(),
                    result.promotionLock()
            ));
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_CREATE_FAILED", "订单创建失败");
        }
    }

    @PostMapping("/{orderNo}/pay")
    @Operation(summary = "发起订单支付", description = "为已创建订单创建预支付单，并回写支付流水号到订单服务。")
    @RateLimited(resource = "bff-order-pay")
    public ApiResponse<BffOrderPaymentResponse> pay(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestBody(required = false) OrderPaymentRequest request
    ) {
        String paymentChannel = normalizeUpperDefault(request == null ? null : request.paymentChannel(), "WECHAT");
        String appId = normalizeTextDefault(request == null ? null : request.appId(), user.appId());
        log.info("bff.order.pay orderNo={} paymentChannel={} appId={}", orderNo, paymentChannel, appId);
        try {
            OrderView order = requireOk(orderClient.detail(orderNo, user.externalUserId()), "ORDER_DETAIL_FAILED");
            if (!List.of("PENDING_PAYMENT", "PAYING").contains(order.orderStatus())) {
                return ApiResponse.failure("ORDER_PAYMENT_NOT_ALLOWED", "当前订单状态不允许发起支付");
            }
            if ("PAYING".equals(order.orderStatus())) {
                return ApiResponse.failure("ORDER_PAYMENT_CANCEL_REQUIRED", "上一次支付未完成，请取消订单后重新提交");
            }
            Map<String, Object> prepay = requireOk(payClient.prepay(prepayRequest(order, user, paymentChannel, appId)), "PAY_PREPAY_FAILED");
            String payNo = text(prepay, "payNo");
            OrderView paidOrder = requireOk(orderClient.paymentStarted(
                    orderNo,
                    user.externalUserId(),
                    new OrderPaymentStartedRequest(payNo, paymentChannel, order.payableAmountCent())
            ), "ORDER_PAYMENT_STARTED_FAILED");
            return ApiResponse.ok(new BffOrderPaymentResponse(BffOrderViews.order(paidOrder), prepay));
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_PAY_FAILED", "发起支付失败");
        }
    }

    @PostMapping("/{orderNo}/cancel")
    @Operation(summary = "取消订单", description = "取消未支付订单并释放优惠券锁和库存锁。")
    @RateLimited(resource = "bff-order-cancel")
    public ApiResponse<OrderOperationResponse> cancel(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestBody(required = false) OrderCancelRequest request
    ) {
        log.info("bff.order.cancel orderNo={}", orderNo);
        return orderResponse(
                () -> orderClient.cancel(orderNo, user.externalUserId(), request == null ? new OrderCancelRequest(null) : request),
                "ORDER_CANCEL_FAILED",
                "订单取消失败"
        );
    }

    @PostMapping("/{orderNo}/refunds")
    @Operation(summary = "提交订单退款申请", description = "小程序提交退款申请后进入后台售后待审核流程，审核通过后再执行支付退款。")
    @RateLimited(resource = "bff-order-refund")
    public ApiResponse<OrderOperationResponse> refund(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestBody(required = false) OrderRefundRequest request
    ) {
        log.info("bff.order.refund.application orderNo={}", orderNo);
        return orderResponse(
                () -> ApiResponse.ok(submitRefundApplication(user, orderNo, request, "mini-program-order-refund")),
                "ORDER_REFUND_APPLICATION_FAILED",
                "退款申请提交失败"
        );
    }

    @PostMapping("/{orderNo}/confirm-receive")
    @Operation(summary = "确认收货", description = "商城订单会员确认收货，不要求额外签名。")
    @RateLimited(resource = "bff-order-confirm-receive")
    public ApiResponse<OrderConfirmReceiveResponse> confirmReceive(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestBody(required = false) OrderConfirmReceiveRequest request
    ) {
        log.info("bff.order.confirm.receive orderNo={}", orderNo);
        return orderResponse(
                () -> orderClient.confirmReceive(orderNo, user.externalUserId(),
                        request == null ? new OrderConfirmReceiveRequest(null, null) : request),
                "ORDER_CONFIRM_RECEIVE_FAILED",
                "确认收货失败"
        );
    }

    @GetMapping({"/{orderNo}", "/{orderNo}/detail"})
    @Operation(summary = "查询订单详情", description = "小程序订单详情页使用，order-service 底层先查 Redis，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-order-detail")
    public ApiResponse<BffOrderView> detail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo
    ) {
        log.info("bff.order.detail orderNo={}", orderNo);
        try {
            MemberOrderScope orderScope = currentMemberOrderScope(user);
            Supplier<ApiResponse<OrderView>> detailSupplier = () -> orderClient.detailForScope(
                    orderNo,
                    user.externalUserId(),
                    orderScope.memberNo(),
                    orderScope.memberPhone(),
                    orderScope.idCardNo(),
                    orderScope.includeNonMemberOrders()
            );
            ApiResponse<OrderView> response = refreshZhiyoubaoTicketOrder(
                    orderNo,
                    detailSupplier.get(),
                    detailSupplier
            );
            return mapOrderResponse(response, user.externalUserId());
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_DETAIL_FAILED", "订单详情查询失败");
        }
    }

    @GetMapping("/{orderNo}/package-items/{itemNo}")
    @Operation(summary = "查询套餐伪子单详情", description = "订单明细点击套餐子项：返回二维码、状态和商品快照，不创建真实子订单。")
    @RateLimited(resource = "bff-order-package-item-detail")
    public ApiResponse<Map<String, Object>> packageItemDetail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @PathVariable String itemNo
    ) {
        log.info("bff.order.package.item.detail orderNo={} itemNo={}", orderNo, itemNo);
        MemberOrderScope orderScope = currentMemberOrderScope(user);
        return orderResponse(
                () -> orderClient.packageItemDetail(
                        orderNo,
                        itemNo,
                        user.externalUserId(),
                        orderScope.memberNo(),
                        orderScope.memberPhone(),
                        orderScope.idCardNo(),
                        orderScope.includeNonMemberOrders()
                ),
                "ORDER_PACKAGE_ITEM_DETAIL_FAILED",
                "套餐子项详情查询失败"
        );
    }

    @GetMapping("/{orderNo}/status-snapshot")
    @Operation(summary = "查询订单状态轻量快照", description = "供小程序静默轮询状态变化，不要求额外签名。")
    @RateLimited(resource = "bff-order-status-snapshot")
    public ApiResponse<OrderStatusSnapshotView> statusSnapshot(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo
    ) {
        log.info("bff.order.status.snapshot orderNo={}", orderNo);
        try {
            Supplier<ApiResponse<OrderStatusSnapshotView>> snapshotSupplier =
                    () -> orderClient.statusSnapshot(orderNo, user.externalUserId());
            return refreshZhiyoubaoTicketSnapshot(orderNo, snapshotSupplier.get(), snapshotSupplier);
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_STATUS_SNAPSHOT_FAILED", "订单状态快照查询失败");
        }
    }

    @GetMapping
    @Operation(summary = "查询订单列表", description = "小程序我的订单页使用，按当前登录用户查询；不传 startAt/endAt 默认最近 1 年，最大跨度 1 年。")
    @RateLimited(resource = "bff-order-list")
    public ApiResponse<List<BffOrderView>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "TICKET") String sceneType,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt
    ) {
        log.info("bff.order.list sceneType={} startAt={} endAt={}", sceneType, startAt, endAt);
        try {
            String normalizedSceneType = normalizeUpperDefault(sceneType, "TICKET");
            MemberOrderScope orderScope = currentMemberOrderScope(user);
            return ApiResponse.ok(BffOrderViews.orders(loadOrders(user.externalUserId(), orderScope, normalizedSceneType, startAt, endAt)));
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_LIST_FAILED", "订单列表查询失败");
        }
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询订单中心全量列表", description = "聚合 TICKET/MALL/HOTEL 三业态订单，返回分页列表和状态计数；不传 startAt/endAt 默认最近 1 年，最大跨度 1 年。")
    @RateLimited(resource = "bff-order-page")
    public ApiResponse<BffOrderPageResponse> page(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "ALL") String sceneType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer pageSize
    ) {
        log.info("bff.order.page sceneType={} status={} startAt={} endAt={} page={} current={} size={} pageSize={}",
                sceneType, status, startAt, endAt, page, current, size, pageSize);
        try {
            MemberOrderScope orderScope = currentMemberOrderScope(user);
            int normalizedPage = normalizePage(current == null ? page : current);
            int normalizedPageSize = normalizePageSize(pageSize == null ? size : pageSize);
            OrderListTimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
            String normalizedSceneType = normalizeUpperDefault(sceneType, "ALL");
            validateOrderScene(normalizedSceneType, sceneType);
            OrderPageResult<OrderView> result = requireOk(resolveOrderPage(
                    user.externalUserId(),
                    orderScope,
                    normalizedSceneType,
                    normalizeText(status),
                    formatOrderListTime(timeWindow.startAt()),
                    formatOrderListTime(timeWindow.endAt()),
                    normalizedPage,
                    normalizedPageSize
            ), "ORDER_PAGE_FAILED");
            List<BffOrderView> pageOrders = BffOrderViews.orders(result == null || result.list() == null ? List.of() : result.list());
            OrderAggregateCountsView counts = loadAggregateCounts(
                    user.externalUserId(),
                    orderScope,
                    normalizedSceneType,
                    formatOrderListTime(timeWindow.startAt()),
                    formatOrderListTime(timeWindow.endAt())
            );
            Set<String> reviewedMallItemKeys = loadReviewedMallItemKeys(user);
            counts = adjustPendingReviewAggregateCounts(
                    user,
                    orderScope,
                    normalizedSceneType,
                    timeWindow,
                    counts,
                    reviewedMallItemKeys
            );
            return ApiResponse.ok(new BffOrderPageResponse(
                    pageOrders,
                    List.of(),
                    result == null ? 0L : result.total(),
                    normalizedPage,
                    normalizedPage,
                    normalizedPageSize,
                    normalizedPageSize,
                    counts.statusCounts(),
                    counts.tabCounts(),
                    counts.sceneCounts(),
                    bffTabs(counts)
            ));
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_PAGE_FAILED", "订单分页查询失败");
        }
    }

    @GetMapping("/status-counts")
    @Operation(summary = "查询订单中心状态计数", description = "聚合 TICKET/MALL/HOTEL 三业态订单，返回状态、Tab 和业态计数；不传 startAt/endAt 默认最近 1 年，最大跨度 1 年。")
    @RateLimited(resource = "bff-order-status-counts")
    public ApiResponse<BffOrderStatusCountsResponse> statusCounts(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "ALL") String sceneType,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt
    ) {
        log.info("bff.order.status-counts sceneType={} startAt={} endAt={}", sceneType, startAt, endAt);
        try {
            MemberOrderScope orderScope = currentMemberOrderScope(user);
            OrderListTimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
            String normalizedSceneType = normalizeUpperDefault(sceneType, "ALL");
            validateOrderScene(normalizedSceneType, sceneType);
            OrderAggregateCountsView counts = loadAggregateCounts(
                    user.externalUserId(),
                    orderScope,
                    normalizedSceneType,
                    formatOrderListTime(timeWindow.startAt()),
                    formatOrderListTime(timeWindow.endAt())
            );
            Set<String> reviewedMallItemKeys = loadReviewedMallItemKeys(user);
            counts = adjustPendingReviewAggregateCounts(
                    user,
                    orderScope,
                    normalizedSceneType,
                    timeWindow,
                    counts,
                    reviewedMallItemKeys
            );
            return ApiResponse.ok(bffStatusCounts(counts));
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, "ORDER_STATUS_COUNTS_FAILED", "订单状态计数查询失败");
        }
    }

    private MemberOrderScope currentMemberOrderScope(AuthenticatedUser user) {
        if (user == null) {
            return MemberOrderScope.nonMember();
        }
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return MemberOrderScope.nonMember();
        }
        try {
            ApiResponse<CrmMemberProfileView> response = memberClient.findProfile(identity(user));
            if (response == null || !response.success() || response.data() == null) {
                return MemberOrderScope.nonMember();
            }
            CrmMemberProfileView profile = response.data();
            if (!StringUtils.hasText(profile.memberNo()) || !StringUtils.hasText(profile.phone())) {
                return MemberOrderScope.nonMember();
            }
            return new MemberOrderScope(firstText(profile.memberNo()), firstText(profile.phone()), firstText(profile.idCardNo()), true);
        } catch (RuntimeException exception) {
            log.warn("bff.order.member-scope.resolve-failed externalUserId={} message={}", user.externalUserId(), exception.getMessage());
            return MemberOrderScope.nonMember();
        }
    }

    private OrderSubmitRequest withResolvedMemberLevel(AuthenticatedUser user, OrderSubmitRequest request) {
        MemberCheckoutContext memberContext = currentMemberCheckoutContext(user);
        String memberLevel = memberContext.memberCheckout() ? memberContext.memberLevel() : "";
        List<String> selectedCouponNos = memberContext.memberCheckout()
                ? safeStringList(request.selectedCouponNos())
                : List.of();
        Map<String, String> context = checkoutContext(request.context(), memberContext);
        if (memberLevel.equals(firstText(request.memberLevel()))
                && selectedCouponNos.equals(safeStringList(request.selectedCouponNos()))
                && context.equals(request.context() == null ? Map.of() : request.context())) {
            return request;
        }
        return new OrderSubmitRequest(
                request.sceneType(),
                memberLevel,
                request.channel(),
                request.paymentChannel(),
                request.items(),
                request.freightAmountCent(),
                selectedCouponNos,
                context,
                request.contactName(),
                request.contactPhone(),
                request.remark(),
                request.createPayment()
        );
    }

    private OrderUnifiedRequest withResolvedMemberLevel(AuthenticatedUser user, OrderUnifiedRequest request) {
        MemberCheckoutContext memberContext = currentMemberCheckoutContext(user);
        String memberLevel = memberContext.memberCheckout() ? memberContext.memberLevel() : "";
        List<String> selectedCouponNos = memberContext.memberCheckout()
                ? safeStringList(request.selectedCouponNos())
                : List.of();
        Map<String, String> context = checkoutContext(request.context(), memberContext);
        if (memberLevel.equals(firstText(request.memberLevel()))
                && selectedCouponNos.equals(safeStringList(request.selectedCouponNos()))
                && context.equals(request.context() == null ? Map.of() : request.context())) {
            return request;
        }
        return new OrderUnifiedRequest(
                request.sceneType(),
                memberLevel,
                request.channel(),
                request.paymentChannel(),
                request.items(),
                request.freightAmountCent(),
                selectedCouponNos,
                context,
                request.contactName(),
                request.contactPhone(),
                request.remark()
        );
    }

    private MemberCheckoutContext currentMemberCheckoutContext(AuthenticatedUser user) {
        if (user == null) {
            return MemberCheckoutContext.noMember("NO_AUTHENTICATED_USER");
        }
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return MemberCheckoutContext.noMember("MEMBER_LOGGED_OUT");
        }
        try {
            ApiResponse<CrmMemberProfileView> response = memberClient.findProfile(identity(user));
            if (response == null || !response.success() || response.data() == null) {
                return MemberCheckoutContext.noMember("NO_MEMBER_PROFILE");
            }
            CrmMemberProfileView profile = response.data();
            if (!StringUtils.hasText(profile.memberNo()) || !StringUtils.hasText(profile.phone())) {
                return MemberCheckoutContext.noMember("NO_BOUND_MEMBER_PHONE");
            }
            return new MemberCheckoutContext(
                    true,
                    firstText(profile.levelCode()),
                    "MEMBER_AUTHORIZED",
                    firstText(profile.memberNo()),
                    firstText(profile.phone())
            );
        } catch (RuntimeException exception) {
            log.warn("bff.order.member-level.resolve-failed externalUserId={}", user.externalUserId(), exception);
            return MemberCheckoutContext.noMember("MEMBER_PROFILE_UNAVAILABLE");
        }
    }

    private Map<String, String> checkoutContext(Map<String, String> context, MemberCheckoutContext memberContext) {
        LinkedHashMap<String, String> payload = new LinkedHashMap<>(context == null ? Map.of() : context);
        payload.put("memberCheckout", String.valueOf(memberContext.memberCheckout()));
        payload.put("memberIdentitySource", memberContext.source());
        if (memberContext.memberCheckout()) {
            payload.put("memberNo", memberContext.memberNo());
            payload.put("memberPhone", memberContext.memberPhone());
        } else {
            payload.remove("memberNo");
            payload.remove("memberPhone");
        }
        return payload;
    }

    private List<String> safeStringList(List<String> values) {
        return values == null ? List.of() : values;
    }

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(user.platform().name(), user.appId(), user.externalUserId());
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "内部服务调用失败" : response.message());
        }
        return response.data();
    }

    private OrderOperationResponse submitRefundApplication(
            AuthenticatedUser user,
            String orderNo,
            OrderRefundRequest request,
            String source
    ) {
        OrderRefundRequest resolvedRequest = request == null
                ? new OrderRefundRequest(null, null, null)
                : request;
        return requireOk(
                orderClient.createRefundApplication(orderNo, user.externalUserId(), source, resolvedRequest),
                "ORDER_REFUND_APPLICATION_FAILED"
        );
    }

    private <T> ApiResponse<T> orderResponse(
            Supplier<ApiResponse<T>> supplier,
            String fallbackCode,
            String fallbackMessage
    ) {
        try {
            return supplier.get();
        } catch (RuntimeException exception) {
            return upstreamFailure(exception, fallbackCode, fallbackMessage);
        }
    }

    /**
     * Feign 开启 circuitbreaker 后，下游 4xx 常被包成 NoFallbackAvailableException；
     * 需解包后才能把 order 业务码/中文提示透传给小程序。
     */
    private FeignException findFeignException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof FeignException feignException) {
                return feignException;
            }
            current = current.getCause();
        }
        return null;
    }

    private <T> ApiResponse<T> upstreamFailure(Throwable exception, String fallbackCode, String fallbackMessage) {
        FeignException feignException = findFeignException(exception);
        if (feignException == null) {
            if (exception instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException(exception);
        }
        String body = feignException.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(asString(response.get("code")), fallbackCode);
            String message = firstText(asString(response.get("message")), fallbackMessage);
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private ApiResponse<BffOrderView> mapOrderResponse(ApiResponse<OrderView> response, String userId) {
        if (response == null) {
            return ApiResponse.failure("ORDER_DETAIL_UNAVAILABLE", "订单服务暂不可用");
        }
        PromotionOrderCouponFactsView couponFacts = loadOrderCouponFacts(userId, response.data());
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffOrderViews.order(response.data(), couponFacts)
        );
    }

    private ApiResponse<OrderView> refreshZhiyoubaoTicketOrder(
            String orderNo,
            ApiResponse<OrderView> response,
            Supplier<ApiResponse<OrderView>> reload
    ) {
        OrderView order = response == null || !response.success() ? null : response.data();
        if (order == null || !shouldSyncZhiyoubaoStatus(
                order.sceneType(),
                order.orderStatus(),
                ""
        )) {
            return response;
        }
        // 详情首屏不阻塞智游宝：先返回库内数据，后台异步同步，由 status-snapshot 轮询带出最新态。
        triggerZhiyoubaoStatusSyncAsync(orderNo);
        return response;
    }

    private ApiResponse<OrderStatusSnapshotView> refreshZhiyoubaoTicketSnapshot(
            String orderNo,
            ApiResponse<OrderStatusSnapshotView> response,
            Supplier<ApiResponse<OrderStatusSnapshotView>> reload
    ) {
        OrderStatusSnapshotView snapshot = response == null || !response.success() ? null : response.data();
        if (snapshot == null || !shouldSyncZhiyoubaoStatus(
                snapshot.sceneType(),
                snapshot.orderStatus(),
                snapshot.refundStatus()
        )) {
            return response;
        }
        return syncZhiyoubaoStatusAndReload(orderNo, response, reload);
    }

    private void triggerZhiyoubaoStatusSyncAsync(String orderNo) {
        if (!acquireZhiyoubaoSyncSlot(orderNo)) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                ApiResponse<Map<String, Object>> syncResponse = orderClient.syncZhiyoubaoStatus(orderNo);
                if (syncResponse == null || !syncResponse.success()) {
                    log.warn("bff.order.zhiyoubao.status-sync.async-failed orderNo={} code={} message={}",
                            orderNo,
                            syncResponse == null ? null : syncResponse.code(),
                            syncResponse == null ? null : syncResponse.message());
                }
            } catch (RuntimeException exception) {
                log.warn("bff.order.zhiyoubao.status-sync.async-unavailable orderNo={} type={} message={}",
                        orderNo, exception.getClass().getSimpleName(), exception.getMessage());
            }
        });
    }

    private <T> ApiResponse<T> syncZhiyoubaoStatusAndReload(
            String orderNo,
            ApiResponse<T> original,
            Supplier<ApiResponse<T>> reload
    ) {
        if (!acquireZhiyoubaoSyncSlot(orderNo)) {
            return original;
        }
        try {
            ApiResponse<Map<String, Object>> syncResponse = orderClient.syncZhiyoubaoStatus(orderNo);
            if (syncResponse == null || !syncResponse.success()) {
                log.warn("bff.order.zhiyoubao.status-sync.failed orderNo={} code={} message={}",
                        orderNo,
                        syncResponse == null ? null : syncResponse.code(),
                        syncResponse == null ? null : syncResponse.message());
                return original;
            }
            ApiResponse<T> refreshed = reload.get();
            return refreshed == null ? original : refreshed;
        } catch (FeignException exception) {
            log.warn("bff.order.zhiyoubao.status-sync.unavailable orderNo={} status={}",
                    orderNo, exception.status());
            return original;
        }
    }

    private boolean acquireZhiyoubaoSyncSlot(String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            return false;
        }
        long now = System.currentTimeMillis();
        Long previous = zhiyoubaoSyncAttemptAt.put(orderNo, now);
        return previous == null || now - previous >= ZHIYOUBAO_SYNC_MIN_INTERVAL_MS;
    }

    private boolean shouldSyncZhiyoubaoStatus(String sceneType, String orderStatus, String refundStatus) {
        if (!"TICKET".equalsIgnoreCase(firstText(sceneType))) {
            return false;
        }
        String normalizedOrderStatus = firstText(orderStatus).toUpperCase(java.util.Locale.ROOT);
        String normalizedRefundStatus = firstText(refundStatus).toUpperCase(java.util.Locale.ROOT);
        return Set.of("PAID", "FULFILLING", "WAIT_USE", "PART_USED").contains(normalizedOrderStatus)
                && !Set.of("REQUESTED", "PROCESSING", "PART_REFUNDED", "REFUNDED").contains(normalizedRefundStatus);
    }

    private PromotionOrderCouponFactsView loadOrderCouponFacts(String userId, OrderView order) {
        if (order == null || !StringUtils.hasText(userId) || !StringUtils.hasText(order.orderNo())) {
            return null;
        }
        try {
            ApiResponse<PromotionOrderCouponFactsView> response = promotionClient.orderCouponFacts(
                    userId,
                    order.orderNo(),
                    order.promotionSnapshotNo()
            );
            if (response == null || !response.success()) {
                log.warn("bff.order.detail.coupon-facts-missing orderNo={} code={} message={}",
                        order.orderNo(),
                        response == null ? null : response.code(),
                        response == null ? null : response.message());
                return null;
            }
            return response.data();
        } catch (FeignException | NoFallbackAvailableException exception) {
            log.warn("bff.order.detail.coupon-facts-unavailable orderNo={} type={} message={}",
                    order.orderNo(), exception.getClass().getSimpleName(), exception.getMessage());
            return null;
        }
    }

    private List<OrderView> loadOrders(String userId, MemberOrderScope orderScope, String sceneType, String startAt, String endAt) {
        OrderListTimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
        List<OrderView> orders = new ArrayList<>();
        for (String normalizedSceneType : orderScenes(sceneType)) {
            int page = 1;
            boolean hasMore;
            do {
                ApiResponse<OrderPageResult<OrderView>> response = resolveOrderList(
                        userId,
                        orderScope,
                        normalizedSceneType,
                        formatOrderListTime(timeWindow.startAt()),
                        formatOrderListTime(timeWindow.endAt()),
                        page,
                        100
                );
                if (response == null) {
                    throw new BizException("ORDER_LIST_UNAVAILABLE", "订单服务暂不可用");
                }
                if (!response.success()) {
                    throw new BizException(
                            firstText(response.code(), "ORDER_LIST_FAILED"),
                            firstText(response.message(), "订单列表查询失败")
                    );
                }
                OrderPageResult<OrderView> result = response.data();
                if (result != null && result.list() != null) {
                    orders.addAll(result.list());
                }
                hasMore = result != null && result.hasMore();
                page++;
            } while (hasMore);
        }
        return orders.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator
                        .comparing(OrderView::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(OrderView::orderNo, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private ApiResponse<OrderPageResult<OrderView>> resolveOrderList(
            String userId,
            MemberOrderScope orderScope,
            String sceneType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        MemberOrderScope resolvedScope = orderScope == null ? MemberOrderScope.nonMember() : orderScope;
        return orderClient.listForScope(
                userId,
                resolvedScope.memberNo(),
                resolvedScope.memberPhone(),
                resolvedScope.idCardNo(),
                resolvedScope.includeNonMemberOrders(),
                sceneType,
                startAt,
                endAt,
                page,
                size
        );
    }

    private ApiResponse<OrderPageResult<OrderView>> resolveOrderPage(
            String userId,
            MemberOrderScope orderScope,
            String sceneType,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        MemberOrderScope resolvedScope = orderScope == null ? MemberOrderScope.nonMember() : orderScope;
        return orderClient.listForScope(
                userId,
                resolvedScope.memberNo(),
                resolvedScope.memberPhone(),
                resolvedScope.idCardNo(),
                resolvedScope.includeNonMemberOrders(),
                sceneType,
                status,
                startAt,
                endAt,
                page,
                size
        );
    }

    private OrderAggregateCountsView loadAggregateCounts(
            String userId,
            MemberOrderScope orderScope,
            String sceneType,
            String startAt,
            String endAt
    ) {
        MemberOrderScope resolvedScope = orderScope == null ? MemberOrderScope.nonMember() : orderScope;
        return requireOk(orderClient.aggregateCountsForScope(
                userId,
                resolvedScope.memberNo(),
                resolvedScope.memberPhone(),
                resolvedScope.idCardNo(),
                resolvedScope.includeNonMemberOrders(),
                sceneType,
                startAt,
                endAt
        ), "ORDER_STATUS_COUNTS_FAILED");
    }

    private Map<String, Object> prepayRequest(OrderView order, AuthenticatedUser user, String paymentChannel, String appId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderNo", order.orderNo());
        payload.put("sceneType", order.sceneType());
        payload.put("channel", paymentChannel);
        payload.put("amountCent", order.payableAmountCent());
        payload.put("subject", paymentSubject(order, paymentChannel));
        payload.put("description", "Hello Kitty Park 小程序订单");
        if ("WECHAT".equalsIgnoreCase(paymentChannel)) {
            payload.put("attach", paymentAttach(order));
        }
        if ("WECHAT".equalsIgnoreCase(paymentChannel) && "TICKET".equalsIgnoreCase(order.sceneType())) {
            List<Map<String, Object>> goodsDetails = wechatTicketGoodsDetails(order);
            if (!goodsDetails.isEmpty()) {
                payload.put("goodsDetails", goodsDetails);
            }
        }
        payload.put("appId", appId);
        payload.put("userUuid", user.externalUserId());
        payload.put("channelOpenId", user.externalUserId());
        payload.put("payerId", user.externalUserId());
        return payload;
    }

    private String paymentSubject(OrderView order, String paymentChannel) {
        String orderSubject = order.sceneType() + "订单 " + order.orderNo();
        if (!"WECHAT".equalsIgnoreCase(paymentChannel) || !"TICKET".equalsIgnoreCase(order.sceneType())) {
            return orderSubject;
        }

        String productDetails = order.items() == null ? "" : order.items().stream()
                .filter(Objects::nonNull)
                .filter(item -> StringUtils.hasText(item.itemName()))
                .map(this::wechatTicketItemDescription)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining("、"));
        if (!StringUtils.hasText(productDetails)) {
            return orderSubject;
        }
        return truncateWechatDescription(productDetails);
    }

    private String paymentAttach(OrderView order) {
        String orderData = "orderNo=" + order.orderNo();
        String goods = order.items() == null ? "" : order.items().stream()
                .filter(Objects::nonNull)
                .filter(item -> StringUtils.hasText(item.itemName()))
                .map(item -> collapseRepeatedSegments(item.itemName().trim())
                        + (item.quantity() > 1 ? "×" + item.quantity() : ""))
                .collect(Collectors.joining("、"));
        if (StringUtils.hasText(goods)) {
            orderData += ";goods=" + goods;
        }
        return truncateWechatAttach(orderData);
    }

    private String wechatTicketItemDescription(OrderItemView item) {
        String itemName = item.itemName().trim();
        String parkSuffix = WECHAT_TICKET_PARK_SUFFIX;
        if (itemName.contains("安吉Hello Kitty乐园") && !itemName.endsWith(WECHAT_TICKET_PARK_SUFFIX)) {
            parkSuffix = "";
        }
        String quantity = item.quantity() > 1 ? "×" + item.quantity() : "";

        if (itemName.endsWith(WECHAT_TICKET_PARK_SUFFIX)) {
            itemName = itemName.substring(0, itemName.length() - WECHAT_TICKET_PARK_SUFFIX.length());
        }
        return itemName + quantity + parkSuffix;
    }

    private String truncateWechatDescription(String description) {
        return truncateWithEllipsis(description, WECHAT_DESCRIPTION_MAX_CODE_POINTS);
    }

    private List<Map<String, Object>> wechatTicketGoodsDetails(OrderView order) {
        if (order.items() == null || order.items().isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> goodsDetails = new ArrayList<>();
        for (OrderItemView item : order.items()) {
            if (item == null || !StringUtils.hasText(item.itemName()) || item.quantity() < 1 || item.unitPriceCent() < 0) {
                continue;
            }
            Map<String, Object> goodsDetail = new LinkedHashMap<>();
            goodsDetail.put("merchantGoodsId", wechatMerchantGoodsId(item, goodsDetails.size() + 1));
            goodsDetail.put("goodsName", truncateWithEllipsis(item.itemName().trim(), 256));
            goodsDetail.put("quantity", item.quantity());
            goodsDetail.put("unitPriceCent", item.unitPriceCent());
            goodsDetails.add(goodsDetail);
        }
        return List.copyOf(goodsDetails);
    }

    private String wechatMerchantGoodsId(OrderItemView item, int sequence) {
        String source = StringUtils.hasText(item.itemId()) ? item.itemId() : item.lineNo();
        String normalized = source == null ? "" : source.trim().replaceAll("[^A-Za-z0-9_-]", "_");
        if (!StringUtils.hasText(normalized)) {
            normalized = "HKP-GOODS-" + sequence;
        }
        return normalized.length() <= 32 ? normalized : normalized.substring(0, 32);
    }

    private String truncateWithEllipsis(String value, int maxCodePoints) {
        int codePointCount = value.codePointCount(0, value.length());
        if (codePointCount <= maxCodePoints) {
            return value;
        }
        int endIndex = value.offsetByCodePoints(0, maxCodePoints - 1);
        return value.substring(0, endIndex) + "…";
    }

    private String truncateWechatAttach(String value) {
        if (value.getBytes(StandardCharsets.UTF_8).length <= WECHAT_ATTACH_MAX_BYTES) {
            return value;
        }
        int budget = WECHAT_ATTACH_MAX_BYTES - WECHAT_ATTACH_ELLIPSIS_BYTES;
        int endIndex = 0;
        int usedBytes = 0;
        while (endIndex < value.length()) {
            int codePoint = value.codePointAt(endIndex);
            int charCount = Character.charCount(codePoint);
            int nextBytes = value.substring(endIndex, endIndex + charCount).getBytes(StandardCharsets.UTF_8).length;
            if (usedBytes + nextBytes > budget) {
                break;
            }
            usedBytes += nextBytes;
            endIndex += charCount;
        }
        return value.substring(0, endIndex) + "…";
    }

    /**
     * 去掉末尾重复片段。酒店房型标题和价格方案标题相同时，商品名会被拼成两遍。
     */
    private String collapseRepeatedSegments(String value) {
        String trimmed = value.trim().replaceAll("\\s+", " ");
        String[] parts = trimmed.split(" ");
        int end = parts.length;
        boolean changed = true;
        while (changed && end >= 2) {
            changed = false;
            for (int size = 1; size * 2 <= end; size++) {
                boolean repeated = true;
                for (int index = 0; index < size; index++) {
                    if (!parts[end - size + index].equals(parts[end - 2 * size + index])) {
                        repeated = false;
                        break;
                    }
                }
                if (repeated) {
                    end -= size;
                    changed = true;
                    break;
                }
            }
        }
        if (end == parts.length) {
            return trimmed;
        }
        return String.join(" ", Arrays.copyOf(parts, end));
    }

    private OrderListTimeWindow orderListTimeWindow(String startAt, String endAt) {
        OffsetDateTime start = parseOrderListTime(startAt, "ORDER_TIME_RANGE_INVALID", "开始时间格式不合法");
        OffsetDateTime end = parseOrderListTime(endAt, "ORDER_TIME_RANGE_INVALID", "结束时间格式不合法");
        OffsetDateTime endExclusive = end == null ? null : end.plusMinutes(1);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE).withSecond(0).withNano(0);

        if (start == null && endExclusive == null) {
            end = now;
            endExclusive = now.plusMinutes(1);
            start = now.minusYears(1);
        } else if (start == null) {
            start = end.minusYears(1);
        } else if (endExclusive == null) {
            end = start.plusYears(1);
            endExclusive = end.plusMinutes(1);
        }
        if (start == null || end == null || endExclusive == null || !start.isBefore(endExclusive)) {
            throw new BizException("ORDER_TIME_RANGE_INVALID", "开始时间不能晚于结束时间");
        }
        if (endExclusive.isAfter(start.plusYears(1).plusMinutes(1))) {
            throw new BizException("ORDER_TIME_RANGE_TOO_LARGE", "订单列表查询时间跨度不能超过 1 年");
        }
        return new OrderListTimeWindow(start, end);
    }

    private OffsetDateTime parseOrderListTime(String value, String code, String message) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        try {
            return java.time.LocalDateTime.parse(normalized, ORDER_LIST_TIME_FORMATTER)
                    .atZone(DEFAULT_ZONE)
                    .toOffsetDateTime();
        } catch (java.time.format.DateTimeParseException exception) {
            try {
                return OffsetDateTime.parse(normalized);
            } catch (java.time.format.DateTimeParseException ignored) {
                throw new BizException(code, message);
            }
        }
    }

    private String formatOrderListTime(OffsetDateTime value) {
        return value == null ? null : value.atZoneSameInstant(DEFAULT_ZONE).format(ORDER_LIST_TIME_FORMATTER);
    }

    private List<String> orderScenes(String sceneType) {
        String normalizedSceneType = normalizeUpperDefault(sceneType, "ALL");
        if ("ALL".equals(normalizedSceneType)) {
            return ORDER_SCENES;
        }
        if (ORDER_SCENES.contains(normalizedSceneType)) {
            return List.of(normalizedSceneType);
        }
        throw new BizException("ORDER_SCENE_NOT_SUPPORTED", "暂不支持的订单场景：" + sceneType);
    }

    private void validateOrderScene(String normalizedSceneType, String originalSceneType) {
        if (!"ALL".equals(normalizedSceneType) && !ORDER_SCENES.contains(normalizedSceneType)) {
            throw new BizException("ORDER_SCENE_NOT_SUPPORTED", "暂不支持的订单场景：" + originalSceneType);
        }
    }

    private boolean matchesOrderStatus(BffOrderView order, String status, Set<String> reviewedMallItemKeys) {
        if (!StringUtils.hasText(status) || "ALL".equalsIgnoreCase(status)) {
            return true;
        }
        String normalizedStatus = status.trim();
        String tabKey = orderTabKey(order, reviewedMallItemKeys);
        if (tabKey.equalsIgnoreCase(normalizedStatus)) {
            return true;
        }
        return normalizeUpperDefault(order.orderStatus(), "").equals(normalizedStatus.toUpperCase());
    }

    private Map<String, Long> statusCounts(List<BffOrderView> orders) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (BffOrderView order : orders) {
            String status = normalizeUpperDefault(order.orderStatus(), "UNKNOWN");
            counts.put(status, counts.getOrDefault(status, 0L) + 1);
        }
        return counts;
    }

    private Map<String, Long> tabCounts(List<BffOrderView> orders, Set<String> reviewedMallItemKeys) {
        Map<String, Long> counts = defaultTabCounts();
        counts.put("all", (long) orders.size());
        for (BffOrderView order : orders) {
            String tabKey = orderTabKey(order, reviewedMallItemKeys);
            if (!"all".equals(tabKey)) {
                counts.put(tabKey, counts.getOrDefault(tabKey, 0L) + 1);
            }
        }
        return counts;
    }

    private Map<String, Long> sceneCounts(List<BffOrderView> orders) {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", (long) orders.size());
        for (String scene : ORDER_SCENES) {
            counts.put(scene, 0L);
        }
        for (BffOrderView order : orders) {
            String sceneType = normalizeUpperDefault(order.sceneType(), "UNKNOWN");
            counts.put(sceneType, counts.getOrDefault(sceneType, 0L) + 1);
        }
        return counts;
    }

    private List<BffOrderTabCount> tabs(List<BffOrderView> orders, Set<String> reviewedMallItemKeys) {
        Map<String, Long> counts = tabCounts(orders, reviewedMallItemKeys);
        return ORDER_TAB_KEYS.stream()
                .map(key -> new BffOrderTabCount(key, ORDER_TAB_TEXTS.get(key), counts.getOrDefault(key, 0L)))
                .toList();
    }

    private List<BffOrderTabCount> bffTabs(OrderAggregateCountsView counts) {
        if (counts == null || counts.tabs() == null) {
            return ORDER_TAB_KEYS.stream()
                    .map(key -> new BffOrderTabCount(key, ORDER_TAB_TEXTS.get(key), 0L))
                    .toList();
        }
        Map<String, Long> countByKey = new LinkedHashMap<>();
        for (OrderTabCountView tab : counts.tabs()) {
            if (tab != null && StringUtils.hasText(tab.key())) {
                countByKey.put(tab.key(), tab.count());
            }
        }
        return ORDER_TAB_KEYS.stream()
                .map(key -> new BffOrderTabCount(key, ORDER_TAB_TEXTS.get(key), countByKey.getOrDefault(key, 0L)))
                .toList();
    }

    private BffOrderStatusCountsResponse bffStatusCounts(OrderAggregateCountsView counts) {
        if (counts == null) {
            return new BffOrderStatusCountsResponse(
                    0L,
                    Map.of(),
                    defaultTabCounts(),
                    defaultSceneCounts(),
                    bffTabs(null)
            );
        }
        return new BffOrderStatusCountsResponse(
                counts.total(),
                counts.statusCounts() == null ? Map.of() : counts.statusCounts(),
                counts.tabCounts() == null ? defaultTabCounts() : counts.tabCounts(),
                counts.sceneCounts() == null ? defaultSceneCounts() : counts.sceneCounts(),
                bffTabs(counts)
        );
    }

    private Map<String, Long> defaultTabCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String key : ORDER_TAB_KEYS) {
            counts.put(key, 0L);
        }
        return counts;
    }

    private Map<String, Long> defaultSceneCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", 0L);
        for (String scene : ORDER_SCENES) {
            counts.put(scene, 0L);
        }
        return counts;
    }

    private String orderTabKey(BffOrderView order, Set<String> reviewedMallItemKeys) {
        String normalizedStatus = normalizeUpperDefault(order.orderStatus(), "");
        if (PENDING_PAY_STATUSES.contains(normalizedStatus)) {
            return "pendingPay";
        }
        if (AFTERSALE_STATUSES.contains(normalizedStatus)) {
            return "aftersale";
        }
        if (REVIEW_STATUSES.contains(normalizedStatus)) {
            return hasPendingMallReview(order, reviewedMallItemKeys) ? "pendingReview" : "all";
        }
        if (PENDING_RECEIVE_STATUSES.contains(normalizedStatus)) {
            return "pendingReceive";
        }
        return "all";
    }

    private Set<String> reviewedMallItemKeys(AuthenticatedUser user, List<BffOrderView> orders) {
        if (orders == null || orders.stream().noneMatch(this::mallReviewCandidate)) {
            return Set.of();
        }
        return loadReviewedMallItemKeys(user);
    }

    private Set<String> loadReviewedMallItemKeys(AuthenticatedUser user) {
        String memberNo = currentMemberNo(user);
        if (!StringUtils.hasText(memberNo)) {
            return Set.of();
        }
        try {
            ApiResponse<PageResult<Map<String, Object>>> response = orderClient.miniProgramOrderReviews(
                    memberNo,
                    null,
                    null,
                    "mall",
                    null,
                    1,
                    REVIEW_LOOKUP_SIZE
            );
            if (response == null || !response.success() || response.data() == null || response.data().list() == null) {
                log.warn("bff.order.review.lookup-missing memberNo={} code={} message={}",
                        memberNo,
                        response == null ? null : response.code(),
                        response == null ? null : response.message());
                return Set.of();
            }
            Set<String> reviewedKeys = new HashSet<>();
            for (Map<String, Object> row : response.data().list()) {
                if (row == null) {
                    continue;
                }
                String orderNo = firstText(asString(row.get("orderNo")));
                String itemId = firstText(asString(row.get("itemId")));
                if (StringUtils.hasText(orderNo) && StringUtils.hasText(itemId)) {
                    reviewedKeys.add(mallReviewItemKey(orderNo, itemId));
                }
            }
            return reviewedKeys;
        } catch (RuntimeException exception) {
            log.warn("bff.order.review.lookup-degraded memberNo={} message={}", memberNo, exception.getMessage());
            return Set.of();
        }
    }

    private OrderAggregateCountsView adjustPendingReviewAggregateCounts(
            AuthenticatedUser user,
            MemberOrderScope orderScope,
            String sceneType,
            OrderListTimeWindow timeWindow,
            OrderAggregateCountsView counts,
            Set<String> reviewedMallItemKeys
    ) {
        if (counts == null || counts.tabCounts() == null) {
            return counts;
        }
        long pendingReview = counts.tabCounts().getOrDefault("pendingReview", 0L);
        if (pendingReview <= 0) {
            return counts;
        }
        long correctedPendingReview = countPendingMallReviewOrders(
                user,
                orderScope,
                sceneType,
                timeWindow,
                reviewedMallItemKeys
        );
        if (correctedPendingReview == pendingReview) {
            return counts;
        }
        Map<String, Long> tabCounts = new LinkedHashMap<>(counts.tabCounts());
        tabCounts.put("pendingReview", correctedPendingReview);
        List<OrderTabCountView> tabs = ORDER_TAB_KEYS.stream()
                .map(key -> new OrderTabCountView(key, ORDER_TAB_TEXTS.get(key), tabCounts.getOrDefault(key, 0L)))
                .toList();
        return new OrderAggregateCountsView(
                counts.total(),
                counts.statusCounts(),
                tabCounts,
                counts.sceneCounts(),
                tabs
        );
    }

    private long countPendingMallReviewOrders(
            AuthenticatedUser user,
            MemberOrderScope orderScope,
            String sceneType,
            OrderListTimeWindow timeWindow,
            Set<String> reviewedMallItemKeys
    ) {
        long total = 0L;
        int page = 1;
        int pageSize = 200;
        String startAt = formatOrderListTime(timeWindow.startAt());
        String endAt = formatOrderListTime(timeWindow.endAt());
        while (page <= 50) {
            ApiResponse<OrderPageResult<OrderView>> response = resolveOrderPage(
                    user.externalUserId(),
                    orderScope,
                    sceneType,
                    "pendingReview",
                    startAt,
                    endAt,
                    page,
                    pageSize
            );
            OrderPageResult<OrderView> result = response == null || !response.success() ? null : response.data();
            List<BffOrderView> orders = BffOrderViews.orders(result == null || result.list() == null ? List.of() : result.list());
            if (orders.isEmpty()) {
                break;
            }
            total += orders.stream().filter(order -> hasPendingMallReview(order, reviewedMallItemKeys)).count();
            if (orders.size() < pageSize) {
                break;
            }
            if (result != null && result.total() > 0 && total >= result.total()) {
                break;
            }
            page++;
        }
        return total;
    }

    private String currentMemberNo(AuthenticatedUser user) {
        if (user == null) {
            return "";
        }
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return "";
        }
        try {
            ApiResponse<CrmMemberProfileView> response = memberClient.findProfile(identity(user));
            if (response == null || !response.success() || response.data() == null) {
                return "";
            }
            return firstText(response.data().memberNo());
        } catch (RuntimeException exception) {
            log.warn("bff.order.member-no.resolve-failed externalUserId={} message={}", user.externalUserId(), exception.getMessage());
            return "";
        }
    }

    private boolean mallReviewCandidate(BffOrderView order) {
        return order != null
                && "MALL".equals(normalizeUpperDefault(order.sceneType(), ""))
                && REVIEW_STATUSES.contains(normalizeUpperDefault(order.orderStatus(), ""));
    }

    private boolean hasPendingMallReview(BffOrderView order, Set<String> reviewedMallItemKeys) {
        if (!mallReviewCandidate(order)) {
            return false;
        }
        if (order.items() == null || order.items().isEmpty()) {
            return true;
        }
        List<String> itemIds = order.items().stream()
                .filter(Objects::nonNull)
                .map(item -> firstText(item.itemId(), item.lineNo()))
                .filter(StringUtils::hasText)
                .toList();
        if (itemIds.isEmpty()) {
            return true;
        }
        Set<String> reviewedKeys = reviewedMallItemKeys == null ? Set.of() : reviewedMallItemKeys;
        return itemIds.stream().noneMatch(itemId -> reviewedKeys.contains(mallReviewItemKey(order.orderNo(), itemId)));
    }

    private String mallReviewItemKey(String orderNo, String itemId) {
        return firstText(orderNo) + "#" + firstText(itemId);
    }

    private int normalizePage(int value) {
        return Math.max(value, 1);
    }

    private int normalizePageSize(Integer value) {
        if (value == null) {
            return 20;
        }
        return Math.min(Math.max(value, 1), 200);
    }

    private long number(Map<String, Object> data, String key) {
        Object value = data.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        throw new BizException("ORDER_PROMOTION_RESPONSE_INVALID", "促销响应缺少字段：" + key);
    }

    private String text(Map<String, Object> data, String key) {
        Object value = data.get(key);
        if (value != null && StringUtils.hasText(String.valueOf(value))) {
            return String.valueOf(value);
        }
        throw new BizException("ORDER_PROMOTION_RESPONSE_INVALID", "促销响应缺少字段：" + key);
    }

    private String normalizeUpperDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : defaultValue;
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeTextDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private record MemberOrderScope(String memberNo, String memberPhone, String idCardNo, boolean includeNonMemberOrders) {

        private static MemberOrderScope nonMember() {
            return new MemberOrderScope("", "", "", true);
        }
    }

    private record MemberCheckoutContext(boolean memberCheckout, String memberLevel, String source, String memberNo, String memberPhone) {

        private static MemberCheckoutContext noMember(String source) {
            return new MemberCheckoutContext(false, "", source, "", "");
        }
    }

    public record BffOrderSubmitResponse(
            BffOrderView order,
            Map<String, Object> promotionQuote,
            Map<String, Object> promotionLock,
            Map<String, Object> prepay
    ) {
    }

    public record BffOrderCreateResponse(
            BffOrderView order,
            OrderConfirmResponse confirmation,
            Map<String, Object> promotionLock
    ) {
    }

    public record BffOrderPaymentResponse(
            BffOrderView order,
            Map<String, Object> prepay
    ) {
    }

    public record BffOrderPageResponse(
            List<BffOrderView> list,
            List<BffOrderView> items,
            long total,
            int page,
            int current,
            int size,
            int pageSize,
            Map<String, Long> statusCounts,
            Map<String, Long> tabCounts,
            Map<String, Long> sceneCounts,
            List<BffOrderTabCount> tabs
    ) {
    }

    public record BffOrderStatusCountsResponse(
            long total,
            Map<String, Long> statusCounts,
            Map<String, Long> tabCounts,
            Map<String, Long> sceneCounts,
            List<BffOrderTabCount> tabs
    ) {
    }

    public record BffOrderTabCount(
            String key,
            String text,
            long count
    ) {
    }

    private record OrderListTimeWindow(OffsetDateTime startAt, OffsetDateTime endAt) {
    }
}
