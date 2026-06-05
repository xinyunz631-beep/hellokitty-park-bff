package com.example.hellokitty.order.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.order.service.OrderThirdPartyService;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaConfirmOrderRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaReturnGoodsRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaTryCalcOrderRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoReturnTicketItem;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoReturnTicketRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoSendCodeRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 订单服务暴露的三方订单链路内部接口。
 */
@RestController
@RequestMapping("/api/order/thirdparty")
public class OrderThirdPartyController {

    private final OrderThirdPartyService orderThirdPartyService;

    public OrderThirdPartyController(OrderThirdPartyService orderThirdPartyService) {
        this.orderThirdPartyService = orderThirdPartyService;
    }

    @GetMapping("/status")
    public ApiResponse<ModuleStatus> status() {
        return ApiResponse.ok(orderThirdPartyService.status());
    }

    @PostMapping("/shenda/orders/try-calc")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(
            @RequestBody ShendaTryCalcOrderRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.tryCalcShendaOrder(request));
    }

    @PostMapping("/shenda/orders/confirm")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(
            @RequestBody ShendaConfirmOrderRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.confirmShendaOrder(request));
    }

    @PostMapping("/shenda/returns/try-calc")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.tryCalcShendaReturn(request));
    }

    @PostMapping("/shenda/returns/confirm")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.confirmShendaReturn(request));
    }

    @PostMapping("/zhiyoubao/orders/send-code")
    public ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(
            @RequestBody ZhiyoubaoSendCodeRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.sendZhiyoubaoCode(request));
    }

    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoCheckStatus(orderCode));
    }

    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.cancelZhiyoubaoOrder(orderCode));
    }

    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoCodeImage(orderCode));
    }

    @GetMapping("/zhiyoubao/orders/{orderCode}")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoOrder(orderCode));
    }

    @PostMapping("/zhiyoubao/tickets/return")
    public ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(
            @RequestBody ZhiyoubaoReturnTicketRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.returnZhiyoubaoTicket(request));
    }

    @PostMapping("/zhiyoubao/tickets/batch-return")
    public ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    ) {
        return ApiResponse.ok(orderThirdPartyService.batchReturnZhiyoubaoTickets(request));
    }

    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoRetreatStatus(retreatBatchNo));
    }

    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoSubOrderCheckRecords(subOrderCode));
    }

    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.cancelZhiyoubaoSpotOrder(orderCode));
    }
}
