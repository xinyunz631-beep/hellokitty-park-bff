package com.example.hellokitty.promotion.runtime.marketing;

import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeRecords;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeRepository;
import com.example.hellokitty.promotion.runtime.marketing.MarketingRuntimeRepository.RecordType;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 管理后台营销中心业务入口。
 */
@Service
public class MarketingRuntimeService {

    private final MarketingRuntimeRepository marketingRuntimeRepository;

    public MarketingRuntimeService(MarketingRuntimeRepository marketingRuntimeRepository) {
        this.marketingRuntimeRepository = marketingRuntimeRepository;
    }

    @RateLimited(resource = "promotion-runtime-marketing-list")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> list(RecordType type, Map<String, String> query) {
        return marketingRuntimeRepository.list(type, query);
    }

    @RateLimited(resource = "promotion-runtime-marketing-detail")
    public MarketingRuntimeRecords.MarketingRecord detail(RecordType type, String id) {
        return marketingRuntimeRepository.detail(type, id);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-create")
    public MarketingRuntimeRecords.MarketingRecord create(RecordType type, Map<String, Object> payload) {
        return marketingRuntimeRepository.create(type, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-update")
    public MarketingRuntimeRecords.MarketingRecord update(RecordType type, String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.update(type, id, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-operation")
    public MarketingRuntimeRecords.MarketingRecord patchStatus(RecordType type, String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.patchStatus(type, id, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-batch-stock")
    public MarketingRuntimeRecords.MarketingRecord updateBatchStock(String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.updateBatchStock(id, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-code-generate")
    public List<MarketingRuntimeRecords.MarketingRecord> generateCodes(Map<String, Object> payload) {
        return marketingRuntimeRepository.generateCodes(payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-code-import")
    public List<MarketingRuntimeRecords.MarketingRecord> importCodes(Map<String, Object> payload) {
        return marketingRuntimeRepository.importCodes(payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-package-grant")
    public MarketingRuntimeRecords.MarketingRecord grantPackage(String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.grantPackage(id, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-package-copy")
    public MarketingRuntimeRecords.MarketingRecord copyCouponPackage(String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.copyCouponPackage(id, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-package-operation")
    public MarketingRuntimeRecords.MarketingRecord operateCouponPackage(String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.operateCouponPackageWithInstanceCompatibility(id, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-package-batch-create")
    public MarketingRuntimeRecords.MarketingRecord createCouponPackageBatch(String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.createCouponPackageBatch(id, payload);
    }

    @RateLimited(resource = "promotion-runtime-marketing-task-recipient-list")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> recipients(String id, Map<String, String> query) {
        return marketingRuntimeRepository.recipients(id, query);
    }

    @RateLimited(resource = "promotion-runtime-marketing-task-failure-list")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> issueTaskFailures(String id, Map<String, String> query) {
        return marketingRuntimeRepository.issueTaskFailures(id, query);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-task-failure-export")
    public MarketingRuntimeRecords.MarketingRecord createIssueTaskFailureExport(String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.createIssueTaskFailureExport(id, payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-task-failure-retry")
    public MarketingRuntimeRecords.MarketingRecord retryIssueTaskFailures(String id, Map<String, Object> payload) {
        return marketingRuntimeRepository.retryIssueTaskFailures(id, payload);
    }

    @RateLimited(resource = "promotion-runtime-marketing-coupon-instance-list")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> couponInstances(Map<String, String> query) {
        return marketingRuntimeRepository.couponInstances(query);
    }

    @RateLimited(resource = "promotion-runtime-marketing-claim-activity-member-count")
    public int claimActivityMemberClaimedCount(String activityId, String externalUserId) {
        return marketingRuntimeRepository.claimActivityMemberClaimedCount(activityId, externalUserId);
    }

    @RateLimited(resource = "promotion-runtime-marketing-claim-activity-member-records")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> claimActivityMemberRecords(
            String activityId,
            String externalUserId,
            Map<String, String> query
    ) {
        return marketingRuntimeRepository.claimActivityMemberRecords(activityId, externalUserId, query);
    }

    @RateLimited(resource = "promotion-runtime-marketing-coupon-instance-detail")
    public MarketingRuntimeRecords.MarketingRecord couponInstance(String couponNo) {
        return marketingRuntimeRepository.couponInstance(couponNo);
    }

    @RateLimited(resource = "promotion-runtime-marketing-coupon-instance-statistics")
    public MarketingRuntimeRecords.MarketingRecord couponInstanceStatistics(Map<String, String> query) {
        return marketingRuntimeRepository.couponInstanceStatistics(query);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-coupon-instance-operation")
    public MarketingRuntimeRecords.MarketingRecord operateCouponInstance(String couponNo, Map<String, Object> payload) {
        return marketingRuntimeRepository.operateCouponInstance(couponNo, payload);
    }

    @RateLimited(resource = "promotion-runtime-marketing-coupon-instance-verify-history")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> couponInstanceVerifyHistory(
            String couponNo,
            Map<String, String> query
    ) {
        return marketingRuntimeRepository.couponInstanceVerifyHistory(couponNo, query);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-coupon-instance-export")
    public MarketingRuntimeRecords.MarketingRecord createCouponInstanceExport(Map<String, Object> payload) {
        return marketingRuntimeRepository.createCouponInstanceExport(payload);
    }

    @RateLimited(resource = "promotion-runtime-marketing-coupon-package-instance-list")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> couponPackageInstances(Map<String, String> query) {
        return marketingRuntimeRepository.couponPackageInstances(query);
    }

    @RateLimited(resource = "promotion-runtime-marketing-coupon-package-instance-detail")
    public MarketingRuntimeRecords.MarketingRecord couponPackageInstance(String packageNo) {
        return marketingRuntimeRepository.couponPackageInstance(packageNo);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-coupon-package-operation")
    public MarketingRuntimeRecords.MarketingRecord operateCouponPackageInstance(String packageNo, Map<String, Object> payload) {
        return marketingRuntimeRepository.operateCouponPackageInstance(packageNo, payload);
    }

    @RateLimited(resource = "promotion-runtime-marketing-member-coupon-asset-list")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> memberCouponAssets(Map<String, String> query) {
        return marketingRuntimeRepository.memberCouponAssets(query);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-member-coupon-asset-grant")
    public MarketingRuntimeRecords.MarketingRecord grantMemberCouponAsset(String memberNo, Map<String, Object> payload) {
        return marketingRuntimeRepository.grantMemberCouponAsset(memberNo, payload);
    }

    @RateLimited(resource = "promotion-runtime-marketing-new-user-gift-record-list")
    public PageResult<MarketingRuntimeRecords.MarketingRecord> newUserGiftRecords(String activityId, Map<String, String> query) {
        return marketingRuntimeRepository.newUserGiftRecords(activityId, query);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-new-user-gift-record-retry")
    public MarketingRuntimeRecords.MarketingRecord retryNewUserGiftRecord(String activityId, String recordId, Map<String, Object> payload) {
        return marketingRuntimeRepository.retryNewUserGiftRecord(activityId, recordId, payload);
    }

    @RateLimited(resource = "promotion-runtime-marketing-mini-program-new-user-gift-current")
    public Map<String, Object> currentNewUserGift(String memberNo) {
        return marketingRuntimeRepository.currentNewUserGift(memberNo);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-mini-program-new-user-gift-trigger")
    public Map<String, Object> triggerNewUserGift(Map<String, Object> payload) {
        return marketingRuntimeRepository.triggerNewUserGift(payload);
    }

    @Transactional
    @RateLimited(resource = "promotion-runtime-marketing-mini-program-new-user-gift-confirm")
    public Map<String, Object> confirmNewUserGift(String activityId, Map<String, Object> payload) {
        return marketingRuntimeRepository.confirmNewUserGift(activityId, payload);
    }
}
