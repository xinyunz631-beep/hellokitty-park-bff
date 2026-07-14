package com.example.hellokitty.adminconfig.dto.member;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Map;

/**
 * 管理后台会员中心接口 DTO。
 */
public final class MemberAdminRecords {

    private MemberAdminRecords() {
    }

    public record ProfileView(
            String memberNo,
            String memberType,
            String memberTypeDisplay,
            String platform,
            String platformDisplay,
            String appId,
            String externalUserId,
            String nickName,
            String avatarUrl,
            String phoneCountryCode,
            String phone,
            String email,
            String address,
            String idCardType,
            String idCardNo,
            String birthday,
            String birthdayUpdatedAt,
            String gender,
            String genderDisplay,
            String regionCode,
            String regionName,
            String sourceChannel,
            String sourceChannelDisplay,
            String memberSchemeId,
            String memberSchemeName,
            String joinStoreId,
            String joinStoreName,
            String joinStoreDisplay,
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
            String pointsExpireAt,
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
            List<String> memberTags,
            List<String> segmentTags,
            List<String> riskFlags,
            boolean blacklistFlag,
            boolean legacyBound,
            String legacyMemberNo,
            String status,
            String statusDisplay,
            String lastVisitAt,
            String lastOrderAt,
            String registeredAt,
            String lastPaidAt,
            int ticketPurchaseCount,
            int fastPassPurchaseCount,
            int annualCardPurchaseCount,
            boolean hasPurchasedTicket,
            boolean hasPurchasedFastPass,
            boolean hasPurchasedAnnualCard,
            List<CouponHolding> couponHoldings,
            List<ChannelUser> channelUsers,
            List<CardAsset> cardAssets,
            List<RightsCard> rightsCards,
            List<TransactionRecord> transactionRecords,
            List<GrowthRecordView> growthRecords,
            List<LevelChangeRecord> levelChangeRecords,
            List<BenefitUsageRecord> benefitRecords,
            List<PointLedgerRecord> pointsRecords,
            List<FreezeRecord> freezeRecords,
            List<PhoneChangeRecord> phoneChangeRecords,
            List<CouponPackageRecord> couponPackages,
            List<RiskRecord> riskRecords,
            List<Map<String, Object>> storedValueRecords,
            List<Map<String, Object>> cardStateRecords,
            List<Map<String, Object>> annualCards,
            String createdAt,
            String updatedAt
    ) {
    }

    public record ProfileLookupView(
            boolean exists,
            boolean canCreate,
            String memberNo,
            String memberStatus,
            String memberSchemeId,
            String memberSchemeName,
            String levelCode,
            String levelName,
            List<CardAsset> cardAssets,
            String targetMemberNo,
            String targetPhone,
            String targetName,
            String targetNickName,
            String targetStatus,
            String targetLevelCode,
            String targetLevelName,
            String targetSchemeId,
            String targetSchemeName,
            String targetJoinStoreId,
            String targetJoinStoreName,
            List<CardAsset> targetCards,
            String suggestedAction
    ) {
    }

    public record ProfileCreateRequest(
            String memberNo,
            String cardNo,
            String phoneCountryCode,
            @NotBlank(message = "phone 不能为空")
            String phone,
            String nickName,
            String memberType,
            String memberSchemeId,
            String memberSchemeName,
            String levelCode,
            String levelName,
            String joinStoreId,
            String joinStoreName,
            String supplementMode,
            String targetMemberNo,
            Boolean openCard,
            String cardSchemeId,
            String cardSchemeName,
            String cardType,
            Boolean autoGenerateCardNo,
            String sourceChannel,
            String operatorReason,
            String remark,
            String operator
    ) {
    }

    public record ProfileOperationRequest(
            @NotBlank(message = "operationType 不能为空")
            String operationType,
            String targetLevelCode,
            String targetLevelName,
            String phoneCountryCode,
            String newPhone,
            String phoneChangeChannel,
            String phoneMergeType,
            Long principalChangeCent,
            Long giftChangeCent,
            Long pointsChange,
            Long growthChange,
            String storeId,
            String storeName,
            List<String> freezeAssetTypes,
            Integer freezeDays,
            String reason,
            String remark,
            String operator
    ) {
    }

    public record ChangeRecordView(
            String changeNo,
            String memberNo,
            String memberName,
            String changeType,
            String beforeValue,
            String afterValue,
            String reason,
            String operatorName,
            String changedAt,
            String remark
    ) {
    }

    public record BlacklistRequest(
            @NotBlank(message = "memberNo 不能为空")
            String memberNo,
            String reason,
            String remark,
            String operatorName
    ) {
    }

    public record BlacklistView(
            String memberNo,
            String memberName,
            String phone,
            List<String> riskTags,
            String reason,
            String operatorName,
            String joinedAt,
            String status,
            String removedAt,
            String removeReason
    ) {
    }

    public record StoreOption(
            String storeId,
            String storeName,
            String storeType,
            String source,
            String storeCode,
            String parentStoreId,
            List<String> sceneTags,
            String status
    ) {
    }

    public record LevelRuleView(
            String levelCode,
            String levelName,
            int levelNo,
            long growthThreshold,
            Double pointsMultiplier,
            Integer qualifyPeriodDays,
            Integer retainPeriodDays,
            Integer gracePeriodDays,
            String downgradePolicy,
            List<String> linkedBenefitNos,
            List<String> memberSchemeIds,
            List<String> memberSchemeNames,
            String badgeColor,
            String iconUrl,
            int sortOrder,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String description,
            String updatedAt
    ) {
    }

    public record LevelRuleUpsertRequest(
            @NotBlank(message = "levelCode 不能为空")
            String levelCode,
            @NotBlank(message = "levelName 不能为空")
            String levelName,
            Integer levelNo,
            Long growthThreshold,
            Double pointsMultiplier,
            Integer qualifyPeriodDays,
            Integer retainPeriodDays,
            Integer gracePeriodDays,
            String downgradePolicy,
            List<String> linkedBenefitNos,
            String badgeColor,
            String iconUrl,
            Integer sortOrder,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String description,
            String operator
    ) {
    }

    public record BenefitView(
            String benefitNo,
            String levelCode,
            List<String> targetLevelCodes,
            List<String> memberSchemeIds,
            List<String> memberSchemeNames,
            String benefitType,
            String benefitTitle,
            String benefitSummary,
            String iconUrl,
            String highlightText,
            int sortOrder,
            String description,
            List<String> linkedCouponTemplateIds,
            List<String> linkedObjectIds,
            String claimMode,
            Integer quotaPerMember,
            String resetPeriod,
            Integer usageWindowDays,
            Integer grantedMemberCount,
            Integer usedMemberCount,
            String lastGrantedAt,
            List<BenefitClaimRecord> claimRecords,
            List<BenefitGrantBatch> grantBatches,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator,
            String updatedAt
    ) {
    }

    public record BenefitUpsertRequest(
            @NotBlank(message = "benefitNo 不能为空")
            String benefitNo,
            @NotBlank(message = "levelCode 不能为空")
            String levelCode,
            List<String> targetLevelCodes,
            @NotBlank(message = "benefitType 不能为空")
            String benefitType,
            @NotBlank(message = "benefitTitle 不能为空")
            String benefitTitle,
            @NotBlank(message = "benefitSummary 不能为空")
            String benefitSummary,
            String iconUrl,
            String highlightText,
            Integer sortOrder,
            String description,
            List<String> linkedCouponTemplateIds,
            List<String> linkedObjectIds,
            String claimMode,
            Integer quotaPerMember,
            String resetPeriod,
            Integer usageWindowDays,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator
    ) {
    }

    public record BenefitGrantRequest(
            @NotBlank(message = "fileName 不能为空")
            String fileName,
            boolean needRegister,
            Boolean allowRegister,
            String memberSchemeId,
            String memberSchemeName,
            String cardLevelCode,
            String cardLevelName,
            String storeId,
            String storeName,
            String shopId,
            String shopName,
            String grantReason,
            String operatorRemark,
            String remark,
            String operator
    ) {
    }

    public record GrowthRecordView(
            String recordId,
            String memberNo,
            String bizType,
            String bizTypeDisplay,
            String bizNo,
            String bizNoDisplay,
            String title,
            long growthValue,
            Long pointsValue,
            String changeType,
            String changeTypeDisplay,
            String pointsStatus,
            String pointsStatusDisplay,
            Long balanceAfter,
            String expireAt,
            String storeName,
            String operatorName,
            String posTerminalId,
            String occurredAt,
            String remark
    ) {
    }

    public record GrowthSchemeView(
            String schemeId,
            String schemeName,
            String memberSchemeId,
            String memberSchemeName,
            String schemeStatus,
            String publishStatus,
            List<String> levelCodes,
            List<String> transactionTypes,
            List<String> transactionTypeDisplays,
            String settlementBase,
            String settlementBaseDisplay,
            Long baseAmountCent,
            long growthValue,
            boolean pointsLinked,
            Double pointsMultiplier,
            String pointsMultiplierDisplay,
            String expireMode,
            String expireModeDisplay,
            Integer expireAfterDays,
            String expireAt,
            Integer maxDailyTimes,
            Integer memberDailyCap,
            Integer totalDailyCap,
            String downgradePolicy,
            String downgradePolicyDisplay,
            List<GrowthSchemeRule> rules,
            List<String> channels,
            List<String> channelDisplays,
            String effectiveAt,
            String expiredAt,
            String description,
            String operator,
            String updatedAt
    ) {
    }

    public record GrowthSchemeRule(
            String ruleId,
            String sceneName,
            String sourceType,
            String sourceTypeDisplay,
            String transactionType,
            String transactionTypeDisplay,
            String settlementBase,
            String settlementBaseDisplay,
            Long baseAmountCent,
            long growthValue,
            Integer dailyMemberCap,
            Integer monthlyMemberCap,
            String effectiveAfter,
            String effectiveAfterDisplay
    ) {
    }

    public record GrowthSchemeUpsertRequest(
            @NotBlank(message = "schemeId 不能为空")
            String schemeId,
            @NotBlank(message = "schemeName 不能为空")
            String schemeName,
            String memberSchemeId,
            String memberSchemeName,
            String schemeStatus,
            String publishStatus,
            List<String> levelCodes,
            List<String> transactionTypes,
            String settlementBase,
            Long baseAmountCent,
            Long growthValue,
            Boolean pointsLinked,
            Double pointsMultiplier,
            String expireMode,
            Integer expireAfterDays,
            String expireAt,
            Integer maxDailyTimes,
            Integer memberDailyCap,
            Integer totalDailyCap,
            String downgradePolicy,
            List<GrowthSchemeRule> rules,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String description,
            String operator
    ) {
    }

    public record GrowthSchemeStatusRequest(
            @NotBlank(message = "schemeStatus 不能为空")
            String schemeStatus,
            String operator
    ) {
    }

    public record CodeRecordView(
            String memberNo,
            String nickName,
            String qrContent,
            int refreshIntervalSeconds,
            boolean legacyBound,
            String legacyMemberNo,
            String lastRefreshAt,
            int writeOffCount,
            String lastWriteOffAt,
            List<CodeWriteOffRecord> writeOffRecords
    ) {
    }

    public record AddressRecordView(
            String addressNo,
            String memberNo,
            String nickName,
            String contactName,
            String phone,
            String provinceCode,
            String provinceName,
            String cityCode,
            String cityName,
            String districtCode,
            String districtName,
            String locationName,
            String detailAddress,
            String addressTag,
            boolean defaultAddress,
            Integer addressLimit,
            String createdAt,
            String updatedAt
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record EntryItemView(
            String itemNo,
            String itemType,
            String itemName,
            String subtitle,
            String imageUrl,
            String shareImageUrl,
            String linkType,
            String linkTarget,
            Long priceCent,
            Long originalPriceCent,
            Integer pointsCost,
            Integer originalPointsCost,
            Integer stockTotal,
            Integer stockAvailable,
            Integer exchangedCount,
            Integer limitPerMember,
            String fulfillmentType,
            List<String> targetMemberLevelCodes,
            String badgeText,
            String tagText,
            int sortOrder,
            List<EntryRuleItem> ruleItems,
            String extraPayload,
            String detailHtml,
            String description,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator,
            String updatedAt
    ) {
    }

    public record EntryItemUpsertRequest(
            @NotBlank(message = "itemNo 不能为空")
            String itemNo,
            @NotBlank(message = "itemType 不能为空")
            String itemType,
            @NotBlank(message = "itemName 不能为空")
            String itemName,
            String subtitle,
            String imageUrl,
            String shareImageUrl,
            String linkType,
            String linkTarget,
            Long priceCent,
            Long originalPriceCent,
            Integer pointsCost,
            Integer originalPointsCost,
            Integer stockTotal,
            Integer stockAvailable,
            Integer exchangedCount,
            Integer limitPerMember,
            String fulfillmentType,
            List<String> targetMemberLevelCodes,
            String badgeText,
            String tagText,
            Integer sortOrder,
            List<EntryRuleItem> ruleItems,
            String extraPayload,
            String detailHtml,
            String description,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator
    ) {
    }

    public record EntryRuleItem(
            String ruleType,
            String title,
            String value,
            Integer limitValue
    ) {
    }

    public record CouponHolding(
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
            String claimedAt,
            String usedAt,
            String expiredAt,
            String batchId,
            String batchTitle,
            String issueSource,
            String issueSourceDisplay,
            String issueSceneName,
            String storeName,
            String operatorName,
            String businessType,
            String businessTypeDisplay,
            String businessNo,
            String businessNoDisplay,
            String orderNo,
            String orderNoDisplay
    ) {
    }

    public record ChannelUser(
            String channelUserId,
            String channelName,
            String appName,
            String appId,
            String openId,
            String unionId,
            String externalUserId,
            String joinedAt,
            String lastActiveAt,
            String status
    ) {
    }

    public record CardAsset(
            String cardId,
            String cardNo,
            String cardSchemeName,
            String cardType,
            String planName,
            String brandName,
            String levelName,
            String openStoreId,
            String openStoreName,
            long balanceCent,
            long cardCoinBalanceCent,
            long activityBalanceCent,
            Long principalBalanceCent,
            Long giftBalanceCent,
            Long frozenBalanceCent,
            Long rechargeAmountTotalCent,
            Integer rechargeTimesTotal,
            Long consumptionAmountTotalCent,
            Integer consumptionTimesTotal,
            String validUntil,
            String validityText,
            String state,
            String stateUpdatedAt,
            long pointsBalance,
            long growthValue
    ) {
    }

    public record RightsCard(String rightsCardNo, String brandName, String planName, String validUntil, String cardStatus, List<String> linkedBenefitNos) {
    }

    public record TransactionRecord(
            String transactionNo,
            String cardNo,
            String type,
            String typeDisplay,
            String source,
            String sourceDisplay,
            String storeName,
            String occurredAt,
            long amountCent,
            Long discountAmountCent,
            String payMethod,
            String payMethodDisplay,
            String status,
            String statusDisplay,
            String orderNo,
            String orderNoDisplay
    ) {
    }

    public record LevelChangeRecord(String changeNo, String cardNo, String beforeLevelName, String afterLevelName, String planName, String changeType, String operatorName, String changedAt, Long paidAmountCent, String remark) {
    }

    public record BenefitUsageRecord(
            String benefitNo,
            String benefitTitle,
            String benefitDisplay,
            String benefitSummaryDisplay,
            String claimMode,
            String claimModeDisplay,
            String sourceBatchNo,
            String sourceFileName,
            String sourceBatchDisplay,
            String claimedAt,
            String validUntil,
            String validityDisplay,
            Long paidAmountCent,
            String status,
            String statusDisplay,
            String operatorName,
            String remark
    ) {
    }

    public record BenefitClaimRecord(String claimRecordId, String memberNo, String memberName, String memberPhone, String levelName, String claimMode, String sourceBatchNo, String sourceFileName, String claimedAt, String validUntil, Long paidAmountCent, String status, String operatorName, String remark) {
    }

    public record BenefitGrantBatch(String batchNo, String benefitNo, String benefitTitle, String fileName, boolean needRegister, String memberSchemeName, String cardLevelName, String shopName, String submittedAt, String finishedAt, String resultStatus, int successCount, int failCount, long totalAmountCent, String operatorName, String failFileName) {
    }

    public record PointLedgerRecord(
            String pointNo,
            String cardNo,
            String planName,
            String occurredAt,
            String source,
            String sourceDisplay,
            String transactionType,
            String transactionTypeDisplay,
            String changeType,
            String changeTypeDisplay,
            long pointsValue,
            long balanceAfter,
            String orderNo,
            String orderNoDisplay
    ) {
    }

    public record FreezeRecord(String freezeNo, String assetNo, String freezeType, String frozenAt, String deadlineAt, String reason, String status, String unfrozenAt) {
    }

    public record PhoneChangeRecord(String changeNo, String oldPhone, String newPhone, String changedAt, String channel, String operatorName, String remark) {
    }

    public record CouponPackageRecord(
            String packageNo,
            String packageInstanceId,
            String packageId,
            String packageName,
            String brandName,
            String memberNo,
            String source,
            String sourceDisplay,
            String sourceId,
            String sourceName,
            String businessNo,
            String businessNoDisplay,
            List<String> couponNos,
            int couponInstanceCount,
            long redeemedCouponCount,
            String claimAt,
            String expiredAt,
            String changedAt,
            String status,
            String statusDisplay,
            String packageStatus,
            String packageStatusDisplay,
            String sourceActivityName
    ) {
    }

    public record RiskRecord(String riskNo, String riskType, String triggerCondition, String triggeredAt, String status, String action, String operatorName) {
    }

    public record CodeWriteOffRecord(
            String recordId,
            String writeOffAt,
            String storeName,
            String operatorName,
            String posTerminalId,
            String deviceId,
            String verificationMethod,
            String idCardMasked,
            String result,
            String businessType,
            String businessNo
    ) {
    }
}
