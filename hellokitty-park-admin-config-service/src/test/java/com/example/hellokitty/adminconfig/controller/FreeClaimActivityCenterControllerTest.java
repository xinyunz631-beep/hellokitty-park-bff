package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository.RecordType;
import com.example.hellokitty.adminconfig.service.MarketingAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FreeClaimActivityCenterControllerTest {

    @Test
    void publishCheckShouldResolveCouponBatchBeforeCouponTemplate() {
        MarketingAdminService marketingAdminService = mock(MarketingAdminService.class);
        FreeClaimActivityCenterController controller = new FreeClaimActivityCenterController(marketingAdminService);
        when(marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, "claim_activity_001")).thenReturn(record(Map.of(
                "activityId", "claim_activity_001",
                "activityName", "免费领券活动",
                "startAt", "2026-06-29 10:00:00",
                "endAt", "2026-06-30 10:00:00",
                "pagePath", "/pages/coupon-center/index?activityId=claim_activity_001",
                "giftItems", List.of(Map.of(
                        "giftType", "coupon",
                        "giftObjectId", "batch_family_center_001",
                        "batchId", "batch_family_center_001",
                        "issueBatchId", "batch_family_center_001",
                        "couponTemplateId", "coupon_family_center_001",
                        "templateNo", "coupon_family_center_001",
                        "giftTotalCount", 1000
                ))
        )));
        when(marketingAdminService.detail(RecordType.COUPON_TEMPLATE, "batch_family_center_001"))
                .thenThrow(new BizException("NOT_FOUND", "优惠券模板不存在"));
        when(marketingAdminService.detail(RecordType.COUPON_BATCH, "batch_family_center_001")).thenReturn(record(Map.of(
                "batchId", "batch_family_center_001",
                "batchStatus", "published",
                "status", "published",
                "couponTemplateId", "coupon_family_center_001",
                "templateId", "coupon_family_center_001",
                "remainingStock", 200,
                "channels", List.of("miniProgram")
        )));
        when(marketingAdminService.detail(RecordType.COUPON_TEMPLATE, "coupon_family_center_001")).thenReturn(record(Map.of(
                "couponTemplateId", "coupon_family_center_001",
                "status", "published",
                "remainingStock", 200,
                "issueStartAt", "2026-06-29 09:00:00",
                "issueEndAt", "2099-06-30 10:00:00"
        )));

        ApiResponse<Map<String, Object>> response = controller.publishCheck("claim_activity_001");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("passed", true);
        assertThat(response.data().get("blockers")).asList().isEmpty();
    }

    @Test
    void publishCheckShouldAcceptRunningCouponBatchStatus() {
        MarketingAdminService marketingAdminService = mock(MarketingAdminService.class);
        FreeClaimActivityCenterController controller = new FreeClaimActivityCenterController(marketingAdminService);
        when(marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, "claim_activity_001")).thenReturn(record(Map.of(
                "activityId", "claim_activity_001",
                "activityName", "免费领券活动",
                "startAt", "2026-06-29 10:00:00",
                "endAt", "2026-06-30 10:00:00",
                "pagePath", "/pages/coupon-center/index?activityId=claim_activity_001",
                "giftItems", List.of(Map.of(
                        "giftType", "coupon",
                        "issueBatchId", "batch_family_center_001",
                        "couponTemplateId", "coupon_family_center_001"
                ))
        )));
        when(marketingAdminService.detail(RecordType.COUPON_BATCH, "batch_family_center_001")).thenReturn(record(Map.of(
                "batchId", "batch_family_center_001",
                "batchStatus", "running",
                "templateId", "coupon_family_center_001",
                "remainingStock", 200,
                "channels", List.of("miniProgram")
        )));
        when(marketingAdminService.detail(RecordType.COUPON_TEMPLATE, "coupon_family_center_001")).thenReturn(record(Map.of(
                "couponTemplateId", "coupon_family_center_001",
                "status", "published",
                "remainingStock", 200,
                "issueStartAt", "2026-06-29 09:00:00",
                "issueEndAt", "2099-06-30 10:00:00"
        )));

        ApiResponse<Map<String, Object>> response = controller.publishCheck("claim_activity_001");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("passed", true);
        assertThat(response.data().get("blockers")).asList().isEmpty();
    }

    @Test
    void publishCheckShouldAcceptFutureIssueWindowWhenItOverlapsActivityWindow() {
        MarketingAdminService marketingAdminService = mock(MarketingAdminService.class);
        FreeClaimActivityCenterController controller = new FreeClaimActivityCenterController(marketingAdminService);
        when(marketingAdminService.detail(RecordType.CLAIM_ACTIVITY, "claim_activity_001")).thenReturn(record(Map.of(
                "activityId", "claim_activity_001",
                "activityName", "免费领券活动",
                "startAt", "2030-07-01 10:00:00",
                "endAt", "2030-07-02 10:00:00",
                "pagePath", "/pages/coupon-center/index?activityId=claim_activity_001",
                "giftItems", List.of(Map.of(
                        "giftType", "coupon",
                        "issueBatchId", "batch_family_center_001",
                        "couponTemplateId", "coupon_family_center_001"
                ))
        )));
        when(marketingAdminService.detail(RecordType.COUPON_BATCH, "batch_family_center_001")).thenReturn(record(Map.of(
                "batchId", "batch_family_center_001",
                "batchStatus", "pending",
                "templateId", "coupon_family_center_001",
                "remainingStock", 200,
                "channels", List.of("miniProgram"),
                "issueStartAt", "2030-07-01 00:00:00",
                "issueEndAt", "2030-07-03 00:00:00"
        )));
        when(marketingAdminService.detail(RecordType.COUPON_TEMPLATE, "coupon_family_center_001")).thenReturn(record(Map.of(
                "couponTemplateId", "coupon_family_center_001",
                "status", "published",
                "remainingStock", 200,
                "issueStartAt", "2030-07-01 00:00:00",
                "issueEndAt", "2030-07-03 00:00:00"
        )));

        ApiResponse<Map<String, Object>> response = controller.publishCheck("claim_activity_001");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsEntry("passed", true);
        assertThat(response.data().get("blockers")).asList().isEmpty();
    }

    private MarketingAdminRecords.MarketingRecord record(Map<String, Object> payload) {
        return new MarketingAdminRecords.MarketingRecord(payload);
    }
}
