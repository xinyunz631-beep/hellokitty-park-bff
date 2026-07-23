package com.example.hellokitty.order.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.order.service.OrderThirdPartyService;
import com.example.hellokitty.order.service.UnifiedOrderService;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMethodCallRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoCodeImagesResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoOrderStatusCallbackRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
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

    private final UnifiedOrderService unifiedOrderService;

    public OrderThirdPartyController(
            OrderThirdPartyService orderThirdPartyService,
            UnifiedOrderService unifiedOrderService
    ) {
        this.orderThirdPartyService = orderThirdPartyService;
        this.unifiedOrderService = unifiedOrderService;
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
     * 转发深大基础数据 METHOD 请求，按 METHODNAME 和 INPARAMS 透传查询参数。
     */
    @PostMapping("/shenda/methods/call")
    @Operation(summary = "深大 METHOD 调用", description = "转发深大基础数据 METHOD 请求，返回 OUTPARAMS 和数据明细。")
    public ApiResponse<ShendaMobileApiResponse> callShendaMethod(
            @RequestBody ShendaMethodCallRequest request
    ) {
        log.info("order.thirdparty.http.shenda.method-call methodName={}", request.methodName());
        return ApiResponse.ok(orderThirdPartyService.callShendaMethod(request));
    }

    /**
     * 转发深大零售消费单据上报请求，将订单单据推送给深大。
     */
    @PostMapping("/shenda/bills/upload")
    @Operation(summary = "深大零售单据上报", description = "转发深大零售消费单据上报请求，将订单单据推送给深大。")
    public ApiResponse<ShendaMobileApiResponse> uploadShendaBill(
            @RequestBody ShendaBillUploadRequest request
    ) {
        log.info("order.thirdparty.http.shenda.bill-upload billNo={} goodsCount={} payCount={}",
                request.billNo(), request.goodsInfo() == null ? 0 : request.goodsInfo().size(),
                request.payInfo() == null ? 0 : request.payInfo().size());
        return ApiResponse.ok(orderThirdPartyService.uploadShendaBill(request));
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
     * 触发智游宝为已出票订单发送短信；模板编码为空时使用智游宝默认短信模板。
     */
    @PostMapping("/zhiyoubao/orders/{orderCode}/sms")
    @Operation(summary = "发送智游宝订单短信", description = "触发智游宝向订单联系人发送短信；未传模板编码时使用默认模板。")
    public ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoSms(
            @PathVariable("orderCode") String orderCode,
            @RequestParam(value = "templateCode", required = false) String templateCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.send-sms orderCode={} templateCodePresent={}",
                orderCode, templateCode != null && !templateCode.isBlank());
        return ApiResponse.ok(orderThirdPartyService.sendZhiyoubaoSms(orderCode, templateCode));
    }

    /**
     * 接收外交部标准化后的智游宝订单状态回调，更新本地票务履约和订单状态。
     *
     * @deprecated 智游宝回调已改为 thirdparty-service 验签后通过 MQ 投递，保留 HTTP 端点仅供兼容旧链路。
     */
    @Deprecated
    @PostMapping("/zhiyoubao/callback/order-status")
    @Operation(summary = "智游宝订单状态回调", description = "接收三方服务标准化后的智游宝订单状态回调，幂等更新本地票务履约状态。")
    public ApiResponse<OrderOperationResponse> handleZhiyoubaoOrderStatusCallback(
            @RequestBody ZhiyoubaoOrderStatusCallbackRequest request
    ) {
        log.info("order.thirdparty.http.zhiyoubao.callback.order-status orderCode={} subOrderCode={} ticketCode={}",
                request.orderCode(), request.subOrderCode(), request.ticketCode());
        return ApiResponse.ok(unifiedOrderService.handleZhiyoubaoOrderStatusCallback(request));
    }

    /**
     * 查询智游宝订单核销状态，用于订单履约状态同步。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    @Operation(summary = "查询并同步智游宝核销状态", description = "查询智游宝订单核销状态，并将核销次数同步到本地票务履约。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(
            @PathVariable("orderCode") String orderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.check-status orderCode={}", orderCode);
        return ApiResponse.ok(unifiedOrderService.syncZhiyoubaoCheckStatus(orderCode));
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
     * 解析智游宝短链/长链展示页，返回订单下全部入园二维码图片。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/code-images")
    @Operation(
            summary = "查询智游宝全部入园二维码图片",
            description = "按主订单号解析短链/长链展示页，返回全部入园码图片供订单详情展示。"
    )
    public ApiResponse<ZhiyoubaoCodeImagesResponse> queryZhiyoubaoCodeImages(
            @PathVariable("orderCode") String orderCode
    ) {
        log.info("order.thirdparty.http.zhiyoubao.code-images orderCode={}", orderCode);
        return ApiResponse.ok(orderThirdPartyService.queryZhiyoubaoCodeImages(orderCode));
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
