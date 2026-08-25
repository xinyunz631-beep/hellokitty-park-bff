package com.example.hellokitty.adminconfig.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.order.OrderRefundRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 后台配置服务调用订单服务的内部客户端。
 */
@FeignClient(name = "hellokitty-park-order-service", path = "/api/order")
public interface AdminOrderClient {

    @PostMapping("/orders/{orderNo}/refunds")
    ApiResponse<Map<String, Object>> refund(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestParam(value = "operatorType", required = false) String operatorType,
            @RequestParam(value = "operatorId", required = false) String operatorId,
            @RequestBody OrderRefundRequest request
    );

    @PostMapping("/orders/{orderNo}/refund-applications")
    ApiResponse<Map<String, Object>> createRefundApplication(
            @PathVariable("orderNo") String orderNo,
            @RequestParam("userId") String userId,
            @RequestParam(value = "source", required = false, defaultValue = "admin-manual-refund") String source,
            @RequestBody OrderRefundRequest request
    );

    @PostMapping("/orders/{orderNo}/refund-applications/{recordId}/reject")
    ApiResponse<Map<String, Object>> rejectRefundApplication(
            @PathVariable("orderNo") String orderNo,
            @PathVariable("recordId") String recordId,
            @RequestParam("userId") String userId,
            @RequestParam(value = "remark", required = false) String remark
    );
}
