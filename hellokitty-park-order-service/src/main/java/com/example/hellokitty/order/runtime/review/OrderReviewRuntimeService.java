package com.example.hellokitty.order.runtime.review;

import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * 小程序订单评价运行态服务。
 */
@Service
public class OrderReviewRuntimeService {

    private final OrderReviewRuntimeRepository orderReviewRuntimeRepository;

    public OrderReviewRuntimeService(OrderReviewRuntimeRepository orderReviewRuntimeRepository) {
        this.orderReviewRuntimeRepository = orderReviewRuntimeRepository;
    }

    @RateLimited(resource = "order-runtime-mini-program-order-review-list")
    public PageResult<Map<String, Object>> reviews(
            String memberNo,
            String orderNo,
            String itemId,
            String businessType,
            String reviewStatus,
            int page,
            int size
    ) {
        return orderReviewRuntimeRepository.reviews(memberNo, orderNo, itemId, businessType, reviewStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mini-program-order-review-create")
    public Map<String, Object> createReview(Map<String, Object> request) {
        return orderReviewRuntimeRepository.createReview(request);
    }
}
