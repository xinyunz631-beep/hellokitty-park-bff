package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 管理后台会员中心 Mapper。
 */
@Mapper
public interface MemberAdminMapper {

    long countProfiles(
            @Param("keyword") String keyword,
            @Param("memberNoKeyword") String memberNoKeyword,
            @Param("phoneKeyword") String phoneKeyword,
            @Param("levelCode") String levelCode,
            @Param("memberType") String memberType,
            @Param("memberSchemeId") String memberSchemeId,
            @Param("sourceChannel") String sourceChannel,
            @Param("legacyBound") Boolean legacyBound,
            @Param("riskFlag") String riskFlag,
            @Param("status") String status,
            @Param("registeredStartAt") OffsetDateTime registeredStartAt,
            @Param("registeredEndAt") OffsetDateTime registeredEndAt,
            @Param("lastPaidStartAt") OffsetDateTime lastPaidStartAt,
            @Param("lastPaidEndAt") OffsetDateTime lastPaidEndAt,
            @Param("joinStoreId") String joinStoreId,
            @Param("hasPhone") Boolean hasPhone,
            @Param("hasPurchasedTicket") Boolean hasPurchasedTicket,
            @Param("hasPurchasedFastPass") Boolean hasPurchasedFastPass,
            @Param("hasPurchasedAnnualCard") Boolean hasPurchasedAnnualCard,
            @Param("purchaseStartAt") OffsetDateTime purchaseStartAt,
            @Param("purchaseEndAt") OffsetDateTime purchaseEndAt
    );

    List<MemberProfileRow> findProfileRows(
            @Param("keyword") String keyword,
            @Param("memberNoKeyword") String memberNoKeyword,
            @Param("phoneKeyword") String phoneKeyword,
            @Param("levelCode") String levelCode,
            @Param("memberType") String memberType,
            @Param("memberSchemeId") String memberSchemeId,
            @Param("sourceChannel") String sourceChannel,
            @Param("legacyBound") Boolean legacyBound,
            @Param("riskFlag") String riskFlag,
            @Param("status") String status,
            @Param("registeredStartAt") OffsetDateTime registeredStartAt,
            @Param("registeredEndAt") OffsetDateTime registeredEndAt,
            @Param("lastPaidStartAt") OffsetDateTime lastPaidStartAt,
            @Param("lastPaidEndAt") OffsetDateTime lastPaidEndAt,
            @Param("joinStoreId") String joinStoreId,
            @Param("hasPhone") Boolean hasPhone,
            @Param("hasPurchasedTicket") Boolean hasPurchasedTicket,
            @Param("hasPurchasedFastPass") Boolean hasPurchasedFastPass,
            @Param("hasPurchasedAnnualCard") Boolean hasPurchasedAnnualCard,
            @Param("purchaseStartAt") OffsetDateTime purchaseStartAt,
            @Param("purchaseEndAt") OffsetDateTime purchaseEndAt,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberProfileRow findProfileRowByMemberNo(
            @Param("memberNo") String memberNo,
            @Param("purchaseStartAt") OffsetDateTime purchaseStartAt,
            @Param("purchaseEndAt") OffsetDateTime purchaseEndAt
    );

    MemberProfileRow findProfileRowForLookup(
            @Param("keyword") String keyword,
            @Param("memberNo") String memberNo,
            @Param("phoneCountryCode") String phoneCountryCode,
            @Param("phone") String phone,
            @Param("cardNo") String cardNo,
            @Param("purchaseStartAt") OffsetDateTime purchaseStartAt,
            @Param("purchaseEndAt") OffsetDateTime purchaseEndAt
    );

    int insertProfile(
            @Param("memberNo") String memberNo,
            @Param("platform") String platform,
            @Param("appId") String appId,
            @Param("externalUserId") String externalUserId,
            @Param("nickName") String nickName,
            @Param("phoneCountryCode") String phoneCountryCode,
            @Param("phone") String phone,
            @Param("memberType") String memberType,
            @Param("memberSchemeId") String memberSchemeId,
            @Param("memberSchemeName") String memberSchemeName,
            @Param("primaryCardNo") String primaryCardNo,
            @Param("levelCode") String levelCode,
            @Param("sourceChannel") String sourceChannel,
            @Param("joinStoreId") String joinStoreId,
            @Param("joinStoreName") String joinStoreName,
            @Param("firstCardBrandName") String firstCardBrandName,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int insertMemberStatIfAbsent(@Param("memberNo") String memberNo, @Param("now") OffsetDateTime now);

    List<StoreOptionRow> findStoreOptions(
            @Param("keyword") String keyword,
            @Param("storeType") String storeType,
            @Param("limit") int limit
    );

    long countProfileCouponHoldingRows(@Param("memberNo") String memberNo);

    List<MemberProfileCouponHoldingRow> findProfileCouponHoldingRows(
            @Param("memberNo") String memberNo,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countProfileCouponPackageRows(@Param("memberNo") String memberNo);

    List<MemberProfileCouponPackageRow> findProfileCouponPackageRows(
            @Param("memberNo") String memberNo,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<Map<String, Object>> findAnnualCardRowsByMemberNo(
            @Param("memberNo") String memberNo,
            @Param("limit") int limit
    );

    long countMemberTransactionRows(
            @Param("memberNo") String memberNo,
            @Param("externalUserId") String externalUserId
    );

    List<MemberTransactionRow> findMemberTransactionRows(
            @Param("memberNo") String memberNo,
            @Param("externalUserId") String externalUserId,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    int insertProfileExportTask(
            @Param("taskId") String taskId,
            @Param("taskName") String taskName,
            @Param("exportType") String exportType,
            @Param("exportFormat") String exportFormat,
            @Param("status") String status,
            @Param("totalCount") long totalCount,
            @Param("timeRangeStartAt") OffsetDateTime timeRangeStartAt,
            @Param("timeRangeEndAt") OffsetDateTime timeRangeEndAt,
            @Param("operatorName") String operatorName,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("filtersSnapshot") String filtersSnapshot,
            @Param("columnsSnapshot") String columnsSnapshot,
            @Param("now") OffsetDateTime now
    );

    int completeProfileExportTask(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("totalCount") Long totalCount,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("fileSizeBytes") Long fileSizeBytes,
            @Param("failureReason") String failureReason,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt
    );

    int startProfileExportTask(
            @Param("taskId") String taskId,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now
    );

    int updateProfileExportTaskProgress(
            @Param("taskId") String taskId,
            @Param("processedCount") long processedCount,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now
    );

    long countProfileExportTasks(
            @Param("exportType") String exportType,
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt
    );

    List<MemberExportTaskRow> findProfileExportTasks(
            @Param("exportType") String exportType,
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberExportTaskRow findProfileExportTaskByIdentity(@Param("taskId") String taskId);

    int insertImportTask(
            @Param("taskId") String taskId,
            @Param("fileName") String fileName,
            @Param("fileUrl") String fileUrl,
            @Param("status") String status,
            @Param("columnsSnapshot") String columnsSnapshot,
            @Param("submitPayload") String submitPayload,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now
    );

    int submitImportTask(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("submitPayload") String submitPayload,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now
    );

    int finishImportTask(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("totalCount") int totalCount,
            @Param("successCount") int successCount,
            @Param("failCount") int failCount,
            @Param("errorFileUrl") String errorFileUrl,
            @Param("errorRowsSnapshot") String errorRowsSnapshot,
            @Param("submitPayload") String submitPayload,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now
    );

    long countImportTasks(@Param("keyword") String keyword, @Param("status") String status);

    List<MemberImportTaskRow> findImportTasks(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberImportTaskRow findImportTaskByIdentity(@Param("taskId") String taskId);

    long countAssetAdjustmentTasks(@Param("keyword") String keyword, @Param("status") String status);

    List<MemberImportTaskRow> findAssetAdjustmentTasks(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    int updateProfileOperation(
            @Param("memberNo") String memberNo,
            @Param("levelCode") String levelCode,
            @Param("phone") String phone,
            @Param("status") String status,
            @Param("growthChange") Long growthChange,
            @Param("pointsChange") Long pointsChange,
            @Param("principalChangeCent") Long principalChangeCent,
            @Param("giftChangeCent") Long giftChangeCent,
            @Param("blacklistFlag") Boolean blacklistFlag,
            @Param("riskFlags") String riskFlags,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateProfileCardOperation(
            @Param("memberNo") String memberNo,
            @Param("status") String status,
            @Param("principalChangeCent") Long principalChangeCent,
            @Param("giftChangeCent") Long giftChangeCent,
            @Param("frozenChangeCent") Long frozenChangeCent,
            @Param("pointsChange") Long pointsChange,
            @Param("growthChange") Long growthChange,
            @Param("riskFlags") String riskFlags,
            @Param("joinStoreId") String joinStoreId,
            @Param("joinStoreName") String joinStoreName,
            @Param("primaryCardNo") String primaryCardNo,
            @Param("now") OffsetDateTime now
    );

    int insertProfileOperationLog(
            @Param("operationNo") String operationNo,
            @Param("memberNo") String memberNo,
            @Param("operationType") String operationType,
            @Param("payload") String payload,
            @Param("reason") String reason,
            @Param("remark") String remark,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateMemberTags(
            @Param("memberNo") String memberNo,
            @Param("memberTags") String memberTags,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertLegacyMemberBind(
            @Param("memberNo") String memberNo,
            @Param("phone") String phone,
            @Param("legacyMemberNo") String legacyMemberNo,
            @Param("now") OffsetDateTime now
    );

    long countChangeRecords(
            @Param("memberNo") String memberNo,
            @Param("keyword") String keyword,
            @Param("changeType") String changeType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt
    );

    List<MemberChangeRecordRow> findChangeRecordRows(
            @Param("memberNo") String memberNo,
            @Param("keyword") String keyword,
            @Param("changeType") String changeType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countBlacklist(@Param("keyword") String keyword);

    List<MemberBlacklistRow> findBlacklistRows(@Param("keyword") String keyword, @Param("limit") int limit, @Param("offset") int offset);

    long countRemovedBlacklist(@Param("keyword") String keyword);

    List<MemberBlacklistRow> findRemovedBlacklistRows(@Param("keyword") String keyword, @Param("limit") int limit, @Param("offset") int offset);

    long countLevels(@Param("keyword") String keyword, @Param("publishStatus") String publishStatus);

    List<MemberLevelRow> findLevelRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberLevelRow findLevelRowByCode(@Param("levelCode") String levelCode);

    int upsertLevel(
            @Param("levelCode") String levelCode,
            @Param("levelName") String levelName,
            @Param("levelNo") int levelNo,
            @Param("growthThreshold") long growthThreshold,
            @Param("pointsMultiplier") Double pointsMultiplier,
            @Param("qualifyPeriodDays") Integer qualifyPeriodDays,
            @Param("retainPeriodDays") Integer retainPeriodDays,
            @Param("gracePeriodDays") Integer gracePeriodDays,
            @Param("downgradePolicy") String downgradePolicy,
            @Param("linkedBenefitNos") String linkedBenefitNos,
            @Param("badgeColor") String badgeColor,
            @Param("iconUrl") String iconUrl,
            @Param("sortOrder") int sortOrder,
            @Param("status") String status,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("description") String description,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countBenefits(@Param("keyword") String keyword, @Param("publishStatus") String publishStatus);

    List<MemberBenefitRow> findBenefitRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberBenefitRow findBenefitRowByNo(@Param("benefitNo") String benefitNo);

    int upsertBenefit(
            @Param("benefitNo") String benefitNo,
            @Param("levelCode") String levelCode,
            @Param("targetLevelCodes") String targetLevelCodes,
            @Param("benefitType") String benefitType,
            @Param("benefitTitle") String benefitTitle,
            @Param("benefitSummary") String benefitSummary,
            @Param("iconUrl") String iconUrl,
            @Param("highlightText") String highlightText,
            @Param("sortOrder") int sortOrder,
            @Param("description") String description,
            @Param("linkedCouponTemplateIds") String linkedCouponTemplateIds,
            @Param("linkedObjectIds") String linkedObjectIds,
            @Param("claimMode") String claimMode,
            @Param("quotaPerMember") Integer quotaPerMember,
            @Param("resetPeriod") String resetPeriod,
            @Param("usageWindowDays") Integer usageWindowDays,
            @Param("status") String status,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int appendBenefitGrantBatch(
            @Param("benefitNo") String benefitNo,
            @Param("grantBatches") String grantBatches,
            @Param("claimRecords") String claimRecords,
            @Param("grantedMemberCount") int grantedMemberCount,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countGrowthRecords(@Param("keyword") String keyword);

    List<MemberGrowthRecordRow> findGrowthRecordRows(
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countGrowthRecordsByMemberNo(@Param("memberNo") String memberNo);

    List<MemberGrowthRecordRow> findGrowthRecordRowsByMemberNo(
            @Param("memberNo") String memberNo,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countGrowthSchemes(
            @Param("keyword") String keyword,
            @Param("schemeStatus") String schemeStatus,
            @Param("publishStatus") String publishStatus
    );

    List<MemberGrowthSchemeRow> findGrowthSchemeRows(
            @Param("keyword") String keyword,
            @Param("schemeStatus") String schemeStatus,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberGrowthSchemeRow findGrowthSchemeRowById(@Param("schemeId") String schemeId);

    int upsertGrowthScheme(
            @Param("schemeId") String schemeId,
            @Param("schemeName") String schemeName,
            @Param("memberSchemeId") String memberSchemeId,
            @Param("memberSchemeName") String memberSchemeName,
            @Param("schemeStatus") String schemeStatus,
            @Param("publishStatus") String publishStatus,
            @Param("levelCodes") String levelCodes,
            @Param("transactionTypes") String transactionTypes,
            @Param("settlementBase") String settlementBase,
            @Param("baseAmountCent") Long baseAmountCent,
            @Param("growthValue") long growthValue,
            @Param("pointsLinked") boolean pointsLinked,
            @Param("pointsMultiplier") Double pointsMultiplier,
            @Param("expireMode") String expireMode,
            @Param("expireAfterDays") Integer expireAfterDays,
            @Param("expireAt") LocalDate expireAt,
            @Param("maxDailyTimes") Integer maxDailyTimes,
            @Param("memberDailyCap") Integer memberDailyCap,
            @Param("totalDailyCap") Integer totalDailyCap,
            @Param("downgradePolicy") String downgradePolicy,
            @Param("rules") String rules,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("description") String description,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateGrowthSchemeStatus(
            @Param("schemeId") String schemeId,
            @Param("schemeStatus") String schemeStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countMemberSchemes(@Param("keyword") String keyword, @Param("schemeStatus") String schemeStatus);

    List<MemberSchemeRow> findMemberSchemes(
            @Param("keyword") String keyword,
            @Param("schemeStatus") String schemeStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberSchemeRow findMemberSchemeByIdentity(@Param("schemeId") String schemeId);

    int upsertMemberScheme(
            @Param("schemeId") String schemeId,
            @Param("schemeName") String schemeName,
            @Param("schemeStatus") String schemeStatus,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("growthPolicy") String growthPolicy,
            @Param("pointsPolicy") String pointsPolicy,
            @Param("downgradePolicy") String downgradePolicy,
            @Param("benefitGrantPolicy") String benefitGrantPolicy,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now
    );

    long countCodes(@Param("keyword") String keyword);

    List<MemberCodeRow> findCodeRows(@Param("keyword") String keyword, @Param("limit") int limit, @Param("offset") int offset);

    List<MemberCodeWriteOffRow> findCodeWriteOffRows(@Param("memberNo") String memberNo);

    long countAddresses(@Param("keyword") String keyword);

    List<MemberAddressRow> findAddressRows(@Param("keyword") String keyword, @Param("limit") int limit, @Param("offset") int offset);

    long countEntries(
            @Param("keyword") String keyword,
            @Param("itemType") String itemType,
            @Param("publishStatus") String publishStatus
    );

    List<MemberEntryRow> findEntryRows(
            @Param("keyword") String keyword,
            @Param("itemType") String itemType,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    MemberEntryRow findEntryRowByNo(@Param("itemNo") String itemNo);

    int upsertEntry(
            @Param("itemNo") String itemNo,
            @Param("itemType") String itemType,
            @Param("itemName") String itemName,
            @Param("subtitle") String subtitle,
            @Param("imageUrl") String imageUrl,
            @Param("shareImageUrl") String shareImageUrl,
            @Param("linkType") String linkType,
            @Param("linkTarget") String linkTarget,
            @Param("priceCent") Long priceCent,
            @Param("originalPriceCent") Long originalPriceCent,
            @Param("pointsCost") Integer pointsCost,
            @Param("originalPointsCost") Integer originalPointsCost,
            @Param("stockTotal") Integer stockTotal,
            @Param("stockAvailable") Integer stockAvailable,
            @Param("exchangedCount") Integer exchangedCount,
            @Param("limitPerMember") Integer limitPerMember,
            @Param("fulfillmentType") String fulfillmentType,
            @Param("targetMemberLevelCodes") String targetMemberLevelCodes,
            @Param("badgeText") String badgeText,
            @Param("tagText") String tagText,
            @Param("sortOrder") int sortOrder,
            @Param("ruleItems") String ruleItems,
            @Param("extraPayload") String extraPayload,
            @Param("detailHtml") String detailHtml,
            @Param("description") String description,
            @Param("status") String status,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    record MemberProfileRow(
            String memberNo,
            String platform,
            String appId,
            String externalUserId,
            String memberType,
            String nickName,
            String avatarUrl,
            String phoneCountryCode,
            String phone,
            String email,
            String address,
            String idCardType,
            String idCardNo,
            LocalDate birthday,
            OffsetDateTime birthdayUpdatedAt,
            String gender,
            String regionCode,
            String regionName,
            String sourceChannel,
            String memberSchemeId,
            String memberSchemeName,
            String joinStoreId,
            String joinStoreName,
            String primaryCardNo,
            String firstCardBrandName,
            String remark,
            String carPlateNo,
            String onlineStoreUrl,
            String levelCode,
            String levelName,
            int levelNo,
            String badgeColor,
            String iconUrl,
            long growthValue,
            String nextLevelCode,
            String nextLevelName,
            Long nextLevelGrowth,
            long pointsBalance,
            Long pendingPoints,
            Long expiringPoints,
            OffsetDateTime pointsExpireAt,
            int couponCount,
            int favoriteCount,
            Integer orderCount,
            Long paidAmountCent,
            long cardCoinBalanceCent,
            long activityBalanceCent,
            Long cardBalanceCent,
            Long principalBalanceCent,
            Long giftBalanceCent,
            Long frozenBalanceCent,
            long distributionAmountCent,
            String memberTags,
            String segmentTags,
            String riskFlags,
            boolean blacklistFlag,
            boolean legacyBound,
            String legacyMemberNo,
            String status,
            OffsetDateTime lastVisitAt,
            OffsetDateTime lastOrderAt,
            OffsetDateTime registeredAt,
            OffsetDateTime lastPaidAt,
            int ticketPurchaseCount,
            int fastPassPurchaseCount,
            int annualCardPurchaseCount,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record StoreOptionRow(
            String storeId,
            String storeName,
            String storeType,
            String source
    ) {
    }

    record MemberProfileCouponHoldingRow(
            String couponInstanceId,
            String couponCodeRecordId,
            String couponNo,
            String couponPassword,
            String couponTemplateId,
            String title,
            String status,
            String amountText,
            String thresholdText,
            String validityText,
            OffsetDateTime claimedAt,
            OffsetDateTime usedAt,
            OffsetDateTime expiredAt,
            String batchId,
            String batchTitle,
            String issueSource,
            String issueSceneName,
            String storeName,
            String operatorName,
            String businessType,
            String businessNo
    ) {
    }

    record MemberProfileCouponPackageRow(
            String packageNo,
            String packageInstanceId,
            String packageId,
            String packageName,
            String brandName,
            String memberNo,
            String source,
            String sourceId,
            String sourceName,
            String businessNo,
            String couponNos,
            int couponInstanceCount,
            long redeemedCouponCount,
            OffsetDateTime claimAt,
            OffsetDateTime expiredAt,
            OffsetDateTime changedAt,
            String status,
            String sourceActivityName
    ) {
    }

    record MemberTransactionRow(
            String orderNo,
            String sceneType,
            String paymentChannel,
            String channel,
            String storeName,
            long payableAmountCent,
            long discountAmountCent,
            String transactionStatus,
            OffsetDateTime occurredAt
    ) {
    }

    record MemberExportTaskRow(
            String taskId,
            String taskName,
            String exportType,
            String exportFormat,
            String status,
            long totalCount,
            long processedCount,
            OffsetDateTime timeRangeStartAt,
            OffsetDateTime timeRangeEndAt,
            String operatorName,
            String downloadUrl,
            String filePath,
            Long fileSizeBytes,
            String failureReason,
            String filtersSnapshot,
            String columnsSnapshot,
            OffsetDateTime startedAt,
            OffsetDateTime finishedAt,
            OffsetDateTime expiresAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record MemberImportTaskRow(
            String taskId,
            String fileName,
            String fileUrl,
            String status,
            int totalCount,
            int successCount,
            int failCount,
            String errorFileUrl,
            String columnsSnapshot,
            String errorRowsSnapshot,
            String submitPayload,
            String operatorName,
            OffsetDateTime submittedAt,
            OffsetDateTime finishedAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record MemberChangeRecordRow(
            String changeNo,
            String memberNo,
            String memberName,
            String operationType,
            String payload,
            String reason,
            String operatorName,
            OffsetDateTime changedAt,
            String remark
    ) {
    }

    record MemberBlacklistRow(
            String memberNo,
            String memberName,
            String phone,
            String riskFlags,
            String reason,
            String operatorName,
            OffsetDateTime joinedAt,
            String status,
            OffsetDateTime removedAt,
            String removeReason
    ) {
    }

    record MemberLevelRow(
            String levelCode,
            String levelName,
            int levelNo,
            long growthThreshold,
            Double pointsMultiplier,
            Integer qualifyPeriodDays,
            Integer retainPeriodDays,
            Integer gracePeriodDays,
            String downgradePolicy,
            String linkedBenefitNos,
            String badgeColor,
            String iconUrl,
            int sortOrder,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String description,
            OffsetDateTime updatedAt
    ) {
    }

    record MemberBenefitRow(
            String benefitNo,
            String levelCode,
            String targetLevelCodes,
            String benefitType,
            String benefitTitle,
            String benefitSummary,
            String iconUrl,
            String highlightText,
            int sortOrder,
            String description,
            String linkedCouponTemplateIds,
            String linkedObjectIds,
            String claimMode,
            Integer quotaPerMember,
            String resetPeriod,
            Integer usageWindowDays,
            Integer grantedMemberCount,
            Integer usedMemberCount,
            OffsetDateTime lastGrantedAt,
            String claimRecords,
            String grantBatches,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record MemberGrowthRecordRow(String recordId, String memberNo, String bizType, String bizNo, String title, long growthValue, Long pointsValue, String changeType, String pointsStatus, Long balanceAfter, OffsetDateTime expireAt, String storeName, String operatorName, String posTerminalId, OffsetDateTime occurredAt, String remark) {
    }

    record MemberSchemeRow(
            String schemeId,
            String schemeName,
            String schemeStatus,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String growthPolicy,
            String pointsPolicy,
            String downgradePolicy,
            String benefitGrantPolicy,
            String operatorName,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record MemberGrowthSchemeRow(String schemeId, String schemeName, String memberSchemeId, String memberSchemeName, String schemeStatus, String publishStatus, String levelCodes, String transactionTypes, String settlementBase, Long baseAmountCent, long growthValue, boolean pointsLinked, Double pointsMultiplier, String expireMode, Integer expireAfterDays, LocalDate expireAt, Integer maxDailyTimes, Integer memberDailyCap, Integer totalDailyCap, String downgradePolicy, String rules, String channels, OffsetDateTime effectiveAt, OffsetDateTime expiredAt, String description, String operator, OffsetDateTime updatedAt) {
    }

    record MemberCodeRow(String memberNo, String nickName, boolean legacyBound, String legacyMemberNo, OffsetDateTime lastRefreshAt, int writeOffCount, OffsetDateTime lastWriteOffAt) {
    }

    record MemberCodeWriteOffRow(String recordId, OffsetDateTime writeOffAt, String storeName, String operatorName, String posTerminalId, String deviceId, String verificationMethod, String idCardMasked, String result, String businessType, String businessNo) {
    }

    record MemberAddressRow(String addressNo, String memberNo, String nickName, String contactName, String phone, String provinceCode, String provinceName, String cityCode, String cityName, String districtCode, String districtName, String locationName, String detailAddress, String addressTag, boolean defaultAddress, Integer addressLimit, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    record MemberEntryRow(String itemNo, String itemType, String itemName, String subtitle, String imageUrl, String shareImageUrl, String linkType, String linkTarget, Long priceCent, Long originalPriceCent, Integer pointsCost, Integer originalPointsCost, Integer stockTotal, Integer stockAvailable, Integer exchangedCount, Integer limitPerMember, String fulfillmentType, String targetMemberLevelCodes, String badgeText, String tagText, int sortOrder, String ruleItems, String extraPayload, String detailHtml, String description, String publishStatus, String channels, OffsetDateTime effectiveAt, OffsetDateTime expiredAt, String operator, OffsetDateTime updatedAt) {
    }
}
