package com.example.hellokitty.thirdparty.api;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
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

import java.util.List;

/**
 * 三方服务对内部订单链路暴露的共享接口契约。
 */
public interface ThirdPartyOrderApi {

    @GetMapping("/status")
    ApiResponse<ModuleStatus> status();

    @PostMapping("/shenda/orders/try-calc")
    ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(@RequestBody ShendaTryCalcOrderRequest request);

    @PostMapping("/shenda/orders/confirm")
    ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(@RequestBody ShendaConfirmOrderRequest request);

    @PostMapping("/shenda/returns/try-calc")
    ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(@RequestBody ShendaReturnGoodsRequest request);

    @PostMapping("/shenda/returns/confirm")
    ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(@RequestBody ShendaReturnGoodsRequest request);

    @PostMapping("/zhiyoubao/orders/send-code")
    ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(@RequestBody ZhiyoubaoSendCodeRequest request);

    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(@PathVariable("orderCode") String orderCode);

    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(@PathVariable("orderCode") String orderCode);

    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(@PathVariable("orderCode") String orderCode);

    @GetMapping("/zhiyoubao/orders/{orderCode}")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(@PathVariable("orderCode") String orderCode);

    @PostMapping("/zhiyoubao/tickets/return")
    ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(@RequestBody ZhiyoubaoReturnTicketRequest request);

    @PostMapping("/zhiyoubao/tickets/batch-return")
    ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    );

    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    );

    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    );

    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(@PathVariable("orderCode") String orderCode);
}
