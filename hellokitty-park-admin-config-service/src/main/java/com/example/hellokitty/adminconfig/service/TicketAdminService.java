package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.verifier.CouponVerificationResponse;
import com.example.hellokitty.adminconfig.dto.verifier.VerifyCouponRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductAuditActionRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductAuditView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductSortRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductSortResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductUpsertRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.repository.TicketAdminRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 管理后台票务商品和库存业务入口。
 */
@Service
public class TicketAdminService {

    private final TicketAdminRepository ticketAdminRepository;

    public TicketAdminService(TicketAdminRepository ticketAdminRepository) {
        this.ticketAdminRepository = ticketAdminRepository;
    }

    @RateLimited(resource = "admin-config-ticket-product-list")
    public PageResult<TicketProductView> products(
            String keyword,
            String publishStatus,
            String productType,
            String channel,
            int page,
            int size
    ) {
        return ticketAdminRepository.findProducts(keyword, publishStatus, productType, channel, page, size);
    }

    @RateLimited(resource = "admin-config-ticket-product-list")
    public PageResult<TicketProductView> products(
            String keyword,
            String publishStatus,
            String productType,
            String categorySection,
            String channel,
            int page,
            int size
    ) {
        return ticketAdminRepository.findProducts(keyword, publishStatus, productType, categorySection, channel, page, size);
    }

    @RateLimited(resource = "admin-config-ticket-product-list-by-statuses")
    public PageResult<TicketProductView> products(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String channel,
            int page,
            int size
    ) {
        return ticketAdminRepository.findProductsByPublishStatuses(keyword, publishStatuses, productType, channel, page, size);
    }

    @RateLimited(resource = "admin-config-ticket-product-list-by-statuses")
    public PageResult<TicketProductView> products(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String categorySection,
            String channel,
            int page,
            int size
    ) {
        return ticketAdminRepository.findProductsByPublishStatuses(
                keyword,
                publishStatuses,
                productType,
                categorySection,
                channel,
                page,
                size
        );
    }

    @RateLimited(resource = "admin-config-ticket-product-detail")
    public TicketProductView product(String id) {
        return ticketAdminRepository.findProduct(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-product-upsert")
    public TicketProductView createProduct(TicketProductUpsertRequest request) {
        return ticketAdminRepository.upsertProduct(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-product-update")
    public TicketProductView updateProduct(String id, TicketProductUpsertRequest request) {
        return ticketAdminRepository.upsertProduct(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-product-sort")
    public TicketProductSortResponse sortProducts(TicketProductSortRequest request, String operator) {
        return ticketAdminRepository.sortProducts(
                request == null ? null : request.orderedIds(),
                operator
        );
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-product-status")
    public TicketProductView updateProductStatus(String id, TicketProductStatusUpdateRequest request) {
        return ticketAdminRepository.updateProductStatus(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-product-submit-review")
    public TicketProductView submitProductReview(String id, TicketProductAuditActionRequest request) {
        return ticketAdminRepository.submitProductReview(id, request);
    }

    @RateLimited(resource = "admin-config-ticket-audit-list")
    public PageResult<TicketProductAuditView> audits(String keyword, String auditStatus, int page, int size) {
        return ticketAdminRepository.audits(keyword, auditStatus, page, size);
    }

    @RateLimited(resource = "admin-config-ticket-audit-detail")
    public TicketProductAuditView audit(String auditId) {
        return ticketAdminRepository.audit(auditId);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-audit-approve")
    public TicketProductView approveAudit(String auditId, TicketProductAuditActionRequest request) {
        return ticketAdminRepository.approveAudit(auditId, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-audit-reject")
    public TicketProductView rejectAudit(String auditId, TicketProductAuditActionRequest request) {
        return ticketAdminRepository.rejectAudit(auditId, request);
    }

    @RateLimited(resource = "admin-config-ticket-inventory-list")
    public PageResult<TicketInventoryDayView> inventoryDays(
            String productId,
            String skuId,
            String startDate,
            String endDate,
            String publishStatus,
            String saleStatus,
            int page,
            int size
    ) {
        return ticketAdminRepository.findInventoryDays(productId, skuId, startDate, endDate, publishStatus, saleStatus, page, size);
    }

    @RateLimited(resource = "admin-config-ticket-calendar-batch")
    public TicketCalendarBatchResponse inventoryCalendarBatch(TicketCalendarBatchRequest request) {
        return ticketAdminRepository.findInventoryCalendarBatch(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-inventory-update")
    public TicketInventoryDayView updateInventoryDay(String id, TicketInventoryDayUpdateRequest request) {
        return ticketAdminRepository.updateInventoryDay(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-inventory-batch-update")
    public TicketInventoryBatchUpdateResponse updateInventoryBatch(TicketInventoryBatchUpdateRequest request) {
        return ticketAdminRepository.updateInventoryBatch(request);
    }

    @RateLimited(resource = "admin-config-ticket-instance-list")
    public PageResult<Map<String, Object>> instances(
            String ticketNo,
            String orderNo,
            String productId,
            String status,
            int page,
            int size
    ) {
        return ticketAdminRepository.instances(ticketNo, orderNo, productId, status, page, size);
    }

    @RateLimited(resource = "admin-config-ticket-instance-detail")
    public Map<String, Object> instance(String ticketNo) {
        return ticketAdminRepository.instance(ticketNo);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-instance-void")
    public Map<String, Object> voidInstance(String ticketNo, Map<String, Object> request) {
        return voidInstance(ticketNo, request, null);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-instance-void")
    public Map<String, Object> voidInstance(String ticketNo, Map<String, Object> request, String operator) {
        return ticketAdminRepository.voidInstance(ticketNo, request, operator);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-instance-resend")
    public Map<String, Object> resendInstance(String ticketNo) {
        return resendInstance(ticketNo, null);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-instance-resend")
    public Map<String, Object> resendInstance(String ticketNo, String operator) {
        return ticketAdminRepository.resendInstance(ticketNo, operator);
    }

    @RateLimited(resource = "admin-config-ticket-verification-list")
    public PageResult<Map<String, Object>> verifications(
            String keyword,
            String status,
            String productType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return ticketAdminRepository.verifications(keyword, status, productType, startAt, endAt, page, size);
    }

    @RateLimited(resource = "admin-config-ticket-annual-card-list")
    public PageResult<Map<String, Object>> annualCards(
            String keyword,
            String mobile,
            String idCard,
            String orderNo,
            String memberNo,
            String externalUserId,
            String cardNo,
            String status,
            String productCode,
            String createdAtStart,
            String createdAtEnd,
            String activatedAtStart,
            String activatedAtEnd,
            int page,
            int size
    ) {
        return ticketAdminRepository.annualCards(
                keyword,
                mobile,
                idCard,
                orderNo,
                memberNo,
                externalUserId,
                cardNo,
                status,
                productCode,
                createdAtStart,
                createdAtEnd,
                activatedAtStart,
                activatedAtEnd,
                page,
                size
        );
    }

    @RateLimited(resource = "admin-config-ticket-annual-card-detail")
    public Map<String, Object> annualCard(String cardId) {
        return ticketAdminRepository.annualCard(cardId);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-annual-card-activate")
    public Map<String, Object> activateAnnualCard(String cardId, Map<String, Object> request) {
        return activateAnnualCard(cardId, request, null);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-annual-card-activate")
    public Map<String, Object> activateAnnualCard(String cardId, Map<String, Object> request, String operator) {
        return ticketAdminRepository.activateAnnualCard(cardId, request, operator);
    }

    @RateLimited(resource = "admin-config-mini-program-annual-card-list")
    public Map<String, Object> miniProgramAnnualCards(String memberNo, String externalUserId, String status, int page, int size) {
        return ticketAdminRepository.miniProgramAnnualCards(memberNo, externalUserId, status, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-verification-manual")
    public Map<String, Object> manualVerify(Map<String, Object> request) {
        return manualVerify(request, null);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-verification-manual")
    public Map<String, Object> manualVerify(Map<String, Object> request, String operator) {
        return ticketAdminRepository.manualVerify(request, operator);
    }

    @Transactional
    @RateLimited(resource = "admin-config-ticket-verification-device")
    public CouponVerificationResponse verifyByDevice(VerifyCouponRequest request) {
        return ticketAdminRepository.deviceVerify(request);
    }

    @RateLimited(resource = "admin-config-ticket-verification-device-list")
    public List<CouponVerificationResponse> deviceVerificationRecords(String deviceNo, int page, int pageSize) {
        return ticketAdminRepository.deviceVerificationRecords(deviceNo, page, pageSize);
    }
}
