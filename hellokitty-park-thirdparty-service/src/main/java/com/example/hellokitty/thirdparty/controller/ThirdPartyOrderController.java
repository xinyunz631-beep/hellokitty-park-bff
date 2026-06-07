package com.example.hellokitty.thirdparty.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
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
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoVerifyCouponRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@Tag(name = "Thirdparty 三方订单接口", description = "深大移动平台和智游宝票务网关内部代理")
@RestController
@RequestMapping("/api/thirdparty/order")
public class ThirdPartyOrderController {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyOrderController.class);

    private final ShendaMobileApiClient shendaMobileApiClient;

    private final ZhiyoubaoGatewayClient zhiyoubaoGatewayClient;

    public ThirdPartyOrderController(ShendaMobileApiClient shendaMobileApiClient,
                                     ZhiyoubaoGatewayClient zhiyoubaoGatewayClient) {
        this.shendaMobileApiClient = shendaMobileApiClient;
        this.zhiyoubaoGatewayClient = zhiyoubaoGatewayClient;
    }

    /**
     * 查询三方服务健康状态，供订单链路做连通性检查。
     */
    @GetMapping("/status")
    @Operation(summary = "查询三方订单服务状态", description = "供订单链路做三方服务连通性检查。")
    public ApiResponse<ModuleStatus> status() {
        log.info("thirdparty.order.status");
        return ApiResponse.ok(new ModuleStatus("thirdparty", "UP"));
    }

    /**
     * 调用深大移动平台订单试算接口，返回外部平台试算结果。
     */
    @PostMapping("/shenda/orders/try-calc")
    @Operation(summary = "深大订单试算", description = "调用深大移动平台订单试算接口，返回外部平台试算结果。")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(
            @RequestBody ShendaTryCalcOrderRequest request
    ) {
        return callVendor("shenda.tryCalcOrder", () -> shendaMobileApiClient.tryCalcOrder(request));
    }

    /**
     * 调用深大移动平台订单确认接口，完成外部订单确认。
     */
    @PostMapping("/shenda/orders/confirm")
    @Operation(summary = "深大订单确认", description = "调用深大移动平台订单确认接口，完成外部订单确认。")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(
            @RequestBody ShendaConfirmOrderRequest request
    ) {
        return callVendor("shenda.confirmOrder", () -> shendaMobileApiClient.confirmOrder(request));
    }

    /**
     * 调用深大移动平台退货试算接口，返回外部平台退货试算结果。
     */
    @PostMapping("/shenda/returns/try-calc")
    @Operation(summary = "深大退货试算", description = "调用深大移动平台退货试算接口，返回外部平台退货试算结果。")
    public ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return callVendor("shenda.tryCalcReturn", () -> shendaMobileApiClient.tryCalcReturnGoods(request));
    }

    /**
     * 调用深大移动平台退货确认接口，完成外部退货确认。
     */
    @PostMapping("/shenda/returns/confirm")
    @Operation(summary = "深大退货确认", description = "调用深大移动平台退货确认接口，完成外部退货确认。")
    public ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(
            @RequestBody ShendaReturnGoodsRequest request
    ) {
        return callVendor("shenda.confirmReturn", () -> shendaMobileApiClient.confirmReturnGoods(request));
    }

    /**
     * 调用智游宝发送电子码接口，为订单下发入园凭证。
     */
    @PostMapping("/zhiyoubao/orders/send-code")
    @Operation(summary = "智游宝发码", description = "调用智游宝发送电子码接口，为订单下发入园凭证。")
    public ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(
            @RequestBody ZhiyoubaoSendCodeRequest request
    ) {
        return callVendor("zhiyoubao.sendCode", () -> zhiyoubaoGatewayClient.sendCode(request));
    }

    /**
     * 查询智游宝订单核销状态，用于订单履约状态同步。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    @Operation(summary = "查询智游宝核销状态", description = "查询智游宝订单核销状态，用于订单履约状态同步。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(
            @PathVariable("orderCode") String orderCode
    ) {
        return callVendor("zhiyoubao.queryCheckStatus", () -> zhiyoubaoGatewayClient.queryCheckStatus(orderCode));
    }

    /**
     * 取消智游宝订单，释放未使用的外部票券。
     */
    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    @Operation(summary = "取消智游宝订单", description = "取消智游宝订单，释放未使用的外部票券。")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(@PathVariable("orderCode") String orderCode) {
        return callVendor("zhiyoubao.cancelOrder", () -> zhiyoubaoGatewayClient.cancelOrder(orderCode));
    }

    /**
     * 查询智游宝订单二维码图片，供订单链路展示电子凭证。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    @Operation(summary = "查询智游宝二维码图片", description = "查询智游宝订单二维码图片，供订单链路展示电子凭证。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(
            @PathVariable("orderCode") String orderCode
    ) {
        return callVendor("zhiyoubao.queryCodeImage", () -> zhiyoubaoGatewayClient.queryCodeImage(orderCode));
    }

    /**
     * 查询智游宝订单详情，供订单链路补偿或状态确认。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}")
    @Operation(summary = "查询智游宝订单详情", description = "查询智游宝订单详情，供订单链路补偿或状态确认。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(@PathVariable("orderCode") String orderCode) {
        return callVendor("zhiyoubao.queryOrder", () -> zhiyoubaoGatewayClient.queryOrder(orderCode));
    }

    /**
     * 发起智游宝单笔退票，处理订单售后退款链路。
     */
    @PostMapping("/zhiyoubao/tickets/return")
    @Operation(summary = "智游宝单笔退票", description = "发起智游宝单笔退票，处理订单售后退款链路。")
    public ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(
            @RequestBody ZhiyoubaoReturnTicketRequest request
    ) {
        return callVendor("zhiyoubao.returnTicket", () -> zhiyoubaoGatewayClient.returnTicket(request));
    }

    /**
     * 发起智游宝批量退票，处理同一订单多票券售后。
     */
    @PostMapping("/zhiyoubao/tickets/batch-return")
    @Operation(summary = "智游宝批量退票", description = "发起智游宝批量退票，处理同一订单多票券售后。")
    public ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    ) {
        return callVendor("zhiyoubao.batchReturnTickets", () -> zhiyoubaoGatewayClient.batchReturnTickets(request));
    }

    /**
     * 查询智游宝退票批次状态，用于售后结果回查。
     */
    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    @Operation(summary = "查询智游宝退票批次状态", description = "查询智游宝退票批次状态，用于售后结果回查。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    ) {
        return callVendor("zhiyoubao.queryRetreatStatus",
                () -> zhiyoubaoGatewayClient.queryRetreatStatus(retreatBatchNo));
    }

    /**
     * 查询智游宝子订单核销记录，用于核销明细同步。
     */
    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    @Operation(summary = "查询智游宝子订单核销记录", description = "查询智游宝子订单核销记录，用于核销明细同步。")
    public ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    ) {
        return callVendor("zhiyoubao.querySubOrderCheckRecords",
                () -> zhiyoubaoGatewayClient.querySubOrderCheckRecord(subOrderCode));
    }

    /**
     * 取消智游宝景区现付订单，处理到景区支付类订单撤销。
     */
    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    @Operation(summary = "取消智游宝景区现付订单", description = "取消智游宝景区现付订单，处理到景区支付类订单撤销。")
    public ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(
            @PathVariable("orderCode") String orderCode
    ) {
        return callVendor("zhiyoubao.cancelSpotOrder", () -> zhiyoubaoGatewayClient.cancelSpotOrder(orderCode));
    }

    /**
     * 调用智游宝供应商核销交易，核销商米设备扫描到的电子券码。
     */
    @PostMapping("/zhiyoubao/coupons/verify")
    @Operation(summary = "智游宝券码核销", description = "按供应商配置的智游宝交易名和 XML 模板核销电子券。")
    public ApiResponse<ZhiyoubaoGatewayResponse> verifyZhiyoubaoCoupon(
            @Valid @RequestBody ZhiyoubaoVerifyCouponRequest request
    ) {
        return callVendor("zhiyoubao.verifyCoupon", () -> zhiyoubaoGatewayClient.verifyCoupon(request));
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
