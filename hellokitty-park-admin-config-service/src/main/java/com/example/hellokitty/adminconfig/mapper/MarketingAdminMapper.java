package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台营销中心配置 Mapper。
 */
@Mapper
public interface MarketingAdminMapper {

    long countRecords(
            @Param("tableName") String tableName,
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("status") String status
    );

    List<MarketingRow> findRecords(
            @Param("tableName") String tableName,
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countCouponCodeRecords(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("codeStatus") String codeStatus,
            @Param("codeType") String codeType,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("batchId") String batchId,
            @Param("exchangeStatus") String exchangeStatus,
            @Param("issueTaskId") String issueTaskId,
            @Param("activityId") String activityId,
            @Param("memberNo") String memberNo,
            @Param("memberPhone") String memberPhone,
            @Param("exchangeMemberNo") String exchangeMemberNo,
            @Param("exchangeMemberPhone") String exchangeMemberPhone,
            @Param("importBatchNo") String importBatchNo,
            @Param("providerName") String providerName,
            @Param("externalBatchNo") String externalBatchNo
    );

    List<MarketingRow> findCouponCodeRecords(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("codeStatus") String codeStatus,
            @Param("codeType") String codeType,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("batchId") String batchId,
            @Param("exchangeStatus") String exchangeStatus,
            @Param("issueTaskId") String issueTaskId,
            @Param("activityId") String activityId,
            @Param("memberNo") String memberNo,
            @Param("memberPhone") String memberPhone,
            @Param("exchangeMemberNo") String exchangeMemberNo,
            @Param("exchangeMemberPhone") String exchangeMemberPhone,
            @Param("importBatchNo") String importBatchNo,
            @Param("providerName") String providerName,
            @Param("externalBatchNo") String externalBatchNo,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<CouponCodeBatchLedgerRow> findCouponCodeBatchLedgers();

    MarketingRow findRecordByIdentity(
            @Param("tableName") String tableName,
            @Param("identity") String identity
    );

    int upsertRecord(
            @Param("tableName") String tableName,
            @Param("recordId") String recordId,
            @Param("title") String title,
            @Param("publishStatus") String publishStatus,
            @Param("status") String status,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertPromotionActivity(
            @Param("activityNo") String activityNo,
            @Param("sceneType") String sceneType,
            @Param("activityType") String activityType,
            @Param("activityName") String activityName,
            @Param("description") String description,
            @Param("status") String status,
            @Param("priority") int priority,
            @Param("mutualGroupCode") String mutualGroupCode,
            @Param("stackMode") String stackMode,
            @Param("holidayAvailable") boolean holidayAvailable,
            @Param("discountMethod") String discountMethod,
            @Param("thresholdAmountCent") long thresholdAmountCent,
            @Param("discountAmountCent") long discountAmountCent,
            @Param("discountPercent") BigDecimal discountPercent,
            @Param("maxDiscountCent") Long maxDiscountCent,
            @Param("targetScope") String targetScope,
            @Param("targetIdsJson") String targetIdsJson,
            @Param("ruleExpressionJson") String ruleExpressionJson,
            @Param("ruleScriptKey") String ruleScriptKey,
            @Param("budgetTotalCent") Long budgetTotalCent,
            @Param("totalStock") Integer totalStock,
            @Param("perUserLimit") Integer perUserLimit,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    MemberProfileRow findMemberProfileByPhone(@Param("phone") String phone);

    MemberProfileRow findMemberProfileByMemberNo(@Param("memberNo") String memberNo);

    MemberMiniProgramIdentityRow findMemberMiniProgramIdentityByMemberNo(@Param("memberNo") String memberNo);

    int insertCouponNotificationOperationIfAbsent(
            @Param("idempotencyKey") String idempotencyKey,
            @Param("requestFingerprint") String requestFingerprint,
            @Param("memberNo") String memberNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("now") OffsetDateTime now
    );

    CouponNotificationOperationRow findCouponNotificationOperation(
            @Param("idempotencyKey") String idempotencyKey
    );

    CouponNotificationOperationRow findCouponNotificationOperationForUpdate(
            @Param("idempotencyKey") String idempotencyKey
    );

    int updateCouponNotificationCouponResult(
            @Param("idempotencyKey") String idempotencyKey,
            @Param("couponTaskNo") String couponTaskNo,
            @Param("couponNo") String couponNo,
            @Param("couponIssuedAt") OffsetDateTime couponIssuedAt,
            @Param("couponExpiredAt") OffsetDateTime couponExpiredAt,
            @Param("couponStatus") String couponStatus,
            @Param("now") OffsetDateTime now
    );

    CouponIssueTimingRow findCouponIssueTimingByCouponNo(@Param("couponNo") String couponNo);

    int updateCouponNotificationMessageResult(
            @Param("idempotencyKey") String idempotencyKey,
            @Param("messageStatus") String messageStatus,
            @Param("messageId") String messageId,
            @Param("messageErrorCode") String messageErrorCode,
            @Param("messageErrorMessage") String messageErrorMessage,
            @Param("now") OffsetDateTime now
    );

    List<MemberProfileRow> findMemberProfilesByPhones(@Param("phones") List<String> phones);

    int upsertIssueTask(
            @Param("taskId") String taskId,
            @Param("taskName") String taskName,
            @Param("taskType") String taskType,
            @Param("issueMode") String issueMode,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("estimatedMembers") int estimatedMembers,
            @Param("successCount") int successCount,
            @Param("failCount") int failCount,
            @Param("skippedCount") int skippedCount,
            @Param("taskStatus") String taskStatus,
            @Param("source") String source,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateIssueTaskState(
            @Param("taskId") String taskId,
            @Param("taskStatus") String taskStatus,
            @Param("successCount") int successCount,
            @Param("failCount") int failCount,
            @Param("skippedCount") int skippedCount,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertIssueShard(
            @Param("taskId") String taskId,
            @Param("chunkNo") int chunkNo,
            @Param("shardStatus") String shardStatus,
            @Param("totalCount") int totalCount,
            @Param("successCount") int successCount,
            @Param("failCount") int failCount,
            @Param("now") OffsetDateTime now
    );

    int insertIssueRecipient(
            @Param("recipientId") String recipientId,
            @Param("taskId") String taskId,
            @Param("chunkNo") int chunkNo,
            @Param("memberNo") String memberNo,
            @Param("memberPhone") String memberPhone,
            @Param("couponNo") String couponNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("status") String status,
            @Param("failReason") String failReason,
            @Param("payload") String payload,
            @Param("now") OffsetDateTime now
    );

    int insertCouponInstance(
            @Param("couponNo") String couponNo,
            @Param("recipientId") String recipientId,
            @Param("memberNo") String memberNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("issueTaskId") String issueTaskId,
            @Param("couponStatus") String couponStatus,
            @Param("claimAt") OffsetDateTime claimAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("sceneType") String sceneType,
            @Param("source") String source,
            @Param("payload") String payload,
            @Param("now") OffsetDateTime now
    );

    int insertIssueFlowLog(
            @Param("flowNo") String flowNo,
            @Param("taskId") String taskId,
            @Param("recipientId") String recipientId,
            @Param("couponNo") String couponNo,
            @Param("flowType") String flowType,
            @Param("flowStatus") String flowStatus,
            @Param("message") String message,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertMemberStatCouponCount(
            @Param("memberNo") String memberNo,
            @Param("couponCount") int couponCount,
            @Param("now") OffsetDateTime now
    );

    long countIssueRecipients(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("chunkNo") Integer chunkNo
    );

    List<IssueRecipientRow> findIssueRecipients(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("chunkNo") Integer chunkNo,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countCouponInstances(
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("batchId") String batchId,
            @Param("issueTaskId") String issueTaskId,
            @Param("source") String source,
            @Param("activityId") String activityId,
            @Param("packageNo") String packageNo,
            @Param("orderNo") String orderNo,
            @Param("businessType") String businessType
    );

    List<CouponInstanceRow> findCouponInstances(
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("batchId") String batchId,
            @Param("issueTaskId") String issueTaskId,
            @Param("source") String source,
            @Param("activityId") String activityId,
            @Param("packageNo") String packageNo,
            @Param("orderNo") String orderNo,
            @Param("businessType") String businessType,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    CouponInstanceRow findCouponInstanceByCouponNo(@Param("couponNo") String couponNo);

    CouponInstanceStatisticsRow couponInstanceStatistics(
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("batchId") String batchId,
            @Param("issueTaskId") String issueTaskId,
            @Param("source") String source,
            @Param("activityId") String activityId,
            @Param("packageNo") String packageNo,
            @Param("orderNo") String orderNo,
            @Param("businessType") String businessType
    );

    int updateCouponInstanceOperation(
            @Param("couponNo") String couponNo,
            @Param("targetStatus") String targetStatus,
            @Param("operationType") String operationType,
            @Param("allowedStatuses") List<String> allowedStatuses,
            @Param("newExpiredAt") OffsetDateTime newExpiredAt,
            @Param("operationRecords") String operationRecords,
            @Param("now") OffsetDateTime now
    );

    int upsertPromotionCouponTemplate(
            @Param("templateNo") String templateNo,
            @Param("templateName") String templateName,
            @Param("sceneType") String sceneType,
            @Param("couponType") String couponType,
            @Param("status") String status,
            @Param("thresholdAmountCent") long thresholdAmountCent,
            @Param("discountAmountCent") long discountAmountCent,
            @Param("discountPercent") BigDecimal discountPercent,
            @Param("maxDiscountCent") Long maxDiscountCent,
            @Param("validityType") String validityType,
            @Param("validDaysAfterClaim") Integer validDaysAfterClaim,
            @Param("targetScope") String targetScope,
            @Param("targetIds") String targetIds,
            @Param("refundReturnPolicy") String refundReturnPolicy,
            @Param("mutualGroupCode") String mutualGroupCode,
            @Param("stackMode") String stackMode,
            @Param("holidayAvailable") boolean holidayAvailable,
            @Param("issueStartAt") OffsetDateTime issueStartAt,
            @Param("issueEndAt") OffsetDateTime issueEndAt,
            @Param("validStartAt") OffsetDateTime validStartAt,
            @Param("validEndAt") OffsetDateTime validEndAt,
            @Param("totalStock") Integer totalStock,
            @Param("perUserLimit") Integer perUserLimit,
            @Param("usageThresholdText") String usageThresholdText,
            @Param("applicableScopeText") String applicableScopeText,
            @Param("claimSourceText") String claimSourceText,
            @Param("usageInstructionHtml") String usageInstructionHtml,
            @Param("description") String description,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertPromotionMemberCoupon(
            @Param("couponNo") String couponNo,
            @Param("templateNo") String templateNo,
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("couponStatus") String couponStatus,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("source") String source,
            @Param("sourceName") String sourceName,
            @Param("packageNo") String packageNo,
            @Param("now") OffsetDateTime now
    );

    int upsertPromotionExchangeCode(
            @Param("exchangeCode") String exchangeCode,
            @Param("templateNo") String templateNo,
            @Param("codeStatus") String codeStatus,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    List<ExchangeCodeSnapshotRow> findExchangeCodeSnapshots(@Param("exchangeCodes") List<String> exchangeCodes);

    int updatePromotionMemberCouponOperation(
            @Param("couponNo") String couponNo,
            @Param("targetStatus") String targetStatus,
            @Param("operationType") String operationType,
            @Param("newExpiredAt") OffsetDateTime newExpiredAt,
            @Param("now") OffsetDateTime now
    );

    long countCouponInstanceVerifyHistory(@Param("couponNo") String couponNo);

    List<CouponInstanceVerifyHistoryRow> findCouponInstanceVerifyHistory(
            @Param("couponNo") String couponNo,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countCouponPackageInstances(
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("packageNo") String packageNo,
            @Param("packageId") String packageId,
            @Param("source") String source,
            @Param("packageStatus") String packageStatus
    );

    List<String> findCouponPackageInstanceNos(
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("packageNo") String packageNo,
            @Param("packageId") String packageId,
            @Param("source") String source,
            @Param("packageStatus") String packageStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<CouponInstanceRow> findCouponInstancesByPackageNos(@Param("packageNos") List<String> packageNos);

    long countMemberCouponAssets(
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("source") String source,
            @Param("businessType") String businessType
    );

    List<MemberCouponAssetRow> findMemberCouponAssets(
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("couponTemplateId") String couponTemplateId,
            @Param("source") String source,
            @Param("businessType") String businessType,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    int insertCouponInstanceExportTask(
            @Param("taskId") String taskId,
            @Param("taskName") String taskName,
            @Param("exportFormat") String exportFormat,
            @Param("status") String status,
            @Param("totalCount") long totalCount,
            @Param("filters") String filters,
            @Param("columns") String columns,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int insertIssueFailureExportTask(
            @Param("taskId") String taskId,
            @Param("taskName") String taskName,
            @Param("status") String status,
            @Param("totalCount") long totalCount,
            @Param("filters") String filters,
            @Param("columns") String columns,
            @Param("operator") String operator,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("now") OffsetDateTime now
    );

    CouponInstanceExportTaskRow findCouponInstanceExportTaskById(@Param("taskId") String taskId);

    int startCouponExportTask(@Param("taskId") String taskId, @Param("operator") String operator, @Param("now") OffsetDateTime now);

    int completeCouponExportTask(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("totalCount") Long totalCount,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("fileSizeBytes") Long fileSizeBytes,
            @Param("failureReason") String failureReason,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt
    );

    long countNewUserGiftRecords(
            @Param("activityId") String activityId,
            @Param("memberNo") String memberNo,
            @Param("memberPhone") String memberPhone,
            @Param("issueStatus") String issueStatus,
            @Param("popupStatus") String popupStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt
    );

    List<NewUserGiftRecordRow> findNewUserGiftRecords(
            @Param("activityId") String activityId,
            @Param("memberNo") String memberNo,
            @Param("memberPhone") String memberPhone,
            @Param("issueStatus") String issueStatus,
            @Param("popupStatus") String popupStatus,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    NewUserGiftRecordRow findNewUserGiftRecord(
            @Param("activityId") String activityId,
            @Param("recordId") String recordId
    );

    NewUserGiftRecordRow findNewUserGiftRecordByMember(
            @Param("activityId") String activityId,
            @Param("memberNo") String memberNo
    );

    NewUserGiftRecordRow findLatestPendingNewUserGiftRecord(@Param("memberNo") String memberNo);

    int upsertNewUserGiftRecord(
            @Param("recordId") String recordId,
            @Param("activityId") String activityId,
            @Param("memberNo") String memberNo,
            @Param("memberName") String memberName,
            @Param("memberPhone") String memberPhone,
            @Param("triggerScene") String triggerScene,
            @Param("triggerAt") OffsetDateTime triggerAt,
            @Param("issueStatus") String issueStatus,
            @Param("issueMessage") String issueMessage,
            @Param("couponNos") String couponNos,
            @Param("packageNo") String packageNo,
            @Param("popupStatus") String popupStatus,
            @Param("popupShownAt") OffsetDateTime popupShownAt,
            @Param("confirmedAt") OffsetDateTime confirmedAt,
            @Param("retryCount") int retryCount,
            @Param("taskId") String taskId,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    record MarketingRow(
            String id,
            String recordId,
            String title,
            String publishStatus,
            String status,
            String payload,
            String operator,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record MemberProfileRow(String memberNo, String memberName, String memberPhone, String externalUserId) {
    }

    record MemberMiniProgramIdentityRow(String memberNo, String platform, String appId, String externalUserId) {
    }

    record CouponNotificationOperationRow(
            String idempotencyKey,
            String requestFingerprint,
            String memberNo,
            String couponTemplateId,
            String couponTaskNo,
            String couponNo,
            OffsetDateTime couponIssuedAt,
            OffsetDateTime couponExpiredAt,
            String couponStatus,
            String messageStatus,
            String messageId,
            String messageErrorCode,
            String messageErrorMessage
    ) {
    }

    record CouponIssueTimingRow(OffsetDateTime issuedAt, OffsetDateTime expiredAt) {
    }

    record ExchangeCodeSnapshotRow(
            String exchangeCode,
            String exchangeStatus,
            String exchangeMemberNo,
            String exchangeMemberName,
            String exchangeMemberPhone,
            OffsetDateTime exchangeUsedAt,
            String issuedCouponNo
    ) {
    }

    record IssueRecipientRow(
            String recipientId,
            String taskId,
            int chunkNo,
            String memberNo,
            String memberName,
            String memberPhone,
            String couponNo,
            String status,
            String failReason,
            String source,
            String payload,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record CouponInstanceRow(
            String couponNo,
            String memberNo,
            String memberName,
            String memberPhone,
            String couponTemplateId,
            String batchId,
            String issueTaskId,
            String couponStatus,
            OffsetDateTime claimAt,
            OffsetDateTime lockedAt,
            OffsetDateTime redeemedAt,
            OffsetDateTime expiredAt,
            String source,
            String sceneType,
            String lockOrderNo,
            String usedOrderNo,
            String payload,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record CouponInstanceStatisticsRow(
            long totalCount,
            long availableCount,
            long lockedCount,
            long usedCount,
            long expiredCount,
            long voidedCount,
            long memberCount,
            long packageCount
    ) {
    }

    record CouponInstanceVerifyHistoryRow(
            String verificationNo,
            String couponCode,
            String couponName,
            String status,
            String operatorName,
            String deviceNo,
            String vendorCode,
            String vendorMessage,
            String vendorTransaction,
            String vendorReference,
            String message,
            OffsetDateTime recordedAt
    ) {
    }

    record MemberCouponAssetRow(
            String memberNo,
            String memberName,
            String memberPhone,
            long totalCount,
            long availableCount,
            long lockedCount,
            long usedCount,
            long expiredCount,
            long voidedCount,
            String latestCouponNo,
            OffsetDateTime latestClaimAt,
            OffsetDateTime latestUsedAt,
            OffsetDateTime latestExpiredAt
    ) {
    }

    record CouponInstanceExportTaskRow(
            String taskId,
            String taskName,
            String exportFormat,
            String status,
            long totalCount,
            String filters,
            String columns,
            String operatorName,
            String downloadUrl,
            String filePath,
            Long fileSizeBytes,
            String failureReason,
            OffsetDateTime startedAt,
            OffsetDateTime finishedAt,
            OffsetDateTime expiresAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record CouponCodeBatchLedgerRow(
            String batchKey,
            String importBatchNo,
            String issueSceneName,
            String batchTitle,
            String codeType,
            String couponTemplateName,
            String batchId,
            long exportTotal,
            long redeemedCount,
            long unassignedCount,
            long abnormalCount,
            OffsetDateTime createdAt,
            String operatorName
    ) {
    }

    record NewUserGiftRecordRow(
            String recordId,
            String activityId,
            String memberNo,
            String memberName,
            String memberPhone,
            String triggerScene,
            OffsetDateTime triggerAt,
            String issueStatus,
            String issueMessage,
            String couponNos,
            String packageNo,
            String popupStatus,
            OffsetDateTime popupShownAt,
            OffsetDateTime confirmedAt,
            int retryCount,
            String taskId,
            String payload,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
