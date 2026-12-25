package com.example.hellokitty.order.runtime.ticket;

import com.example.hellokitty.order.runtime.verifier.TicketVerificationResponse;
import com.example.hellokitty.order.runtime.verifier.VerifyCouponRequest;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchRequest;
import com.example.hellokitty.order.runtime.ticket.TicketCalendarBatchResponse;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryDayUpdateRequest;
import com.example.hellokitty.order.runtime.ticket.TicketInventoryDayView;
import com.example.hellokitty.order.runtime.ticket.TicketProductAuditActionRequest;
import com.example.hellokitty.order.runtime.ticket.TicketProductAuditView;
import com.example.hellokitty.order.runtime.ticket.TicketProductStatusUpdateRequest;
import com.example.hellokitty.order.runtime.ticket.TicketProductUpsertRequest;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.runtime.ticket.TicketRuntimeRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 管理后台票务商品和库存业务入口。
 */
@Service
public class TicketRuntimeService {

    private final TicketRuntimeRepository ticketRuntimeRepository;

    public TicketRuntimeService(TicketRuntimeRepository ticketRuntimeRepository) {
        this.ticketRuntimeRepository = ticketRuntimeRepository;
    }

    @RateLimited(resource = "order-runtime-ticket-product-list")
    public PageResult<TicketProductView> products(
            String keyword,
            String publishStatus,
            String productType,
            String channel,
            int page,
            int size
    ) {
        return ticketRuntimeRepository.findProducts(keyword, publishStatus, productType, channel, page, size);
    }

    @RateLimited(resource = "order-runtime-ticket-product-list")
    public PageResult<TicketProductView> products(
            String keyword,
            String publishStatus,
            String productType,
            String categorySection,
            String channel,
            int page,
            int size
    ) {
        return ticketRuntimeRepository.findProducts(keyword, publishStatus, productType, categorySection, channel, page, size);
    }

    @RateLimited(resource = "order-runtime-ticket-product-list-by-statuses")
    public PageResult<TicketProductView> products(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String channel,
            int page,
            int size
    ) {
        return ticketRuntimeRepository.findProductsByPublishStatuses(keyword, publishStatuses, productType, channel, page, size);
    }

    @RateLimited(resource = "order-runtime-ticket-product-list-by-statuses")
    public PageResult<TicketProductView> products(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String categorySection,
            String channel,
            int page,
            int size
    ) {
        return ticketRuntimeRepository.findProductsByPublishStatuses(
                keyword,
                publishStatuses,
                productType,
                categorySection,
                channel,
                page,
                size
        );
    }

    @RateLimited(resource = "order-runtime-ticket-product-list-by-statuses")
    public PageResult<TicketProductView> products(
            String keyword,
            List<String> publishStatuses,
            String productType,
            String categorySection,
            String channel,
            LocalDate visitDate,
            int page,
            int size
    ) {
        return ticketRuntimeRepository.findProductsByPublishStatuses(
                keyword,
                publishStatuses,
                productType,
                categorySection,
                channel,
                visitDate,
                page,
                size
        );
    }

    @RateLimited(resource = "order-runtime-ticket-product-detail")
    public TicketProductView product(String id) {
        return ticketRuntimeRepository.findProduct(id);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-product-upsert")
    public TicketProductView createProduct(TicketProductUpsertRequest request) {
        return ticketRuntimeRepository.upsertProduct(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-product-update")
    public TicketProductView updateProduct(String id, TicketProductUpsertRequest request) {
        return ticketRuntimeRepository.upsertProduct(id, request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-product-status")
    public TicketProductView updateProductStatus(String id, TicketProductStatusUpdateRequest request) {
        return ticketRuntimeRepository.updateProductStatus(id, request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-product-submit-review")
    public TicketProductView submitProductReview(String id, TicketProductAuditActionRequest request) {
        return ticketRuntimeRepository.submitProductReview(id, request);
    }

    @RateLimited(resource = "order-runtime-ticket-audit-list")
    public PageResult<TicketProductAuditView> audits(String keyword, String auditStatus, int page, int size) {
        return ticketRuntimeRepository.audits(keyword, auditStatus, page, size);
    }

    @RateLimited(resource = "order-runtime-ticket-audit-detail")
    public TicketProductAuditView audit(String auditId) {
        return ticketRuntimeRepository.audit(auditId);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-audit-approve")
    public TicketProductView approveAudit(String auditId, TicketProductAuditActionRequest request) {
        return ticketRuntimeRepository.approveAudit(auditId, request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-audit-reject")
    public TicketProductView rejectAudit(String auditId, TicketProductAuditActionRequest request) {
        return ticketRuntimeRepository.rejectAudit(auditId, request);
    }

    @RateLimited(resource = "order-runtime-ticket-inventory-list")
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
        return ticketRuntimeRepository.findInventoryDays(productId, skuId, startDate, endDate, publishStatus, saleStatus, page, size);
    }

    @RateLimited(resource = "order-runtime-ticket-calendar-batch")
    public TicketCalendarBatchResponse inventoryCalendarBatch(TicketCalendarBatchRequest request) {
        return ticketRuntimeRepository.findInventoryCalendarBatch(request);
    }

    @RateLimited(resource = "order-runtime-ticket-booking-window")
    public TicketBookingWindowView bookingWindow() {
        return ticketRuntimeRepository.findBookingWindow();
    }

    @RateLimited(resource = "order-runtime-ticket-checkout-available-dates")
    public TicketCheckoutAvailableDatesResponse checkoutAvailableDates(TicketCheckoutAvailableDatesRequest request) {
        return ticketRuntimeRepository.findCheckoutAvailableDates(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-inventory-update")
    public TicketInventoryDayView updateInventoryDay(String id, TicketInventoryDayUpdateRequest request) {
        return ticketRuntimeRepository.updateInventoryDay(id, request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-inventory-batch-update")
    public TicketInventoryBatchUpdateResponse updateInventoryBatch(TicketInventoryBatchUpdateRequest request) {
        return ticketRuntimeRepository.updateInventoryBatch(request);
    }

    @RateLimited(resource = "order-runtime-ticket-instance-list")
    public PageResult<Map<String, Object>> instances(
            String ticketNo,
            String orderNo,
            String productId,
            String status,
            int page,
            int size
    ) {
        return ticketRuntimeRepository.instances(ticketNo, orderNo, productId, status, page, size);
    }

    @RateLimited(resource = "order-runtime-ticket-instance-detail")
    public Map<String, Object> instance(String ticketNo) {
        return ticketRuntimeRepository.instance(ticketNo);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-instance-void")
    public Map<String, Object> voidInstance(String ticketNo, Map<String, Object> request) {
        return ticketRuntimeRepository.voidInstance(ticketNo, request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-instance-resend")
    public Map<String, Object> resendInstance(String ticketNo) {
        return ticketRuntimeRepository.resendInstance(ticketNo);
    }

    @RateLimited(resource = "order-runtime-ticket-verification-list")
    public PageResult<Map<String, Object>> verifications(String keyword, String status, int page, int size) {
        return ticketRuntimeRepository.verifications(keyword, status, page, size);
    }

    @RateLimited(resource = "order-runtime-ticket-annual-card-list")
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
        return ticketRuntimeRepository.annualCards(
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

    @RateLimited(resource = "order-runtime-ticket-annual-card-detail")
    public Map<String, Object> annualCard(String cardId) {
        return ticketRuntimeRepository.annualCard(cardId);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-annual-card-activate")
    public Map<String, Object> activateAnnualCard(String cardId, Map<String, Object> request) {
        return ticketRuntimeRepository.activateAnnualCard(cardId, request);
    }

    @RateLimited(resource = "order-runtime-mini-program-annual-card-list")
    public Map<String, Object> miniProgramAnnualCards(String memberNo, String externalUserId, String status, int page, int size) {
        return ticketRuntimeRepository.miniProgramAnnualCards(memberNo, externalUserId, status, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-verification-manual")
    public Map<String, Object> manualVerify(Map<String, Object> request) {
        return ticketRuntimeRepository.manualVerify(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-ticket-verification-device")
    public TicketVerificationResponse verifyByDevice(VerifyCouponRequest request) {
        return ticketRuntimeRepository.deviceVerify(request);
    }

    @RateLimited(resource = "order-runtime-ticket-verification-device-list")
    public List<TicketVerificationResponse> deviceVerificationRecords(
            String deviceNo,
            LocalDate verificationDate,
            int page,
            int pageSize
    ) {
        return ticketRuntimeRepository.deviceVerificationRecords(deviceNo, verificationDate, page, pageSize);
    }
}
