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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
@Tag(name = "Order 三方订单代理接口", description = "订单服务转发深大和智游宝三方订单能力")
@RestController
@RequestMapping("/api/order/thirdparty")
public class OrderThirdPartyController {

    private static final Logger log = LoggerFactory.getLogger(OrderThirdPartyController.class);

    private final OrderThirdPartyService orderThirdPartyService;

    public OrderThirdPartyController(OrderThirdPartyService orderThirdPartyService) {
        this.orderThirdPartyService = orderThirdPartyService;
    }

    /**
     * 查询三方订单链路状态，供内部服务做健康检查。
     */
    @GetMapping("/status")
    @Operation(summary = "查询三方订单链路状态", description = "检查 order-service 到 thirdparty-service 的三方订单链路状态。")
    public ApiResponse<ModuleStatus> status() {
        log.info("order.thirdparty.http.status");
        return ApiResponse.ok(orderThirdPartyService.status());
    }

    /**
     * 转发深大订单试算请求，返回外部平台试算结果。
     */
    @PostMapping("/shenda/orders/try-calc")
    @Operation(summary = "深大订单试算", description = "转发深大订单试算请求，返回外部平台试算结果。")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(
            @RequestBody ShendaTryCalcOrderRequest request
    ) {
        log.info("order.thirdparty.http.shenda.try-calc productStoreId={} lineCount={}",
                request.productStoreId(), request.productLines() == null ? 0 : request.productLines().size());
        return ApiResponse.ok(orderThirdPartyService.tryCalcShendaOrder(request));
    }

    /**
     * 转发深大订单确认请求，完成外部订单确认。
     */
    @PostMapping("/shenda/orders/confirm")
    @Operation(summary = "深大订单确认", description = "转发深大订单确认请求，完成外部订单确认。")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(
            @RequestBody ShendaConfirmOrderRequest request
    ) {
        log.info("order.thirdparty.http.shenda.confirm billNum={} productStoreId={} lineCount={}",
                request.billNum(), request.productStoreId(),
                request.productLines() == null ? 0 : request.productLines().size());
        return ApiResponse.ok(orderThirdPartyService.confirmShendaOrder(request));
    }

    /**
     * 转发深大退货试算请求，返回外部平台退货试算结果。
     */
    @PostMapping("/shenda/returns/try-calc")
    @Operation(summary = "深大退货试算", description = "转发深大退货试算请求，返回外部平台退货试算结果。")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        log.info("order.thirdparty.http.shenda.return.try-calc orderId={} lineCount={}",
                request.orderId(), request.productLines() == null ? 0 : request.productLines().size());
        return ApiResponse.ok(orderThirdPartyService.tryCalcShendaReturn(request));
    }

    /**
     * 转发深大退货确认请求，完成外部退货确认。
     */
    @PostMapping("/shenda/returns/confirm")
    @Operation(summary = "深大退货确认", description = "转发深大退货确认请求，完成外部退货确认。")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        log.info("order.thirdparty.http.shenda.return.confirm orderId={} lineCount={}",
                request.orderId(), request.productLines() == null ? 0 : request.productLines().size());
        return ApiResponse.ok(orderThirdPartyService.confirmShendaReturn(request));
    }

    /**
     * 转发智游宝发送电子码请求，为订单下发入园凭证。
     */
    @PostMapping("/zhiyoubao/orders/send-code")
    @Operation(summary = "智游宝发码", description = "转发智游宝发送电子码请求，为订单下发入园凭证。")
    public ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(
            @RequestBody ZhiyoubaoSendCodeRequest request
    ) {
        log.info("order.thirdparty.http.zhiyoubao.send-code orderCode={} ticketCount={}",
                request.orderCode(), request.ticketOrders() == null ? 0 : request.ticketOrders().size());
        return ApiResponse.ok(orderThirdPartyService.sendZhiyoubaoCode(request));
    }

    /**
     * 查询智游宝订单核销状态，用于订单履约状态同步。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    @Operation(summary = "查询智游宝核销状态", description = "查询智游宝订单核销状态，用于订单履约状态同步。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(
            @PathVariable("orderCode") String orderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.check-status orderCode={}", orderCode);
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoCheckStatus(orderCode));
    }

    /**
     * 取消智游宝订单，释放未使用的外部票券。
     */
    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    @Operation(summary = "取消智游宝订单", description = "取消智游宝订单，释放未使用的外部票券。")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.cancel orderCode={}", orderCode);
        return ApiResponse.ok(orderThirdPartyService.cancelZhiyoubaoOrder(orderCode));
    }

    /**
     * 查询智游宝订单二维码图片，供订单链路展示电子凭证。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    @Operation(summary = "查询智游宝二维码图片", description = "查询智游宝订单二维码图片，供订单链路展示电子凭证。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(
            @PathVariable("orderCode") String orderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.code-image orderCode={}", orderCode);
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoCodeImage(orderCode));
    }

    /**
     * 查询智游宝订单详情，供订单链路补偿或状态确认。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}")
    @Operation(summary = "查询智游宝订单详情", description = "查询智游宝订单详情，供订单链路补偿或状态确认。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.query orderCode={}", orderCode);
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoOrder(orderCode));
    }

    /**
     * 发起智游宝单笔退票，处理订单售后退款链路。
     */
    @PostMapping("/zhiyoubao/tickets/return")
    @Operation(summary = "智游宝单笔退票", description = "发起智游宝单笔退票，处理订单售后退款链路。")
    public ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(
            @RequestBody ZhiyoubaoReturnTicketRequest request
    ) {
        log.info("order.thirdparty.http.zhiyoubao.ticket-return orderCode={} returnNum={}",
                request.orderCode(), request.returnNum());
        return ApiResponse.ok(orderThirdPartyService.returnZhiyoubaoTicket(request));
    }

    /**
     * 发起智游宝批量退票，处理同一订单多票券售后。
     */
    @PostMapping("/zhiyoubao/tickets/batch-return")
    @Operation(summary = "智游宝批量退票", description = "发起智游宝批量退票，处理同一订单多票券售后。")
    public ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    ) {
        log.info("order.thirdparty.http.zhiyoubao.ticket-batch-return itemCount={}",
                request == null ? 0 : request.size());
        return ApiResponse.ok(orderThirdPartyService.batchReturnZhiyoubaoTickets(request));
    }

    /**
     * 查询智游宝退票批次状态，用于售后结果回查。
     */
    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    @Operation(summary = "查询智游宝退票批次状态", description = "查询智游宝退票批次状态，用于售后结果回查。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    ) {
        log.info("order.thirdparty.http.zhiyoubao.retreat-status retreatBatchNo={}", retreatBatchNo);
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoRetreatStatus(retreatBatchNo));
    }

    /**
     * 查询智游宝子订单核销记录，用于核销明细同步。
     */
    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    @Operation(summary = "查询智游宝子订单核销记录", description = "查询智游宝子订单核销记录，用于核销明细同步。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.sub-order-check-records subOrderCode={}", subOrderCode);
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoSubOrderCheckRecords(subOrderCode));
    }

    /**
     * 取消智游宝景区现付订单，处理到景区支付类订单撤销。
     */
    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    @Operation(summary = "取消智游宝景区现付订单", description = "取消智游宝景区现付订单，处理到景区支付类订单撤销。")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.spot-order-cancel orderCode={}", orderCode);
        return ApiResponse.ok(orderThirdPartyService.cancelZhiyoubaoSpotOrder(orderCode));
    }
}
