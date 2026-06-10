package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductStatusUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductUpsertRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.repository.TicketAdminRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    @RateLimited(resource = "admin-config-ticket-product-status")
    public TicketProductView updateProductStatus(String id, TicketProductStatusUpdateRequest request) {
        return ticketAdminRepository.updateProductStatus(id, request);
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
}
