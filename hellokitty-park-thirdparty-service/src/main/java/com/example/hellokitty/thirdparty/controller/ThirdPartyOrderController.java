package com.example.hellokitty.thirdparty.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.thirdparty.api.ThirdPartyOrderApi;
import com.example.hellokitty.thirdparty.client.shenda.ShendaMobileApiClient;
import com.example.hellokitty.thirdparty.client.zhiyoubao.ZhiyoubaoGatewayClient;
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
 * 三方订单链路对内部服务暴露的接口。
 */
@RestController
@RequestMapping("/api/thirdparty/order")
public class ThirdPartyOrderController implements ThirdPartyOrderApi {

    private final ShendaMobileApiClient shendaMobileApiClient;

    private final ZhiyoubaoGatewayClient zhiyoubaoGatewayClient;

    public ThirdPartyOrderController(ShendaMobileApiClient shendaMobileApiClient,
                                     ZhiyoubaoGatewayClient zhiyoubaoGatewayClient) {
        this.shendaMobileApiClient = shendaMobileApiClient;
        this.zhiyoubaoGatewayClient = zhiyoubaoGatewayClient;
    }

    @GetMapping("/status")
    @Override
    public ApiResponse<ModuleStatus> status() {
        return ApiResponse.ok(new ModuleStatus("thirdparty", "UP"));
    }

    @PostMapping("/shenda/orders/try-calc")
    @Override
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(
            @RequestBody ShendaTryCalcOrderRequest request
    ) {
        return ApiResponse.ok(shendaMobileApiClient.tryCalcOrder(request));
    }

    @PostMapping("/shenda/orders/confirm")
    @Override
    public ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(
            @RequestBody ShendaConfirmOrderRequest request
    ) {
        return ApiResponse.ok(shendaMobileApiClient.confirmOrder(request));
    }

    @PostMapping("/shenda/returns/try-calc")
    @Override
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return ApiResponse.ok(shendaMobileApiClient.tryCalcReturnGoods(request));
    }

    @PostMapping("/shenda/returns/confirm")
    @Override
    public ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return ApiResponse.ok(shendaMobileApiClient.confirmReturnGoods(request));
    }

    @PostMapping("/zhiyoubao/orders/send-code")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(
            @RequestBody ZhiyoubaoSendCodeRequest request
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.sendCode(request));
    }

    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.queryCheckStatus(orderCode));
    }

    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(@PathVariable("orderCode") String orderCode) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.cancelOrder(orderCode));
    }

    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.queryCodeImage(orderCode));
    }

    @GetMapping("/zhiyoubao/orders/{orderCode}")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(@PathVariable("orderCode") String orderCode) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.queryOrder(orderCode));
    }

    @PostMapping("/zhiyoubao/tickets/return")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(
            @RequestBody ZhiyoubaoReturnTicketRequest request
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.returnTicket(request));
    }

    @PostMapping("/zhiyoubao/tickets/batch-return")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.batchReturnTickets(request));
    }

    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.queryRetreatStatus(retreatBatchNo));
    }

    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.querySubOrderCheckRecord(subOrderCode));
    }

    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(zhiyoubaoGatewayClient.cancelSpotOrder(orderCode));
    }
}
