package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.repository.OrderAdminRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * 管理后台订单中心业务入口。
 */
@Service
public class OrderAdminService {

    private final OrderAdminRepository orderAdminRepository;

    public OrderAdminService(OrderAdminRepository orderAdminRepository) {
        this.orderAdminRepository = orderAdminRepository;
    }

    @RateLimited(resource = "admin-config-order-list")
    public PageResult<Map<String, Object>> orders(String keyword, String businessType, String orderStatus, String channel, int page, int size) {
        return orderAdminRepository.orders(keyword, businessType, orderStatus, channel, page, size);
    }

    @RateLimited(resource = "admin-config-order-detail")
    public Map<String, Object> order(String id) {
        return orderAdminRepository.order(id);
    }

    @RateLimited(resource = "admin-config-order-aftersale-list")
    public PageResult<Map<String, Object>> aftersales(
            String keyword,
            String businessType,
            String aftersaleType,
            String aftersaleStatus,
            int page,
            int size
    ) {
        return orderAdminRepository.aftersales(keyword, businessType, aftersaleType, aftersaleStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-aftersale-audit")
    public Map<String, Object> auditAftersale(String id, Map<String, Object> request) {
        return orderAdminRepository.auditAftersale(id, request);
    }

    @RateLimited(resource = "admin-config-order-logistics-list")
    public PageResult<Map<String, Object>> logistics(
            String keyword,
            String businessType,
            String statusText,
            String logisticsStatus,
            int page,
            int size
    ) {
        return orderAdminRepository.logistics(keyword, businessType, statusText, logisticsStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-logistics-update")
    public Map<String, Object> updateLogistics(String id, Map<String, Object> request) {
        return orderAdminRepository.updateLogistics(id, request);
    }

    @RateLimited(resource = "admin-config-order-review-list")
    public PageResult<Map<String, Object>> reviews(String keyword, String businessType, String reviewStatus, int page, int size) {
        return orderAdminRepository.reviews(keyword, businessType, reviewStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-review-status")
    public Map<String, Object> updateReview(String id, Map<String, Object> request) {
        return orderAdminRepository.updateReview(id, request);
    }

    @RateLimited(resource = "admin-config-analytics-insight-list")
    public PageResult<Map<String, Object>> analyticsInsights(String keyword, String category, String status) {
        return orderAdminRepository.analyticsInsights(keyword, category, status);
    }
}
