package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.mall.MallAdminRecords;
import com.example.hellokitty.adminconfig.repository.MallAdminRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理后台商城中心业务入口。
 */
@Service
public class MallAdminService {

    private final MallAdminRepository mallAdminRepository;

    public MallAdminService(MallAdminRepository mallAdminRepository) {
        this.mallAdminRepository = mallAdminRepository;
    }

    @RateLimited(resource = "admin-config-mall-product-list")
    public PageResult<MallAdminRecords.ProductView> products(
            String keyword,
            String publishStatus,
            String saleStatus,
            String productType,
            String businessScope,
            String shelfStatus,
            String healthFlag,
            String categoryId,
            String merchantId,
            String channel,
            String updatedStartAt,
            String updatedEndAt,
            int page,
            int size
    ) {
        return mallAdminRepository.findProducts(
                keyword,
                publishStatus,
                saleStatus,
                productType,
                businessScope,
                shelfStatus,
                healthFlag,
                categoryId,
                merchantId,
                channel,
                updatedStartAt,
                updatedEndAt,
                page,
                size
        );
    }

    @RateLimited(resource = "admin-config-mall-product-detail")
    public MallAdminRecords.ProductView product(String id) {
        return mallAdminRepository.findProduct(id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-product-create")
    public MallAdminRecords.ProductView createProduct(MallAdminRecords.ProductUpsertRequest request) {
        return mallAdminRepository.upsertProduct(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-product-update")
    public MallAdminRecords.ProductView updateProduct(String id, MallAdminRecords.ProductUpsertRequest request) {
        return mallAdminRepository.upsertProduct(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-product-status")
    public MallAdminRecords.ProductView updateProductStatus(String id, MallAdminRecords.ProductStatusUpdateRequest request) {
        return mallAdminRepository.updateProductStatus(id, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-product-operation")
    public MallAdminRecords.ProductView operateProduct(String id, MallAdminRecords.OperationRequest request) {
        return mallAdminRepository.operateProduct(id, request);
    }

    @RateLimited(resource = "admin-config-mall-product-publish-check")
    public MallAdminRecords.PublishCheckResult checkProductPublish(String id) {
        return mallAdminRepository.checkProductPublish(id);
    }

    @RateLimited(resource = "admin-config-mall-category-list")
    public PageResult<MallAdminRecords.CategoryView> categories(String keyword, String publishStatus, int page, int size) {
        return mallAdminRepository.findCategories(keyword, publishStatus, page, size);
    }

    @RateLimited(resource = "admin-config-mall-category-tree")
    public PageResult<MallAdminRecords.CategoryView> categoryTree(String keyword, String publishStatus, int page, int size) {
        return mallAdminRepository.findCategories(keyword, publishStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-category-upsert")
    public MallAdminRecords.CategoryView upsertCategory(MallAdminRecords.CategoryUpsertRequest request) {
        return mallAdminRepository.upsertCategory(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-category-operation")
    public MallAdminRecords.CategoryView operateCategory(String id, MallAdminRecords.OperationRequest request) {
        return mallAdminRepository.operateCategory(id, request);
    }

    @RateLimited(resource = "admin-config-mall-recommendation-list")
    public PageResult<MallAdminRecords.RecommendationView> recommendations(String keyword, String publishStatus, String placement, int page, int size) {
        return mallAdminRepository.findRecommendations(keyword, publishStatus, placement, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-recommendation-upsert")
    public MallAdminRecords.RecommendationView upsertRecommendation(MallAdminRecords.RecommendationUpsertRequest request) {
        return mallAdminRepository.upsertRecommendation(request);
    }

    @RateLimited(resource = "admin-config-mall-gift-list")
    public PageResult<MallAdminRecords.GiftRuleView> giftRules(
            String keyword,
            String publishStatus,
            String conditionType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return mallAdminRepository.findGiftRules(keyword, publishStatus, conditionType, startAt, endAt, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-gift-upsert")
    public MallAdminRecords.GiftRuleView upsertGiftRule(MallAdminRecords.GiftRuleUpsertRequest request) {
        return mallAdminRepository.upsertGiftRule(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-gift-status")
    public MallAdminRecords.GiftRuleView updateGiftRuleStatus(String id, MallAdminRecords.ProductStatusUpdateRequest request) {
        return mallAdminRepository.updateGiftRuleStatus(id, request);
    }

    @RateLimited(resource = "admin-config-mall-inventory-list")
    public PageResult<MallAdminRecords.InventoryRecordView> inventory(String keyword, String publishStatus, int page, int size) {
        return mallAdminRepository.findInventory(keyword, publishStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "admin-config-mall-inventory-update")
    public MallAdminRecords.InventoryRecordView updateInventory(String id, MallAdminRecords.InventoryUpdateRequest request) {
        return mallAdminRepository.updateInventory(id, request);
    }

    @RateLimited(resource = "admin-config-mall-delivery-options")
    public MallAdminRecords.DeliveryOptions deliveryOptions() {
        return mallAdminRepository.deliveryOptions();
    }

    @RateLimited(resource = "admin-config-mall-rule-conflict-list")
    public PageResult<MallAdminRecords.RuleConflictRecord> ruleConflicts(MallAdminRecords.RuleConflictQuery query, int page, int size) {
        return mallAdminRepository.ruleConflicts(query, page, size);
    }

    @RateLimited(resource = "admin-config-mall-ticket-options")
    public List<MallAdminRecords.TicketProductOption> ticketProductOptions(String keyword, int limit) {
        return mallAdminRepository.ticketProductOptions(keyword, limit);
    }
}
