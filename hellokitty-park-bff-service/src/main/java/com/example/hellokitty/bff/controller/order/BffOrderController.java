package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.order.BffOrderView;
import com.example.hellokitty.bff.order.BffOrderViews;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderCancelRequest;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderCreateResult;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPaymentRequest;
import com.example.hellokitty.common.order.OrderPaymentStartedRequest;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderSubmitRequest;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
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

    private final OrderClient orderClient;

    private final PromotionClient promotionClient;

    private final PayClient payClient;

    private final ObjectMapper objectMapper;

    public BffOrderController(
            OrderClient orderClient,
            PromotionClient promotionClient,
            PayClient payClient,
            ObjectMapper objectMapper
    ) {
        this.orderClient = orderClient;
        this.promotionClient = promotionClient;
        this.payClient = payClient;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/submit")
    @Operation(summary = "提交订单", description = "BFF 编排促销试算、优惠锁定、订单落库和预支付创建。")
    @RateLimited(resource = "bff-order-submit")
    public ApiResponse<BffOrderSubmitResponse> submit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody OrderSubmitRequest request
    ) {
        log.info("bff.order.submit sceneType={} paymentChannel={} itemCount={} createPayment={}",
                request.sceneType(), request.paymentChannel(), request.items().size(), request.createPayment());
        String orderNo = nextOrderNo();
        String userId = user.externalUserId();
        String sceneType = normalizeDefault(request.sceneType(), "TICKET");
        String channel = normalizeDefault(request.channel(), user.platform().name());
        String paymentChannel = normalizeDefault(request.paymentChannel(), "WECHAT");

        Map<String, Object> quote = callPromotionQuote(userId, sceneType, channel, request);
        String quoteSnapshotNo = text(quote, "quoteSnapshotNo");

        Map<String, Object> lock = callPromotionLock(userId, quoteSnapshotNo, orderNo);
        String promotionSnapshotNo = text(lock, "promotionSnapshotNo");

        OrderCreateRequest createRequest = new OrderCreateRequest(
                orderNo,
                userId,
                user.platform().name(),
                user.appId(),
                user.externalUserId(),
                sceneType,
                request.memberLevel(),
                channel,
                paymentChannel,
                request.items(),
                number(quote, "originalAmountCent"),
                number(quote, "freightAmountCent"),
                number(quote, "discountAmountCent"),
                number(quote, "freightDiscountCent"),
                number(quote, "payableAmountCent"),
                quoteSnapshotNo,
                promotionSnapshotNo,
                request.selectedCouponNos(),
                request.context(),
                request.contactName(),
                request.contactPhone(),
                request.remark()
        );

        OrderView order;
        try {
            order = requireOk(orderClient.create(createRequest), "ORDER_CREATE_FAILED");
        } catch (RuntimeException ex) {
            promotionClient.release(Map.of(
                    "userId", userId,
                    "promotionSnapshotNo", promotionSnapshotNo,
                    "orderNo", orderNo,
                    "reason", "ORDER_CREATE_FAILED"
            ));
            throw ex;
        }

        Map<String, Object> prepay = null;
        if (!Boolean.FALSE.equals(request.createPayment()) && order.payableAmountCent() > 0) {
            prepay = requireOk(payClient.prepay(prepayRequest(order, user, paymentChannel)), "PAY_PREPAY_FAILED");
        }
        return ApiResponse.ok(new BffOrderSubmitResponse(BffOrderViews.order(order), quote, lock, prepay));
    }

    @PostMapping("/confirm")
    @Operation(summary = "统一订单确认", description = "酒店、商城和票务下单前统一确认价格、库存和优惠。")
    @RateLimited(resource = "bff-order-confirm")
    public ApiResponse<OrderConfirmResponse> confirm(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody OrderUnifiedRequest request
    ) {
        log.info("bff.order.confirm sceneType={} itemCount={}", request.sceneType(), request.items().size());
        return orderResponse(
                () -> orderClient.confirm(user.externalUserId(), request),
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
        log.info("bff.order.create.unified sceneType={} itemCount={}", request.sceneType(), request.items().size());
        try {
            OrderCreateResult result = requireOk(orderClient.createUnified(
                    user.externalUserId(),
                    user.platform().name(),
                    user.appId(),
                    user.externalUserId(),
                    request
            ), "ORDER_CREATE_FAILED");
            return ApiResponse.ok(new BffOrderCreateResponse(
                    BffOrderViews.order(result.order()),
                    result.confirmation(),
                    result.promotionLock()
            ));
        } catch (FeignException exception) {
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
        String paymentChannel = normalizeDefault(request == null ? null : request.paymentChannel(), "WECHAT");
        log.info("bff.order.pay orderNo={} paymentChannel={}", orderNo, paymentChannel);
        try {
            OrderView order = requireOk(orderClient.detail(orderNo, user.externalUserId()), "ORDER_DETAIL_FAILED");
            if (isTicketAlreadyIssued(order)) {
                return ApiResponse.ok(new BffOrderPaymentResponse(
                        BffOrderViews.order(order),
                        Map.of("paymentSkipped", true, "reason", "TICKET_PAYMENT_BYPASSED")
                ));
            }
            if ("TICKET".equals(order.sceneType())) {
                return ApiResponse.failure("ORDER_TICKET_PAYMENT_NOT_REQUIRED", "门票订单已切换为免支付出票，请刷新订单状态");
            }
            Map<String, Object> prepay = requireOk(payClient.prepay(prepayRequest(order, user, paymentChannel)), "PAY_PREPAY_FAILED");
            String payNo = text(prepay, "payNo");
            OrderView paidOrder = requireOk(orderClient.paymentStarted(
                    orderNo,
                    user.externalUserId(),
                    new OrderPaymentStartedRequest(payNo, paymentChannel, order.payableAmountCent())
            ), "ORDER_PAYMENT_STARTED_FAILED");
            return ApiResponse.ok(new BffOrderPaymentResponse(BffOrderViews.order(paidOrder), prepay));
        } catch (FeignException exception) {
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
    @Operation(summary = "订单退款", description = "发起订单退款，票务订单同步调用三方退票。")
    @RateLimited(resource = "bff-order-refund")
    public ApiResponse<OrderOperationResponse> refund(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo,
            @RequestBody(required = false) OrderRefundRequest request
    ) {
        log.info("bff.order.refund orderNo={}", orderNo);
        return orderResponse(
                () -> orderClient.refund(orderNo, user.externalUserId(), request == null ? new OrderRefundRequest(null, null, null) : request),
                "ORDER_REFUND_FAILED",
                "订单退款失败"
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
            return mapOrderResponse(orderClient.detail(orderNo, user.externalUserId()));
        } catch (FeignException exception) {
            return upstreamFailure(exception, "ORDER_DETAIL_FAILED", "订单详情查询失败");
        }
    }

    @GetMapping
    @Operation(summary = "查询订单列表", description = "小程序我的订单页使用，order-service 底层先查 Redis，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-order-list")
    public ApiResponse<List<BffOrderView>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "TICKET") String sceneType
    ) {
        log.info("bff.order.list sceneType={}", sceneType);
        try {
            return mapOrdersResponse(orderClient.list(user.externalUserId(), sceneType));
        } catch (FeignException exception) {
            return upstreamFailure(exception, "ORDER_LIST_FAILED", "订单列表查询失败");
        }
    }

    private Map<String, Object> callPromotionQuote(
            String userId,
            String sceneType,
            String channel,
            OrderSubmitRequest request
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sceneType", sceneType);
        payload.put("userId", userId);
        payload.put("memberLevel", request.memberLevel());
        payload.put("channel", channel);
        payload.put("items", request.items().stream().map(this::promotionItem).toList());
        payload.put("freightAmountCent", request.freightAmountCent());
        payload.put("selectedCouponNos", request.selectedCouponNos());
        payload.put("context", request.context());
        return requireOk(promotionClient.quote(payload), "PROMOTION_QUOTE_FAILED");
    }

    private Map<String, Object> callPromotionLock(String userId, String quoteSnapshotNo, String orderNo) {
        return requireOk(promotionClient.lock(Map.of(
                "userId", userId,
                "quoteSnapshotNo", quoteSnapshotNo,
                "orderNo", orderNo
        )), "PROMOTION_LOCK_FAILED");
    }

    private Map<String, Object> promotionItem(OrderSubmitItem item) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("lineNo", item.lineNo());
        payload.put("itemId", item.itemId());
        payload.put("itemType", normalizeDefault(item.itemType(), "TICKET"));
        payload.put("itemName", item.itemName());
        payload.put("categoryId", item.categoryId());
        payload.put("brandId", item.brandId());
        payload.put("unitPriceCent", item.unitPriceCent());
        payload.put("quantity", item.quantity());
        payload.put("attributes", item.attributes() == null ? Map.of() : item.attributes());
        return payload;
    }

    private Map<String, Object> prepayRequest(OrderView order, AuthenticatedUser user, String paymentChannel) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderNo", order.orderNo());
        payload.put("sceneType", order.sceneType());
        payload.put("channel", paymentChannel);
        payload.put("amountCent", order.payableAmountCent());
        payload.put("subject", order.sceneType() + "订单 " + order.orderNo());
        payload.put("description", "Hello Kitty Park 小程序订单");
        payload.put("userUuid", user.externalUserId());
        payload.put("channelOpenId", user.externalUserId());
        payload.put("payerId", user.externalUserId());
        return payload;
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "内部服务调用失败" : response.message());
        }
        return response.data();
    }

    private <T> ApiResponse<T> orderResponse(
            Supplier<ApiResponse<T>> supplier,
            String fallbackCode,
            String fallbackMessage
    ) {
        try {
            return supplier.get();
        } catch (FeignException exception) {
            return upstreamFailure(exception, fallbackCode, fallbackMessage);
        }
    }

    private <T> ApiResponse<T> upstreamFailure(FeignException exception, String fallbackCode, String fallbackMessage) {
        String body = exception.contentUTF8();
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

    private ApiResponse<BffOrderView> mapOrderResponse(ApiResponse<OrderView> response) {
        if (response == null) {
            return ApiResponse.failure("ORDER_DETAIL_UNAVAILABLE", "订单服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffOrderViews.order(response.data())
        );
    }

    private ApiResponse<List<BffOrderView>> mapOrdersResponse(ApiResponse<List<OrderView>> response) {
        if (response == null) {
            return ApiResponse.failure("ORDER_LIST_UNAVAILABLE", "订单服务暂不可用");
        }
        return new ApiResponse<>(
                response.success(),
                response.code(),
                response.message(),
                BffOrderViews.orders(response.data())
        );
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

    private String normalizeDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : defaultValue;
    }

    private boolean isTicketAlreadyIssued(OrderView order) {
        return order != null
                && "TICKET".equals(order.sceneType())
                && List.of("WAIT_USE", "PART_USED", "USED", "FULFILLED", "COMPLETED").contains(order.orderStatus());
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String nextOrderNo() {
        String date = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        return "ORD" + date + random;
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
}
