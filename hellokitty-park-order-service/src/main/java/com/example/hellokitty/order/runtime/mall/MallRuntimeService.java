package com.example.hellokitty.order.runtime.mall;

import com.example.hellokitty.order.runtime.mall.MallRuntimeRecords;
import com.example.hellokitty.order.runtime.mall.MallRuntimeRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理后台商城中心业务入口。
 */
@Service
public class MallRuntimeService {

    private final MallRuntimeRepository mallRuntimeRepository;

    public MallRuntimeService(MallRuntimeRepository mallRuntimeRepository) {
        this.mallRuntimeRepository = mallRuntimeRepository;
    }

    @RateLimited(resource = "order-runtime-mall-product-list")
    public PageResult<MallRuntimeRecords.ProductView> products(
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
        return mallRuntimeRepository.findProducts(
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

    @RateLimited(resource = "order-runtime-mall-product-detail")
    public MallRuntimeRecords.ProductView product(String id) {
        return mallRuntimeRepository.findProduct(id);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-product-create")
    public MallRuntimeRecords.ProductView createProduct(MallRuntimeRecords.ProductUpsertRequest request) {
        return mallRuntimeRepository.upsertProduct(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-product-update")
    public MallRuntimeRecords.ProductView updateProduct(String id, MallRuntimeRecords.ProductUpsertRequest request) {
        return mallRuntimeRepository.upsertProduct(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-product-status")
    public MallRuntimeRecords.ProductView updateProductStatus(String id, MallRuntimeRecords.ProductStatusUpdateRequest request) {
        return mallRuntimeRepository.updateProductStatus(id, request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-product-operation")
    public MallRuntimeRecords.ProductView operateProduct(String id, MallRuntimeRecords.OperationRequest request) {
        return mallRuntimeRepository.operateProduct(id, request);
    }

    @RateLimited(resource = "order-runtime-mall-product-publish-check")
    public MallRuntimeRecords.PublishCheckResult checkProductPublish(String id) {
        return mallRuntimeRepository.checkProductPublish(id);
    }

    @RateLimited(resource = "order-runtime-mall-category-list")
    public PageResult<MallRuntimeRecords.CategoryView> categories(String keyword, String publishStatus, int page, int size) {
        return mallRuntimeRepository.findCategories(keyword, publishStatus, page, size);
    }

    @RateLimited(resource = "order-runtime-mall-category-tree")
    public PageResult<MallRuntimeRecords.CategoryView> categoryTree(String keyword, String publishStatus, int page, int size) {
        return mallRuntimeRepository.findCategories(keyword, publishStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-category-upsert")
    public MallRuntimeRecords.CategoryView upsertCategory(MallRuntimeRecords.CategoryUpsertRequest request) {
        return mallRuntimeRepository.upsertCategory(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-category-operation")
    public MallRuntimeRecords.CategoryView operateCategory(String id, MallRuntimeRecords.OperationRequest request) {
        return mallRuntimeRepository.operateCategory(id, request);
    }

    @RateLimited(resource = "order-runtime-mall-recommendation-list")
    public PageResult<MallRuntimeRecords.RecommendationView> recommendations(String keyword, String publishStatus, String placement, int page, int size) {
        return mallRuntimeRepository.findRecommendations(keyword, publishStatus, placement, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-recommendation-upsert")
    public MallRuntimeRecords.RecommendationView upsertRecommendation(MallRuntimeRecords.RecommendationUpsertRequest request) {
        return mallRuntimeRepository.upsertRecommendation(request);
    }

    @RateLimited(resource = "order-runtime-mall-gift-list")
    public PageResult<MallRuntimeRecords.GiftRuleView> giftRules(
            String keyword,
            String publishStatus,
            String conditionType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return mallRuntimeRepository.findGiftRules(keyword, publishStatus, conditionType, startAt, endAt, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-gift-upsert")
    public MallRuntimeRecords.GiftRuleView upsertGiftRule(MallRuntimeRecords.GiftRuleUpsertRequest request) {
        return mallRuntimeRepository.upsertGiftRule(request);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-gift-status")
    public MallRuntimeRecords.GiftRuleView updateGiftRuleStatus(String id, MallRuntimeRecords.ProductStatusUpdateRequest request) {
        return mallRuntimeRepository.updateGiftRuleStatus(id, request);
    }

    @RateLimited(resource = "order-runtime-mall-inventory-list")
    public PageResult<MallRuntimeRecords.InventoryRecordView> inventory(String keyword, String publishStatus, int page, int size) {
        return mallRuntimeRepository.findInventory(keyword, publishStatus, page, size);
    }

    @Transactional
    @RateLimited(resource = "order-runtime-mall-inventory-update")
    public MallRuntimeRecords.InventoryRecordView updateInventory(String id, MallRuntimeRecords.InventoryUpdateRequest request) {
        return mallRuntimeRepository.updateInventory(id, request);
    }

    @RateLimited(resource = "order-runtime-mall-delivery-options")
    public MallRuntimeRecords.DeliveryOptions deliveryOptions() {
        return mallRuntimeRepository.deliveryOptions();
    }

    @RateLimited(resource = "order-runtime-mall-rule-conflict-list")
    public PageResult<MallRuntimeRecords.RuleConflictRecord> ruleConflicts(MallRuntimeRecords.RuleConflictQuery query, int page, int size) {
        return mallRuntimeRepository.ruleConflicts(query, page, size);
    }

    @RateLimited(resource = "order-runtime-mall-ticket-options")
    public List<MallRuntimeRecords.TicketProductOption> ticketProductOptions(String keyword, int limit) {
        return mallRuntimeRepository.ticketProductOptions(keyword, limit);
    }
}
