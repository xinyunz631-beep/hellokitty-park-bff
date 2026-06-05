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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.function.Supplier;

/**
 * 三方订单链路对内部服务暴露的接口。
 */
@RestController
@RequestMapping("/api/thirdparty/order")
public class ThirdPartyOrderController implements ThirdPartyOrderApi {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyOrderController.class);

    private final ShendaMobileApiClient shendaMobileApiClient;

    private final ZhiyoubaoGatewayClient zhiyoubaoGatewayClient;

    public ThirdPartyOrderController(ShendaMobileApiClient shendaMobileApiClient,
                                     ZhiyoubaoGatewayClient zhiyoubaoGatewayClient) {
        this.shendaMobileApiClient = shendaMobileApiClient;
        this.zhiyoubaoGatewayClient = zhiyoubaoGatewayClient;
    }

    /**
     * {@inheritDoc}
     */
    @GetMapping("/status")
    @Override
    public ApiResponse<ModuleStatus> status() {
        return ApiResponse.ok(new ModuleStatus("thirdparty", "UP"));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/shenda/orders/try-calc")
    @Override
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(
            @RequestBody ShendaTryCalcOrderRequest request
    ) {
        return callVendor("shenda.tryCalcOrder", () -> shendaMobileApiClient.tryCalcOrder(request));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/shenda/orders/confirm")
    @Override
    public ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(
            @RequestBody ShendaConfirmOrderRequest request
    ) {
        return callVendor("shenda.confirmOrder", () -> shendaMobileApiClient.confirmOrder(request));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/shenda/returns/try-calc")
    @Override
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return callVendor("shenda.tryCalcReturn", () -> shendaMobileApiClient.tryCalcReturnGoods(request));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/shenda/returns/confirm")
    @Override
    public ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return callVendor("shenda.confirmReturn", () -> shendaMobileApiClient.confirmReturnGoods(request));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/zhiyoubao/orders/send-code")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(
            @RequestBody ZhiyoubaoSendCodeRequest request
    ) {
        return callVendor("zhiyoubao.sendCode", () -> zhiyoubaoGatewayClient.sendCode(request));
    }

    /**
     * {@inheritDoc}
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(
            @PathVariable("orderCode") String orderCode
    ) {
        return callVendor("zhiyoubao.queryCheckStatus", () -> zhiyoubaoGatewayClient.queryCheckStatus(orderCode));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(@PathVariable("orderCode") String orderCode) {
        return callVendor("zhiyoubao.cancelOrder", () -> zhiyoubaoGatewayClient.cancelOrder(orderCode));
    }

    /**
     * {@inheritDoc}
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(
            @PathVariable("orderCode") String orderCode
    ) {
        return callVendor("zhiyoubao.queryCodeImage", () -> zhiyoubaoGatewayClient.queryCodeImage(orderCode));
    }

    /**
     * {@inheritDoc}
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(@PathVariable("orderCode") String orderCode) {
        return callVendor("zhiyoubao.queryOrder", () -> zhiyoubaoGatewayClient.queryOrder(orderCode));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/zhiyoubao/tickets/return")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(
            @RequestBody ZhiyoubaoReturnTicketRequest request
    ) {
        return callVendor("zhiyoubao.returnTicket", () -> zhiyoubaoGatewayClient.returnTicket(request));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/zhiyoubao/tickets/batch-return")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    ) {
        return callVendor("zhiyoubao.batchReturnTickets", () -> zhiyoubaoGatewayClient.batchReturnTickets(request));
    }

    /**
     * {@inheritDoc}
     */
    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    ) {
        return callVendor("zhiyoubao.queryRetreatStatus",
                () -> zhiyoubaoGatewayClient.queryRetreatStatus(retreatBatchNo));
    }

    /**
     * {@inheritDoc}
     */
    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    ) {
        return callVendor("zhiyoubao.querySubOrderCheckRecords",
                () -> zhiyoubaoGatewayClient.querySubOrderCheckRecord(subOrderCode));
    }

    /**
     * {@inheritDoc}
     */
    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    @Override
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return callVendor("zhiyoubao.cancelSpotOrder", () -> zhiyoubaoGatewayClient.cancelSpotOrder(orderCode));
    }

    private <T> ApiResponse<T> callVendor(String operation, Supplier<T> supplier) {
        log.info("thirdparty.order.call.start operation={}", operation);
        try {
            T data = supplier.get();
            log.info("thirdparty.order.call.success operation={} resultType={}",
                    operation, data == null ? "null" : data.getClass().getSimpleName());
            return ApiResponse.ok(data);
        } catch (RuntimeException exception) {
            log.warn("thirdparty.order.call.failed operation={} error={}",
                    operation, exception.getMessage(), exception);
            throw exception;
        }
    }
}
