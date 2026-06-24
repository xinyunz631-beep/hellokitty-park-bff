package com.example.hellokitty.thirdparty.client.order;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.thirdparty.dto.order.ZhiyoubaoOrderStatusCallbackRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 三方服务回调 order-service 的智游宝票务状态内部客户端。
 */
@FeignClient(name = "hellokitty-park-order-service", path = "/api/order/thirdparty/zhiyoubao/callback")
public interface OrderZhiyoubaoCallbackClient {

    /**
     * 将智游宝订单状态回调转交 order-service 记录票券是否已使用。
     */
    @PostMapping("/order-status")
    ApiResponse<OrderOperationResponse> orderStatus(@RequestBody ZhiyoubaoOrderStatusCallbackRequest request);
}
