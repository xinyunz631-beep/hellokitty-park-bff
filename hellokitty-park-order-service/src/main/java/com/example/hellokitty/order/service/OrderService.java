package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderCreateRequest;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 订单业务入口，由 BFF 通过 Bean 直接注入调用。
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /**
     * 返回用于聚合检查的轻量模块状态。
     */
    @RateLimited(resource = "order-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-order-service", "UP");
    }

    @Transactional
    public OrderView create(OrderCreateRequest request) {
        return orderRepository.create(request);
    }

    public OrderView detail(String userId, String orderNo) {
        return orderRepository.findDetail(userId, orderNo)
                .orElseThrow(() -> new BizException("ORDER_NOT_FOUND", "订单不存在"));
    }

    public List<OrderView> list(String userId, String sceneType) {
        return orderRepository.findUserOrders(userId, sceneType);
    }
}
