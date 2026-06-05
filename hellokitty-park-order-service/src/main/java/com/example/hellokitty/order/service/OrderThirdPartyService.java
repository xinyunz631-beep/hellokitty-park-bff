package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.order.client.ThirdPartyOrderClient;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaConfirmOrderRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaReturnGoodsRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaTryCalcOrderRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoReturnTicketItem;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoReturnTicketRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoSendCodeRequest;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 订单服务调用三方对接服务的业务入口。
 */
@Service
public class OrderThirdPartyService {

    private final ThirdPartyOrderClient thirdPartyOrderClient;

    public OrderThirdPartyService(ThirdPartyOrderClient thirdPartyOrderClient) {
        this.thirdPartyOrderClient = thirdPartyOrderClient;
    }

    public ModuleStatus status() {
        return requireOk(thirdPartyOrderClient.status(), "ORDER_THIRDPARTY_STATUS_FAILED");
    }

    public ShendaMobileApiResponse tryCalcShendaOrder(ShendaTryCalcOrderRequest request) {
        return requireOk(thirdPartyOrderClient.tryCalcShendaOrder(request), "ORDER_SHENDA_TRY_CALC_FAILED");
    }

    public ShendaMobileApiResponse confirmShendaOrder(ShendaConfirmOrderRequest request) {
        return requireOk(thirdPartyOrderClient.confirmShendaOrder(request), "ORDER_SHENDA_CONFIRM_FAILED");
    }

    public ShendaMobileApiResponse tryCalcShendaReturn(ShendaReturnGoodsRequest request) {
        return requireOk(thirdPartyOrderClient.tryCalcShendaReturn(request), "ORDER_SHENDA_RETURN_TRY_CALC_FAILED");
    }

    public ShendaMobileApiResponse confirmShendaReturn(ShendaReturnGoodsRequest request) {
        return requireOk(thirdPartyOrderClient.confirmShendaReturn(request), "ORDER_SHENDA_RETURN_CONFIRM_FAILED");
    }

    public ZhiyoubaoGatewayResponse sendZhiyoubaoCode(ZhiyoubaoSendCodeRequest request) {
        return requireOk(thirdPartyOrderClient.sendZhiyoubaoCode(request), "ORDER_ZHIYOUBAO_SEND_CODE_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoCheckStatus(String orderCode) {
        return requireOk(thirdPartyOrderClient.queryZhiyoubaoCheckStatus(orderCode),
                "ORDER_ZHIYOUBAO_CHECK_STATUS_FAILED");
    }

    public ZhiyoubaoGatewayResponse cancelZhiyoubaoOrder(String orderCode) {
        return requireOk(thirdPartyOrderClient.cancelZhiyoubaoOrder(orderCode), "ORDER_ZHIYOUBAO_CANCEL_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoCodeImage(String orderCode) {
        return requireOk(thirdPartyOrderClient.queryZhiyoubaoCodeImage(orderCode),
                "ORDER_ZHIYOUBAO_CODE_IMAGE_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoOrder(String orderCode) {
        return requireOk(thirdPartyOrderClient.queryZhiyoubaoOrder(orderCode), "ORDER_ZHIYOUBAO_QUERY_FAILED");
    }

    public ZhiyoubaoGatewayResponse returnZhiyoubaoTicket(ZhiyoubaoReturnTicketRequest request) {
        return requireOk(thirdPartyOrderClient.returnZhiyoubaoTicket(request), "ORDER_ZHIYOUBAO_RETURN_FAILED");
    }

    public ZhiyoubaoGatewayResponse batchReturnZhiyoubaoTickets(List<ZhiyoubaoReturnTicketItem> request) {
        return requireOk(thirdPartyOrderClient.batchReturnZhiyoubaoTickets(request),
                "ORDER_ZHIYOUBAO_BATCH_RETURN_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoRetreatStatus(String retreatBatchNo) {
        return requireOk(thirdPartyOrderClient.queryZhiyoubaoRetreatStatus(retreatBatchNo),
                "ORDER_ZHIYOUBAO_RETREAT_STATUS_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoSubOrderCheckRecords(String subOrderCode) {
        return requireOk(thirdPartyOrderClient.queryZhiyoubaoSubOrderCheckRecords(subOrderCode),
                "ORDER_ZHIYOUBAO_CHECK_RECORDS_FAILED");
    }

    public ZhiyoubaoGatewayResponse cancelZhiyoubaoSpotOrder(String orderCode) {
        return requireOk(thirdPartyOrderClient.cancelZhiyoubaoSpotOrder(orderCode),
                "ORDER_ZHIYOUBAO_SPOT_CANCEL_FAILED");
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "三方服务调用失败" : response.message());
        }
        return response.data();
    }
}
