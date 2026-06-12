package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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

    MemberProfileRow findMemberProfileByPhone(@Param("phone") String phone);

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

    record MemberProfileRow(String memberNo, String memberName, String memberPhone) {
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
}
