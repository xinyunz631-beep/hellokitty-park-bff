package com.example.hellokitty.order.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.order.service.OrderThirdPartyService;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaConfirmOrderRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaReturnGoodsRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaTryCalcOrderRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketItem;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoSendCodeRequest;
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

    /**
     * 查询三方订单链路状态，供内部服务做健康检查。
     */
    @GetMapping("/status")
    public ApiResponse<ModuleStatus> status() {
        return ApiResponse.ok(orderThirdPartyService.status());
    }

    /**
     * 转发深大订单试算请求，返回外部平台试算结果。
     */
    @PostMapping("/shenda/orders/try-calc")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(
            @RequestBody ShendaTryCalcOrderRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.tryCalcShendaOrder(request));
    }

    /**
     * 转发深大订单确认请求，完成外部订单确认。
     */
    @PostMapping("/shenda/orders/confirm")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(
            @RequestBody ShendaConfirmOrderRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.confirmShendaOrder(request));
    }

    /**
     * 转发深大退货试算请求，返回外部平台退货试算结果。
     */
    @PostMapping("/shenda/returns/try-calc")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.tryCalcShendaReturn(request));
    }

    /**
     * 转发深大退货确认请求，完成外部退货确认。
     */
    @PostMapping("/shenda/returns/confirm")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.confirmShendaReturn(request));
    }

    /**
     * 转发智游宝发送电子码请求，为订单下发入园凭证。
     */
    @PostMapping("/zhiyoubao/orders/send-code")
    public ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(
            @RequestBody ZhiyoubaoSendCodeRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.sendZhiyoubaoCode(request));
    }

    /**
     * 查询智游宝订单核销状态，用于订单履约状态同步。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoCheckStatus(orderCode));
    }

    /**
     * 取消智游宝订单，释放未使用的外部票券。
     */
    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.cancelZhiyoubaoOrder(orderCode));
    }

    /**
     * 查询智游宝订单二维码图片，供订单链路展示电子凭证。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoCodeImage(orderCode));
    }

    /**
     * 查询智游宝订单详情，供订单链路补偿或状态确认。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoOrder(orderCode));
    }

    /**
     * 发起智游宝单笔退票，处理订单售后退款链路。
     */
    @PostMapping("/zhiyoubao/tickets/return")
    public ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(
            @RequestBody ZhiyoubaoReturnTicketRequest request
    ) {
        return ApiResponse.ok(orderThirdPartyService.returnZhiyoubaoTicket(request));
    }

    /**
     * 发起智游宝批量退票，处理同一订单多票券售后。
     */
    @PostMapping("/zhiyoubao/tickets/batch-return")
    public ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    ) {
        return ApiResponse.ok(orderThirdPartyService.batchReturnZhiyoubaoTickets(request));
    }

    /**
     * 查询智游宝退票批次状态，用于售后结果回查。
     */
    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoRetreatStatus(retreatBatchNo));
    }

    /**
     * 查询智游宝子订单核销记录，用于核销明细同步。
     */
    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoSubOrderCheckRecords(subOrderCode));
    }

    /**
     * 取消智游宝景区现付订单，处理到景区支付类订单撤销。
     */
    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return ApiResponse.ok(orderThirdPartyService.cancelZhiyoubaoSpotOrder(orderCode));
    }
}
