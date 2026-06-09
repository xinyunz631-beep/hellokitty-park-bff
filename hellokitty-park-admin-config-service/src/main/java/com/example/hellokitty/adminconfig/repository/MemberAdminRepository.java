package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.AddressRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitClaimRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantBatch;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeWriteOffRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryRuleItem;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeRule;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeStatusRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileOperationRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileView;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberAddressRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberBenefitRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberCodeRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberCodeWriteOffRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberEntryRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberGrowthRecordRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberGrowthSchemeRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberLevelRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台会员中心仓库。
 */
@Repository
public class MemberAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(MemberAdminRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final Set<String> SCHEME_STATUSES = Set.of("enabled", "disabled");

    private static final Set<String> MEMBER_STATUSES = Set.of("active", "silent", "disabled");

    private static final Set<String> ENTRY_TYPES = Set.of("MALL", "COUPON", "EXCHANGE", "HOTEL", "SERVICE");

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<BenefitClaimRecord>> BENEFIT_CLAIM_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<BenefitGrantBatch>> BENEFIT_GRANT_BATCH_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<GrowthSchemeRule>> GROWTH_SCHEME_RULE_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<EntryRuleItem>> ENTRY_RULE_LIST_TYPE = new TypeReference<>() {
    };

    private final MemberAdminMapper memberAdminMapper;

    private final ObjectMapper objectMapper;

    public MemberAdminRepository(MemberAdminMapper memberAdminMapper, ObjectMapper objectMapper) {
        this.memberAdminMapper = memberAdminMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<ProfileView> findProfiles(String keyword, String status, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalMemberStatus(status);
        long total = memberAdminMapper.countProfiles(trimToNull(keyword), normalizedStatus);
        List<ProfileView> list = memberAdminMapper.findProfileRows(
                        trimToNull(keyword),
                        normalizedStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProfileView)
                .toList();
        return new PageResult<>(total, list);
    }

    public ProfileView operateProfile(String memberNo, ProfileOperationRequest request) {
        MemberProfileRow row = resolveProfile(memberNo);
        String operationType = requireText(request.operationType(), "operationType");
        String levelCode = null;
        String phone = null;
        String status = null;
        Long growthChange = null;
        Long pointsChange = null;
        Long principalChangeCent = null;
        Long giftChangeCent = null;
        Boolean blacklistFlag = null;
        String riskFlagsJson = null;
        List<String> riskFlags = new ArrayList<>(readList(row.riskFlags(), STRING_LIST_TYPE, List.of()));

        switch (operationType) {
            case "adjustLevel" -> levelCode = requireText(request.targetLevelCode(), "targetLevelCode");
            case "adjustAsset" -> {
                growthChange = request.growthChange();
                pointsChange = request.pointsChange();
                principalChangeCent = request.principalChangeCent();
                giftChangeCent = request.giftChangeCent();
            }
            case "freezeAsset" -> {
                riskFlags = addFlag(riskFlags, "资产冻结");
                riskFlagsJson = writeJson(riskFlags, List.of());
            }
            case "changePhone" -> phone = requireText(request.newPhone(), "newPhone");
            case "blacklist" -> {
                blacklistFlag = true;
                riskFlags = addFlag(riskFlags, "黑名单");
                riskFlagsJson = writeJson(riskFlags, List.of());
            }
            case "removeBlacklist" -> {
                blacklistFlag = false;
                riskFlags.removeIf("黑名单"::equals);
                riskFlagsJson = writeJson(riskFlags, List.of());
            }
            case "disableMember" -> {
                status = "DISABLED";
                riskFlags = addFlag(riskFlags, "已注销");
                riskFlagsJson = writeJson(riskFlags, List.of());
            }
            default -> throw new BizException("ADMIN_MEMBER_OPERATION_INVALID", "operationType 不合法");
        }

        OffsetDateTime now = OffsetDateTime.now();
        int affected = memberAdminMapper.updateProfileOperation(
                row.memberNo(),
                levelCode,
                phone,
                status,
                growthChange,
                pointsChange,
                principalChangeCent,
                giftChangeCent,
                blacklistFlag,
                riskFlagsJson,
                normalizeOperator(request.operator()),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在");
        }
        memberAdminMapper.insertProfileOperationLog(
                "MEMBER_OP_" + UUID.randomUUID().toString().replace("-", ""),
                row.memberNo(),
                operationType,
                writeJson(request, "{}"),
                trimToNull(request.reason()),
                trimToNull(request.remark()),
                normalizeOperator(request.operator()),
                now
        );
        return toProfileView(resolveProfile(row.memberNo()));
    }

    public PageResult<LevelRuleView> findLevels(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = memberAdminMapper.countLevels(trimToNull(keyword), normalizedPublishStatus);
        List<LevelRuleView> list = memberAdminMapper.findLevelRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toLevelView)
                .toList();
        return new PageResult<>(total, list);
    }

    public LevelRuleView findLevel(String levelCode) {
        return toLevelView(resolveLevel(levelCode));
    }

    public LevelRuleView upsertLevel(LevelRuleUpsertRequest request) {
        String levelCode = requireText(request.levelCode(), "levelCode");
        String publishStatus = normalizePublishStatus(request.publishStatus());
        int affected = memberAdminMapper.upsertLevel(
                levelCode,
                requireText(request.levelName(), "levelName"),
                positiveOrDefault(request.levelNo(), 1),
                defaultLong(request.growthThreshold(), 0L),
                request.pointsMultiplier(),
                request.qualifyPeriodDays(),
                request.retainPeriodDays(),
                request.gracePeriodDays(),
                normalizeOptionalDowngradePolicy(request.downgradePolicy()),
                writeJson(defaultList(request.linkedBenefitNos(), List.of()), List.of()),
                trimToNull(request.badgeColor()),
                trimToNull(request.iconUrl()),
                value(request.sortOrder()),
                dbStatusFromPublish(publishStatus),
                publishStatus,
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                trimToNull(request.description()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存会员等级失败");
        }
        return findLevel(levelCode);
    }

    public PageResult<BenefitView> findBenefits(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = memberAdminMapper.countBenefits(trimToNull(keyword), normalizedPublishStatus);
        List<BenefitView> list = memberAdminMapper.findBenefitRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toBenefitView)
                .toList();
        return new PageResult<>(total, list);
    }

    public BenefitView findBenefit(String benefitNo) {
        return toBenefitView(resolveBenefit(benefitNo));
    }

    public BenefitView upsertBenefit(BenefitUpsertRequest request) {
        String benefitNo = requireText(request.benefitNo(), "benefitNo");
        String publishStatus = normalizePublishStatus(request.publishStatus());
        int affected = memberAdminMapper.upsertBenefit(
                benefitNo,
                requireText(request.levelCode(), "levelCode"),
                writeJson(defaultList(request.targetLevelCodes(), List.of(request.levelCode())), List.of()),
                toDbBenefitType(request.benefitType()),
                requireText(request.benefitTitle(), "benefitTitle"),
                requireText(request.benefitSummary(), "benefitSummary"),
                trimToNull(request.iconUrl()),
                trimToNull(request.highlightText()),
                value(request.sortOrder()),
                trimToNull(request.description()),
                writeJson(defaultList(request.linkedCouponTemplateIds(), List.of()), List.of()),
                writeJson(defaultList(request.linkedObjectIds(), List.of()), List.of()),
                trimToNull(request.claimMode()),
                request.quotaPerMember(),
                trimToNull(request.resetPeriod()),
                request.usageWindowDays(),
                dbStatusFromPublish(publishStatus),
                publishStatus,
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存会员权益失败");
        }
        return findBenefit(benefitNo);
    }

    public BenefitView grantBenefit(String benefitNo, BenefitGrantRequest request) {
        MemberBenefitRow row = resolveBenefit(benefitNo);
        List<BenefitGrantBatch> batches = new ArrayList<>(readList(
                row.grantBatches(),
                BENEFIT_GRANT_BATCH_LIST_TYPE,
                List.of()
        ));
        OffsetDateTime now = OffsetDateTime.now();
        batches.add(0, new BenefitGrantBatch(
                "BENEFIT_GRANT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                row.benefitNo(),
                row.benefitTitle(),
                requireText(request.fileName(), "fileName"),
                request.needRegister(),
                trimToNull(request.memberSchemeName()),
                trimToNull(request.cardLevelName()),
                trimToNull(request.shopName()),
                formatTime(now),
                null,
                "processing",
                0,
                0,
                0L,
                normalizeOperator(request.operator()),
                null
        ));
        int affected = memberAdminMapper.appendBenefitGrantBatch(
                row.benefitNo(),
                writeJson(batches, List.of()),
                writeJson(readList(row.claimRecords(), BENEFIT_CLAIM_LIST_TYPE, List.of()), List.of()),
                0,
                normalizeOperator(request.operator()),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_BENEFIT_NOT_FOUND", "会员权益不存在");
        }
        return findBenefit(row.benefitNo());
    }

    public PageResult<GrowthRecordView> findGrowthRecords(String keyword, int page, int size) {
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countGrowthRecords(trimToNull(keyword));
        List<GrowthRecordView> list = memberAdminMapper.findGrowthRecordRows(trimToNull(keyword), window.limit(), window.offset())
                .stream()
                .map(this::toGrowthRecordView)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<GrowthSchemeView> findGrowthSchemes(String keyword, String schemeStatus, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedSchemeStatus = normalizeOptionalSchemeStatus(schemeStatus);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = memberAdminMapper.countGrowthSchemes(trimToNull(keyword), normalizedSchemeStatus, normalizedPublishStatus);
        List<GrowthSchemeView> list = memberAdminMapper.findGrowthSchemeRows(
                        trimToNull(keyword),
                        normalizedSchemeStatus,
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toGrowthSchemeView)
                .toList();
        return new PageResult<>(total, list);
    }

    public GrowthSchemeView findGrowthScheme(String schemeId) {
        return toGrowthSchemeView(resolveGrowthScheme(schemeId));
    }

    public GrowthSchemeView upsertGrowthScheme(GrowthSchemeUpsertRequest request) {
        String schemeId = requireText(request.schemeId(), "schemeId");
        int affected = memberAdminMapper.upsertGrowthScheme(
                schemeId,
                requireText(request.schemeName(), "schemeName"),
                trimToNull(request.memberSchemeId()),
                trimToNull(request.memberSchemeName()),
                normalizeSchemeStatus(request.schemeStatus()),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.levelCodes(), List.of()), List.of()),
                writeJson(defaultList(request.transactionTypes(), List.of()), List.of()),
                defaultText(request.settlementBase(), "paidAmount"),
                request.baseAmountCent(),
                defaultLong(request.growthValue(), 0L),
                Boolean.TRUE.equals(request.pointsLinked()),
                request.pointsMultiplier(),
                defaultText(request.expireMode(), "never"),
                request.expireAfterDays(),
                parseDate(request.expireAt()),
                request.maxDailyTimes(),
                request.memberDailyCap(),
                request.totalDailyCap(),
                normalizeOptionalDowngradePolicy(request.downgradePolicy()),
                writeJson(defaultList(request.rules(), List.of()), List.of()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                trimToNull(request.description()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存成长值方案失败");
        }
        return findGrowthScheme(schemeId);
    }

    public GrowthSchemeView updateGrowthSchemeStatus(String schemeId, GrowthSchemeStatusRequest request) {
        MemberGrowthSchemeRow row = resolveGrowthScheme(schemeId);
        int affected = memberAdminMapper.updateGrowthSchemeStatus(
                row.schemeId(),
                normalizeSchemeStatus(request.schemeStatus()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_GROWTH_SCHEME_NOT_FOUND", "成长值方案不存在");
        }
        return findGrowthScheme(row.schemeId());
    }

    public PageResult<CodeRecordView> findCodes(String keyword, int page, int size) {
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countCodes(trimToNull(keyword));
        List<CodeRecordView> list = memberAdminMapper.findCodeRows(trimToNull(keyword), window.limit(), window.offset())
                .stream()
                .map(this::toCodeView)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<AddressRecordView> findAddresses(String keyword, int page, int size) {
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countAddresses(trimToNull(keyword));
        List<AddressRecordView> list = memberAdminMapper.findAddressRows(trimToNull(keyword), window.limit(), window.offset())
                .stream()
                .map(this::toAddressView)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<EntryItemView> findEntries(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = memberAdminMapper.countEntries(trimToNull(keyword), normalizedPublishStatus);
        List<EntryItemView> list = memberAdminMapper.findEntryRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toEntryView)
                .toList();
        return new PageResult<>(total, list);
    }

    public EntryItemView findEntry(String itemNo) {
        return toEntryView(resolveEntry(itemNo));
    }

    public EntryItemView upsertEntry(EntryItemUpsertRequest request) {
        String itemNo = requireText(request.itemNo(), "itemNo");
        String publishStatus = normalizePublishStatus(request.publishStatus());
        int affected = memberAdminMapper.upsertEntry(
                itemNo,
                normalizeEntryType(request.itemType()),
                requireText(request.itemName(), "itemName"),
                trimToNull(request.subtitle()),
                trimToNull(request.imageUrl()),
                trimToNull(request.shareImageUrl()),
                defaultText(request.linkType(), "PAGE"),
                trimToNull(request.linkTarget()),
                request.priceCent(),
                request.originalPriceCent(),
                request.pointsCost(),
                request.originalPointsCost(),
                request.stockTotal(),
                request.stockAvailable(),
                request.exchangedCount(),
                request.limitPerMember(),
                trimToNull(request.fulfillmentType()),
                writeJson(defaultList(request.targetMemberLevelCodes(), List.of()), List.of()),
                trimToNull(request.badgeText()),
                trimToNull(request.tagText()),
                value(request.sortOrder()),
                writeJson(defaultList(request.ruleItems(), List.of()), List.of()),
                trimToNull(request.extraPayload()),
                trimToNull(request.detailHtml()),
                trimToNull(request.description()),
                dbStatusFromPublish(publishStatus),
                publishStatus,
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存会员入口失败");
        }
        return findEntry(itemNo);
    }

    private ProfileView toProfileView(MemberProfileRow row) {
        return new ProfileView(
                row.memberNo(),
                defaultText(row.memberType(), "member"),
                "SERVER_SIDE",
                "SERVER_SIDE",
                "MASKED",
                defaultText(row.nickName(), "微信用户"),
                row.avatarUrl(),
                defaultText(row.phone(), "未绑定"),
                row.email(),
                row.address(),
                row.idCardType(),
                row.idCardNo(),
                formatDate(row.birthday()),
                formatTime(row.birthdayUpdatedAt()),
                row.gender(),
                row.regionCode(),
                row.regionName(),
                row.sourceChannel(),
                row.joinStoreId(),
                row.joinStoreName(),
                row.firstCardBrandName(),
                row.remark(),
                row.carPlateNo(),
                row.onlineStoreUrl(),
                row.levelCode(),
                row.levelName(),
                row.levelNo(),
                row.badgeColor(),
                row.iconUrl(),
                row.growthValue(),
                row.nextLevelCode(),
                row.nextLevelName(),
                row.nextLevelGrowth(),
                row.pointsBalance(),
                row.pendingPoints(),
                row.expiringPoints(),
                formatTime(row.pointsExpireAt()),
                row.couponCount(),
                row.favoriteCount(),
                row.orderCount(),
                row.paidAmountCent(),
                row.cardBalanceCent(),
                row.principalBalanceCent(),
                row.giftBalanceCent(),
                row.frozenBalanceCent(),
                row.distributionAmountCent(),
                readList(row.memberTags(), STRING_LIST_TYPE, List.of()),
                readList(row.segmentTags(), STRING_LIST_TYPE, List.of()),
                readList(row.riskFlags(), STRING_LIST_TYPE, List.of()),
                row.blacklistFlag(),
                row.legacyBound(),
                row.legacyMemberNo(),
                row.status(),
                formatTime(row.lastVisitAt()),
                formatTime(row.lastOrderAt()),
                formatTime(row.registeredAt()),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                formatTime(row.createdAt()),
                formatTime(row.updatedAt())
        );
    }

    private LevelRuleView toLevelView(MemberLevelRow row) {
        return new LevelRuleView(
                row.levelCode(),
                row.levelName(),
                row.levelNo(),
                row.growthThreshold(),
                row.pointsMultiplier(),
                row.qualifyPeriodDays(),
                row.retainPeriodDays(),
                row.gracePeriodDays(),
                row.downgradePolicy(),
                readList(row.linkedBenefitNos(), STRING_LIST_TYPE, List.of()),
                row.badgeColor(),
                row.iconUrl(),
                row.sortOrder(),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.description(),
                formatTime(row.updatedAt())
        );
    }

    private BenefitView toBenefitView(MemberBenefitRow row) {
        return new BenefitView(
                row.benefitNo(),
                row.levelCode(),
                readList(row.targetLevelCodes(), STRING_LIST_TYPE, List.of(row.levelCode())),
                toApiBenefitType(row.benefitType()),
                row.benefitTitle(),
                row.benefitSummary(),
                row.iconUrl(),
                row.highlightText(),
                row.sortOrder(),
                row.description(),
                readList(row.linkedCouponTemplateIds(), STRING_LIST_TYPE, List.of()),
                readList(row.linkedObjectIds(), STRING_LIST_TYPE, List.of()),
                row.claimMode(),
                row.quotaPerMember(),
                row.resetPeriod(),
                row.usageWindowDays(),
                row.grantedMemberCount(),
                row.usedMemberCount(),
                formatTime(row.lastGrantedAt()),
                readList(row.claimRecords(), BENEFIT_CLAIM_LIST_TYPE, List.of()),
                readList(row.grantBatches(), BENEFIT_GRANT_BATCH_LIST_TYPE, List.of()),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private GrowthRecordView toGrowthRecordView(MemberGrowthRecordRow row) {
        return new GrowthRecordView(
                row.recordId(),
                row.memberNo(),
                row.bizType(),
                row.bizNo(),
                row.title(),
                row.growthValue(),
                row.pointsValue(),
                row.changeType(),
                row.pointsStatus(),
                row.balanceAfter(),
                formatTime(row.expireAt()),
                row.storeName(),
                row.operatorName(),
                row.posTerminalId(),
                formatTime(row.occurredAt()),
                row.remark()
        );
    }

    private GrowthSchemeView toGrowthSchemeView(MemberGrowthSchemeRow row) {
        return new GrowthSchemeView(
                row.schemeId(),
                row.schemeName(),
                row.memberSchemeId(),
                row.memberSchemeName(),
                row.schemeStatus(),
                row.publishStatus(),
                readList(row.levelCodes(), STRING_LIST_TYPE, List.of()),
                readList(row.transactionTypes(), STRING_LIST_TYPE, List.of()),
                row.settlementBase(),
                row.baseAmountCent(),
                row.growthValue(),
                row.pointsLinked(),
                row.pointsMultiplier(),
                row.expireMode(),
                row.expireAfterDays(),
                formatDate(row.expireAt()),
                row.maxDailyTimes(),
                row.memberDailyCap(),
                row.totalDailyCap(),
                row.downgradePolicy(),
                readList(row.rules(), GROWTH_SCHEME_RULE_LIST_TYPE, List.of()),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.description(),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private CodeRecordView toCodeView(MemberCodeRow row) {
        List<CodeWriteOffRecord> writeOffRecords = memberAdminMapper.findCodeWriteOffRows(row.memberNo())
                .stream()
                .map(this::toCodeWriteOffRecord)
                .toList();
        return new CodeRecordView(
                row.memberNo(),
                row.nickName(),
                "MEMBER_CODE_TOKEN:" + UUID.nameUUIDFromBytes(row.memberNo().getBytes(StandardCharsets.UTF_8)),
                30,
                row.legacyBound(),
                row.legacyMemberNo(),
                formatTime(row.lastRefreshAt()),
                row.writeOffCount(),
                formatTime(row.lastWriteOffAt()),
                writeOffRecords
        );
    }

    private CodeWriteOffRecord toCodeWriteOffRecord(MemberCodeWriteOffRow row) {
        return new CodeWriteOffRecord(
                row.recordId(),
                formatTime(row.writeOffAt()),
                row.storeName(),
                row.operatorName(),
                row.posTerminalId(),
                row.deviceId(),
                row.verificationMethod(),
                row.idCardMasked(),
                row.result(),
                row.businessType(),
                row.businessNo()
        );
    }

    private AddressRecordView toAddressView(MemberAddressRow row) {
        return new AddressRecordView(
                row.addressNo(),
                row.memberNo(),
                row.nickName(),
                row.contactName(),
                row.phone(),
                row.provinceCode(),
                row.provinceName(),
                row.cityCode(),
                row.cityName(),
                row.districtCode(),
                row.districtName(),
                row.locationName(),
                row.detailAddress(),
                row.addressTag(),
                row.defaultAddress(),
                row.addressLimit(),
                formatTime(row.createdAt()),
                formatTime(row.updatedAt())
        );
    }

    private EntryItemView toEntryView(MemberEntryRow row) {
        return new EntryItemView(
                row.itemNo(),
                row.itemType(),
                row.itemName(),
                row.subtitle(),
                row.imageUrl(),
                row.shareImageUrl(),
                row.linkType(),
                row.linkTarget(),
                row.priceCent(),
                row.originalPriceCent(),
                row.pointsCost(),
                row.originalPointsCost(),
                row.stockTotal(),
                row.stockAvailable(),
                row.exchangedCount(),
                row.limitPerMember(),
                row.fulfillmentType(),
                readList(row.targetMemberLevelCodes(), STRING_LIST_TYPE, List.of()),
                row.badgeText(),
                row.tagText(),
                row.sortOrder(),
                readList(row.ruleItems(), ENTRY_RULE_LIST_TYPE, List.of()),
                row.extraPayload(),
                row.detailHtml(),
                row.description(),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private MemberProfileRow resolveProfile(String memberNo) {
        MemberProfileRow row = memberAdminMapper.findProfileRowByMemberNo(requireText(memberNo, "memberNo"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在");
        }
        return row;
    }

    private MemberLevelRow resolveLevel(String levelCode) {
        MemberLevelRow row = memberAdminMapper.findLevelRowByCode(requireText(levelCode, "levelCode"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_LEVEL_NOT_FOUND", "会员等级不存在");
        }
        return row;
    }

    private MemberBenefitRow resolveBenefit(String benefitNo) {
        MemberBenefitRow row = memberAdminMapper.findBenefitRowByNo(requireText(benefitNo, "benefitNo"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_BENEFIT_NOT_FOUND", "会员权益不存在");
        }
        return row;
    }

    private MemberGrowthSchemeRow resolveGrowthScheme(String schemeId) {
        MemberGrowthSchemeRow row = memberAdminMapper.findGrowthSchemeRowById(requireText(schemeId, "schemeId"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_GROWTH_SCHEME_NOT_FOUND", "成长值方案不存在");
        }
        return row;
    }

    private MemberEntryRow resolveEntry(String itemNo) {
        MemberEntryRow row = memberAdminMapper.findEntryRowByNo(requireText(itemNo, "itemNo"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_ENTRY_NOT_FOUND", "会员入口不存在");
        }
        return row;
    }

    private String writeJson(Object value, Object defaultValue) {
        try {
            return objectMapper.writeValueAsString(value == null ? defaultValue : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_MEMBER_JSON_INVALID", "会员配置 JSON 字段不合法");
        }
    }

    private <T> List<T> readList(String value, TypeReference<List<T>> type, List<T> defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            List<T> list = objectMapper.readValue(value, type);
            return list == null ? defaultValue : list;
        } catch (Exception exception) {
            log.warn("解析会员 JSON 字段失败 message={}", exception.getMessage());
            return defaultValue;
        }
    }

    private List<String> addFlag(List<String> flags, String flag) {
        LinkedHashSet<String> merged = new LinkedHashSet<>(flags);
        merged.add(flag);
        return new ArrayList<>(merged);
    }

    private String normalizePublishStatus(String value) {
        String normalized = defaultText(value, "draft");
        if (!PUBLISH_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_PUBLISH_STATUS_INVALID", "publishStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalPublishStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizePublishStatus(value);
    }

    private String normalizeSchemeStatus(String value) {
        String normalized = defaultText(value, "enabled");
        if (!SCHEME_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_SCHEME_STATUS_INVALID", "schemeStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalSchemeStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeSchemeStatus(value);
    }

    private String normalizeOptionalMemberStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!MEMBER_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_STATUS_INVALID", "status 不合法");
        }
        return normalized;
    }

    private String normalizeEntryType(String value) {
        String normalized = requireText(value, "itemType");
        if (!ENTRY_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_ENTRY_TYPE_INVALID", "itemType 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalDowngradePolicy(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        if (!Set.of("retain", "autoDowngrade", "manualReview").contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_DOWNGRADE_POLICY_INVALID", "downgradePolicy 不合法");
        }
        return normalized;
    }

    private String toDbBenefitType(String value) {
        return switch (requireText(value, "benefitType")) {
            case "birthday" -> "BIRTHDAY";
            case "parking" -> "PARKING";
            case "couponPack" -> "COUPON_PACK";
            case "discount" -> "DISCOUNT";
            case "service" -> "SERVICE";
            case "activity" -> "ACTIVITY";
            default -> throw new BizException("ADMIN_MEMBER_BENEFIT_TYPE_INVALID", "benefitType 不合法");
        };
    }

    private String toApiBenefitType(String value) {
        if (!StringUtils.hasText(value)) {
            return "service";
        }
        return switch (value.trim()) {
            case "BIRTHDAY" -> "birthday";
            case "PARKING" -> "parking";
            case "COUPON_PACK" -> "couponPack";
            case "DISCOUNT", "SHOPPING", "DINING" -> "discount";
            case "ACTIVITY" -> "activity";
            default -> "service";
        };
    }

    private String dbStatusFromPublish(String publishStatus) {
        return "published".equals(publishStatus) ? "ENABLED" : "DISABLED";
    }

    private OffsetDateTime parseApiTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
            } catch (DateTimeParseException exception) {
                try {
                    return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                            .atZone(DEFAULT_ZONE)
                            .toOffsetDateTime();
                } catch (DateTimeParseException nested) {
                    throw new BizException("ADMIN_MEMBER_TIME_INVALID", "时间格式必须为 YYYY-MM-DD HH:mm 或 ISO-8601");
                }
            }
        }
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new BizException("ADMIN_MEMBER_DATE_INVALID", "日期格式必须为 YYYY-MM-DD");
        }
    }

    private String formatDate(LocalDate value) {
        return value == null ? null : value.toString();
    }

    private String formatTime(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(API_TIME_FORMATTER);
    }

    private String normalizeOperator(String value) {
        return StringUtils.hasText(value) ? value.trim() : "system";
    }

    private String requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_MEMBER_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private int positiveOrDefault(Integer value, int defaultValue) {
        return value == null || value <= 0 ? defaultValue : value;
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private long defaultLong(Long value, long defaultValue) {
        return value == null ? defaultValue : value;
    }

    private <T> List<T> defaultList(List<T> value, List<T> defaultValue) {
        return value == null || value.isEmpty() ? defaultValue : value;
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private record PageWindow(int limit, int offset) {
    }
}
