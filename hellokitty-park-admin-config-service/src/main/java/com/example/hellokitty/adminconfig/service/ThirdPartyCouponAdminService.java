package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.marketing.ThirdPartyCouponRecords;
import com.example.hellokitty.adminconfig.repository.ThirdPartyCouponAdminRepository;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 管理后台三方券库存业务入口。
 */
@Service
public class ThirdPartyCouponAdminService {

    private final ThirdPartyCouponAdminRepository repository;

    public ThirdPartyCouponAdminService(ThirdPartyCouponAdminRepository repository) {
        this.repository = repository;
    }

    @RateLimited(resource = "admin-config-third-party-coupon-list")
    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> templates(Map<String, String> query) {
        return repository.templates(query);
    }

    @RateLimited(resource = "admin-config-third-party-coupon-detail")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord template(String thirdPartyCouponId) {
        return repository.template(thirdPartyCouponId);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-create")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord createTemplate(Map<String, Object> request) {
        return repository.createTemplate(request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-update")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord updateTemplate(String thirdPartyCouponId, Map<String, Object> request) {
        return repository.updateTemplate(thirdPartyCouponId, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-operation")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord operateTemplate(String thirdPartyCouponId, Map<String, Object> request) {
        return repository.operateTemplate(thirdPartyCouponId, request);
    }

    @RateLimited(resource = "admin-config-third-party-coupon-batch-list")
    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> batches(String thirdPartyCouponId, Map<String, String> query) {
        return repository.batches(thirdPartyCouponId, query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-batch-create")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord createBatch(String thirdPartyCouponId, Map<String, Object> request) {
        return repository.createBatch(thirdPartyCouponId, request);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-batch-upload")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord createBatchByUpload(
            String thirdPartyCouponId,
            Map<String, String> request,
            MultipartFile file
    ) {
        return repository.createBatchByUpload(thirdPartyCouponId, request, file);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-batch-operation")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord operateBatch(String batchId, Map<String, Object> request) {
        return repository.operateBatch(batchId, request);
    }

    @RateLimited(resource = "admin-config-third-party-coupon-upload-record-list")
    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> uploadRecords(String batchId, Map<String, String> query) {
        return repository.uploadRecords(batchId, query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-upload-failure-export")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord exportFailures(String uploadRecordId, Map<String, Object> request) {
        return repository.exportFailures(uploadRecordId, request);
    }

    @RateLimited(resource = "admin-config-third-party-coupon-batch-statistics")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord statistics(String batchId) {
        return repository.statistics(batchId);
    }

    @RateLimited(resource = "admin-config-third-party-coupon-code-list")
    public PageResult<ThirdPartyCouponRecords.ThirdPartyCouponRecord> codes(String batchId, Map<String, String> query) {
        return repository.codes(batchId, query);
    }

    @Transactional
    @RateLimited(resource = "admin-config-third-party-coupon-code-export")
    public ThirdPartyCouponRecords.ThirdPartyCouponRecord exportCodes(String batchId, Map<String, Object> request) {
        return repository.exportCodes(batchId, request);
    }
}
