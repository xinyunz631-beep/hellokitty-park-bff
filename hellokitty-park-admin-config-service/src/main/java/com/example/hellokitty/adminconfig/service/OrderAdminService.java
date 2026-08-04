package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessSessionRoleView;
import com.example.hellokitty.adminconfig.dto.order.AdminOrderPageResult;
import com.example.hellokitty.adminconfig.dto.order.AdminReconciliationPageResult;
import com.example.hellokitty.adminconfig.dto.order.OrderSensitiveInfoRevealView;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.repository.OrderAdminRepository;
import com.example.hellokitty.adminconfig.repository.OrderAdminRepository.ExportFileDownload;
import com.example.hellokitty.adminconfig.security.AdminConsoleOperators;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 管理后台订单中心业务入口。
 */
@Service
public class OrderAdminService {

    private static final Map<String, String> ROLE_ORDER_BUSINESS_TYPES = Map.of(
            "MALL_OPERATOR", "mall",
            "HOTEL_OPERATOR", "hotel",
            "TICKET_OPERATOR", "ticket"
    );

    private static final Set<String> ORDER_BUSINESS_TYPES = Set.of("ticket", "mall", "hotel", "dining");

    private static final Set<String> ORDER_SENSITIVE_REQUIRED_PERMISSIONS = Set.of(
            "API_ADMIN_ORDER_READ",
            "ORDER_SENSITIVE_VIEW",
            "API_ADMIN_ORDER_SENSITIVE_READ"
    );

    private final OrderAdminRepository orderAdminRepository;

    private final AdminAccessRepository adminAccessRepository;

    public OrderAdminService(
            OrderAdminRepository orderAdminRepository,
            AdminAccessRepository adminAccessRepository
    ) {
        this.orderAdminRepository = orderAdminRepository;
        this.adminAccessRepository = adminAccessRepository;
    }

    @RateLimited(resource = "admin-config-order-list")
    public AdminOrderPageResult<Map<String, Object>> orders(
            AdminConsoleUser user,
            String keyword,
            String businessType,
            String productType,
            String orderStatus,
            String channel,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orderAdminRepository.orders(
                keyword,
                businessType,
                productType,
                orderStatus,
                channel,
                startAt,
                endAt,
                page,
                size,
                roleLimitedBusinessTypes(user, businessType)
        );
    }

    @RateLimited(resource = "admin-config-order-list")
    public AdminOrderPageResult<Map<String, Object>> orders(
            String keyword,
            String businessType,
            String productType,
            String orderStatus,
            String channel,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orderAdminRepository.orders(keyword, businessType, productType, orderStatus, channel, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-order-detail")
    public Map<String, Object> order(String id) {
        return orderAdminRepository.order(id);
    }

    @RateLimited(resource = "admin-config-order-detail")
    public Map<String, Object> order(AdminConsoleUser user, String id) {
        return orderAdminRepository.order(id, roleLimitedBusinessTypes(user, null));
    }

    @RateLimited(resource = "admin-config-order-sensitive-info-reveal")
    public OrderSensitiveInfoRevealView revealSensitiveInfo(AdminConsoleUser user, String id, String field) {
        assertTicketSensitiveRole(user);
        return orderAdminRepository.revealSensitiveInfo(id, field);
    }

    @RateLimited(resource = "admin-config-order-aftersale-list")
    public PageResult<Map<String, Object>> aftersales(
            String keyword,
            String businessType,
            String aftersaleType,
            String aftersaleStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orderAdminRepository.aftersales(keyword, businessType, aftersaleType, aftersaleStatus, startAt, endAt, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-aftersale-audit")
    public Map<String, Object> auditAftersale(
            AdminConsoleUser user,
            String id,
            Map<String, Object> request
    ) {
        if (user == null) {
            throw new BizException("ADMIN_AUTH_ACCESS_DENIED", "未获取到当前登录账号");
        }
        return orderAdminRepository.auditAftersale(
                id,
                request,
                AdminConsoleOperators.operatorName(user)
        );
    }

    @RateLimited(resource = "admin-config-order-logistics-list")
    public PageResult<Map<String, Object>> logistics(
            String keyword,
            String businessType,
            String statusText,
            String logisticsStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orderAdminRepository.logistics(keyword, businessType, statusText, logisticsStatus, startAt, endAt, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-logistics-update")
    public Map<String, Object> updateLogistics(String id, Map<String, Object> request) {
        return orderAdminRepository.updateLogistics(id, request);
    }

    @RateLimited(resource = "admin-config-order-review-list")
    public PageResult<Map<String, Object>> reviews(
            String keyword,
            String businessType,
            String reviewStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orderAdminRepository.reviews(keyword, businessType, reviewStatus, startAt, endAt, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-review-status")
    public Map<String, Object> updateReview(String id, Map<String, Object> request) {
        return orderAdminRepository.updateReview(id, request);
    }

    @RateLimited(resource = "admin-config-mini-program-order-review-list")
    public PageResult<Map<String, Object>> miniProgramReviews(
            String memberNo,
            String orderNo,
            String itemId,
            String businessType,
            String reviewStatus,
            int page,
            int size
    ) {
        return orderAdminRepository.miniProgramReviews(memberNo, orderNo, itemId, businessType, reviewStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mini-program-order-review-create")
    public Map<String, Object> createMiniProgramReview(Map<String, Object> request) {
        return orderAdminRepository.createMiniProgramReview(request);
    }

    @RateLimited(resource = "admin-config-analytics-insight-list")
    public PageResult<Map<String, Object>> analyticsInsights(String keyword, String category, String status) {
        return orderAdminRepository.analyticsInsights(keyword, category, status);
    }

    @RateLimited(resource = "admin-config-dashboard-overview")
    public Map<String, Object> dashboardOverview() {
        return orderAdminRepository.dashboardOverview();
    }

    @RateLimited(resource = "admin-config-order-workbench")
    public Map<String, Object> workbench(String startAt, String endAt, String businessType, String channel) {
        return orderAdminRepository.workbench(startAt, endAt, businessType, channel);
    }

    @RateLimited(resource = "admin-config-order-timeline")
    public Map<String, Object> timeline(String id) {
        return orderAdminRepository.timeline(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-remark")
    public Map<String, Object> addRemark(String id, Map<String, Object> request) {
        return orderAdminRepository.addRemark(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-system-remark")
    public Map<String, Object> updateSystemRemark(AdminConsoleUser user, String id, Map<String, Object> request) {
        return orderAdminRepository.updateSystemRemark(
                id,
                withOperator(user, request),
                roleLimitedBusinessTypes(user, null)
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-room-notice-action")
    public Map<String, Object> recordRoomNoticeAction(AdminConsoleUser user, String id, Map<String, Object> request) {
        return orderAdminRepository.recordRoomNoticeAction(
                id,
                withOperator(user, request),
                roleLimitedBusinessTypes(user, null)
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-cancel")
    public Map<String, Object> cancelOrder(String id, Map<String, Object> request) {
        return orderAdminRepository.cancelOrder(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-manual-refund")
    public Map<String, Object> manualRefund(String id, Map<String, Object> request) {
        return orderAdminRepository.manualRefund(id, request);
    }

    @RateLimited(resource = "admin-config-order-coupons")
    public Map<String, Object> orderCoupons(String id) {
        return orderAdminRepository.orderCoupons(id);
    }

    @RateLimited(resource = "admin-config-order-payment-events")
    public Map<String, Object> paymentEvents(String id) {
        return orderAdminRepository.paymentEvents(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-risk")
    public Map<String, Object> updateRisk(String id, Map<String, Object> request) {
        return orderAdminRepository.updateRisk(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-risk-update")
    public Map<String, Object> updateRiskRecord(String riskId, Map<String, Object> request) {
        return orderAdminRepository.updateRiskRecord(riskId, request);
    }

    @RateLimited(resource = "admin-config-order-risk-list")
    public PageResult<Map<String, Object>> risks(
            String keyword,
            String businessType,
            String riskLevel,
            String riskStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orderAdminRepository.risks(keyword, businessType, riskLevel, riskStatus, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-order-reconciliation-list")
    public AdminReconciliationPageResult<Map<String, Object>> reconciliation(
            String keyword,
            String businessType,
            String channel,
            String paymentStatus,
            String refundStatus,
            String reconciliationStatus,
            String startAt,
            String endAt,
            String refundStartAt,
            String refundEndAt,
            int page,
            int size
    ) {
        return orderAdminRepository.reconciliation(
                keyword,
                businessType,
                channel,
                paymentStatus,
                refundStatus,
                reconciliationStatus,
                startAt,
                endAt,
                refundStartAt,
                refundEndAt,
                page,
                size
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-reconciliation-export")
    public Map<String, Object> createReconciliationExport(Map<String, Object> request) {
        return orderAdminRepository.createReconciliationExport(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-order-reconciliation-export")
    public Map<String, Object> createReconciliationExport(AdminConsoleUser user, Map<String, Object> request) {
        return orderAdminRepository.createReconciliationExport(
                withOperator(user, request),
                roleLimitedBusinessTypes(user, null)
        );
    }

    @RateLimited(resource = "admin-config-order-reconciliation-export-task-list")
    public PageResult<Map<String, Object>> reconciliationExportTasks(
            String keyword,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orderAdminRepository.reconciliationExportTasks(keyword, status, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-order-reconciliation-export-task-download")
    public Map<String, Object> downloadReconciliationExportTask(String taskId) {
        return orderAdminRepository.downloadReconciliationExportTask(taskId);
    }

    @RateLimited(resource = "admin-config-order-reconciliation-export-task-file")
    public ExportFileDownload reconciliationExportTaskFile(String taskId) {
        return orderAdminRepository.reconciliationExportTaskFile(taskId);
    }

    @RateLimited(resource = "admin-config-order-ticket-verification-list")
    public PageResult<Map<String, Object>> ticketVerifications(String keyword, String status, String startAt, String endAt, int page, int size) {
        return orderAdminRepository.ticketVerifications(keyword, status, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-order-hotel-stay-list")
    public PageResult<Map<String, Object>> hotelStays(
            String keyword,
            String stayStatus,
            String checkInDate,
            String checkOutDate,
            int page,
            int size
    ) {
        return orderAdminRepository.hotelStays(keyword, stayStatus, checkInDate, checkOutDate, page, size);
    }

    private Map<String, Object> withOperator(AdminConsoleUser user, Map<String, Object> request) {
        Map<String, Object> payload = new LinkedHashMap<>(request == null ? Map.of() : request);
        payload.put("operator", AdminConsoleOperators.operatorName(user));
        return payload;
    }

    private List<String> roleLimitedBusinessTypes(AdminConsoleUser user, String requestedBusinessType) {
        if (user == null || user.superAdmin()) {
            return null;
        }
        LinkedHashSet<String> businessTypes = new LinkedHashSet<>();
        for (AdminAccessSessionRoleView role : adminAccessRepository.findAccountSession(user.accountNo()).roles()) {
            if (!"ENABLED".equals(role.status())) {
                continue;
            }
            String roleCode = role.roleCode() == null ? "" : role.roleCode().trim().toUpperCase(Locale.ROOT);
            String businessType = ROLE_ORDER_BUSINESS_TYPES.get(roleCode);
            if (businessType != null) {
                businessTypes.add(businessType);
            }
        }
        if (businessTypes.isEmpty()) {
            return null;
        }
        String normalizedRequested = supportedBusinessType(requestedBusinessType);
        if (normalizedRequested == null) {
            return List.copyOf(businessTypes);
        }
        return businessTypes.contains(normalizedRequested) ? List.of(normalizedRequested) : List.of();
    }

    private void assertTicketSensitiveRole(AdminConsoleUser user) {
        if (user != null && user.superAdmin()) {
            return;
        }
        if (user == null) {
            throw new BizException("ADMIN_AUTH_ACCESS_DENIED", "没有票务订单敏感信息查看权限");
        }
        boolean ticketOperator = adminAccessRepository.findAccountSession(user.accountNo()).roles().stream()
                .filter(role -> "ENABLED".equals(role.status()))
                .map(AdminAccessSessionRoleView::roleCode)
                .filter(StringUtils::hasText)
                .map(roleCode -> roleCode.trim().toUpperCase(Locale.ROOT))
                .anyMatch("TICKET_OPERATOR"::equals);
        Set<String> permissionCodes = adminAccessRepository.findPermissionCodesByAccount(user.accountNo());
        if (ticketOperator && permissionCodes.containsAll(ORDER_SENSITIVE_REQUIRED_PERMISSIONS)) {
            return;
        }
        throw new BizException("ADMIN_AUTH_ACCESS_DENIED", "没有票务订单敏感信息查看权限");
    }

    private String supportedBusinessType(String businessType) {
        if (!StringUtils.hasText(businessType) || "all".equalsIgnoreCase(businessType.trim())) {
            return null;
        }
        String normalized = businessType.trim();
        return ORDER_BUSINESS_TYPES.contains(normalized) ? normalized : null;
    }
}
