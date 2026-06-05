package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.order.client.ThirdPartyOrderClient;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaConfirmOrderRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaReturnGoodsRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaTryCalcOrderRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketItem;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoSendCodeRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Supplier;

/**
 * 订单服务调用三方对接服务的业务入口。
 */
@Service
public class OrderThirdPartyService {

    private static final Logger log = LoggerFactory.getLogger(OrderThirdPartyService.class);

    private final ThirdPartyOrderClient thirdPartyOrderClient;

    public OrderThirdPartyService(ThirdPartyOrderClient thirdPartyOrderClient) {
        this.thirdPartyOrderClient = thirdPartyOrderClient;
    }

    public ModuleStatus status() {
        return callThirdParty("status", thirdPartyOrderClient::status, "ORDER_THIRDPARTY_STATUS_FAILED");
    }

    public ShendaMobileApiResponse tryCalcShendaOrder(ShendaTryCalcOrderRequest request) {
        return callThirdParty("shenda.tryCalcOrder",
                () -> thirdPartyOrderClient.tryCalcShendaOrder(request),
                "ORDER_SHENDA_TRY_CALC_FAILED");
    }

    public ShendaMobileApiResponse confirmShendaOrder(ShendaConfirmOrderRequest request) {
        return callThirdParty("shenda.confirmOrder",
                () -> thirdPartyOrderClient.confirmShendaOrder(request),
                "ORDER_SHENDA_CONFIRM_FAILED");
    }

    public ShendaMobileApiResponse tryCalcShendaReturn(ShendaReturnGoodsRequest request) {
        return callThirdParty("shenda.tryCalcReturn",
                () -> thirdPartyOrderClient.tryCalcShendaReturn(request),
                "ORDER_SHENDA_RETURN_TRY_CALC_FAILED");
    }

    public ShendaMobileApiResponse confirmShendaReturn(ShendaReturnGoodsRequest request) {
        return callThirdParty("shenda.confirmReturn",
                () -> thirdPartyOrderClient.confirmShendaReturn(request),
                "ORDER_SHENDA_RETURN_CONFIRM_FAILED");
    }

    public ZhiyoubaoGatewayResponse sendZhiyoubaoCode(ZhiyoubaoSendCodeRequest request) {
        return callThirdParty("zhiyoubao.sendCode",
                () -> thirdPartyOrderClient.sendZhiyoubaoCode(request),
                "ORDER_ZHIYOUBAO_SEND_CODE_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoCheckStatus(String orderCode) {
        return callThirdParty("zhiyoubao.queryCheckStatus",
                () -> thirdPartyOrderClient.queryZhiyoubaoCheckStatus(orderCode),
                "ORDER_ZHIYOUBAO_CHECK_STATUS_FAILED");
    }

    public ZhiyoubaoGatewayResponse cancelZhiyoubaoOrder(String orderCode) {
        return callThirdParty("zhiyoubao.cancelOrder",
                () -> thirdPartyOrderClient.cancelZhiyoubaoOrder(orderCode),
                "ORDER_ZHIYOUBAO_CANCEL_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoCodeImage(String orderCode) {
        return callThirdParty("zhiyoubao.queryCodeImage",
                () -> thirdPartyOrderClient.queryZhiyoubaoCodeImage(orderCode),
                "ORDER_ZHIYOUBAO_CODE_IMAGE_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoOrder(String orderCode) {
        return callThirdParty("zhiyoubao.queryOrder",
                () -> thirdPartyOrderClient.queryZhiyoubaoOrder(orderCode),
                "ORDER_ZHIYOUBAO_QUERY_FAILED");
    }

    public ZhiyoubaoGatewayResponse returnZhiyoubaoTicket(ZhiyoubaoReturnTicketRequest request) {
        return callThirdParty("zhiyoubao.returnTicket",
                () -> thirdPartyOrderClient.returnZhiyoubaoTicket(request),
                "ORDER_ZHIYOUBAO_RETURN_FAILED");
    }

    public ZhiyoubaoGatewayResponse batchReturnZhiyoubaoTickets(List<ZhiyoubaoReturnTicketItem> request) {
        return callThirdParty("zhiyoubao.batchReturnTickets",
                () -> thirdPartyOrderClient.batchReturnZhiyoubaoTickets(request),
                "ORDER_ZHIYOUBAO_BATCH_RETURN_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoRetreatStatus(String retreatBatchNo) {
        return callThirdParty("zhiyoubao.queryRetreatStatus",
                () -> thirdPartyOrderClient.queryZhiyoubaoRetreatStatus(retreatBatchNo),
                "ORDER_ZHIYOUBAO_RETREAT_STATUS_FAILED");
    }

    public ZhiyoubaoGatewayResponse queryZhiyoubaoSubOrderCheckRecords(String subOrderCode) {
        return callThirdParty("zhiyoubao.querySubOrderCheckRecords",
                () -> thirdPartyOrderClient.queryZhiyoubaoSubOrderCheckRecords(subOrderCode),
                "ORDER_ZHIYOUBAO_CHECK_RECORDS_FAILED");
    }

    public ZhiyoubaoGatewayResponse cancelZhiyoubaoSpotOrder(String orderCode) {
        return callThirdParty("zhiyoubao.cancelSpotOrder",
                () -> thirdPartyOrderClient.cancelZhiyoubaoSpotOrder(orderCode),
                "ORDER_ZHIYOUBAO_SPOT_CANCEL_FAILED");
    }

    private <T> T callThirdParty(String operation, Supplier<ApiResponse<T>> supplier, String code) {
        log.info("order.thirdparty.call.start operation={}", operation);
        try {
            T data = requireOk(supplier.get(), code);
            log.info("order.thirdparty.call.success operation={} resultType={}",
                    operation, data == null ? "null" : data.getClass().getSimpleName());
            return data;
        } catch (RuntimeException exception) {
            log.warn("order.thirdparty.call.failed operation={} error={}",
                    operation, exception.getMessage(), exception);
            throw exception;
        }
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "三方服务调用失败" : response.message());
        }
        return response.data();
    }
}
