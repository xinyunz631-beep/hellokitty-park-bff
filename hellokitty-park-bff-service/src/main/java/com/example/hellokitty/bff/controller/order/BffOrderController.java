package com.example.hellokitty.bff.controller.order;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.PayClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.order.BffOrderView;
import com.example.hellokitty.bff.order.BffOrderViews;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderSubmitRequest;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.ratelimit.RateLimited;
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

/**
 * BFF 订单接口，负责小程序下单链路编排。
 */
@Tag(name = "BFF 订单接口", description = "小程序下单、订单列表和订单详情")
@RestController
@RequestMapping("/api/bff/orders")
public class BffOrderController {

    private static final Logger log = LoggerFactory.getLogger(BffOrderController.class);

    private final OrderClient orderClient;

    private final PromotionClient promotionClient;

    private final PayClient payClient;

    public BffOrderController(OrderClient orderClient, PromotionClient promotionClient, PayClient payClient) {
        this.orderClient = orderClient;
        this.promotionClient = promotionClient;
        this.payClient = payClient;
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

    @GetMapping("/{orderNo}")
    @Operation(summary = "查询订单详情", description = "小程序订单详情页使用，order-service 底层先查 Redis，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-order-detail")
    public ApiResponse<BffOrderView> detail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String orderNo
    ) {
        log.info("bff.order.detail orderNo={}", orderNo);
        return mapOrderResponse(orderClient.detail(orderNo, user.externalUserId()));
    }

    @GetMapping
    @Operation(summary = "查询订单列表", description = "小程序我的订单页使用，order-service 底层先查 Redis，未命中再查 PostgreSQL。")
    @RateLimited(resource = "bff-order-list")
    public ApiResponse<List<BffOrderView>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(defaultValue = "TICKET") String sceneType
    ) {
        log.info("bff.order.list sceneType={}", sceneType);
        return mapOrdersResponse(orderClient.list(user.externalUserId(), sceneType));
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
}
