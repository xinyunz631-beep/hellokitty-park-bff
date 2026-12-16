package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository.RecordType;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 管理后台营销中心业务入口。
 */
@Service
public class MarketingAdminService {

    private final MarketingAdminRepository marketingAdminRepository;

    public MarketingAdminService(MarketingAdminRepository marketingAdminRepository) {
        this.marketingAdminRepository = marketingAdminRepository;
    }

    @RateLimited(resource = "admin-config-marketing-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> list(RecordType type, Map<String, String> query) {
        return marketingAdminRepository.list(type, query);
    }

    @RateLimited(resource = "admin-config-marketing-code-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> couponCodes(Map<String, String> query) {
        return marketingAdminRepository.couponCodes(query);
    }

    @RateLimited(resource = "admin-config-marketing-code-batch-ledgers")
    public List<MarketingAdminRecords.MarketingRecord> couponCodeBatchLedgers() {
        return marketingAdminRepository.couponCodeBatchLedgers();
    }

    @RateLimited(resource = "admin-config-marketing-code-export-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> couponCodesForExport(Map<String, String> query, int maxRows) {
        return marketingAdminRepository.couponCodes(query, maxRows);
    }

    @RateLimited(resource = "admin-config-marketing-detail")
    public MarketingAdminRecords.MarketingRecord detail(RecordType type, String id) {
        return marketingAdminRepository.detail(type, id);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-create")
    public MarketingAdminRecords.MarketingRecord create(RecordType type, Map<String, Object> payload) {
        return marketingAdminRepository.create(type, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-update")
    public MarketingAdminRecords.MarketingRecord update(RecordType type, String id, Map<String, Object> payload) {
        return marketingAdminRepository.update(type, id, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-operation")
    public MarketingAdminRecords.MarketingRecord patchStatus(RecordType type, String id, Map<String, Object> payload) {
        return marketingAdminRepository.patchStatus(type, id, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-batch-stock")
    public MarketingAdminRecords.MarketingRecord updateBatchStock(String id, Map<String, Object> payload) {
        return marketingAdminRepository.updateBatchStock(id, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-code-generate")
    public List<MarketingAdminRecords.MarketingRecord> generateCodes(Map<String, Object> payload) {
        return marketingAdminRepository.generateCodes(payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-code-import")
    public List<MarketingAdminRecords.MarketingRecord> importCodes(Map<String, Object> payload) {
        return marketingAdminRepository.importCodes(payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-package-grant")
    public MarketingAdminRecords.MarketingRecord grantPackage(String id, Map<String, Object> payload) {
        return marketingAdminRepository.grantPackage(id, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-package-copy")
    public MarketingAdminRecords.MarketingRecord copyCouponPackage(String id, Map<String, Object> payload) {
        return marketingAdminRepository.copyCouponPackage(id, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-package-operation")
    public MarketingAdminRecords.MarketingRecord operateCouponPackage(String id, Map<String, Object> payload) {
        return marketingAdminRepository.operateCouponPackageWithInstanceCompatibility(id, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-package-batch-create")
    public MarketingAdminRecords.MarketingRecord createCouponPackageBatch(String id, Map<String, Object> payload) {
        return marketingAdminRepository.createCouponPackageBatch(id, payload);
    }

    @RateLimited(resource = "admin-config-marketing-task-recipient-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> recipients(String id, Map<String, String> query) {
        return marketingAdminRepository.recipients(id, query);
    }

    @RateLimited(resource = "admin-config-marketing-task-failure-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> issueTaskFailures(String id, Map<String, String> query) {
        return marketingAdminRepository.issueTaskFailures(id, query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-task-failure-export")
    public MarketingAdminRecords.MarketingRecord createIssueTaskFailureExport(String id, Map<String, Object> payload) {
        return marketingAdminRepository.createIssueTaskFailureExport(id, payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-task-failure-retry")
    public MarketingAdminRecords.MarketingRecord retryIssueTaskFailures(String id, Map<String, Object> payload) {
        return marketingAdminRepository.retryIssueTaskFailures(id, payload);
    }

    @RateLimited(resource = "admin-config-marketing-task-import-parse")
    public Map<String, Object> parseIssueTaskImportFile(MultipartFile file) {
        return marketingAdminRepository.parseIssueTaskImportFile(file);
    }

    @RateLimited(resource = "admin-config-marketing-coupon-instance-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> couponInstances(Map<String, String> query) {
        return marketingAdminRepository.couponInstances(query);
    }

    @RateLimited(resource = "admin-config-marketing-coupon-instance-detail")
    public MarketingAdminRecords.MarketingRecord couponInstance(String couponNo) {
        return marketingAdminRepository.couponInstance(couponNo);
    }

    @RateLimited(resource = "admin-config-marketing-coupon-instance-statistics")
    public MarketingAdminRecords.MarketingRecord couponInstanceStatistics(Map<String, String> query) {
        return marketingAdminRepository.couponInstanceStatistics(query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-coupon-instance-operation")
    public MarketingAdminRecords.MarketingRecord operateCouponInstance(String couponNo, Map<String, Object> payload) {
        return marketingAdminRepository.operateCouponInstance(couponNo, payload);
    }

    @RateLimited(resource = "admin-config-marketing-coupon-instance-verify-history")
    public PageResult<MarketingAdminRecords.MarketingRecord> couponInstanceVerifyHistory(
            String couponNo,
            Map<String, String> query
    ) {
        return marketingAdminRepository.couponInstanceVerifyHistory(couponNo, query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-coupon-instance-export")
    public MarketingAdminRecords.MarketingRecord createCouponInstanceExport(Map<String, Object> payload) {
        return marketingAdminRepository.createCouponInstanceExport(payload);
    }

    @RateLimited(resource = "admin-config-marketing-coupon-package-instance-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> couponPackageInstances(Map<String, String> query) {
        return marketingAdminRepository.couponPackageInstances(query);
    }

    @RateLimited(resource = "admin-config-marketing-coupon-package-instance-detail")
    public MarketingAdminRecords.MarketingRecord couponPackageInstance(String packageNo) {
        return marketingAdminRepository.couponPackageInstance(packageNo);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-coupon-package-operation")
    public MarketingAdminRecords.MarketingRecord operateCouponPackageInstance(String packageNo, Map<String, Object> payload) {
        return marketingAdminRepository.operateCouponPackageInstance(packageNo, payload);
    }

    @RateLimited(resource = "admin-config-marketing-member-coupon-asset-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> memberCouponAssets(Map<String, String> query) {
        return marketingAdminRepository.memberCouponAssets(query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-member-coupon-asset-grant")
    public MarketingAdminRecords.MarketingRecord grantMemberCouponAsset(String memberNo, Map<String, Object> payload) {
        return marketingAdminRepository.grantMemberCouponAsset(memberNo, payload);
    }

    @RateLimited(resource = "admin-config-marketing-new-user-gift-record-list")
    public PageResult<MarketingAdminRecords.MarketingRecord> newUserGiftRecords(String activityId, Map<String, String> query) {
        return marketingAdminRepository.newUserGiftRecords(activityId, query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-new-user-gift-record-retry")
    public MarketingAdminRecords.MarketingRecord retryNewUserGiftRecord(String activityId, String recordId, Map<String, Object> payload) {
        return marketingAdminRepository.retryNewUserGiftRecord(activityId, recordId, payload);
    }

    @RateLimited(resource = "admin-config-marketing-mini-program-new-user-gift-current")
    public Map<String, Object> currentNewUserGift(String memberNo) {
        return marketingAdminRepository.currentNewUserGift(memberNo);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-mini-program-new-user-gift-trigger")
    public Map<String, Object> triggerNewUserGift(Map<String, Object> payload) {
        return marketingAdminRepository.triggerNewUserGift(payload);
    }

    @Transactional
    @RateLimited(resource = "admin-config-marketing-mini-program-new-user-gift-confirm")
    public Map<String, Object> confirmNewUserGift(String activityId, Map<String, Object> payload) {
        return marketingAdminRepository.confirmNewUserGift(activityId, payload);
    }
}
