package com.example.hellokitty.order.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaConfirmOrderRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaReturnGoodsRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaTryCalcOrderRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketItem;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoSendCodeRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 订单服务调用三方服务的 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-thirdparty-service", path = "/api/thirdparty/order")
public interface ThirdPartyOrderClient {

    /**
     * 查询三方服务健康状态，供订单链路做连通性检查。
     */
    @GetMapping("/status")
    ApiResponse<ModuleStatus> status();

    /**
     * 调用深大移动平台订单试算接口，返回外部平台试算结果。
     */
    @PostMapping("/shenda/orders/try-calc")
    ApiResponse<ShendaMobileApiResponse> tryCalcShendaOrder(@RequestBody ShendaTryCalcOrderRequest request);

    /**
     * 调用深大移动平台订单确认接口，完成外部订单确认。
     */
    @PostMapping("/shenda/orders/confirm")
    ApiResponse<ShendaMobileApiResponse> confirmShendaOrder(@RequestBody ShendaConfirmOrderRequest request);

    /**
     * 调用深大移动平台退货试算接口，返回外部平台退货试算结果。
     */
    @PostMapping("/shenda/returns/try-calc")
    ApiResponse<ShendaMobileApiResponse> tryCalcShendaReturn(@RequestBody ShendaReturnGoodsRequest request);

    /**
     * 调用深大移动平台退货确认接口，完成外部退货确认。
     */
    @PostMapping("/shenda/returns/confirm")
    ApiResponse<ShendaMobileApiResponse> confirmShendaReturn(@RequestBody ShendaReturnGoodsRequest request);

    /**
     * 调用智游宝发送电子码接口，为订单下发入园凭证。
     */
    @PostMapping("/zhiyoubao/orders/send-code")
    ApiResponse<ZhiyoubaoGatewayResponse> sendZhiyoubaoCode(@RequestBody ZhiyoubaoSendCodeRequest request);

    /**
     * 查询智游宝订单核销状态，用于订单履约状态同步。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/check-status")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCheckStatus(@PathVariable("orderCode") String orderCode);

    /**
     * 取消智游宝订单，释放未使用的外部票券。
     */
    @PostMapping("/zhiyoubao/orders/{orderCode}/cancel")
    ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoOrder(@PathVariable("orderCode") String orderCode);

    /**
     * 查询智游宝订单二维码图片，供订单链路展示电子凭证。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}/code-image")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoCodeImage(@PathVariable("orderCode") String orderCode);

    /**
     * 查询智游宝订单详情，供订单链路补偿或状态确认。
     */
    @GetMapping("/zhiyoubao/orders/{orderCode}")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoOrder(@PathVariable("orderCode") String orderCode);

    /**
     * 发起智游宝单笔退票，处理订单售后退款链路。
     */
    @PostMapping("/zhiyoubao/tickets/return")
    ApiResponse<ZhiyoubaoGatewayResponse> returnZhiyoubaoTicket(@RequestBody ZhiyoubaoReturnTicketRequest request);

    /**
     * 发起智游宝批量退票，处理同一订单多票券售后。
     */
    @PostMapping("/zhiyoubao/tickets/batch-return")
    ApiResponse<ZhiyoubaoGatewayResponse> batchReturnZhiyoubaoTickets(
            @RequestBody List<ZhiyoubaoReturnTicketItem> request
    );

    /**
     * 查询智游宝退票批次状态，用于售后结果回查。
     */
    @GetMapping("/zhiyoubao/tickets/retreat-status/{retreatBatchNo}")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoRetreatStatus(
            @PathVariable("retreatBatchNo") String retreatBatchNo
    );

    /**
     * 查询智游宝子订单核销记录，用于核销明细同步。
     */
    @GetMapping("/zhiyoubao/sub-orders/{subOrderCode}/check-records")
    ApiResponse<ZhiyoubaoGatewayResponse> queryZhiyoubaoSubOrderCheckRecords(
            @PathVariable("subOrderCode") String subOrderCode
    );

    /**
     * 取消智游宝景区现付订单，处理到景区支付类订单撤销。
     */
    @PostMapping("/zhiyoubao/spot-orders/{orderCode}/cancel")
    ApiResponse<ZhiyoubaoGatewayResponse> cancelZhiyoubaoSpotOrder(@PathVariable("orderCode") String orderCode);
}
