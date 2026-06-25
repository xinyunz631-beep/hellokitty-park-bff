package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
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
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
/**
 * 订单服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-order-service", path = "/api/order")
public interface OrderClient extends ModuleStatusClient {

    @PostMapping("/orders")
    ApiResponse<OrderView> create(@RequestBody OrderCreateRequest request);

    @PostMapping("/orders/confirm")
    ApiResponse<OrderConfirmResponse> confirm(
            @RequestParam("userId") String userId,
            @RequestBody OrderUnifiedRequest request
    );

    @PostMapping("/orders/unified")
    ApiResponse<OrderCreateResult> createUnified(
            @RequestParam("userId") String userId,
            @RequestParam("platform") String platform,
            @RequestParam("appId") String appId,
            @RequestParam("externalUserId") String externalUserId,
            @RequestBody OrderUnifiedRequest request
    );

    @PostMapping("/orders/{orderNo}/payment-started")
    ApiResponse<OrderView> paymentStarted(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody OrderPaymentStartedRequest request
    );

    @PostMapping("/orders/{orderNo}/cancel")
    ApiResponse<OrderOperationResponse> cancel(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody OrderCancelRequest request
    );

    @PostMapping("/orders/{orderNo}/refunds")
    ApiResponse<OrderOperationResponse> refund(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody OrderRefundRequest request
    );

    @PostMapping("/orders/{orderNo}/confirm-receive")
    ApiResponse<OrderConfirmReceiveResponse> confirmReceive(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestBody(required = false) OrderConfirmReceiveRequest request
    );

    @GetMapping("/orders/{orderNo}")
    ApiResponse<OrderView> detail(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId
    );

    @GetMapping("/orders/{orderNo}/status-snapshot")
    ApiResponse<OrderStatusSnapshotView> statusSnapshot(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId
    );

    @GetMapping("/orders")
    ApiResponse<OrderPageResult<OrderView>> list(
            @RequestParam("userId") String userId,
            @RequestParam(value = "sceneType", required = false) String sceneType,
            @RequestParam(value = "startAt", required = false) String startAt,
            @RequestParam(value = "endAt", required = false) String endAt,
            @RequestParam("page") int page,
            @RequestParam("size") int size
    );

    @GetMapping("/orders/status-counts")
    ApiResponse<OrderStatusCountsView> statusCounts(@RequestParam("userId") String userId);
}
