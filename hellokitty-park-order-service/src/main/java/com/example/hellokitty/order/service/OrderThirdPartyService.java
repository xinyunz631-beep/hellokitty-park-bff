package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.order.client.ThirdPartyOrderClient;
import com.example.hellokitty.order.dto.thirdparty.chuanglan.ChuanglanSmsSendResponse;
import com.example.hellokitty.order.dto.thirdparty.chuanglan.ChuanglanTicketIssueFailedSmsRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMethodCallRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoCodeImagesResponse;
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

    public ShendaMobileApiResponse callShendaMethod(ShendaMethodCallRequest request) {
        return callThirdParty("shenda.callMethod",
                () -> thirdPartyOrderClient.callShendaMethod(request),
                "ORDER_SHENDA_METHOD_FAILED");
    }

    public ShendaMobileApiResponse uploadShendaBill(ShendaBillUploadRequest request) {
        return callThirdParty("shenda.uploadBill",
                () -> thirdPartyOrderClient.uploadShendaBill(request),
                "ORDER_SHENDA_BILL_UPLOAD_FAILED");
    }

    public ChuanglanSmsSendResponse sendChuanglanTicketIssueFailedSms(ChuanglanTicketIssueFailedSmsRequest request) {
        return callThirdParty("chuanglan.ticketIssueFailedSms",
                () -> thirdPartyOrderClient.sendChuanglanTicketIssueFailedSms(request),
                "ORDER_CHUANGLAN_TICKET_ISSUE_FAILED_SMS_FAILED");
    }

    public ZhiyoubaoGatewayResponse sendZhiyoubaoCode(ZhiyoubaoSendCodeRequest request) {
        return callThirdParty("zhiyoubao.sendCode",
                () -> thirdPartyOrderClient.sendZhiyoubaoCode(request),
                "ORDER_ZHIYOUBAO_SEND_CODE_FAILED");
    }

    /**
     * 触发智游宝为已出票订单发送短信；模板编码为空时使用智游宝默认短信模板。
     */
    public ZhiyoubaoGatewayResponse sendZhiyoubaoSms(String orderCode, String templateCode) {
        return callThirdParty("zhiyoubao.sendSms",
                () -> thirdPartyOrderClient.sendZhiyoubaoSms(orderCode, templateCode),
                "ORDER_ZHIYOUBAO_SEND_SMS_FAILED");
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

    public ZhiyoubaoCodeImagesResponse queryZhiyoubaoCodeImages(String orderCode) {
        return callThirdParty("zhiyoubao.queryCodeImages",
                () -> thirdPartyOrderClient.queryZhiyoubaoCodeImages(orderCode),
                "ORDER_ZHIYOUBAO_CODE_IMAGES_FAILED");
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
            log.error("order.thirdparty.call.failed operation={} error={}",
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
