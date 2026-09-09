package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.AddressRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitClaimRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantBatch;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitGrantRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUsageRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BlacklistRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BlacklistView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CardAsset;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ChangeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ChannelUser;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CodeWriteOffRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CouponHolding;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.CouponPackageRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryRuleItem;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.FreezeRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthRecordView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeRule;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeStatusRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.GrowthSchemeView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleUpsertRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelRuleView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.LevelChangeRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.PhoneChangeRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.PointLedgerRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileCreateRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileLookupView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileOperationRequest;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.RightsCard;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.RiskRecord;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.StoreOption;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.TransactionRecord;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberAddressRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberBenefitRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberCodeRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberCodeWriteOffRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileCouponHoldingRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileCouponPackageRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberEntryRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberExportTaskRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberChangeRecordRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberBlacklistRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberGrowthRecordRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberGrowthSchemeRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberImportTaskRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberLevelRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberSchemeRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberTransactionRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.StoreOptionRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage.StoredExport;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import com.example.hellokitty.common.redis.CrmRedisKeys;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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

    private static final Set<String> EXPORT_FORMATS = Set.of("xlsx", "csv");

    private static final Set<String> EXPORT_TASK_STATUSES = Set.of("queued", "processing", "finished", "failed");

    private static final Set<String> IMPORT_TASK_STATUSES = Set.of("uploaded", "queued", "processing", "finished", "failed");

    private static final Set<String> EXPORT_OBJECTS = Set.of("profile", "profiles", "address", "code", "change", "blacklist", "asset");

    private static final Map<String, String> MEMBER_EXPORT_HEADER_LABELS = Map.ofEntries(
            Map.entry("memberNo", "会员编号"),
            Map.entry("memberName", "会员姓名"),
            Map.entry("phone", "手机号"),
            Map.entry("levelCode", "等级编码"),
            Map.entry("levelName", "会员等级"),
            Map.entry("memberSchemeName", "会员方案"),
            Map.entry("primaryCardNo", "主卡号"),
            Map.entry("pointsBalance", "可用积分"),
            Map.entry("growthValue", "成长值"),
            Map.entry("cardCoinBalanceCent", "K币/卡币余额(分)"),
            Map.entry("activityBalanceCent", "活动币余额(分)"),
            Map.entry("principalBalanceCent", "本金余额(分)"),
            Map.entry("giftBalanceCent", "赠送余额(分)"),
            Map.entry("frozenBalanceCent", "冻结余额(分)"),
            Map.entry("cardBalanceCent", "账户总额(分)"),
            Map.entry("memberType", "会员类型"),
            Map.entry("status", "状态"),
            Map.entry("blacklistFlag", "是否黑名单"),
            Map.entry("legacyBound", "是否绑定老会员"),
            Map.entry("legacyMemberNo", "老会员编号"),
            Map.entry("joinStoreId", "入会门店编码"),
            Map.entry("joinStoreName", "入会门店"),
            Map.entry("registeredAt", "注册时间"),
            Map.entry("lastPaidAt", "最近支付时间"),
            Map.entry("ticketPurchaseCount", "门票购买次数"),
            Map.entry("fastPassPurchaseCount", "快速通购买次数"),
            Map.entry("annualCardPurchaseCount", "年卡购买次数"),
            Map.entry("hasPurchasedTicket", "是否买过门票"),
            Map.entry("hasPurchasedFastPass", "是否买过快速通"),
            Map.entry("hasPurchasedAnnualCard", "是否买过年卡"),
            Map.entry("updatedAt", "更新时间"),
            Map.entry("addressNo", "地址编号"),
            Map.entry("contactName", "联系人"),
            Map.entry("provinceName", "省"),
            Map.entry("cityName", "市"),
            Map.entry("districtName", "区县"),
            Map.entry("detailAddress", "详细地址"),
            Map.entry("defaultAddress", "是否默认地址"),
            Map.entry("writeOffCount", "核销次数"),
            Map.entry("lastWriteOffAt", "最近核销时间"),
            Map.entry("changeNo", "变更编号"),
            Map.entry("changeType", "变更类型"),
            Map.entry("beforeValue", "变更前"),
            Map.entry("afterValue", "变更后"),
            Map.entry("reason", "原因"),
            Map.entry("operatorName", "操作人"),
            Map.entry("changedAt", "变更时间"),
            Map.entry("remark", "备注"),
            Map.entry("riskTags", "风险标签"),
            Map.entry("joinedAt", "加入时间")
    );

    private static final Set<String> CHANGE_TYPES = Set.of("phone", "level", "points", "asset", "freeze", "blacklist", "status");

    private static final Pattern PHONE_KEYWORD_PATTERN = Pattern.compile("\\d{7,15}");

    private static final Pattern MEMBER_NO_KEYWORD_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{5,}");

    private static final int MAX_SYNC_ROWS = 50_000;

    private static final int EXPORT_BATCH_SIZE = 5_000;

    private static final int XLSX_ROW_LIMIT = 1_048_576;

    private static final int XLSX_DATA_ROWS_PER_SHEET = XLSX_ROW_LIMIT - 1;

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Object>> OBJECT_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Map<String, Object>>> OBJECT_MAP_LIST_TYPE = new TypeReference<>() {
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

    private final AdminExportTaskDispatcher exportTaskDispatcher;

    private final AdminExportFileStorage exportFileStorage;

    private final ObjectMapper objectMapper;

    private final StringRedisTemplate redisTemplate;

    public MemberAdminRepository(
            MemberAdminMapper memberAdminMapper,
            AdminExportTaskDispatcher exportTaskDispatcher,
            AdminExportFileStorage exportFileStorage,
            ObjectMapper objectMapper,
            StringRedisTemplate redisTemplate
    ) {
        this.memberAdminMapper = memberAdminMapper;
        this.exportTaskDispatcher = exportTaskDispatcher;
        this.exportFileStorage = exportFileStorage;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    public PageResult<ProfileView> findProfiles(
            String keyword,
            String levelCode,
            String memberType,
            String memberSchemeId,
            String sourceChannel,
            Boolean legacyBound,
            String riskFlag,
            String status,
            String registeredStartAt,
            String registeredEndAt,
            String lastPaidStartAt,
            String lastPaidEndAt,
            String joinStoreId,
            Boolean hasPhone,
            Boolean hasPurchasedTicket,
            Boolean hasPurchasedFastPass,
            Boolean hasPurchasedAnnualCard,
            String purchaseStartAt,
            String purchaseEndAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalMemberStatus(status);
        TimeWindow registeredWindow = memberQueryTimeWindow(registeredStartAt, registeredEndAt);
        TimeWindow lastPaidWindow = memberQueryTimeWindow(lastPaidStartAt, lastPaidEndAt);
        TimeWindow purchaseWindow = memberQueryTimeWindow(purchaseStartAt, purchaseEndAt);
        String normalizedKeyword = trimToNull(keyword);
        String phoneKeyword = exactPhoneKeyword(normalizedKeyword);
        String memberNoKeyword = exactMemberNoKeyword(normalizedKeyword);
        String fuzzyKeyword = phoneKeyword != null || memberNoKeyword != null ? null : normalizedKeyword;
        long total = memberAdminMapper.countProfiles(
                fuzzyKeyword,
                memberNoKeyword,
                phoneKeyword,
                trimToNull(levelCode),
                normalizeOptionalMemberType(memberType),
                trimToNull(memberSchemeId),
                trimToNull(sourceChannel),
                legacyBound,
                normalizeOptionalRiskFlag(riskFlag),
                normalizedStatus,
                registeredWindow.startAt(),
                registeredWindow.endAt(),
                lastPaidWindow.startAt(),
                lastPaidWindow.endAt(),
                trimToNull(joinStoreId),
                hasPhone,
                hasPurchasedTicket,
                hasPurchasedFastPass,
                hasPurchasedAnnualCard,
                purchaseWindow.startAt(),
                purchaseWindow.endAt()
        );
        List<ProfileView> list = memberAdminMapper.findProfileRows(
                        fuzzyKeyword,
                        memberNoKeyword,
                        phoneKeyword,
                        trimToNull(levelCode),
                        normalizeOptionalMemberType(memberType),
                        trimToNull(memberSchemeId),
                        trimToNull(sourceChannel),
                        legacyBound,
                        normalizeOptionalRiskFlag(riskFlag),
                        normalizedStatus,
                        registeredWindow.startAt(),
                        registeredWindow.endAt(),
                        lastPaidWindow.startAt(),
                        lastPaidWindow.endAt(),
                        trimToNull(joinStoreId),
                        hasPhone,
                        hasPurchasedTicket,
                        hasPurchasedFastPass,
                        hasPurchasedAnnualCard,
                        purchaseWindow.startAt(),
                        purchaseWindow.endAt(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProfileListView)
                .toList();
        return new PageResult<>(total, list);
    }

    public ProfileView findProfile(String memberNo) {
        return toProfileDetailView(resolveProfile(memberNo));
    }

    public PageResult<CouponHolding> findProfileCouponHoldings(String memberNo, int page, int size) {
        resolveProfile(memberNo);
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countProfileCouponHoldingRows(memberNo);
        List<CouponHolding> list = couponHoldings(memberNo, window.limit(), window.offset());
        return new PageResult<>(total, list, page, window.limit());
    }

    public PageResult<CouponPackageRecord> findProfileCouponPackages(String memberNo, int page, int size) {
        resolveProfile(memberNo);
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countProfileCouponPackageRows(memberNo);
        List<CouponPackageRecord> list = couponPackages(memberNo, window.limit(), window.offset());
        return new PageResult<>(total, list, page, window.limit());
    }

    public PageResult<TransactionRecord> findProfileTransactions(String memberNo, int page, int size) {
        MemberProfileRow row = resolveProfile(memberNo);
        PageWindow window = pageWindow(page, size);
        String externalUserId = trimToNull(row.externalUserId());
        long total = memberAdminMapper.countMemberTransactionRows(row.memberNo(), externalUserId);
        List<TransactionRecord> list = transactionRecords(row, window.limit(), window.offset());
        return new PageResult<>(total, list, page, window.limit());
    }

    public PageResult<LevelChangeRecord> findProfileLevelChanges(String memberNo, int page, int size) {
        MemberProfileRow row = resolveProfile(memberNo);
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countChangeRecords(row.memberNo(), null, "level", null, null);
        List<LevelChangeRecord> list = levelChangeRecords(row, window.limit(), window.offset());
        return new PageResult<>(total, list, page, window.limit());
    }

    public PageResult<GrowthRecordView> findProfileGrowthRecords(String memberNo, int page, int size) {
        resolveProfile(memberNo);
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countGrowthRecordsByMemberNo(memberNo);
        List<GrowthRecordView> list = growthRecords(memberNo, window.limit(), window.offset());
        return new PageResult<>(total, list, page, window.limit());
    }

    public PageResult<PointLedgerRecord> findProfilePointsRecords(String memberNo, int page, int size) {
        MemberProfileRow row = resolveProfile(memberNo);
        PageWindow window = pageWindow(page, size);
        long total = memberAdminMapper.countGrowthRecordsByMemberNo(row.memberNo());
        List<PointLedgerRecord> list = pointsRecords(row, window.limit(), window.offset());
        return new PageResult<>(total, list, page, window.limit());
    }

    public PageResult<BenefitUsageRecord> findProfileBenefitRecords(String memberNo, int page, int size) {
        MemberProfileRow row = resolveProfile(memberNo);
        return pageResult(benefitRecords(row), page, size);
    }

    public ProfileLookupView lookupProfile(String keyword, String memberNo, String phoneCountryCode, String phone, String cardNo) {
        String normalizedKeyword = trimToNull(keyword);
        String normalizedMemberNo = trimToNull(memberNo);
        String normalizedPhone = trimToNull(phone);
        String normalizedPhoneCountryCode = normalizedPhone == null ? null : normalizePhoneCountryCode(phoneCountryCode);
        String normalizedCardNo = trimToNull(cardNo);
        if (normalizedKeyword == null && normalizedMemberNo == null && normalizedPhone == null && normalizedCardNo == null) {
            throw new BizException("ADMIN_MEMBER_LOOKUP_PARAM_REQUIRED", "keyword、memberNo、phone、cardNo 至少传一个");
        }
        MemberProfileRow row = memberAdminMapper.findProfileRowForLookup(
                normalizedKeyword,
                normalizedMemberNo,
                normalizedPhoneCountryCode,
                normalizedPhone,
                normalizedCardNo,
                null,
                null
        );
        if (row == null) {
            return new ProfileLookupView(
                    false,
                    true,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    List.of(),
                    null,
                    normalizedPhone,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    List.of(),
                    "create"
            );
        }
        return toProfileLookupView(row);
    }

    public Map<String, Object> lookupMemberPhone(String phone, String excludeMemberNo) {
        String normalizedPhone = requireText(phone, "phone");
        MemberProfileRow row = memberAdminMapper.findProfileRowForLookup(
                null,
                null,
                null,
                normalizedPhone,
                null,
                null,
                null
        );
        if (row == null || normalizedEquals(row.memberNo(), excludeMemberNo)) {
            return Map.of(
                    "exists", false,
                    "targetPhone", normalizedPhone,
                    "targetCards", List.of()
            );
        }
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("exists", true);
        view.put("targetMemberNo", row.memberNo());
        view.put("targetPhone", row.phone());
        view.put("targetName", defaultText(row.nickName(), "微信用户"));
        view.put("targetNickName", defaultText(row.nickName(), "微信用户"));
        view.put("targetLevelCode", row.levelCode());
        view.put("targetLevelName", row.levelName());
        view.put("targetStatus", row.status());
        view.put("targetStatusCode", row.status());
        view.put("targetStatusDisplay", AdminDisplayLabels.packageStatus(row.status()));
        view.put("targetBlacklistFlag", row.blacklistFlag());
        view.put("targetCreatedAt", formatTime(row.createdAt()));
        view.put("targetCards", List.of(toCardAssetMap(row)));
        return view;
    }

    public Map<String, Object> memberCard(String cardNo) {
        return toMemberCardDetail(resolveProfileByCardNo(cardNo));
    }

    public Map<String, Object> previewMemberCardBalanceClear(String cardNo, Map<String, Object> request) {
        MemberProfileRow row = resolveProfileByCardNo(cardNo);
        Map<String, Object> payload = mutable(request);
        long clearPrincipal = boolValue(payload.get("clearPrincipal"), true) ? defaultLong(row.principalBalanceCent(), 0) : 0;
        long clearGift = boolValue(payload.get("clearGift"), true) ? defaultLong(row.giftBalanceCent(), 0) : 0;
        long clearFrozen = boolValue(payload.get("clearFrozen"), false) ? defaultLong(row.frozenBalanceCent(), 0) : 0;
        LinkedHashMap<String, Object> view = new LinkedHashMap<>(toCardAssetMap(row));
        view.put("memberNo", row.memberNo());
        view.put("memberName", defaultText(row.nickName(), "微信用户"));
        view.put("memberPhone", row.phone());
        view.put("memberSchemeName", row.memberSchemeName());
        view.put("pointsBalance", row.pointsBalance());
        view.put("growthValue", row.growthValue());
        view.put("clearPrincipalCent", clearPrincipal);
        view.put("clearGiftCent", clearGift);
        view.put("clearFrozenCent", clearFrozen);
        view.put("changeRecords", cardStateRecords(row.memberNo()));
        return view;
    }

    public Map<String, Object> confirmMemberCardBalanceClear(String cardNo, Map<String, Object> request) {
        MemberProfileRow row = resolveProfileByCardNo(cardNo);
        Map<String, Object> payload = mutable(request);
        long clearPrincipal = boolValue(payload.get("clearPrincipal"), true) ? defaultLong(row.principalBalanceCent(), 0) : 0;
        long clearGift = boolValue(payload.get("clearGift"), true) ? defaultLong(row.giftBalanceCent(), 0) : 0;
        long clearFrozen = boolValue(payload.get("clearFrozen"), false) ? defaultLong(row.frozenBalanceCent(), 0) : 0;
        payload.put("operationType", "balanceClear");
        payload.put("principalChangeCent", -clearPrincipal);
        payload.put("giftChangeCent", -clearGift);
        payload.put("frozenChangeCent", -clearFrozen);
        payload.put("clearPrincipalCent", clearPrincipal);
        payload.put("clearGiftCent", clearGift);
        payload.put("clearFrozenCent", clearFrozen);
        return operateMemberCard(cardNo, payload);
    }

    public Map<String, Object> operateMemberCard(String cardNo, Map<String, Object> request) {
        MemberProfileRow row = resolveProfileByCardNo(cardNo);
        Map<String, Object> payload = mutable(request);
        String operationType = normalizeMemberCardOperation(text(payload.get("operationType")));
        List<String> riskFlags = new ArrayList<>(readList(row.riskFlags(), STRING_LIST_TYPE, List.of()));
        String status = null;
        Long principalChangeCent = null;
        Long giftChangeCent = null;
        Long frozenChangeCent = null;
        Long pointsChange = null;
        Long growthChange = null;
        String riskFlagsJson = null;
        String joinStoreId = null;
        String joinStoreName = null;

        switch (operationType) {
            case "adjustAsset" -> {
                principalChangeCent = optionalLong(payload.get("principalChangeCent"));
                giftChangeCent = optionalLong(payload.get("giftChangeCent"));
                frozenChangeCent = optionalLong(payload.get("frozenChangeCent"));
                pointsChange = optionalLong(payload.get("pointsChange"));
                growthChange = optionalLong(payload.get("growthChange"));
            }
            case "balanceClear" -> {
                principalChangeCent = optionalLong(payload.get("principalChangeCent"));
                giftChangeCent = optionalLong(payload.get("giftChangeCent"));
                frozenChangeCent = optionalLong(payload.get("frozenChangeCent"));
            }
            case "freeze" -> {
                riskFlags = addFlag(riskFlags, "资产冻结");
                riskFlagsJson = writeJson(riskFlags, List.of());
                frozenChangeCent = optionalLong(payload.get("frozenChangeCent"));
            }
            case "unfreeze" -> {
                riskFlags.removeIf("资产冻结"::equals);
                riskFlagsJson = writeJson(riskFlags, List.of());
                long frozenBalance = defaultLong(row.frozenBalanceCent(), 0);
                frozenChangeCent = optionalLong(payload.get("frozenChangeCent"));
                if (frozenChangeCent == null && frozenBalance > 0) {
                    frozenChangeCent = -frozenBalance;
                }
            }
            case "loss" -> {
                riskFlags = addFlag(riskFlags, "挂失");
                riskFlagsJson = writeJson(riskFlags, List.of());
            }
            case "unloss" -> {
                riskFlags.removeIf("挂失"::equals);
                riskFlagsJson = writeJson(riskFlags, List.of());
            }
            case "void" -> {
                status = "DISABLED";
                riskFlags = addFlag(riskFlags, "作废");
                riskFlagsJson = writeJson(riskFlags, List.of());
            }
            case "changeBindingStore" -> {
                joinStoreId = trimToNull(text(payload.get("targetStoreId")));
                joinStoreName = trimToNull(text(payload.get("targetStoreName")));
                if (joinStoreName == null) {
                    joinStoreName = trimToNull(text(payload.get("storeName")));
                }
                if (joinStoreId == null && joinStoreName == null) {
                    throw new BizException("ADMIN_MEMBER_CARD_STORE_REQUIRED", "targetStoreId 或 targetStoreName 不能为空");
                }
            }
            default -> throw new BizException("ADMIN_MEMBER_CARD_OPERATION_INVALID", "会员卡运营动作不合法");
        }

        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = memberAdminMapper.updateProfileCardOperation(
                row.memberNo(),
                status,
                principalChangeCent,
                giftChangeCent,
                frozenChangeCent,
                pointsChange,
                growthChange,
                riskFlagsJson,
                joinStoreId,
                joinStoreName,
                null,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在");
        }
        MemberProfileRow afterRow = resolveProfile(row.memberNo());
        payload.put("cardNo", firstText(row.primaryCardNo(), row.memberNo()));
        payload.put("operationType", operationType);
        memberAdminMapper.insertProfileOperationLog(
                "MEMBER_CARD_OP_" + UUID.randomUUID().toString().replace("-", ""),
                row.memberNo(),
                operationLogType(operationType),
                writeJson(profileOperationPayload(payload, row, afterRow), "{}"),
                trimToNull(text(payload.get("reason"))),
                trimToNull(text(payload.get("remark"))),
                normalizeOperator(firstText(text(payload.get("operatorName")), text(payload.get("operator")))),
                now
        );
        return toMemberCardDetail(afterRow);
    }

    public ProfileView createProfile(ProfileCreateRequest request) {
        String phone = requireText(request.phone(), "phone");
        String phoneCountryCode = normalizePhoneCountryCode(request.phoneCountryCode());
        String memberNo = trimToNull(request.memberNo());
        if (memberNo == null) {
            memberNo = nextMemberNo();
        }
        String cardNo = trimToNull(request.cardNo());
        MemberProfileRow duplicated = memberAdminMapper.findProfileRowForLookup(
                null,
                memberNo,
                phoneCountryCode,
                phone,
                cardNo,
                null,
                null
        );
        if (duplicated != null) {
            if ("supplementCard".equals(request.supplementMode())) {
                return supplementMemberCard(duplicated, request);
            }
            throw new BizException("ADMIN_MEMBER_PROFILE_DUPLICATED", "会员已存在：" + duplicated.memberNo());
        }
        String levelCode = defaultText(request.levelCode(), "L1");
        MemberLevelRow level = resolveLevel(levelCode);
        String memberSchemeId = trimToNull(request.memberSchemeId());
        String memberSchemeName = trimToNull(request.memberSchemeName());
        if (memberSchemeId != null && memberSchemeName == null) {
            MemberSchemeRow scheme = memberAdminMapper.findMemberSchemeByIdentity(memberSchemeId);
            if (scheme != null) {
                memberSchemeName = scheme.schemeName();
            }
        }
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String sourceChannel = defaultText(request.sourceChannel(), "offlineManual");
        String firstCardBrandName = firstText(memberSchemeName, request.levelName(), level.levelName(), "会员卡");
        memberAdminMapper.insertProfile(
                memberNo,
                "WECHAT",
                "ADMIN_OFFLINE",
                "OFFLINE:" + firstText(cardNo, memberNo),
                defaultText(request.nickName(), "线下会员"),
                phoneCountryCode,
                phone,
                normalizeMemberType(request.memberType()),
                memberSchemeId,
                memberSchemeName,
                cardNo,
                level.levelCode(),
                sourceChannel,
                trimToNull(request.joinStoreId()),
                trimToNull(request.joinStoreName()),
                firstCardBrandName,
                trimToNull(firstText(request.remark(), request.operatorReason())),
                operator,
                now
        );
        memberAdminMapper.insertMemberStatIfAbsent(memberNo, now);
        memberAdminMapper.insertProfileOperationLog(
                "MEMBER_OP_" + UUID.randomUUID().toString().replace("-", ""),
                memberNo,
                "createProfile",
                writeJson(request, "{}"),
                trimToNull(request.operatorReason()),
                trimToNull(request.remark()),
                operator,
                now
        );
        LinkedHashMap<String, Object> levelPayload = new LinkedHashMap<>();
        levelPayload.put("targetLevelCode", level.levelCode());
        levelPayload.put("targetLevelName", level.levelName());
        levelPayload.put("memberSchemeId", memberSchemeId);
        levelPayload.put("memberSchemeName", memberSchemeName);
        levelPayload.put("operationType", "initialLevel");
        memberAdminMapper.insertProfileOperationLog(
                "MEMBER_LEVEL_INIT_" + UUID.randomUUID().toString().replace("-", ""),
                memberNo,
                "adjustLevel",
                writeJson(levelPayload, "{}"),
                "会员注册初始化等级",
                "创建会员档案时自动写入初始等级",
                operator,
                now
        );
        return toProfileDetailView(resolveProfile(memberNo));
    }

    private ProfileView supplementMemberCard(MemberProfileRow row, ProfileCreateRequest request) {
        String targetMemberNo = trimToNull(request.targetMemberNo());
        if (targetMemberNo != null && !targetMemberNo.equals(row.memberNo())) {
            throw new BizException("ADMIN_MEMBER_PROFILE_TARGET_MISMATCH", "补卡目标会员与查重结果不一致");
        }
        if (StringUtils.hasText(row.primaryCardNo())) {
            throw new BizException("ADMIN_MEMBER_PROFILE_CARD_ALREADY_EXISTS", "目标会员已有主卡，请在会员卡治理中处理");
        }
        String cardNo = trimToNull(request.cardNo());
        if (cardNo == null && Boolean.TRUE.equals(request.autoGenerateCardNo())) {
            cardNo = "CARD_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        }
        if (cardNo == null) {
            throw new BizException("ADMIN_MEMBER_PROFILE_CARD_NO_REQUIRED", "补卡时 cardNo 不能为空");
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = memberAdminMapper.updateProfileCardOperation(
                row.memberNo(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                trimToNull(request.joinStoreId()),
                trimToNull(request.joinStoreName()),
                cardNo,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在");
        }
        memberAdminMapper.insertProfileOperationLog(
                "MEMBER_OP_" + UUID.randomUUID().toString().replace("-", ""),
                row.memberNo(),
                "supplementCard",
                writeJson(request, "{}"),
                trimToNull(request.operatorReason()),
                trimToNull(request.remark()),
                normalizeOperator(request.operator()),
                now
        );
        return toProfileDetailView(resolveProfile(row.memberNo()));
    }

    public PageResult<StoreOption> stores(
            String keyword,
            String storeType,
            String scene,
            String status,
            String memberSchemeId,
            int page,
            int size
    ) {
        List<StoreOption> filtered = memberAdminMapper.findStoreOptions(trimToNull(keyword), normalizeOptionalStoreType(storeType), 1000)
                .stream()
                .map(row -> new StoreOption(
                        row.storeId(),
                        row.storeName(),
                        row.storeType(),
                        row.source(),
                        row.storeId(),
                        null,
                        storeSceneTags(row),
                        "enabled"
                ))
                .filter(store -> matchesStoreScene(store, scene))
                .filter(store -> matchesStoreStatus(store, status))
                .toList();
        PageWindow window = pageWindow(page, size);
        int from = Math.min(window.offset(), filtered.size());
        int to = Math.min(from + window.limit(), filtered.size());
        return new PageResult<>(filtered.size(), filtered.subList(from, to), page, size);
    }

    public Map<String, Object> createProfileExport(Map<String, Object> request) {
        return createExportTask("profiles", request);
    }

    private Map<String, Object> createExportTask(String exportObject, Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        String normalizedExportObject = normalizeExportObject(exportObject);
        String exportFormat = normalizeExportFormat(defaultText(text(payload.get("exportFormat")), "xlsx"));
        Map<String, Object> filters = nestedMap(payload.get("filters"));
        String keyword = trimToNull(text(filters.get("keyword")));
        String memberStatus = normalizeOptionalMemberStatus(text(filters.get("status")));
        String levelCode = trimToNull(text(filters.get("levelCode")));
        String memberType = normalizeOptionalMemberType(text(filters.get("memberType")));
        String memberSchemeId = trimToNull(text(filters.get("memberSchemeId")));
        String sourceChannel = trimToNull(text(filters.get("sourceChannel")));
        Boolean legacyBound = optionalBool(filters.get("legacyBound"));
        String riskFlag = normalizeOptionalRiskFlag(text(filters.get("riskFlag")));
        String joinStoreId = trimToNull(text(filters.get("joinStoreId")));
        Boolean hasPhone = optionalBool(filters.get("hasPhone"));
        Boolean hasPurchasedTicket = optionalBool(filters.get("hasPurchasedTicket"));
        Boolean hasPurchasedFastPass = optionalBool(filters.get("hasPurchasedFastPass"));
        Boolean hasPurchasedAnnualCard = optionalBool(filters.get("hasPurchasedAnnualCard"));
        TimeWindow timeWindow = timeWindow(text(filters.get("startAt")), text(filters.get("endAt")));
        TimeWindow registeredWindow = memberQueryTimeWindow(text(filters.get("registeredStartAt")), text(filters.get("registeredEndAt")));
        TimeWindow lastPaidWindow = memberQueryTimeWindow(text(filters.get("lastPaidStartAt")), text(filters.get("lastPaidEndAt")));
        TimeWindow purchaseWindow = memberQueryTimeWindow(text(filters.get("purchaseStartAt")), text(filters.get("purchaseEndAt")));
        Object columns = columns(payload.get("columns"));
        LinkedHashMap<String, Object> normalizedFilters = new LinkedHashMap<>();
        if (keyword != null) {
            normalizedFilters.put("keyword", keyword);
        }
        if (levelCode != null) {
            normalizedFilters.put("levelCode", levelCode);
        }
        if (memberType != null) {
            normalizedFilters.put("memberType", memberType);
        }
        if (memberSchemeId != null) {
            normalizedFilters.put("memberSchemeId", memberSchemeId);
        }
        if (sourceChannel != null) {
            normalizedFilters.put("sourceChannel", sourceChannel);
        }
        if (legacyBound != null) {
            normalizedFilters.put("legacyBound", legacyBound);
        }
        if (riskFlag != null) {
            normalizedFilters.put("riskFlag", riskFlag);
        }
        if (memberStatus != null) {
            normalizedFilters.put("status", memberStatus);
        }
        if (registeredWindow.startAt() != null) {
            normalizedFilters.put("registeredStartAt", formatTime(registeredWindow.startAt()));
        }
        if (registeredWindow.endAt() != null) {
            normalizedFilters.put("registeredEndAt", formatTime(registeredWindow.endAt()));
        }
        if (lastPaidWindow.startAt() != null) {
            normalizedFilters.put("lastPaidStartAt", formatTime(lastPaidWindow.startAt()));
        }
        if (lastPaidWindow.endAt() != null) {
            normalizedFilters.put("lastPaidEndAt", formatTime(lastPaidWindow.endAt()));
        }
        if (joinStoreId != null) {
            normalizedFilters.put("joinStoreId", joinStoreId);
        }
        if (hasPhone != null) {
            normalizedFilters.put("hasPhone", hasPhone);
        }
        if (hasPurchasedTicket != null) {
            normalizedFilters.put("hasPurchasedTicket", hasPurchasedTicket);
        }
        if (hasPurchasedFastPass != null) {
            normalizedFilters.put("hasPurchasedFastPass", hasPurchasedFastPass);
        }
        if (hasPurchasedAnnualCard != null) {
            normalizedFilters.put("hasPurchasedAnnualCard", hasPurchasedAnnualCard);
        }
        if (purchaseWindow.startAt() != null) {
            normalizedFilters.put("purchaseStartAt", formatTime(purchaseWindow.startAt()));
        }
        if (purchaseWindow.endAt() != null) {
            normalizedFilters.put("purchaseEndAt", formatTime(purchaseWindow.endAt()));
        }
        if (timeWindow.startAt() != null) {
            normalizedFilters.put("startAt", formatTime(timeWindow.startAt()));
        }
        if (timeWindow.endAt() != null) {
            normalizedFilters.put("endAt", formatTime(timeWindow.endAt()));
        }
        String operator = normalizeOperator(text(payload.get("operator")));
        long totalCount = estimateExportRowCount(normalizedExportObject, normalizedFilters, timeWindow);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String taskId = "MEM-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        String taskName = exportObjectTitle(normalizedExportObject) + "导出-" + now.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        memberAdminMapper.insertProfileExportTask(
                taskId,
                taskName,
                normalizedExportObject,
                exportFormat,
                "queued",
                totalCount,
                timeWindow.startAt(),
                timeWindow.endAt(),
                operator,
                null,
                null,
                writeJson(normalizedFilters, Map.of()),
                writeJson(columns, List.of()),
                now
        );
        exportTaskDispatcher.dispatchAfterCommit(taskId, () -> runExportTask(
                taskId,
                taskName,
                normalizedExportObject,
                exportFormat,
                normalizedFilters,
                timeWindow,
                operator
        ));
        MemberExportTaskRow row = memberAdminMapper.findProfileExportTaskByIdentity(taskId);
        return toProfileExportTask(row == null
                ? new MemberExportTaskRow(taskId, taskName, normalizedExportObject, exportFormat, "queued",
                totalCount, 0L, timeWindow.startAt(), timeWindow.endAt(), operator, null, null, null, null,
                writeJson(normalizedFilters, Map.of()), writeJson(columns, List.of()),
                null, null, null, now, now)
                : row);
    }

    private void runExportTask(
            String taskId,
            String taskName,
            String exportObject,
            String exportFormat,
            Map<String, Object> filters,
            TimeWindow timeWindow,
            String operator
    ) {
        try {
            memberAdminMapper.startProfileExportTask(taskId, operator, OffsetDateTime.now(DEFAULT_ZONE));
            ExportFile exportFile = buildExportFile(
                    taskId,
                    taskName,
                    exportObject,
                    exportFormat,
                    filters,
                    timeWindow,
                    operator
            );
            OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
            memberAdminMapper.completeProfileExportTask(
                    taskId,
                    "finished",
                    exportFile.totalCount(),
                    exportFile.downloadUrl(),
                    exportFile.filePath().toString(),
                    exportFile.fileSizeBytes(),
                    null,
                    operator,
                    now,
                    now.plusDays(7)
            );
        } catch (Throwable exception) {
            log.error("会员导出任务执行失败 taskId={} exportObject={} exportFormat={}", taskId, exportObject, exportFormat, exception);
            OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
            memberAdminMapper.completeProfileExportTask(
                    taskId,
                    "failed",
                    null,
                    null,
                    null,
                    null,
                    defaultText(exception.getMessage(), exception.getClass().getSimpleName()),
                    operator,
                    now,
                    now.plusDays(1)
            );
        }
    }

    public PageResult<Map<String, Object>> profileExportTasks(
            String keyword,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalExportTaskStatus(status);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        long total = memberAdminMapper.countProfileExportTasks(
                "profile",
                trimToNull(keyword),
                normalizedStatus,
                timeWindow.startAt(),
                timeWindow.endAt()
        );
        List<Map<String, Object>> list = memberAdminMapper.findProfileExportTasks(
                        "profile",
                        trimToNull(keyword),
                        normalizedStatus,
                        timeWindow.startAt(),
                        timeWindow.endAt(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProfileExportTask)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> downloadProfileExportTask(String taskId) {
        MemberExportTaskRow row = memberAdminMapper.findProfileExportTaskByIdentity(requireText(taskId, "taskId"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TASK_NOT_FOUND", "会员导出任务不存在");
        }
        if (!StringUtils.hasText(row.downloadUrl())) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY", "导出任务尚未生成下载文件，请稍后重试");
        }
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("downloadUrl", row.downloadUrl());
        view.put("fileSizeBytes", row.fileSizeBytes());
        view.put("fileSize", row.fileSizeBytes());
        return view;
    }

    public ExportFileDownload exportTaskFile(String taskId) {
        MemberExportTaskRow row = memberAdminMapper.findProfileExportTaskByIdentity(requireText(taskId, "taskId"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TASK_NOT_FOUND", "会员导出任务不存在");
        }
        if (!StringUtils.hasText(row.filePath())) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY", "导出任务尚未生成下载文件，请稍后重试");
        }
        Path path = Path.of(row.filePath());
        if (!Files.isRegularFile(path)) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TASK_FILE_MISSING", "导出文件不存在，请重新导出");
        }
        try {
            String fileName = path.getFileName().toString();
            String contentType = "xlsx".equalsIgnoreCase(row.exportFormat())
                    ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    : "text/csv;charset=UTF-8";
            return new ExportFileDownload(fileName, contentType, Files.readAllBytes(path));
        } catch (IOException exception) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TASK_FILE_READ_FAILED", "读取导出文件失败");
        }
    }

    public Map<String, Object> createExport(Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        String exportObject = normalizeExportObject(text(payload.get("exportObject")));
        payload.put("exportObject", toApiExportObject(exportObject));
        return createExportTask(exportObject, payload);
    }

    public PageResult<Map<String, Object>> exportTasks(
            String exportObject,
            String keyword,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        String normalizedExportObject = normalizeOptionalExportObject(exportObject);
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalExportTaskStatus(status);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        long total = memberAdminMapper.countProfileExportTasks(
                normalizedExportObject,
                trimToNull(keyword),
                normalizedStatus,
                timeWindow.startAt(),
                timeWindow.endAt()
        );
        List<Map<String, Object>> list = memberAdminMapper.findProfileExportTasks(
                        normalizedExportObject,
                        trimToNull(keyword),
                        normalizedStatus,
                        timeWindow.startAt(),
                        timeWindow.endAt(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProfileExportTask)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> downloadExportTask(String exportId) {
        return downloadProfileExportTask(exportId);
    }

    public Map<String, Object> uploadImport(Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        String importType = normalizeImportType(text(payload.get("importType")));
        payload.put("importType", importType);
        String fileName = requireText(text(payload.get("fileName")), "fileName");
        String fileUrl = trimToNull(text(payload.get("fileUrl")));
        Object columns = columns(payload.get("columns"));
        String operator = normalizeOperator(text(payload.get("operator")));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String taskId = "MIMP-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        memberAdminMapper.insertImportTask(
                taskId,
                fileName,
                fileUrl,
                "uploaded",
                writeJson(columns, List.of()),
                writeJson(payload, Map.of()),
                operator,
                now
        );
        MemberImportTaskRow row = memberAdminMapper.findImportTaskByIdentity(taskId);
        return toImportTask(row == null
                ? new MemberImportTaskRow(taskId, fileName, fileUrl, "uploaded", 0, 0, 0, null,
                writeJson(columns, List.of()), "[]", writeJson(payload, Map.of()), operator, null, null, now, now)
                : row);
    }

    public Map<String, Object> uploadImport(
            String importType,
            String fileName,
            String contentType,
            Long fileSize,
            String operator,
            MultipartFile file
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("importType", normalizeImportType(importType));
        payload.put("fileName", requireText(fileName, "fileName"));
        payload.put("contentType", trimToNull(contentType));
        payload.put("fileSize", fileSize);
        payload.put("operator", operator);
        List<Map<String, Object>> rows = parseMultipartRows(file);
        if (!rows.isEmpty()) {
            payload.put("rows", rows);
            payload.put("columns", new ArrayList<>(rows.get(0).keySet()));
        }
        return uploadImport(payload);
    }

    public Map<String, Object> submitImport(String taskId, Map<String, Object> request) {
        String normalizedTaskId = requireText(taskId, "taskId");
        MemberImportTaskRow existing = memberAdminMapper.findImportTaskByIdentity(normalizedTaskId);
        if (existing == null) {
            throw new BizException("ADMIN_MEMBER_IMPORT_TASK_NOT_FOUND", "会员导入任务不存在");
        }
        Map<String, Object> payload = new LinkedHashMap<>(readMap(existing.submitPayload()));
        payload.putAll(mutable(request));
        String importType = normalizeImportType(text(payload.get("importType")));
        payload.put("importType", importType);
        String operator = normalizeOperator(text(payload.get("operator")));
        ImportExecutionResult result = switch (importType) {
            case "tag" -> executeTagImport(payload, operator);
            case "legacyBind" -> executeLegacyBindImport(payload, operator);
            default -> executeProfileImport(payload, operator);
        };
        String status = result.successCount() > 0 && result.failCount() == 0 ? "finished" : result.successCount() > 0 ? "finished" : "failed";
        int affected = memberAdminMapper.finishImportTask(
                normalizedTaskId,
                status,
                result.totalCount(),
                result.successCount(),
                result.failCount(),
                result.failCount() > 0 ? "/api/admin-config/members/imports/" + normalizedTaskId + "/errors" : null,
                writeJson(result.errors(), List.of()),
                writeJson(payload, Map.of()),
                operator,
                OffsetDateTime.now(DEFAULT_ZONE)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_IMPORT_TASK_NOT_FOUND", "会员导入任务不存在");
        }
        return toImportTask(memberAdminMapper.findImportTaskByIdentity(normalizedTaskId));
    }

    public PageResult<Map<String, Object>> imports(String keyword, String status, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalImportTaskStatus(status);
        long total = memberAdminMapper.countImportTasks(trimToNull(keyword), normalizedStatus);
        List<Map<String, Object>> list = memberAdminMapper.findImportTasks(
                        trimToNull(keyword),
                        normalizedStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toImportTask)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<Map<String, Object>> importErrors(String taskId, int page, int size) {
        MemberImportTaskRow row = memberAdminMapper.findImportTaskByIdentity(requireText(taskId, "taskId"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_IMPORT_TASK_NOT_FOUND", "会员导入任务不存在");
        }
        List<Map<String, Object>> errors = readList(row.errorRowsSnapshot(), OBJECT_MAP_LIST_TYPE, List.of());
        PageWindow window = pageWindow(page, size);
        int fromIndex = Math.min(window.offset(), errors.size());
        int toIndex = Math.min(fromIndex + window.limit(), errors.size());
        return new PageResult<>(errors.size(), errors.subList(fromIndex, toIndex));
    }

    public PageResult<Map<String, Object>> assetAdjustments(String keyword, String status, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalImportTaskStatus(status);
        long total = memberAdminMapper.countAssetAdjustmentTasks(trimToNull(keyword), normalizedStatus);
        List<Map<String, Object>> list = memberAdminMapper.findAssetAdjustmentTasks(
                        trimToNull(keyword),
                        normalizedStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toAssetAdjustmentTask)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> assetAdjustment(String taskId) {
        return toAssetAdjustmentTask(resolveAssetAdjustmentTask(taskId));
    }

    public Map<String, Object> uploadAssetAdjustment(Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        payload.put("importType", "assetAdjustment");
        payload.put("adjustmentType", defaultText(text(payload.get("adjustmentType")), "storedValue"));
        String fileName = requireText(text(payload.get("fileName")), "fileName");
        String fileUrl = trimToNull(text(payload.get("fileUrl")));
        Object columns = columns(payload.get("columns"));
        String operator = normalizeOperator(firstText(text(payload.get("operatorName")), text(payload.get("operator"))));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String taskId = "MATA-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        memberAdminMapper.insertImportTask(
                taskId,
                fileName,
                fileUrl,
                "uploaded",
                writeJson(columns, List.of()),
                writeJson(payload, Map.of()),
                operator,
                now
        );
        MemberImportTaskRow row = memberAdminMapper.findImportTaskByIdentity(taskId);
        return toAssetAdjustmentTask(row == null
                ? new MemberImportTaskRow(taskId, fileName, fileUrl, "uploaded", 0, 0, 0, null,
                writeJson(columns, List.of()), "[]", writeJson(payload, Map.of()), operator, null, null, now, now)
                : row);
    }

    public Map<String, Object> uploadAssetAdjustment(
            Map<String, String> request,
            String fileName,
            String contentType,
            Long fileSize,
            MultipartFile file
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (request != null) {
            payload.putAll(request);
        }
        payload.put("fileName", firstText(fileName, text(payload.get("fileName"))));
        payload.put("contentType", trimToNull(contentType));
        payload.put("fileSize", fileSize);
        List<Map<String, Object>> rows = parseMultipartRows(file);
        if (!rows.isEmpty()) {
            payload.put("rows", rows);
            payload.put("columns", new ArrayList<>(rows.get(0).keySet()));
        }
        return uploadAssetAdjustment(payload);
    }

    public Map<String, Object> submitAssetAdjustment(String taskId, Map<String, Object> request) {
        MemberImportTaskRow existing = resolveAssetAdjustmentTask(taskId);
        Map<String, Object> submitPayload = readMap(existing.submitPayload());
        submitPayload.putAll(mutable(request));
        submitPayload.put("importType", "assetAdjustment");
        String operator = normalizeOperator(firstText(text(submitPayload.get("operatorName")), text(submitPayload.get("operator"))));
        ImportExecutionResult result = executeAssetAdjustment(submitPayload, operator);
        int affected = memberAdminMapper.finishImportTask(
                existing.taskId(),
                result.successCount() > 0 && result.failCount() == 0 ? "finished" : result.successCount() > 0 ? "finished" : "failed",
                result.totalCount(),
                result.successCount(),
                result.failCount(),
                result.failCount() > 0 ? "/api/admin-config/members/asset-adjustments/" + existing.taskId() + "/errors" : null,
                writeJson(result.errors(), List.of()),
                writeJson(submitPayload, Map.of()),
                operator,
                OffsetDateTime.now(DEFAULT_ZONE)
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_ASSET_ADJUSTMENT_NOT_FOUND", "会员资产调整任务不存在");
        }
        return toAssetAdjustmentTask(memberAdminMapper.findImportTaskByIdentity(existing.taskId()));
    }

    public PageResult<Map<String, Object>> assetAdjustmentErrors(String taskId, int page, int size) {
        MemberImportTaskRow row = resolveAssetAdjustmentTask(taskId);
        List<Map<String, Object>> errors = readList(row.errorRowsSnapshot(), OBJECT_MAP_LIST_TYPE, List.of());
        PageWindow window = pageWindow(page, size);
        int fromIndex = Math.min(window.offset(), errors.size());
        int toIndex = Math.min(fromIndex + window.limit(), errors.size());
        return new PageResult<>(errors.size(), errors.subList(fromIndex, toIndex));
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
            case "adjustLevel" -> {
                MemberLevelRow level = resolveLevel(requireText(request.targetLevelCode(), "targetLevelCode"));
                if (normalizedEquals(level.levelCode(), row.levelCode())) {
                    throw new BizException("ADMIN_MEMBER_LEVEL_UNCHANGED", "目标等级不能和当前等级一致");
                }
                levelCode = level.levelCode();
            }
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
        MemberProfileRow afterRow = resolveProfile(row.memberNo());
        memberAdminMapper.insertProfileOperationLog(
                "MEMBER_OP_" + UUID.randomUUID().toString().replace("-", ""),
                row.memberNo(),
                operationType,
                writeJson(profileOperationPayload(request, row, afterRow, operationType), "{}"),
                trimToNull(request.reason()),
                trimToNull(request.remark()),
                normalizeOperator(request.operator()),
                now
        );
        evictMemberProfileCache(row);
        return toProfileDetailView(afterRow);
    }

    public PageResult<ChangeRecordView> changeRecords(
            String memberNo,
            String keyword,
            String changeType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedChangeType = normalizeOptionalChangeType(changeType);
        long total = memberAdminMapper.countChangeRecords(
                trimToNull(memberNo),
                trimToNull(keyword),
                normalizedChangeType,
                timeWindow.startAt(),
                timeWindow.endAt()
        );
        List<ChangeRecordView> list = memberAdminMapper.findChangeRecordRows(
                        trimToNull(memberNo),
                        trimToNull(keyword),
                        normalizedChangeType,
                        timeWindow.startAt(),
                        timeWindow.endAt(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toChangeRecordView)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<BlacklistView> blacklist(String keyword, String status, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalBlacklistStatus(status);
        if ("removed".equals(normalizedStatus)) {
            long total = memberAdminMapper.countRemovedBlacklist(trimToNull(keyword));
            List<BlacklistView> list = memberAdminMapper.findRemovedBlacklistRows(trimToNull(keyword), window.limit(), window.offset())
                    .stream()
                    .map(this::toBlacklistView)
                    .toList();
            return new PageResult<>(total, list);
        }
        long total = memberAdminMapper.countBlacklist(trimToNull(keyword));
        List<BlacklistView> list = memberAdminMapper.findBlacklistRows(trimToNull(keyword), window.limit(), window.offset())
                .stream()
                .map(this::toBlacklistView)
                .toList();
        return new PageResult<>(total, list);
    }

    public ProfileView addBlacklist(BlacklistRequest request) {
        return operateProfile(
                request.memberNo(),
                blacklistOperation("blacklist", request.reason(), request.remark(), request.operatorName())
        );
    }

    public ProfileView removeBlacklist(String memberNo, BlacklistRequest request) {
        return operateProfile(
                memberNo,
                blacklistOperation(
                        "removeBlacklist",
                        request == null ? null : request.reason(),
                        request == null ? null : request.remark(),
                        request == null ? null : request.operatorName()
                )
        );
    }

    public PageResult<LevelRuleView> findLevels(String keyword, String memberSchemeId, String publishStatus, int page, int size) {
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        MemberSchemeScope scope = memberSchemeScope();
        List<LevelRuleView> filtered = memberAdminMapper.findLevelRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        MAX_SYNC_ROWS,
                        0
                )
                .stream()
                .filter(row -> matchesMemberScheme(row.levelCode(), memberSchemeId, scope))
                .map(row -> toLevelView(row, scope))
                .toList();
        return pageResult(filtered, page, size);
    }

    public LevelRuleView findLevel(String levelCode) {
        return toLevelView(resolveLevel(levelCode), memberSchemeScope());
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

    public PageResult<BenefitView> findBenefits(String keyword, String memberSchemeId, String publishStatus, int page, int size) {
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        MemberSchemeScope scope = memberSchemeScope();
        List<BenefitView> filtered = memberAdminMapper.findBenefitRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        MAX_SYNC_ROWS,
                        0
                )
                .stream()
                .filter(row -> matchesMemberScheme(benefitLevelCodes(row), memberSchemeId, scope))
                .map(row -> toBenefitView(row, scope))
                .toList();
        return pageResult(filtered, page, size);
    }

    public BenefitView findBenefit(String benefitNo) {
        return toBenefitView(resolveBenefit(benefitNo), memberSchemeScope());
    }

    public BenefitView upsertBenefit(BenefitUpsertRequest request) {
        String benefitNo = requireText(request.benefitNo(), "benefitNo");
        String publishStatus = normalizePublishStatus(request.publishStatus());
        MemberBenefitRow existing = memberAdminMapper.findBenefitRowByNo(benefitNo);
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
        evictBenefitCache(benefitNo, existing, request);
        return findBenefit(benefitNo);
    }

    public BenefitView grantBenefit(String benefitNo, BenefitGrantRequest request) {
        return grantBenefit(benefitNo, request, null);
    }

    public BenefitView grantBenefit(String benefitNo, BenefitGrantRequest request, MultipartFile file) {
        MemberBenefitRow row = resolveBenefit(benefitNo);
        List<BenefitGrantBatch> batches = new ArrayList<>(readList(
                row.grantBatches(),
                BENEFIT_GRANT_BATCH_LIST_TYPE,
                List.of()
        ));
        List<BenefitClaimRecord> claimRecords = new ArrayList<>(readList(
                row.claimRecords(),
                BENEFIT_CLAIM_LIST_TYPE,
                List.of()
        ));
        OffsetDateTime now = OffsetDateTime.now();
        String batchNo = "BENEFIT_GRANT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        List<Map<String, Object>> memberRows = parseMultipartRows(file);
        if (memberRows.isEmpty()) {
            memberRows = extractRows(requestToMap(request));
        }
        BenefitGrantExecutionResult result = executeBenefitGrant(row, request, batchNo, memberRows, claimRecords, now);
        batches.add(0, new BenefitGrantBatch(
                batchNo,
                row.benefitNo(),
                row.benefitTitle(),
                requireText(request.fileName(), "fileName"),
                request.needRegister(),
                trimToNull(request.memberSchemeName()),
                trimToNull(request.cardLevelName()),
                trimToNull(firstText(request.shopName(), request.storeName())),
                formatTime(now),
                formatTime(now),
                result.successCount() > 0 && result.failCount() == 0 ? "finished" : result.successCount() > 0 ? "partialFinished" : "failed",
                result.successCount(),
                result.failCount(),
                result.totalAmountCent(),
                normalizeOperator(request.operator()),
                result.failCount() > 0 ? "benefit-grant-errors:" + result.failCount() : null
        ));
        int affected = memberAdminMapper.appendBenefitGrantBatch(
                row.benefitNo(),
                writeJson(batches, List.of()),
                writeJson(claimRecords, List.of()),
                result.successCount(),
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

    public PageResult<GrowthSchemeView> findGrowthSchemes(String keyword, String memberSchemeId, String schemeStatus, String publishStatus, int page, int size) {
        String normalizedSchemeStatus = normalizeOptionalSchemeStatus(schemeStatus);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        MemberSchemeScope scope = memberSchemeScope();
        List<GrowthSchemeView> filtered = memberAdminMapper.findGrowthSchemeRows(
                        trimToNull(keyword),
                        normalizedSchemeStatus,
                        normalizedPublishStatus,
                        MAX_SYNC_ROWS,
                        0
                )
                .stream()
                .filter(row -> matchesGrowthScheme(row, memberSchemeId, scope))
                .map(this::toGrowthSchemeView)
                .toList();
        return pageResult(filtered, page, size);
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

    public PageResult<Map<String, Object>> schemes(String keyword, String schemeStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedStatus = normalizeOptionalSchemeStatus(schemeStatus);
        long total = memberAdminMapper.countMemberSchemes(trimToNull(keyword), normalizedStatus);
        List<Map<String, Object>> list = memberAdminMapper.findMemberSchemes(
                        trimToNull(keyword),
                        normalizedStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toMemberScheme)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> scheme(String schemeId) {
        MemberSchemeRow row = memberAdminMapper.findMemberSchemeByIdentity(requireText(schemeId, "schemeId"));
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_SCHEME_NOT_FOUND", "会员方案不存在");
        }
        return toMemberScheme(row);
    }

    public Map<String, Object> schemeConfiguration(String schemeId) {
        String normalizedSchemeId = requireText(schemeId, "schemeId");
        MemberSchemeRow scheme = memberAdminMapper.findMemberSchemeByIdentity(normalizedSchemeId);
        if (scheme == null) {
            throw new BizException("ADMIN_MEMBER_SCHEME_NOT_FOUND", "会员方案不存在");
        }
        MemberSchemeScope scope = memberSchemeScope();
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("scheme", toMemberScheme(scheme));
        payload.put("levels", memberAdminMapper.findLevelRows(null, null, MAX_SYNC_ROWS, 0)
                .stream()
                .filter(row -> matchesMemberScheme(row.levelCode(), normalizedSchemeId, scope))
                .map(row -> toLevelView(row, scope))
                .toList());
        payload.put("benefits", memberAdminMapper.findBenefitRows(null, null, MAX_SYNC_ROWS, 0)
                .stream()
                .filter(row -> matchesMemberScheme(benefitLevelCodes(row), normalizedSchemeId, scope))
                .map(row -> toBenefitView(row, scope))
                .toList());
        payload.put("growthSchemes", memberAdminMapper.findGrowthSchemeRows(null, null, null, MAX_SYNC_ROWS, 0)
                .stream()
                .filter(row -> matchesGrowthScheme(row, normalizedSchemeId, scope))
                .map(this::toGrowthSchemeView)
                .toList());
        payload.put("joinStores", stores(null, null, "join", "enabled", normalizedSchemeId, 1, 200).list());
        payload.put("allStores", stores(null, null, "all", "enabled", normalizedSchemeId, 1, 200).list());
        return payload;
    }

    public Map<String, Object> upsertScheme(String pathId, Map<String, Object> request) {
        Map<String, Object> payload = mutable(request);
        String schemeId = trimToNull(text(payload.get("schemeId")));
        if (schemeId == null) {
            schemeId = trimToNull(pathId);
        }
        if (schemeId == null) {
            schemeId = "MSCH-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
        }
        String schemeName = requireText(text(payload.get("schemeName")), "schemeName");
        String schemeStatus = normalizeSchemeStatus(text(payload.get("schemeStatus")));
        OffsetDateTime effectiveAt = parseApiTime(text(payload.get("effectiveAt")));
        if (effectiveAt == null) {
            throw new BizException("ADMIN_MEMBER_SCHEME_EFFECTIVE_AT_REQUIRED", "effectiveAt 不能为空");
        }
        OffsetDateTime expiredAt = parseApiTime(text(payload.get("expiredAt")));
        if (expiredAt != null && !effectiveAt.isBefore(expiredAt)) {
            throw new BizException("ADMIN_MEMBER_SCHEME_TIME_RANGE_INVALID", "会员方案失效时间必须晚于生效时间");
        }
        String operator = normalizeOperator(text(payload.get("operatorName")));
        int affected = memberAdminMapper.upsertMemberScheme(
                schemeId,
                schemeName,
                schemeStatus,
                effectiveAt,
                expiredAt,
                writeJson(nestedMap(payload.get("growthPolicy")), Map.of()),
                writeJson(nestedMap(payload.get("pointsPolicy")), Map.of()),
                defaultText(text(payload.get("downgradePolicy")), "retain"),
                defaultText(text(payload.get("benefitGrantPolicy")), "autoIssue"),
                operator,
                OffsetDateTime.now(DEFAULT_ZONE)
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存会员方案失败");
        }
        return scheme(schemeId);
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

    public PageResult<EntryItemView> findEntries(String keyword, String itemType, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedItemType = StringUtils.hasText(itemType) ? normalizeEntryType(itemType) : null;
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = memberAdminMapper.countEntries(trimToNull(keyword), normalizedItemType, normalizedPublishStatus);
        List<EntryItemView> list = memberAdminMapper.findEntryRows(
                        trimToNull(keyword),
                        normalizedItemType,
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

    private ProfileView toProfileListView(MemberProfileRow row) {
        return toProfileView(row, false);
    }

    private ProfileView toProfileDetailView(MemberProfileRow row) {
        return toProfileView(row, true);
    }

    private ProfileLookupView toProfileLookupView(MemberProfileRow row) {
        List<CardAsset> cards = cardAssets(row);
        String suggestedAction = StringUtils.hasText(row.primaryCardNo()) ? "viewDetail" : "supplementCard";
        return new ProfileLookupView(
                true,
                false,
                row.memberNo(),
                row.status(),
                row.memberSchemeId(),
                row.memberSchemeName(),
                row.levelCode(),
                row.levelName(),
                cards,
                row.memberNo(),
                row.phone(),
                row.nickName(),
                row.nickName(),
                row.status(),
                row.levelCode(),
                row.levelName(),
                row.memberSchemeId(),
                row.memberSchemeName(),
                row.joinStoreId(),
                row.joinStoreName(),
                cards,
                suggestedAction
        );
    }

    private ProfileView toProfileView(MemberProfileRow row, boolean includeDetail) {
        List<CouponHolding> couponHoldings = includeDetail ? couponHoldings(row.memberNo(), 20, 0) : List.of();
        List<ChannelUser> channelUsers = includeDetail ? channelUsers(row) : List.of();
        List<CardAsset> cardAssets = includeDetail ? cardAssets(row) : List.of();
        List<RightsCard> rightsCards = includeDetail ? rightsCards(row) : List.of();
        List<TransactionRecord> transactionRecords = includeDetail ? transactionRecords(row, 20, 0) : List.of();
        List<GrowthRecordView> growthRecords = includeDetail ? growthRecords(row.memberNo(), 20, 0) : List.of();
        List<LevelChangeRecord> levelChangeRecords = includeDetail ? levelChangeRecords(row, 20, 0) : List.of();
        List<BenefitUsageRecord> benefitRecords = includeDetail ? benefitRecords(row) : List.of();
        List<PointLedgerRecord> pointsRecords = includeDetail ? pointsRecords(row, 20, 0) : List.of();
        List<FreezeRecord> freezeRecords = includeDetail ? freezeRecords(row.memberNo()) : List.of();
        List<PhoneChangeRecord> phoneChangeRecords = includeDetail ? phoneChangeRecords(row.memberNo()) : List.of();
        List<CouponPackageRecord> couponPackages = includeDetail ? couponPackages(row.memberNo(), 20, 0) : List.of();
        List<RiskRecord> riskRecords = includeDetail ? riskRecords(row) : List.of();
        List<Map<String, Object>> storedValueRecords = includeDetail ? storedValueRecords(row.memberNo()) : List.of();
        List<Map<String, Object>> cardStateRecords = includeDetail ? cardStateRecords(row.memberNo()) : List.of();
        List<Map<String, Object>> annualCards = includeDetail ? annualCards(row.memberNo()) : List.of();
        String sourceChannel = resolveSourceChannel(row);
        return new ProfileView(
                row.memberNo(),
                defaultText(row.memberType(), "member"),
                AdminDisplayLabels.memberType(defaultText(row.memberType(), "member")),
                row.platform(),
                AdminDisplayLabels.memberPlatform(row.platform()),
                row.appId(),
                maskSensitiveId(row.externalUserId()),
                defaultText(row.nickName(), "微信用户"),
                row.avatarUrl(),
                defaultText(row.phoneCountryCode(), "86"),
                defaultText(row.phone(), "未绑定"),
                row.email(),
                row.address(),
                row.idCardType(),
                row.idCardNo(),
                formatDate(row.birthday()),
                formatTime(row.birthdayUpdatedAt()),
                row.gender(),
                AdminDisplayLabels.memberGender(row.gender()),
                row.regionCode(),
                row.regionName(),
                sourceChannel,
                AdminDisplayLabels.memberSourceChannel(sourceChannel),
                row.memberSchemeId(),
                row.memberSchemeName(),
                row.joinStoreId(),
                row.joinStoreName(),
                firstText(row.joinStoreName(), row.joinStoreId()),
                row.primaryCardNo(),
                row.firstCardBrandName(),
                row.remark(),
                row.carPlateNo(),
                row.onlineStoreUrl(),
                row.levelCode(),
                row.levelName(),
                row.levelNo(),
                row.badgeColor(),
                memberLevelIconUrl(row),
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
                row.cardCoinBalanceCent(),
                row.activityBalanceCent(),
                row.cardBalanceCent(),
                row.principalBalanceCent(),
                row.giftBalanceCent(),
                row.frozenBalanceCent(),
                row.distributionAmountCent(),
                displayMemberTags(row.memberTags()),
                readList(row.segmentTags(), STRING_LIST_TYPE, List.of()),
                readList(row.riskFlags(), STRING_LIST_TYPE, List.of()),
                row.blacklistFlag(),
                row.legacyBound(),
                row.legacyMemberNo(),
                row.status(),
                AdminDisplayLabels.memberProfileStatus(row.status()),
                formatTime(row.lastVisitAt()),
                formatTime(row.lastOrderAt()),
                formatTime(firstTime(row.registeredAt(), row.createdAt())),
                formatTime(row.lastPaidAt()),
                row.ticketPurchaseCount(),
                row.fastPassPurchaseCount(),
                row.annualCardPurchaseCount(),
                row.ticketPurchaseCount() > 0,
                row.fastPassPurchaseCount() > 0,
                row.annualCardPurchaseCount() > 0,
                couponHoldings,
                channelUsers,
                cardAssets,
                rightsCards,
                transactionRecords,
                growthRecords,
                levelChangeRecords,
                benefitRecords,
                pointsRecords,
                freezeRecords,
                phoneChangeRecords,
                couponPackages,
                riskRecords,
                storedValueRecords,
                cardStateRecords,
                annualCards,
                formatTime(row.createdAt()),
                formatTime(row.updatedAt())
        );
    }

    private List<String> displayMemberTags(String memberTags) {
        return readList(memberTags, STRING_LIST_TYPE, List.<String>of())
                .stream()
                .filter(StringUtils::hasText)
                .map(AdminDisplayLabels::memberTag)
                .filter(StringUtils::hasText)
                .toList();
    }

    private List<Map<String, Object>> annualCards(String memberNo) {
        return memberAdminMapper.findAnnualCardRowsByMemberNo(memberNo, 100)
                .stream()
                .map(this::toAnnualCardView)
                .toList();
    }

    private Map<String, Object> toAnnualCardView(Map<String, Object> row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        row.forEach((key, value) -> {
            if (!key.endsWith("Json")) {
                view.put(key, value);
            }
        });
        Object entryMethods = row.get("entryMethodsJson");
        if (entryMethods != null) {
            try {
                view.put("entryMethods", objectMapper.readValue(String.valueOf(entryMethods), OBJECT_LIST_TYPE));
            } catch (Exception exception) {
                view.put("entryMethods", List.of());
            }
        } else {
            view.put("entryMethods", List.of());
        }
        return view;
    }

    private List<CouponHolding> couponHoldings(String memberNo, int limit, int offset) {
        return memberAdminMapper.findProfileCouponHoldingRows(memberNo, limit, offset)
                .stream()
                .map(this::toCouponHolding)
                .toList();
    }

    private CouponHolding toCouponHolding(MemberProfileCouponHoldingRow row) {
        return new CouponHolding(
                row.couponInstanceId(),
                row.couponCodeRecordId(),
                row.couponNo(),
                row.couponPassword(),
                row.couponTemplateId(),
                defaultText(row.title(), "优惠券"),
                defaultText(row.status(), "available"),
                defaultText(row.amountText(), "-"),
                defaultText(row.thresholdText(), "-"),
                defaultText(row.validityText(), "长期有效"),
                formatTime(row.claimedAt()),
                formatTime(row.usedAt()),
                formatTime(row.expiredAt()),
                row.batchId(),
                row.batchTitle(),
                row.issueSource(),
                AdminDisplayLabels.source(row.issueSource()),
                row.issueSceneName(),
                row.storeName(),
                row.operatorName(),
                row.businessType(),
                AdminDisplayLabels.businessType(row.businessType()),
                row.businessNo(),
                row.businessNo(),
                row.businessNo(),
                row.businessNo()
        );
    }

    private List<ChannelUser> channelUsers(MemberProfileRow row) {
        String externalUserId = trimToNull(row.externalUserId());
        if (externalUserId == null) {
            return List.of();
        }
        String platform = defaultText(row.platform(), "WECHAT");
        OffsetDateTime joinedAt = firstTime(row.registeredAt(), row.createdAt());
        OffsetDateTime lastActiveAt = firstTime(row.lastVisitAt(), row.lastPaidAt(), row.lastOrderAt(), row.updatedAt(), row.createdAt());
        return List.of(new ChannelUser(
                "CHANNEL:" + row.memberNo() + ":" + platform,
                channelName(platform),
                AdminDisplayLabels.memberSourceChannel(resolveSourceChannel(row)),
                row.appId(),
                maskSensitiveId(externalUserId),
                null,
                maskSensitiveId(externalUserId),
                formatTime(joinedAt),
                formatTime(lastActiveAt),
                row.status()
        ));
    }

    private List<CardAsset> cardAssets(MemberProfileRow row) {
        long cardCoinBalance = row.cardCoinBalanceCent();
        long activityBalance = row.activityBalanceCent();
        long principalBalance = defaultLong(row.principalBalanceCent(), 0);
        long giftBalance = defaultLong(row.giftBalanceCent(), 0);
        long frozenBalance = defaultLong(row.frozenBalanceCent(), 0);
        long balance = defaultLong(row.cardBalanceCent(), principalBalance + giftBalance);
        if (balance == 0 && cardCoinBalance == 0 && activityBalance == 0
                && principalBalance == 0 && giftBalance == 0 && frozenBalance == 0) {
            return List.of();
        }
        return List.of(new CardAsset(
                "MEMBER_BALANCE:" + row.memberNo(),
                firstText(row.primaryCardNo(), row.memberNo()),
                defaultText(row.firstCardBrandName(), "会员余额资产"),
                "storedValue",
                firstText(row.memberSchemeName(), row.levelName(), "会员方案"),
                defaultText(row.firstCardBrandName(), "Hello Kitty Park"),
                row.levelName(),
                row.joinStoreId(),
                row.joinStoreName(),
                balance,
                cardCoinBalance,
                activityBalance,
                principalBalance,
                giftBalance,
                frozenBalance,
                null,
                null,
                null,
                null,
                null,
                "长期有效",
                cardState(row),
                formatTime(row.updatedAt()),
                row.pointsBalance(),
                row.growthValue()
        ));
    }

    private Map<String, Object> toMemberCardDetail(MemberProfileRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>(toCardAssetMap(row));
        view.put("memberNo", row.memberNo());
        view.put("memberName", defaultText(row.nickName(), "微信用户"));
        view.put("memberPhone", row.phone());
        view.put("memberSchemeName", row.memberSchemeName());
        view.put("pointsBalance", row.pointsBalance());
        view.put("growthValue", row.growthValue());
        view.put("storedValueRecords", storedValueRecords(row.memberNo()));
        view.put("cardStateRecords", cardStateRecords(row.memberNo()));
        return view;
    }

    private Map<String, Object> toCardAssetMap(MemberProfileRow row) {
        long cardCoinBalance = row.cardCoinBalanceCent();
        long activityBalance = row.activityBalanceCent();
        long principalBalance = defaultLong(row.principalBalanceCent(), 0);
        long giftBalance = defaultLong(row.giftBalanceCent(), 0);
        long frozenBalance = defaultLong(row.frozenBalanceCent(), 0);
        long balance = defaultLong(row.cardBalanceCent(), principalBalance + giftBalance);
        String cardNo = firstText(row.primaryCardNo(), row.memberNo());
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("cardId", "MEMBER_BALANCE:" + row.memberNo());
        view.put("cardNo", cardNo);
        view.put("cardSchemeName", defaultText(row.firstCardBrandName(), "会员余额资产"));
        view.put("cardType", "storedValue");
        AdminDisplayLabels.addDisplayFields(view, "cardType");
        view.put("planName", firstText(row.memberSchemeName(), row.levelName(), "会员方案"));
        view.put("brandName", defaultText(row.firstCardBrandName(), "Hello Kitty Park"));
        view.put("levelName", row.levelName());
        view.put("openStoreId", row.joinStoreId());
        view.put("openStoreName", row.joinStoreName());
        view.put("balanceCent", balance);
        view.put("cardCoinBalanceCent", cardCoinBalance);
        view.put("activityBalanceCent", activityBalance);
        view.put("principalBalanceCent", principalBalance);
        view.put("giftBalanceCent", giftBalance);
        view.put("frozenBalanceCent", frozenBalance);
        view.put("rechargeAmountTotalCent", null);
        view.put("rechargeTimesTotal", null);
        view.put("consumptionAmountTotalCent", null);
        view.put("consumptionTimesTotal", null);
        view.put("validUntil", null);
        view.put("validityText", "长期有效");
        view.put("state", cardState(row));
        view.put("stateCode", cardState(row));
        view.put("stateDisplay", AdminDisplayLabels.packageStatus(cardState(row)));
        view.put("stateUpdatedAt", formatTime(row.updatedAt()));
        return view;
    }

    private List<Map<String, Object>> storedValueRecords(String memberNo) {
        return memberAdminMapper.findChangeRecordRows(memberNo, null, null, null, null, 30, 0)
                .stream()
                .filter(row -> Set.of("adjustAsset", "balanceClear").contains(row.operationType()))
                .map(row -> {
                    Map<String, Object> payload = readMap(row.payload());
                    long amount = defaultLong(optionalLong(payload.get("principalChangeCent")), 0)
                            + defaultLong(optionalLong(payload.get("giftChangeCent")), 0)
                            + defaultLong(optionalLong(payload.get("frozenChangeCent")), 0);
                    Map<String, Object> view = new LinkedHashMap<>();
                    view.put("recordId", row.changeNo());
                    view.put("transactionNo", row.changeNo());
                    view.put("cardNo", text(payload.get("cardNo")));
                    view.put("transactionType", row.operationType());
                    view.put("type", row.operationType());
                    view.put("source", "merchantAdmin");
                    AdminDisplayLabels.addDisplayFields(view, "transactionType", "type", "source");
                    view.put("storeName", text(payload.get("targetStoreName")));
                    view.put("occurredAt", formatTime(row.changedAt()));
                    view.put("amountCent", amount);
                    view.put("principalChangeCent", optionalLong(payload.get("principalChangeCent")));
                    view.put("giftChangeCent", optionalLong(payload.get("giftChangeCent")));
                    view.put("frozenChangeCent", optionalLong(payload.get("frozenChangeCent")));
                    view.put("operatorName", row.operatorName());
                    view.put("reason", row.reason());
                    view.put("remark", row.remark());
                    return view;
                })
                .toList();
    }

    private List<Map<String, Object>> cardStateRecords(String memberNo) {
        return memberAdminMapper.findChangeRecordRows(memberNo, null, null, null, null, 30, 0)
                .stream()
                .filter(row -> Set.of("freezeAsset", "unfreezeAsset", "lossCard", "unlossCard", "voidCard", "changeBindingStore", "balanceClear").contains(row.operationType()))
                .map(row -> {
                    Map<String, Object> payload = readMap(row.payload());
                    Map<String, Object> view = new LinkedHashMap<>();
                    view.put("recordId", row.changeNo());
                    view.put("operationNo", row.changeNo());
                    view.put("operationType", text(payload.get("operationType")));
                    AdminDisplayLabels.addDisplayFields(view, "operationType");
                    view.put("cardNo", text(payload.get("cardNo")));
                    view.put("operatorName", row.operatorName());
                    view.put("operatedAt", formatTime(row.changedAt()));
                    view.put("reason", row.reason());
                    view.put("remark", row.remark());
                    view.put("payload", payload);
                    return view;
                })
                .toList();
    }

    private String cardState(MemberProfileRow row) {
        List<String> riskFlags = readList(row.riskFlags(), STRING_LIST_TYPE, List.of());
        String status = defaultText(row.status(), "active");
        if ("DISABLED".equalsIgnoreCase(status) || "disabled".equalsIgnoreCase(status) || riskFlags.contains("作废")) {
            return "voided";
        }
        if (riskFlags.contains("挂失")) {
            return "lost";
        }
        if (riskFlags.contains("资产冻结") || defaultLong(row.frozenBalanceCent(), 0) > 0) {
            return "frozen";
        }
        return "active";
    }

    private List<RightsCard> rightsCards(MemberProfileRow row) {
        return memberAdminMapper.findBenefitRows(null, null, 200, 0)
                .stream()
                .flatMap(benefit -> readList(benefit.claimRecords(), BENEFIT_CLAIM_LIST_TYPE, List.of())
                        .stream()
                        .filter(record -> normalizedEquals(record.memberNo(), row.memberNo()))
                        .map(record -> new RightsCard(
                                firstText(record.claimRecordId(), "RIGHTS:" + benefit.benefitNo() + ":" + row.memberNo()),
                                defaultText(benefit.benefitTitle(), "会员权益"),
                                firstText(row.memberSchemeName(), row.levelName(), benefit.benefitTitle()),
                                firstText(record.validUntil(), formatTime(benefit.expiredAt())),
                                defaultText(record.status(), "claimed"),
                                List.of(benefit.benefitNo())
                        )))
                .limit(20)
                .toList();
    }

    private List<TransactionRecord> transactionRecords(MemberProfileRow row, int limit, int offset) {
        return memberAdminMapper.findMemberTransactionRows(row.memberNo(), trimToNull(row.externalUserId()), limit, offset)
                .stream()
                .map(transaction -> toTransactionRecord(row, transaction))
                .toList();
    }

    private TransactionRecord toTransactionRecord(MemberProfileRow profileRow, MemberTransactionRow row) {
        String type = defaultText(row.sceneType(), "ORDER").toLowerCase(Locale.ROOT);
        String source = defaultText(row.channel(), "miniProgram");
        String payMethod = row.paymentChannel();
        String status = defaultText(row.transactionStatus(), "processing");
        return new TransactionRecord(
                row.orderNo(),
                firstText(profileRow.primaryCardNo(), profileRow.memberNo()),
                type,
                AdminDisplayLabels.businessType(type),
                source,
                AdminDisplayLabels.source(source),
                row.storeName(),
                formatTime(row.occurredAt()),
                row.payableAmountCent(),
                row.discountAmountCent(),
                payMethod,
                AdminDisplayLabels.paymentChannel(payMethod),
                status,
                AdminDisplayLabels.operationStatus(status),
                row.orderNo(),
                row.orderNo()
        );
    }

    private List<LevelChangeRecord> levelChangeRecords(MemberProfileRow profileRow, int limit, int offset) {
        return memberAdminMapper.findChangeRecordRows(profileRow.memberNo(), null, "level", null, null, limit, offset)
                .stream()
                .map(row -> {
                    Map<String, Object> payload = readMap(row.payload());
                    Map<String, Object> before = objectToMap(payload.get("before"));
                    Map<String, Object> after = objectToMap(payload.get("after"));
                    String targetLevelName = firstText(
                            text(payload.get("targetLevelName")),
                            text(payload.get("targetLevelCode")),
                            text(after.get("levelName")),
                            text(after.get("levelCode"))
                    );
                    String beforeLevelName = firstText(
                            text(payload.get("beforeLevelName")),
                            text(payload.get("beforeLevelCode")),
                            text(before.get("levelName")),
                            text(before.get("levelCode")),
                            "未记录"
                    );
                    return new LevelChangeRecord(
                            row.changeNo(),
                            firstText(text(payload.get("cardNo")), profileRow.primaryCardNo(), profileRow.memberNo()),
                            beforeLevelName,
                            defaultText(targetLevelName, "未记录"),
                            firstText(text(payload.get("memberSchemeName")), text(payload.get("memberSchemeId")), profileRow.memberSchemeName(), "会员等级"),
                            "会员注册初始化等级".equals(row.reason()) ? "initialLevel" : "adjustLevel",
                            defaultText(row.operatorName(), "system"),
                            formatTime(row.changedAt()),
                            null,
                            row.remark()
                    );
                })
                .toList();
    }

    private List<GrowthRecordView> growthRecords(String memberNo, int limit, int offset) {
        return memberAdminMapper.findGrowthRecordRowsByMemberNo(memberNo, limit, offset)
                .stream()
                .map(this::toGrowthRecordView)
                .toList();
    }

    private List<BenefitUsageRecord> benefitRecords(MemberProfileRow profileRow) {
        List<MemberBenefitRow> benefitRows = memberAdminMapper.findBenefitRows(null, "published", MAX_SYNC_ROWS, 0);
        List<BenefitUsageRecord> claimedRecords = benefitRows
                .stream()
                .flatMap(row -> readList(row.claimRecords(), BENEFIT_CLAIM_LIST_TYPE, List.of())
                        .stream()
                        .filter(record -> normalizedEquals(record.memberNo(), profileRow.memberNo()))
                        .map(record -> new BenefitUsageRecord(
                                row.benefitNo(),
                                row.benefitTitle(),
                                benefitDisplay(row),
                                benefitSummaryDisplay(row),
                                record.claimMode(),
                                benefitClaimModeDisplay(record.claimMode()),
                                record.sourceBatchNo(),
                                record.sourceFileName(),
                                firstText(record.sourceBatchNo(), record.sourceFileName()),
                                record.claimedAt(),
                                firstText(record.validUntil(), formatTime(row.expiredAt())),
                                benefitValidityDisplay(record.validUntil(), row),
                                record.paidAmountCent(),
                                record.status(),
                                AdminDisplayLabels.couponStatus(record.status()),
                                record.operatorName(),
                                record.remark()
                        )))
                .toList();
        Set<String> claimedBenefitNos = claimedRecords.stream()
                .map(BenefitUsageRecord::benefitNo)
                .filter(StringUtils::hasText)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<BenefitUsageRecord> levelBenefits = benefitRows.stream()
                .filter(row -> !claimedBenefitNos.contains(row.benefitNo()))
                .filter(row -> benefitAppliesToLevel(row, profileRow.levelCode()))
                .map(row -> new BenefitUsageRecord(
                        row.benefitNo(),
                        row.benefitTitle(),
                        benefitDisplay(row),
                        benefitSummaryDisplay(row),
                        firstText(row.claimMode(), "levelBenefit"),
                        firstText(benefitClaimModeDisplay(row.claimMode()), "等级自动权益"),
                        null,
                        null,
                        null,
                        formatTime(firstTime(profileRow.registeredAt(), row.effectiveAt(), row.updatedAt())),
                        formatTime(row.expiredAt()),
                        benefitValidityDisplay(null, row),
                        0L,
                        "claimed",
                        "可用",
                        "system",
                        null
                ))
                .toList();
        List<BenefitUsageRecord> records = new ArrayList<>(claimedRecords.size() + levelBenefits.size());
        records.addAll(claimedRecords);
        records.addAll(levelBenefits);
        return records;
    }

    private String benefitDisplay(MemberBenefitRow row) {
        String title = defaultText(row.benefitTitle(), row.benefitNo());
        String highlight = trimToNull(row.highlightText());
        if (highlight == null || title.contains(highlight)) {
            return title;
        }
        return title + " " + highlight;
    }

    private String benefitSummaryDisplay(MemberBenefitRow row) {
        return firstText(row.highlightText(), row.benefitSummary(), row.description());
    }

    private String benefitValidityDisplay(String claimValidUntil, MemberBenefitRow row) {
        String validUntil = firstText(claimValidUntil, formatTime(row.expiredAt()));
        if (validUntil != null) {
            return validUntil;
        }
        Integer usageWindowDays = row.usageWindowDays();
        if (usageWindowDays != null && usageWindowDays > 0) {
            return "领取后 " + usageWindowDays + " 天有效";
        }
        return "长期有效";
    }

    private boolean benefitAppliesToLevel(MemberBenefitRow row, String levelCode) {
        String normalizedLevelCode = trimToNull(levelCode);
        if (normalizedLevelCode == null) {
            return false;
        }
        List<String> targetLevelCodes = benefitLevelCodes(row);
        return targetLevelCodes.stream().anyMatch(value -> normalizedEquals(value, normalizedLevelCode));
    }

    private List<PointLedgerRecord> pointsRecords(MemberProfileRow profileRow, int limit, int offset) {
        return memberAdminMapper.findGrowthRecordRowsByMemberNo(profileRow.memberNo(), limit, offset)
                .stream()
                .map(row -> {
                    String source = defaultText(row.bizType(), "member");
                    String changeType = defaultText(row.changeType(), "increase");
                    return new PointLedgerRecord(
                            row.recordId(),
                            firstText(profileRow.primaryCardNo(), profileRow.memberNo()),
                            defaultText(row.title(), "成长值记录"),
                            formatTime(row.occurredAt()),
                            source,
                            AdminDisplayLabels.source(source),
                            source,
                            AdminDisplayLabels.businessType(source),
                            changeType,
                            AdminDisplayLabels.changeType(changeType),
                            defaultLong(row.pointsValue(), 0),
                            defaultLong(row.balanceAfter(), 0),
                            row.bizNo(),
                            row.bizNo()
                    );
                })
                .toList();
    }

    private List<FreezeRecord> freezeRecords(String memberNo) {
        return memberAdminMapper.findChangeRecordRows(memberNo, null, "freeze", null, null, 20, 0)
                .stream()
                .flatMap(row -> {
                    Map<String, Object> payload = readMap(row.payload());
                    List<String> assetTypes = readStringList(payload.get("freezeAssetTypes"));
                    List<String> normalizedAssetTypes = assetTypes.isEmpty() ? List.of("asset") : assetTypes;
                    return normalizedAssetTypes.stream()
                            .map(assetType -> new FreezeRecord(
                                    row.changeNo() + ":" + assetType,
                                    assetType,
                                    assetType,
                                    formatTime(row.changedAt()),
                                    null,
                                    defaultText(row.reason(), "资产冻结"),
                                    "frozen",
                                    null
                            ));
                })
                .toList();
    }

    private List<PhoneChangeRecord> phoneChangeRecords(String memberNo) {
        return memberAdminMapper.findChangeRecordRows(memberNo, null, "phone", null, null, 20, 0)
                .stream()
                .map(row -> {
                    Map<String, Object> payload = readMap(row.payload());
                    return new PhoneChangeRecord(
                            row.changeNo(),
                            "未记录",
                            defaultText(text(payload.get("newPhone")), "未记录"),
                            formatTime(row.changedAt()),
                            defaultText(text(payload.get("phoneChangeChannel")), "merchantAdmin"),
                            defaultText(row.operatorName(), "system"),
                            row.remark()
                    );
                })
                .toList();
    }

    private List<CouponPackageRecord> couponPackages(String memberNo, int limit, int offset) {
        return memberAdminMapper.findProfileCouponPackageRows(memberNo, limit, offset)
                .stream()
                .map(this::toCouponPackageRecord)
                .toList();
    }

    private CouponPackageRecord toCouponPackageRecord(MemberProfileCouponPackageRow row) {
        String packageStatus = defaultText(row.status(), "available");
        return new CouponPackageRecord(
                row.packageNo(),
                firstText(row.packageInstanceId(), row.packageNo()),
                row.packageId(),
                defaultText(row.packageName(), "券包"),
                defaultText(row.brandName(), "Hello Kitty Park"),
                row.memberNo(),
                row.source(),
                AdminDisplayLabels.source(row.source()),
                row.sourceId(),
                row.sourceName(),
                row.businessNo(),
                row.businessNo(),
                readList(row.couponNos(), STRING_LIST_TYPE, List.of()),
                row.couponInstanceCount(),
                row.redeemedCouponCount(),
                formatTime(row.claimAt()),
                formatTime(row.expiredAt()),
                formatTime(row.changedAt()),
                packageStatus,
                AdminDisplayLabels.packageStatus(packageStatus),
                packageStatus,
                AdminDisplayLabels.packageStatus(packageStatus),
                firstText(row.sourceActivityName(), row.sourceName())
        );
    }

    private List<RiskRecord> riskRecords(MemberProfileRow row) {
        List<String> flags = new ArrayList<>(readList(row.riskFlags(), STRING_LIST_TYPE, List.of()));
        if (row.blacklistFlag() && !flags.contains("黑名单")) {
            flags.add("黑名单");
        }
        return flags.stream()
                .map(flag -> new RiskRecord(
                        "RISK:" + row.memberNo() + ":" + Math.abs(flag.hashCode()),
                        flag,
                        "当前会员风险标签：" + flag,
                        formatTime(row.updatedAt()),
                        row.blacklistFlag() && "黑名单".equals(flag) ? "processing" : "pending",
                        row.blacklistFlag() && "黑名单".equals(flag) ? "已加入黑名单" : null,
                        null
                ))
                .toList();
    }

    private MemberSchemeScope memberSchemeScope() {
        List<MemberSchemeRow> schemeRows = memberAdminMapper.findMemberSchemes(null, null, MAX_SYNC_ROWS, 0);
        List<MemberGrowthSchemeRow> growthSchemeRows = memberAdminMapper.findGrowthSchemeRows(null, null, null, MAX_SYNC_ROWS, 0);
        LinkedHashMap<String, String> schemeNameById = new LinkedHashMap<>();
        LinkedHashMap<String, String> linkedGrowthSchemeIdBySchemeId = new LinkedHashMap<>();
        LinkedHashMap<String, List<String>> schemeLevelCodesBySchemeId = new LinkedHashMap<>();
        LinkedHashMap<String, LinkedHashSet<String>> levelOwnerIds = new LinkedHashMap<>();
        LinkedHashMap<String, LinkedHashSet<String>> levelOwnerNames = new LinkedHashMap<>();
        for (MemberSchemeRow row : schemeRows) {
            schemeNameById.put(row.schemeId(), row.schemeName());
            String linkedGrowthSchemeId = linkedGrowthSchemeId(row);
            linkedGrowthSchemeIdBySchemeId.put(row.schemeId(), linkedGrowthSchemeId);
            List<String> levelCodes = resolveSchemeLevelCodes(row.schemeId(), linkedGrowthSchemeId, growthSchemeRows);
            schemeLevelCodesBySchemeId.put(row.schemeId(), levelCodes);
            for (String levelCode : levelCodes) {
                levelOwnerIds.computeIfAbsent(levelCode, ignored -> new LinkedHashSet<>()).add(row.schemeId());
                levelOwnerNames.computeIfAbsent(levelCode, ignored -> new LinkedHashSet<>()).add(row.schemeName());
            }
        }
        return new MemberSchemeScope(
                schemeNameById,
                linkedGrowthSchemeIdBySchemeId,
                schemeLevelCodesBySchemeId,
                toImmutableMap(levelOwnerIds),
                toImmutableMap(levelOwnerNames)
        );
    }

    private List<String> resolveSchemeLevelCodes(
            String memberSchemeId,
            String linkedGrowthSchemeId,
            List<MemberGrowthSchemeRow> growthSchemeRows
    ) {
        LinkedHashSet<String> levelCodes = new LinkedHashSet<>();
        for (MemberGrowthSchemeRow row : growthSchemeRows) {
            if (memberSchemeId.equals(trimToNull(row.memberSchemeId()))
                    || (linkedGrowthSchemeId != null && linkedGrowthSchemeId.equals(trimToNull(row.schemeId())))) {
                levelCodes.addAll(readList(row.levelCodes(), STRING_LIST_TYPE, List.of()));
            }
        }
        return List.copyOf(levelCodes);
    }

    private String linkedGrowthSchemeId(MemberSchemeRow row) {
        return trimToNull(text(readMap(row.growthPolicy()).get("linkedGrowthSchemeId")));
    }

    private boolean matchesMemberScheme(String levelCode, String memberSchemeId, MemberSchemeScope scope) {
        List<String> ownerIds = scope.levelOwnerSchemeIds().get(levelCode);
        if (!StringUtils.hasText(memberSchemeId)) {
            return true;
        }
        return ownerIds != null && ownerIds.contains(memberSchemeId);
    }

    private boolean matchesMemberScheme(List<String> levelCodes, String memberSchemeId, MemberSchemeScope scope) {
        if (!StringUtils.hasText(memberSchemeId)) {
            return true;
        }
        return levelCodes.stream().anyMatch(levelCode -> matchesMemberScheme(levelCode, memberSchemeId, scope));
    }

    private boolean matchesGrowthScheme(MemberGrowthSchemeRow row, String memberSchemeId, MemberSchemeScope scope) {
        if (!StringUtils.hasText(memberSchemeId)) {
            return true;
        }
        if (memberSchemeId.equals(trimToNull(row.memberSchemeId()))) {
            return true;
        }
        String linkedGrowthSchemeId = scope.linkedGrowthSchemeIdBySchemeId().get(memberSchemeId);
        return linkedGrowthSchemeId != null && linkedGrowthSchemeId.equals(trimToNull(row.schemeId()));
    }

    private void evictBenefitCache(String benefitNo, MemberBenefitRow existing, BenefitUpsertRequest request) {
        LinkedHashSet<String> levelCodes = new LinkedHashSet<>();
        if (existing != null) {
            levelCodes.addAll(benefitLevelCodes(existing));
        }
        if (StringUtils.hasText(request.levelCode())) {
            levelCodes.add(request.levelCode().trim());
        }
        if (request.targetLevelCodes() != null) {
            request.targetLevelCodes().stream()
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .forEach(levelCodes::add);
        }
        redisTemplate.delete(CrmRedisKeys.benefitItem(benefitNo));
        for (String levelCode : levelCodes) {
            String normalizedLevelCode = levelCode.toUpperCase(Locale.ROOT);
            redisTemplate.delete(CrmRedisKeys.benefitActiveList(normalizedLevelCode));
            redisTemplate.delete(CrmRedisKeys.benefitAllList(normalizedLevelCode));
        }
    }

    private void evictMemberProfileCache(MemberProfileRow row) {
        if (row == null
                || !StringUtils.hasText(row.platform())
                || !StringUtils.hasText(row.appId())
                || !StringUtils.hasText(row.externalUserId())) {
            return;
        }
        redisTemplate.delete(CrmRedisKeys.memberProfile(
                row.platform().trim().toUpperCase(Locale.ROOT),
                row.appId().trim(),
                row.externalUserId().trim()
        ));
    }

    private List<String> benefitLevelCodes(MemberBenefitRow row) {
        List<String> targetLevelCodes = readList(row.targetLevelCodes(), STRING_LIST_TYPE, List.of());
        if (!targetLevelCodes.isEmpty()) {
            return targetLevelCodes;
        }
        String levelCode = trimToNull(row.levelCode());
        return levelCode == null ? List.of() : List.of(levelCode);
    }

    private List<String> ownerSchemeIds(List<String> levelCodes, MemberSchemeScope scope) {
        LinkedHashSet<String> ownerIds = new LinkedHashSet<>();
        for (String levelCode : levelCodes) {
            ownerIds.addAll(scope.levelOwnerSchemeIds().getOrDefault(levelCode, List.of()));
        }
        return List.copyOf(ownerIds);
    }

    private <T> PageResult<T> pageResult(List<T> filtered, int page, int size) {
        PageWindow window = pageWindow(page, size);
        int from = Math.min(window.offset(), filtered.size());
        int to = Math.min(from + window.limit(), filtered.size());
        return new PageResult<>(filtered.size(), filtered.subList(from, to), page, size);
    }

    private Map<String, List<String>> toImmutableMap(Map<String, LinkedHashSet<String>> source) {
        LinkedHashMap<String, List<String>> target = new LinkedHashMap<>();
        source.forEach((key, value) -> target.put(key, List.copyOf(value)));
        return target;
    }

    private LevelRuleView toLevelView(MemberLevelRow row, MemberSchemeScope scope) {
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
                scope.levelOwnerSchemeIds().getOrDefault(row.levelCode(), List.of()),
                scope.levelOwnerSchemeNames().getOrDefault(row.levelCode(), List.of()),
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

    private BenefitView toBenefitView(MemberBenefitRow row, MemberSchemeScope scope) {
        List<String> targetLevelCodes = benefitLevelCodes(row);
        List<String> memberSchemeIds = ownerSchemeIds(targetLevelCodes, scope);
        List<String> memberSchemeNames = memberSchemeIds.stream()
                .map(scope.schemeNameById()::get)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        return new BenefitView(
                row.benefitNo(),
                row.levelCode(),
                targetLevelCodes,
                memberSchemeIds,
                memberSchemeNames,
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
                AdminDisplayLabels.businessType(row.bizType()),
                row.bizNo(),
                row.bizNo(),
                row.title(),
                row.growthValue(),
                row.pointsValue(),
                row.changeType(),
                AdminDisplayLabels.changeType(row.changeType()),
                row.pointsStatus(),
                AdminDisplayLabels.displayForField("pointsStatus", row.pointsStatus()),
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
        List<String> transactionTypes = readList(row.transactionTypes(), STRING_LIST_TYPE, List.of());
        boolean pointsLinked = row.pointsLinked();
        Double pointsMultiplier = pointsLinked ? row.pointsMultiplier() == null ? 1D : row.pointsMultiplier() : null;
        List<String> channels = readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram"));
        return new GrowthSchemeView(
                row.schemeId(),
                row.schemeName(),
                row.memberSchemeId(),
                row.memberSchemeName(),
                row.schemeStatus(),
                row.publishStatus(),
                readList(row.levelCodes(), STRING_LIST_TYPE, List.of()),
                transactionTypes,
                transactionTypes.stream().map(AdminDisplayLabels::businessType).toList(),
                row.settlementBase(),
                growthSettlementBaseDisplay(row.settlementBase()),
                row.baseAmountCent(),
                row.growthValue(),
                pointsLinked,
                pointsMultiplier,
                pointsLinked ? formatMultiplier(pointsMultiplier) + "x 积分" : null,
                row.expireMode(),
                growthExpireModeDisplay(row.expireMode()),
                row.expireAfterDays(),
                formatDate(row.expireAt()),
                row.maxDailyTimes(),
                row.memberDailyCap(),
                row.totalDailyCap(),
                row.downgradePolicy(),
                growthDowngradePolicyDisplay(row.downgradePolicy()),
                readList(row.rules(), GROWTH_SCHEME_RULE_LIST_TYPE, List.of()).stream()
                        .map(this::toGrowthSchemeRuleView)
                        .toList(),
                channels,
                channels.stream().map(AdminDisplayLabels::channel).toList(),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.description(),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private GrowthSchemeRule toGrowthSchemeRuleView(GrowthSchemeRule rule) {
        return new GrowthSchemeRule(
                rule.ruleId(),
                rule.sceneName(),
                rule.sourceType(),
                growthSourceTypeDisplay(rule.sourceType()),
                rule.transactionType(),
                AdminDisplayLabels.businessType(rule.transactionType()),
                rule.settlementBase(),
                growthSettlementBaseDisplay(rule.settlementBase()),
                rule.baseAmountCent(),
                rule.growthValue(),
                rule.dailyMemberCap(),
                rule.monthlyMemberCap(),
                rule.effectiveAfter(),
                growthEffectiveAfterDisplay(rule.effectiveAfter())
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

    private Map<String, Object> toProfileExportTask(MemberExportTaskRow row) {
        String exportType = normalizeStoredExportType(row.exportType());
        String exportFormat = defaultText(row.exportFormat(), "xlsx");
        String taskName = defaultText(row.taskName(), exportObjectTitle(exportType) + "导出-" + row.taskId());
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", row.taskId());
        view.put("exportId", row.taskId());
        view.put("exportTaskNo", row.taskId());
        view.put("taskName", taskName);
        view.put("exportType", exportType);
        view.put("exportObject", toApiExportObject(exportType));
        view.put("exportFormat", exportFormat);
        view.put("status", row.status());
        view.put("taskStatus", row.status());
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.status()));
        AdminDisplayLabels.addDisplayFields(view, "exportType", "taskStatus");
        view.put("fileName", taskName + "." + exportFormat);
        view.put("timeRangeStartAt", formatTime(row.timeRangeStartAt()));
        view.put("timeRangeEndAt", formatTime(row.timeRangeEndAt()));
        view.put("operatorName", row.operatorName());
        view.put("downloadUrl", row.downloadUrl());
        view.put("filePath", row.filePath());
        view.put("fileSizeBytes", row.fileSizeBytes());
        view.put("fileSize", row.fileSizeBytes());
        view.put("failureReason", row.failureReason());
        view.put("failedReason", row.failureReason());
        view.put("filters", readMap(row.filtersSnapshot()));
        view.put("filterSummary", filterSummary(row.filtersSnapshot()));
        view.put("columns", readList(row.columnsSnapshot(), OBJECT_LIST_TYPE, List.of()));
        view.put("totalCount", row.totalCount());
        long processedCount = exportProcessedCount(row.status(), row.processedCount(), row.totalCount());
        int progress = exportProgress(row.status(), processedCount, row.totalCount());
        view.put("processedCount", processedCount);
        view.put("progress", progress);
        view.put("progressPercent", progress);
        view.put("startedAt", formatTime(row.startedAt()));
        view.put("finishedAt", formatTime(row.finishedAt()));
        view.put("expiresAt", formatTime(row.expiresAt()));
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return view;
    }

    private ChangeRecordView toChangeRecordView(MemberChangeRecordRow row) {
        Map<String, Object> payload = readMap(row.payload());
        return new ChangeRecordView(
                row.changeNo(),
                row.memberNo(),
                defaultText(row.memberName(), "微信用户"),
                toChangeType(row.operationType()),
                changeValue(payload, "beforeValue", "before"),
                changeValue(payload, "afterValue", "after"),
                row.reason(),
                row.operatorName(),
                formatTime(row.changedAt()),
                row.remark()
        );
    }

    private BlacklistView toBlacklistView(MemberBlacklistRow row) {
        return new BlacklistView(
                row.memberNo(),
                defaultText(row.memberName(), "微信用户"),
                row.phone(),
                readList(row.riskFlags(), STRING_LIST_TYPE, List.of()),
                row.reason(),
                row.operatorName(),
                formatTime(row.joinedAt()),
                defaultText(row.status(), "active"),
                formatTime(row.removedAt()),
                row.removeReason()
        );
    }

    private Map<String, Object> toImportTask(MemberImportTaskRow row) {
        Map<String, Object> submitPayload = readMap(row.submitPayload());
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", row.taskId());
        view.put("importTaskNo", row.taskId());
        view.put("importType", defaultText(text(submitPayload.get("importType")), "profile"));
        view.put("fileName", row.fileName());
        view.put("fileUrl", row.fileUrl());
        view.put("status", row.status());
        view.put("taskStatus", row.status());
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.status()));
        AdminDisplayLabels.addDisplayFields(view, "importType", "taskStatus");
        view.put("totalCount", row.totalCount());
        view.put("successCount", row.successCount());
        view.put("failCount", row.failCount());
        view.put("failedReason", null);
        view.put("errorFileUrl", row.errorFileUrl());
        view.put("errorRows", readList(row.errorRowsSnapshot(), OBJECT_LIST_TYPE, List.of()));
        view.put("columns", readList(row.columnsSnapshot(), OBJECT_LIST_TYPE, List.of()));
        view.put("submitPayload", submitPayload);
        view.put("operatorName", row.operatorName());
        view.put("submittedAt", formatTime(row.submittedAt()));
        view.put("finishedAt", formatTime(row.finishedAt()));
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return view;
    }

    private Map<String, Object> toAssetAdjustmentTask(MemberImportTaskRow row) {
        Map<String, Object> submitPayload = readMap(row.submitPayload());
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", row.taskId());
        view.put("adjustmentTaskNo", row.taskId());
        view.put("adjustmentType", defaultText(text(submitPayload.get("adjustmentType")), "storedValue"));
        view.put("fileName", row.fileName());
        view.put("fileUrl", row.fileUrl());
        view.put("status", row.status());
        view.put("taskStatus", row.status());
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.status()));
        AdminDisplayLabels.addDisplayFields(view, "adjustmentType", "taskStatus");
        view.put("memberSchemeId", text(submitPayload.get("memberSchemeId")));
        view.put("memberSchemeName", text(submitPayload.get("memberSchemeName")));
        view.put("rechargeStoreId", text(submitPayload.get("rechargeStoreId")));
        view.put("rechargeStoreName", text(submitPayload.get("rechargeStoreName")));
        view.put("enableMarketingRule", boolValue(submitPayload.get("enableMarketingRule"), false));
        view.put("allowRegister", boolValue(submitPayload.get("allowRegister"), false));
        view.put("registerLevelCode", text(submitPayload.get("registerLevelCode")));
        view.put("registerLevelName", text(submitPayload.get("registerLevelName")));
        view.put("registerStoreId", text(submitPayload.get("registerStoreId")));
        view.put("registerStoreName", text(submitPayload.get("registerStoreName")));
        view.put("reason", text(submitPayload.get("reason")));
        view.put("remark", text(submitPayload.get("remark")));
        view.put("totalCount", row.totalCount());
        view.put("successCount", row.successCount());
        view.put("failCount", row.failCount());
        view.put("totalAmountCent", defaultLong(optionalLong(submitPayload.get("totalAmountCent")), 0));
        view.put("operatorName", row.operatorName());
        view.put("failedReason", null);
        view.put("errorFileUrl", row.errorFileUrl());
        view.put("errorRows", readList(row.errorRowsSnapshot(), OBJECT_LIST_TYPE, List.of()));
        view.put("columns", readList(row.columnsSnapshot(), OBJECT_LIST_TYPE, List.of()));
        view.put("submitPayload", submitPayload);
        view.put("submittedAt", formatTime(row.submittedAt()));
        view.put("finishedAt", formatTime(row.finishedAt()));
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return view;
    }

    private Map<String, Object> toMemberScheme(MemberSchemeRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("schemeId", row.schemeId());
        view.put("schemeName", row.schemeName());
        view.put("schemeStatus", row.schemeStatus());
        AdminDisplayLabels.addDisplayFields(view, "schemeStatus");
        view.put("effectiveAt", formatTime(row.effectiveAt()));
        view.put("expiredAt", formatTime(row.expiredAt()));
        view.put("growthPolicy", readMap(row.growthPolicy()));
        view.put("pointsPolicy", readMap(row.pointsPolicy()));
        view.put("downgradePolicy", row.downgradePolicy());
        view.put("benefitGrantPolicy", row.benefitGrantPolicy());
        view.put("operatorName", row.operatorName());
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        return view;
    }

    private ProfileOperationRequest blacklistOperation(String operationType, String reason, String remark, String operatorName) {
        return new ProfileOperationRequest(
                operationType,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                reason,
                remark,
                operatorName
        );
    }

    private MemberProfileRow resolveProfile(String memberNo) {
        MemberProfileRow row = memberAdminMapper.findProfileRowByMemberNo(
                requireText(memberNo, "memberNo"),
                null,
                null
        );
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在");
        }
        return row;
    }

    private MemberProfileRow resolveProfileByCardNo(String cardNo) {
        String normalizedCardNo = requireText(cardNo, "cardNo");
        MemberProfileRow row = memberAdminMapper.findProfileRowForLookup(
                null,
                null,
                null,
                null,
                normalizedCardNo,
                null,
                null
        );
        if (row == null) {
            row = memberAdminMapper.findProfileRowByMemberNo(normalizedCardNo, null, null);
        }
        if (row == null) {
            throw new BizException("ADMIN_MEMBER_CARD_NOT_FOUND", "会员卡不存在");
        }
        return row;
    }

    private MemberImportTaskRow resolveAssetAdjustmentTask(String taskId) {
        MemberImportTaskRow row = memberAdminMapper.findImportTaskByIdentity(requireText(taskId, "taskId"));
        if (row == null || !isAssetAdjustmentTask(row)) {
            throw new BizException("ADMIN_MEMBER_ASSET_ADJUSTMENT_NOT_FOUND", "会员资产调整任务不存在");
        }
        return row;
    }

    private boolean isAssetAdjustmentTask(MemberImportTaskRow row) {
        if (row == null) {
            return false;
        }
        Map<String, Object> payload = readMap(row.submitPayload());
        return row.taskId().startsWith("MATA-") || "assetAdjustment".equals(text(payload.get("importType")));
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

    private Map<String, Object> readMap(String value) {
        if (!StringUtils.hasText(value)) {
            return Map.of();
        }
        try {
            Map<String, Object> map = objectMapper.readValue(value, OBJECT_MAP_TYPE);
            return map == null ? Map.of() : map;
        } catch (Exception exception) {
            log.warn("解析会员导出任务 JSON 字段失败 message={}", exception.getMessage());
            return Map.of();
        }
    }

    private List<String> readStringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(this::text)
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .toList();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            return readList(text, STRING_LIST_TYPE, List.of());
        }
        return List.of();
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

    private String normalizeExportFormat(String value) {
        String normalized = StringUtils.hasText(value) ? value.trim().toLowerCase(Locale.ROOT) : null;
        if (normalized == null) {
            throw new BizException("ADMIN_MEMBER_EXPORT_FORMAT_REQUIRED", "导出格式不能为空");
        }
        if (!EXPORT_FORMATS.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_EXPORT_FORMAT_INVALID", "导出格式不合法");
        }
        return normalized;
    }

    private String normalizeOptionalExportTaskStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!EXPORT_TASK_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TASK_STATUS_INVALID", "导出任务状态不合法");
        }
        return normalized;
    }

    private long exportProcessedCount(String status, long processedCount, long totalCount) {
        if ("finished".equals(defaultText(status, "queued"))) {
            return Math.max(totalCount, processedCount);
        }
        return Math.max(0L, Math.min(processedCount, Math.max(totalCount, processedCount)));
    }

    private int exportProgress(String status, long processedCount, long totalCount) {
        return switch (defaultText(status, "queued")) {
            case "finished" -> 100;
            case "processing" -> processingProgress(processedCount, totalCount);
            case "failed" -> 0;
            default -> 0;
        };
    }

    private int processingProgress(long processedCount, long totalCount) {
        if (totalCount <= 0) {
            return processedCount > 0 ? 99 : 1;
        }
        long clampedProcessed = Math.max(0L, Math.min(processedCount, totalCount));
        if (clampedProcessed >= totalCount) {
            return 99;
        }
        return Math.max(1, (int) Math.floor((double) clampedProcessed * 100 / totalCount));
    }

    private String normalizeOptionalImportTaskStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!IMPORT_TASK_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_IMPORT_TASK_STATUS_INVALID", "导入任务状态不合法");
        }
        return normalized;
    }

    private String normalizeExportObject(String value) {
        String normalized = StringUtils.hasText(value) ? value.trim() : "profile";
        if (!EXPORT_OBJECTS.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_EXPORT_OBJECT_INVALID", "exportObject 不合法");
        }
        return normalized;
    }

    private String normalizeStoredExportType(String value) {
        return EXPORT_OBJECTS.contains(value) ? value : "profile";
    }

    private String normalizeOptionalExportObject(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeExportObject(value);
    }

    private String toApiExportObject(String value) {
        return "profiles".equals(value) ? "profile" : value;
    }

    private String exportObjectTitle(String value) {
        return switch (toApiExportObject(value)) {
            case "address" -> "会员地址";
            case "code" -> "会员码";
            case "change" -> "会员变更记录";
            case "blacklist" -> "会员黑名单";
            case "asset" -> "会员资产";
            default -> "会员档案";
        };
    }

    private String normalizeImportType(String value) {
        String normalized = defaultText(value, "profile");
        if (!Set.of("profile", "tag", "legacyBind").contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_IMPORT_TYPE_INVALID", "importType 不合法");
        }
        return normalized;
    }

    private String normalizeMemberCardOperation(String value) {
        String normalized = requireText(value, "operationType")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace("_", "")
                .replace("-", "");
        return switch (normalized) {
            case "adjustasset", "assetadjust", "adjustbalance", "asset" -> "adjustAsset";
            case "balanceclear", "clearbalance", "clear" -> "balanceClear";
            case "freeze", "freezeasset", "frozen" -> "freeze";
            case "unfreeze", "unfreezeasset", "thaw" -> "unfreeze";
            case "loss", "lost", "reportloss", "lossreport" -> "loss";
            case "unloss", "cancelLoss", "cancelloss", "restoreloss" -> "unloss";
            case "void", "voided", "cancel", "disable", "disabled" -> "void";
            case "changebindingstore", "changestore", "bindstore" -> "changeBindingStore";
            default -> throw new BizException("ADMIN_MEMBER_CARD_OPERATION_INVALID", "会员卡运营动作不支持：" + value);
        };
    }

    private String operationLogType(String operationType) {
        return switch (operationType) {
            case "freeze" -> "freezeAsset";
            case "unfreeze" -> "unfreezeAsset";
            case "loss" -> "lossCard";
            case "unloss" -> "unlossCard";
            case "void" -> "voidCard";
            default -> operationType;
        };
    }

    private String normalizeOptionalChangeType(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!CHANGE_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_CHANGE_TYPE_INVALID", "changeType 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalBlacklistStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!Set.of("active", "removed").contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_BLACKLIST_STATUS_INVALID", "status 不合法");
        }
        return normalized;
    }

    private String toChangeType(String operationType) {
        if (!StringUtils.hasText(operationType)) {
            return "status";
        }
        return switch (operationType.trim()) {
            case "changePhone" -> "phone";
            case "adjustLevel" -> "level";
            case "adjustAsset" -> "asset";
            case "freezeAsset" -> "freeze";
            case "blacklist", "removeBlacklist" -> "blacklist";
            case "disableMember" -> "status";
            default -> "status";
        };
    }

    private String filterSummary(String filtersSnapshot) {
        Map<String, Object> filters = readMap(filtersSnapshot);
        return filters.isEmpty() ? "全部会员" : filters.toString();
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

    private String normalizeOptionalMemberType(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!Set.of("visitor", "member", "paidMember").contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_TYPE_INVALID", "memberType 不合法");
        }
        return normalized;
    }

    private String normalizeMemberType(String value) {
        return defaultText(normalizeOptionalMemberType(value), "member");
    }

    private String normalizePhoneCountryCode(String value) {
        String normalized = defaultText(value, "86").replace("+", "").trim();
        if (!normalized.matches("\\d{1,4}")) {
            throw new BizException("ADMIN_MEMBER_PHONE_COUNTRY_CODE_INVALID", "phoneCountryCode 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalStoreType(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        if (!Set.of("memberJoin", "mallPickup", "mallWarehouse").contains(normalized)) {
            throw new BizException("ADMIN_MEMBER_STORE_TYPE_INVALID", "storeType 不合法");
        }
        return normalized;
    }

    private List<String> storeSceneTags(StoreOptionRow row) {
        String storeType = row.storeType();
        if ("mallPickup".equals(storeType)) {
            return List.of("adjust", "writeOff", "openCard", "all");
        }
        if ("mallWarehouse".equals(storeType)) {
            return List.of("adjust", "all");
        }
        return List.of("join", "openCard", "adjust", "writeOff", "all");
    }

    private boolean matchesStoreScene(StoreOption store, String scene) {
        String normalizedScene = trimToNull(scene);
        if (normalizedScene == null || "all".equalsIgnoreCase(normalizedScene)) {
            return true;
        }
        return store.sceneTags() != null && store.sceneTags().contains(normalizedScene);
    }

    private boolean matchesStoreStatus(StoreOption store, String status) {
        String normalizedStatus = trimToNull(status);
        if (normalizedStatus == null || "all".equalsIgnoreCase(normalizedStatus)) {
            return true;
        }
        return normalizedStatus.equals(store.status());
    }

    private String normalizeOptionalRiskFlag(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return value.trim();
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

    private TimeWindow timeWindow(String startAt, String endAt) {
        OffsetDateTime start = parseApiTime(startAt);
        OffsetDateTime end = parseApiTime(endAt);
        if (start != null && end != null && !start.isBefore(end)) {
            throw new BizException("ADMIN_MEMBER_EXPORT_TIME_RANGE_INVALID", "导出任务结束时间必须晚于开始时间");
        }
        return new TimeWindow(start, end);
    }

    private TimeWindow memberQueryTimeWindow(String startAt, String endAt) {
        OffsetDateTime start = parseApiTime(startAt);
        OffsetDateTime end = parseApiTime(endAt);
        if (start != null && end != null && !start.isBefore(end)) {
            throw new BizException("ADMIN_MEMBER_QUERY_TIME_RANGE_INVALID", "会员筛选结束时间必须晚于开始时间");
        }
        return new TimeWindow(start, end);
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

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String exactPhoneKeyword(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        String compact = normalized.replaceAll("[\\s-]", "");
        return PHONE_KEYWORD_PATTERN.matcher(compact).matches() ? compact : null;
    }

    private String exactMemberNoKeyword(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        return MEMBER_NO_KEYWORD_PATTERN.matcher(normalized).matches() ? normalized : null;
    }

    private String maskSensitiveId(String value) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            return null;
        }
        if (normalized.length() <= 8) {
            return normalized.charAt(0) + "****" + normalized.charAt(normalized.length() - 1);
        }
        return normalized.substring(0, 4) + "****" + normalized.substring(normalized.length() - 4);
    }

    private String resolveSourceChannel(MemberProfileRow row) {
        String sourceChannel = trimToNull(row.sourceChannel());
        if (sourceChannel != null) {
            return sourceChannel;
        }
        if ("WECHAT".equalsIgnoreCase(defaultText(row.platform(), "")) && trimToNull(row.externalUserId()) != null) {
            return "miniProgram";
        }
        return sourceChannel;
    }

    private String memberLevelIconUrl(MemberProfileRow row) {
        String iconUrl = trimToNull(row.iconUrl());
        if (iconUrl != null && !iconUrl.toLowerCase(Locale.ROOT).contains("member-benefit-")) {
            return iconUrl;
        }
        String levelCode = defaultText(row.levelCode(), "L1")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "");
        if (!StringUtils.hasText(levelCode)) {
            levelCode = "L1";
        }
        String badgeColor = normalizeHexColor(row.badgeColor());
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"96\" height=\"96\" viewBox=\"0 0 96 96\">"
                + "<rect width=\"96\" height=\"96\" rx=\"18\" fill=\"" + badgeColor + "\"/>"
                + "<circle cx=\"72\" cy=\"24\" r=\"14\" fill=\"#ffffff\" fill-opacity=\"0.28\"/>"
                + "<path d=\"M24 68h48\" stroke=\"#ffffff\" stroke-width=\"8\" stroke-linecap=\"round\" opacity=\"0.45\"/>"
                + "<text x=\"48\" y=\"55\" text-anchor=\"middle\" font-family=\"Arial, sans-serif\" font-size=\"30\" font-weight=\"700\" fill=\"#ffffff\">"
                + levelCode
                + "</text></svg>";
        return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
    }

    private String normalizeHexColor(String value) {
        String color = trimToNull(value);
        if (color != null && color.matches("#[0-9a-fA-F]{6}")) {
            return color;
        }
        return "#F06A9D";
    }

    private OffsetDateTime firstTime(OffsetDateTime... values) {
        if (values == null) {
            return null;
        }
        for (OffsetDateTime value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String benefitClaimModeDisplay(String value) {
        return switch (defaultText(value, "").replace("_", "").replace("-", "").toLowerCase(Locale.ROOT)) {
            case "autoissue" -> "自动发放";
            case "manualclaim" -> "手动领取";
            case "manual", "manualissue" -> "人工发放";
            case "writeoffgrant" -> "核销后发放";
            default -> defaultText(value, "-");
        };
    }

    private String growthSourceTypeDisplay(String value) {
        return switch (defaultText(value, "").replace("_", "").replace("-", "").toLowerCase(Locale.ROOT)) {
            case "consumption" -> "消费";
            case "activity" -> "活跃行为";
            case "task" -> "会员任务";
            case "game" -> "会员游戏";
            default -> defaultText(value, "-");
        };
    }

    private String growthSettlementBaseDisplay(String value) {
        return switch (defaultText(value, "").replace("_", "").replace("-", "").toLowerCase(Locale.ROOT)) {
            case "paidamount" -> "按实付金额";
            case "orderamount" -> "按订单金额";
            case "storedamount" -> "按储值金额";
            case "visitcount" -> "按入园次数";
            case "manualvalue" -> "按人工录入值";
            case "eventcount" -> "按事件次数";
            default -> defaultText(value, "-");
        };
    }

    private String growthExpireModeDisplay(String value) {
        return switch (defaultText(value, "").replace("_", "").replace("-", "").toLowerCase(Locale.ROOT)) {
            case "never" -> "永久有效";
            case "afterdays" -> "固定天数后过期";
            case "calendaryear" -> "自然年清零";
            case "fixeddate" -> "指定日期过期";
            default -> defaultText(value, "-");
        };
    }

    private String growthDowngradePolicyDisplay(String value) {
        return switch (defaultText(value, "").replace("_", "").replace("-", "").toLowerCase(Locale.ROOT)) {
            case "retain" -> "保级";
            case "annualretain", "yearlyretain" -> "年度保级";
            case "annualdowngrade", "yearlydowngrade" -> "按年度保级，宽限期后降级";
            case "downgradeaftergrace" -> "宽限期后降级";
            case "none" -> "不降级";
            default -> defaultText(value, "-");
        };
    }

    private String growthEffectiveAfterDisplay(String value) {
        return switch (defaultText(value, "").replace("_", "").replace("-", "").toLowerCase(Locale.ROOT)) {
            case "paid", "payment" -> "支付成功后";
            case "completed", "finished" -> "订单完成后";
            case "writeoff", "verified" -> "核销后";
            case "manual" -> "人工确认后";
            default -> defaultText(value, "-");
        };
    }

    private String formatMultiplier(Double value) {
        double normalized = value == null ? 1D : value;
        if (normalized == Math.rint(normalized)) {
            return String.valueOf((long) normalized);
        }
        return String.format(Locale.ROOT, "%.2f", normalized).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private String channelName(String platform) {
        String normalized = defaultText(platform, "WECHAT").toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "WECHAT" -> "微信";
            case "ALIPAY" -> "支付宝";
            default -> normalized;
        };
    }

    private boolean normalizedEquals(String left, String right) {
        String normalizedLeft = trimToNull(left);
        String normalizedRight = trimToNull(right);
        return normalizedLeft != null && normalizedLeft.equals(normalizedRight);
    }

    private String nextMemberNo() {
        return BusinessNoGenerator.nextMemberNo("ADMIN");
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

    private Long optionalLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException exception) {
            throw new BizException("ADMIN_MEMBER_NUMBER_INVALID", "数字参数不合法：" + text);
        }
    }

    private boolean boolValue(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return defaultValue;
        }
        return Set.of("true", "1", "yes", "y", "on").contains(text.toLowerCase(Locale.ROOT));
    }

    private Boolean optionalBool(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty() || "all".equalsIgnoreCase(text)) {
            return null;
        }
        return Set.of("true", "1", "yes", "y", "on").contains(text.toLowerCase(Locale.ROOT));
    }

    private ExportFile buildExportFile(
            String taskId,
            String taskName,
            String exportObject,
            String exportFormat,
            Map<String, Object> filters,
            TimeWindow timeWindow,
            String operator
    ) {
        AtomicLong rowCount = new AtomicLong();
        ExportProgressReporter progressReporter = processedCount -> memberAdminMapper.updateProfileExportTaskProgress(
                taskId,
                processedCount,
                operator,
                OffsetDateTime.now(DEFAULT_ZONE)
        );
        StoredExport storedExport = exportFileStorage.writeStreaming("member-exports", exportFilePrefix(taskName, taskId), exportFormat, outputStream -> {
            long writtenRows = "xlsx".equals(exportFormat)
                    ? writeXlsx(taskName, exportObject, filters, timeWindow, outputStream, progressReporter)
                    : writeCsv(exportObject, filters, timeWindow, outputStream, progressReporter);
            rowCount.set(writtenRows);
        });
        return new ExportFile(Path.of(storedExport.filePath()), storedExport.downloadUrl(), storedExport.fileSizeBytes(), rowCount.get());
    }

    private String exportFilePrefix(String taskName, String taskId) {
        return defaultText(taskName, exportObjectTitle("profile") + "导出") + "-" + taskId;
    }

    private long estimateExportRowCount(String exportObject, Map<String, Object> filters, TimeWindow timeWindow) {
        if (!Set.of("profile", "profiles", "asset").contains(toApiExportObject(exportObject))) {
            return 0L;
        }
        String keyword = trimToNull(text(filters.get("keyword")));
        String phoneKeyword = exactPhoneKeyword(keyword);
        String memberNoKeyword = exactMemberNoKeyword(keyword);
        String fuzzyKeyword = phoneKeyword != null || memberNoKeyword != null ? null : keyword;
        TimeWindow registeredWindow = memberQueryTimeWindow(text(filters.get("registeredStartAt")), text(filters.get("registeredEndAt")));
        TimeWindow lastPaidWindow = memberQueryTimeWindow(text(filters.get("lastPaidStartAt")), text(filters.get("lastPaidEndAt")));
        TimeWindow purchaseWindow = memberQueryTimeWindow(text(filters.get("purchaseStartAt")), text(filters.get("purchaseEndAt")));
        return memberAdminMapper.countProfiles(
                fuzzyKeyword,
                memberNoKeyword,
                phoneKeyword,
                trimToNull(text(filters.get("levelCode"))),
                normalizeOptionalMemberType(text(filters.get("memberType"))),
                trimToNull(text(filters.get("memberSchemeId"))),
                trimToNull(text(filters.get("sourceChannel"))),
                optionalBool(filters.get("legacyBound")),
                normalizeOptionalRiskFlag(text(filters.get("riskFlag"))),
                normalizeOptionalMemberStatus(text(filters.get("status"))),
                registeredWindow.startAt(),
                registeredWindow.endAt(),
                lastPaidWindow.startAt(),
                lastPaidWindow.endAt(),
                trimToNull(text(filters.get("joinStoreId"))),
                optionalBool(filters.get("hasPhone")),
                optionalBool(filters.get("hasPurchasedTicket")),
                optionalBool(filters.get("hasPurchasedFastPass")),
                optionalBool(filters.get("hasPurchasedAnnualCard")),
                purchaseWindow.startAt(),
                purchaseWindow.endAt()
        );
    }

    private long writeCsv(
            String exportObject,
            Map<String, Object> filters,
            TimeWindow timeWindow,
            OutputStream outputStream,
            ExportProgressReporter progressReporter
    ) throws IOException {
        CsvExportRowWriter writer = new CsvExportRowWriter(outputStream);
        streamExportRows(exportObject, filters, timeWindow, writer::writeRow, progressReporter);
        return writer.finish();
    }

    private long writeXlsx(
            String taskName,
            String exportObject,
            Map<String, Object> filters,
            TimeWindow timeWindow,
            OutputStream outputStream,
            ExportProgressReporter progressReporter
    ) throws IOException {
        SXSSFWorkbook workbook = new SXSSFWorkbook(500);
        workbook.setCompressTempFiles(true);
        try {
            XlsxExportRowWriter writer = new XlsxExportRowWriter(workbook, taskName);
            streamExportRows(exportObject, filters, timeWindow, writer::writeRow, progressReporter);
            long rowCount = writer.finish();
            workbook.write(outputStream);
            return rowCount;
        } finally {
            try {
                workbook.close();
            } finally {
                workbook.dispose();
            }
        }
    }

    private void streamExportRows(
            String exportObject,
            Map<String, Object> filters,
            TimeWindow timeWindow,
            ExportRowConsumer consumer,
            ExportProgressReporter progressReporter
    ) throws IOException {
        String keyword = trimToNull(text(filters.get("keyword")));
        switch (toApiExportObject(exportObject)) {
            case "address" -> streamAddressExportRows(keyword, consumer, progressReporter);
            case "code" -> streamCodeExportRows(keyword, consumer, progressReporter);
            case "change" -> streamChangeExportRows(keyword, timeWindow, consumer, progressReporter);
            case "blacklist" -> streamBlacklistExportRows(keyword, consumer, progressReporter);
            case "asset" -> streamProfileExportRows(filters, true, consumer, progressReporter);
            default -> streamProfileExportRows(filters, false, consumer, progressReporter);
        }
    }

    private void streamAddressExportRows(
            String keyword,
            ExportRowConsumer consumer,
            ExportProgressReporter progressReporter
    ) throws IOException {
        long processedCount = 0L;
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            List<MemberAddressRow> rows = memberAdminMapper.findAddressRows(keyword, EXPORT_BATCH_SIZE, offset);
            if (rows.isEmpty()) {
                return;
            }
            for (MemberAddressRow row : rows) {
                consumer.accept(toAddressExportRow(row));
            }
            processedCount += rows.size();
            progressReporter.update(processedCount);
        }
    }

    private void streamCodeExportRows(
            String keyword,
            ExportRowConsumer consumer,
            ExportProgressReporter progressReporter
    ) throws IOException {
        long processedCount = 0L;
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            List<MemberCodeRow> rows = memberAdminMapper.findCodeRows(keyword, EXPORT_BATCH_SIZE, offset);
            if (rows.isEmpty()) {
                return;
            }
            for (MemberCodeRow row : rows) {
                consumer.accept(toCodeExportRow(row));
            }
            processedCount += rows.size();
            progressReporter.update(processedCount);
        }
    }

    private void streamChangeExportRows(
            String keyword,
            TimeWindow timeWindow,
            ExportRowConsumer consumer,
            ExportProgressReporter progressReporter
    ) throws IOException {
        long processedCount = 0L;
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            List<MemberChangeRecordRow> rows = memberAdminMapper.findChangeRecordRows(
                    null,
                    keyword,
                    null,
                    timeWindow.startAt(),
                    timeWindow.endAt(),
                    EXPORT_BATCH_SIZE,
                    offset
            );
            if (rows.isEmpty()) {
                return;
            }
            for (MemberChangeRecordRow row : rows) {
                consumer.accept(toChangeExportRow(row));
            }
            processedCount += rows.size();
            progressReporter.update(processedCount);
        }
    }

    private void streamBlacklistExportRows(
            String keyword,
            ExportRowConsumer consumer,
            ExportProgressReporter progressReporter
    ) throws IOException {
        long processedCount = 0L;
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            List<MemberBlacklistRow> rows = memberAdminMapper.findBlacklistRows(keyword, EXPORT_BATCH_SIZE, offset);
            if (rows.isEmpty()) {
                return;
            }
            for (MemberBlacklistRow row : rows) {
                consumer.accept(toBlacklistExportRow(row));
            }
            processedCount += rows.size();
            progressReporter.update(processedCount);
        }
    }

    private void streamProfileExportRows(
            Map<String, Object> filters,
            boolean assetOnly,
            ExportRowConsumer consumer,
            ExportProgressReporter progressReporter
    ) throws IOException {
        String keyword = trimToNull(text(filters.get("keyword")));
        String phoneKeyword = exactPhoneKeyword(keyword);
        String memberNoKeyword = exactMemberNoKeyword(keyword);
        String fuzzyKeyword = phoneKeyword != null || memberNoKeyword != null ? null : keyword;
        TimeWindow registeredWindow = memberQueryTimeWindow(text(filters.get("registeredStartAt")), text(filters.get("registeredEndAt")));
        TimeWindow lastPaidWindow = memberQueryTimeWindow(text(filters.get("lastPaidStartAt")), text(filters.get("lastPaidEndAt")));
        TimeWindow purchaseWindow = memberQueryTimeWindow(text(filters.get("purchaseStartAt")), text(filters.get("purchaseEndAt")));
        long processedCount = 0L;
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            List<MemberProfileRow> rows = memberAdminMapper.findProfileRows(
                    fuzzyKeyword,
                    memberNoKeyword,
                    phoneKeyword,
                    trimToNull(text(filters.get("levelCode"))),
                    normalizeOptionalMemberType(text(filters.get("memberType"))),
                    trimToNull(text(filters.get("memberSchemeId"))),
                    trimToNull(text(filters.get("sourceChannel"))),
                    optionalBool(filters.get("legacyBound")),
                    normalizeOptionalRiskFlag(text(filters.get("riskFlag"))),
                    normalizeOptionalMemberStatus(text(filters.get("status"))),
                    registeredWindow.startAt(),
                    registeredWindow.endAt(),
                    lastPaidWindow.startAt(),
                    lastPaidWindow.endAt(),
                    trimToNull(text(filters.get("joinStoreId"))),
                    optionalBool(filters.get("hasPhone")),
                    optionalBool(filters.get("hasPurchasedTicket")),
                    optionalBool(filters.get("hasPurchasedFastPass")),
                    optionalBool(filters.get("hasPurchasedAnnualCard")),
                    purchaseWindow.startAt(),
                    purchaseWindow.endAt(),
                    EXPORT_BATCH_SIZE,
                    offset
            );
            if (rows.isEmpty()) {
                return;
            }
            for (MemberProfileRow row : rows) {
                consumer.accept(toProfileExportRow(row, assetOnly));
            }
            processedCount += rows.size();
            progressReporter.update(processedCount);
        }
    }

    private Map<String, Object> toAddressExportRow(MemberAddressRow row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("addressNo", row.addressNo());
        item.put("memberNo", row.memberNo());
        item.put("memberName", row.nickName());
        item.put("contactName", row.contactName());
        item.put("phone", row.phone());
        item.put("provinceName", row.provinceName());
        item.put("cityName", row.cityName());
        item.put("districtName", row.districtName());
        item.put("detailAddress", row.detailAddress());
        item.put("defaultAddress", yesNo(row.defaultAddress()));
        item.put("updatedAt", formatTime(row.updatedAt()));
        return item;
    }

    private Map<String, Object> toCodeExportRow(MemberCodeRow row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("memberNo", row.memberNo());
        item.put("memberName", row.nickName());
        item.put("legacyBound", yesNo(row.legacyBound()));
        item.put("legacyMemberNo", row.legacyMemberNo());
        item.put("writeOffCount", row.writeOffCount());
        item.put("lastWriteOffAt", formatTime(row.lastWriteOffAt()));
        return item;
    }

    private Map<String, Object> toChangeExportRow(MemberChangeRecordRow row) {
        ChangeRecordView view = toChangeRecordView(row);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("changeNo", view.changeNo());
        item.put("memberNo", view.memberNo());
        item.put("memberName", view.memberName());
        item.put("changeType", AdminDisplayLabels.changeType(view.changeType()));
        item.put("beforeValue", view.beforeValue());
        item.put("afterValue", view.afterValue());
        item.put("reason", view.reason());
        item.put("operatorName", view.operatorName());
        item.put("changedAt", view.changedAt());
        item.put("remark", view.remark());
        return item;
    }

    private Map<String, Object> toBlacklistExportRow(MemberBlacklistRow row) {
        BlacklistView view = toBlacklistView(row);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("memberNo", view.memberNo());
        item.put("memberName", view.memberName());
        item.put("phone", view.phone());
        item.put("riskTags", view.riskTags());
        item.put("reason", view.reason());
        item.put("operatorName", view.operatorName());
        item.put("joinedAt", view.joinedAt());
        item.put("status", memberBlacklistStatus(view.status()));
        return item;
    }

    private Map<String, Object> toProfileExportRow(MemberProfileRow row, boolean assetOnly) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("memberNo", row.memberNo());
        item.put("memberName", defaultText(row.nickName(), "微信用户"));
        item.put("phone", row.phone());
        item.put("levelCode", row.levelCode());
        item.put("levelName", row.levelName());
        item.put("memberSchemeName", row.memberSchemeName());
        item.put("primaryCardNo", row.primaryCardNo());
        item.put("pointsBalance", row.pointsBalance());
        item.put("growthValue", row.growthValue());
        item.put("cardCoinBalanceCent", row.cardCoinBalanceCent());
        item.put("activityBalanceCent", row.activityBalanceCent());
        item.put("principalBalanceCent", row.principalBalanceCent());
        item.put("giftBalanceCent", row.giftBalanceCent());
        item.put("frozenBalanceCent", row.frozenBalanceCent());
        item.put("cardBalanceCent", row.cardBalanceCent());
        if (!assetOnly) {
            item.put("memberType", AdminDisplayLabels.memberType(defaultText(row.memberType(), "member")));
            item.put("status", AdminDisplayLabels.memberProfileStatus(row.status()));
            item.put("blacklistFlag", yesNo(row.blacklistFlag()));
            item.put("legacyBound", yesNo(row.legacyBound()));
            item.put("legacyMemberNo", row.legacyMemberNo());
            item.put("joinStoreId", row.joinStoreId());
            item.put("joinStoreName", row.joinStoreName());
            item.put("registeredAt", formatTime(firstTime(row.registeredAt(), row.createdAt())));
            item.put("lastPaidAt", formatTime(row.lastPaidAt()));
            item.put("ticketPurchaseCount", row.ticketPurchaseCount());
            item.put("fastPassPurchaseCount", row.fastPassPurchaseCount());
            item.put("annualCardPurchaseCount", row.annualCardPurchaseCount());
            item.put("hasPurchasedTicket", yesNo(row.ticketPurchaseCount() > 0));
            item.put("hasPurchasedFastPass", yesNo(row.fastPassPurchaseCount() > 0));
            item.put("hasPurchasedAnnualCard", yesNo(row.annualCardPurchaseCount() > 0));
        }
        item.put("updatedAt", formatTime(row.updatedAt()));
        return item;
    }

    private String yesNo(boolean value) {
        return value ? "是" : "否";
    }

    private String memberBlacklistStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return "";
        }
        return switch (status.trim().toLowerCase(Locale.ROOT)) {
            case "active" -> "生效中";
            case "removed" -> "已移出";
            default -> AdminDisplayLabels.taskStatus(status);
        };
    }

    @FunctionalInterface
    private interface ExportRowConsumer {

        void accept(Map<String, Object> row) throws IOException;
    }

    @FunctionalInterface
    private interface ExportProgressReporter {

        void update(long processedCount);
    }

    private final class CsvExportRowWriter {

        private final BufferedWriter writer;

        private List<String> headers;

        private long rowCount;

        private CsvExportRowWriter(OutputStream outputStream) {
            this.writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        }

        private void writeRow(Map<String, Object> row) throws IOException {
            ensureHeaders(row);
            writeLine(headers.stream()
                    .map(header -> escapeCsv(exportValue(row.get(header))))
                    .toList());
            rowCount++;
        }

        private long finish() throws IOException {
            if (headers == null) {
                writeHeader(List.of("empty"));
            }
            writer.flush();
            return rowCount;
        }

        private void ensureHeaders(Map<String, Object> row) throws IOException {
            if (headers == null) {
                writeHeader(new ArrayList<>(row.keySet()));
            }
        }

        private void writeHeader(List<String> exportHeaders) throws IOException {
            headers = exportHeaders;
            writer.append('\uFEFF');
            writeLine(headers.stream().map(header -> escapeCsv(memberExportHeaderLabel(header))).toList());
        }

        private void writeLine(List<String> values) throws IOException {
            writer.append(String.join(",", values)).append('\n');
        }
    }

    private final class XlsxExportRowWriter {

        private final SXSSFWorkbook workbook;

        private final String taskName;

        private List<String> headers;

        private Sheet sheet;

        private int sheetIndex;

        private int rowIndex;

        private long rowCount;

        private XlsxExportRowWriter(SXSSFWorkbook workbook, String taskName) {
            this.workbook = workbook;
            this.taskName = taskName;
        }

        private void writeRow(Map<String, Object> row) {
            ensureHeaders(row);
            if (rowIndex > XLSX_DATA_ROWS_PER_SHEET) {
                createNextSheet();
            }
            Row sheetRow = sheet.createRow(rowIndex++);
            for (int columnIndex = 0; columnIndex < headers.size(); columnIndex++) {
                sheetRow.createCell(columnIndex).setCellValue(exportValue(row.get(headers.get(columnIndex))));
            }
            rowCount++;
        }

        private long finish() {
            if (headers == null) {
                headers = List.of("empty");
                createNextSheet();
            }
            return rowCount;
        }

        private void ensureHeaders(Map<String, Object> row) {
            if (headers == null) {
                headers = new ArrayList<>(row.keySet());
                createNextSheet();
            }
        }

        private void createNextSheet() {
            sheet = workbook.createSheet(sheetName(taskName, ++sheetIndex));
            rowIndex = 0;
            Row headerRow = sheet.createRow(rowIndex++);
            for (int columnIndex = 0; columnIndex < headers.size(); columnIndex++) {
                headerRow.createCell(columnIndex).setCellValue(memberExportHeaderLabel(headers.get(columnIndex)));
            }
        }
    }

    private String memberExportHeaderLabel(String header) {
        return MEMBER_EXPORT_HEADER_LABELS.getOrDefault(header, header);
    }

    private String exportValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Boolean bool) {
            return bool ? "是" : "否";
        }
        if (value instanceof List<?> || value instanceof Map<?, ?>) {
            return writeJson(value, value instanceof List<?> ? List.of() : Map.of());
        }
        return String.valueOf(value);
    }

    private String escapeCsv(String value) {
        String normalized = value == null ? "" : value;
        if (normalized.contains(",") || normalized.contains("\"") || normalized.contains("\n") || normalized.contains("\r")) {
            return "\"" + normalized.replace("\"", "\"\"") + "\"";
        }
        return normalized;
    }

    private String sheetName(String taskName, int index) {
        String baseName = safeSheetName(taskName);
        if (index <= 1) {
            return baseName;
        }
        String suffix = "-" + index;
        int maxBaseLength = Math.max(1, 31 - suffix.length());
        return baseName.substring(0, Math.min(baseName.length(), maxBaseLength)) + suffix;
    }

    private String safeSheetName(String taskName) {
        String normalized = defaultText(taskName, "member-export").replaceAll("[\\\\/?*\\[\\]:]", "-");
        return normalized.length() > 31 ? normalized.substring(0, 31) : normalized;
    }

    private List<Map<String, Object>> parseMultipartRows(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return List.of();
        }
        String fileName = defaultText(file.getOriginalFilename(), "");
        try {
            byte[] bytes = file.getBytes();
            String lowerName = fileName.toLowerCase(Locale.ROOT);
            if (lowerName.endsWith(".xlsx") || lowerName.endsWith(".xls")) {
                return parseWorkbookRows(bytes);
            }
            return parseDelimitedRows(new String(bytes, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new BizException("ADMIN_MEMBER_IMPORT_FILE_READ_FAILED", "读取上传文件失败");
        }
    }

    private List<Map<String, Object>> parseWorkbookRows(byte[] bytes) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                return List.of();
            }
            DataFormatter formatter = new DataFormatter();
            Row header = sheet.getRow(sheet.getFirstRowNum());
            List<String> headers = workbookHeaders(header, formatter);
            List<Map<String, Object>> rows = new ArrayList<>();
            for (int i = sheet.getFirstRowNum() + 1; i <= sheet.getLastRowNum() && rows.size() < MAX_SYNC_ROWS; i++) {
                Row sourceRow = sheet.getRow(i);
                if (sourceRow == null) {
                    continue;
                }
                LinkedHashMap<String, Object> item = new LinkedHashMap<>();
                boolean hasValue = false;
                for (int columnIndex = 0; columnIndex < headers.size(); columnIndex++) {
                    Cell cell = sourceRow.getCell(columnIndex);
                    String value = cell == null ? null : trimToNull(formatter.formatCellValue(cell));
                    if (value != null) {
                        hasValue = true;
                    }
                    item.put(headers.get(columnIndex), value);
                }
                if (hasValue) {
                    rows.add(item);
                }
            }
            return rows;
        }
    }

    private List<String> workbookHeaders(Row header, DataFormatter formatter) {
        if (header == null) {
            return List.of();
        }
        List<String> headers = new ArrayList<>();
        for (int i = 0; i < header.getLastCellNum(); i++) {
            String headerName = trimToNull(formatter.formatCellValue(header.getCell(i)));
            headers.add(headerName == null ? "column" + (i + 1) : headerName);
        }
        return headers;
    }

    private List<Map<String, Object>> parseDelimitedRows(String content) {
        String normalized = content.replace("\r\n", "\n").replace('\r', '\n');
        List<String> lines = normalized.lines()
                .filter(StringUtils::hasText)
                .toList();
        if (lines.isEmpty()) {
            return List.of();
        }
        List<String> headers = parseCsvLine(lines.get(0));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 1; i < lines.size() && rows.size() < MAX_SYNC_ROWS; i++) {
            List<String> values = parseCsvLine(lines.get(i));
            LinkedHashMap<String, Object> item = new LinkedHashMap<>();
            boolean hasValue = false;
            for (int columnIndex = 0; columnIndex < headers.size(); columnIndex++) {
                String value = columnIndex < values.size() ? trimToNull(values.get(columnIndex)) : null;
                if (value != null) {
                    hasValue = true;
                }
                String header = defaultText(headers.get(columnIndex), "column" + (columnIndex + 1));
                item.put(header, value);
            }
            if (hasValue) {
                rows.add(item);
            }
        }
        return rows;
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (ch == ',' && !quoted) {
                values.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        values.add(current.toString());
        return values;
    }

    private List<Map<String, Object>> extractRows(Map<String, Object> payload) {
        for (String key : List.of("rows", "items", "members", "memberRows", "data")) {
            List<Map<String, Object>> rows = asMapRows(payload.get(key));
            if (!rows.isEmpty()) {
                return rows;
            }
        }
        List<String> memberNos = readStringList(payload.get("memberNos"));
        if (!memberNos.isEmpty()) {
            return memberNos.stream()
                    .map(memberNo -> {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("memberNo", memberNo);
                        return row;
                    })
                    .toList();
        }
        return List.of();
    }

    private List<Map<String, Object>> asMapRows(Object value) {
        if (value instanceof List<?> list) {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> raw) {
                    LinkedHashMap<String, Object> row = new LinkedHashMap<>();
                    raw.forEach((key, rowValue) -> row.put(String.valueOf(key), rowValue));
                    rows.add(row);
                } else if (item != null) {
                    LinkedHashMap<String, Object> row = new LinkedHashMap<>();
                    row.put("memberNo", String.valueOf(item));
                    rows.add(row);
                }
            }
            return rows;
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                List<Map<String, Object>> rows = objectMapper.readValue(text, OBJECT_MAP_LIST_TYPE);
                return rows == null ? List.of() : rows;
            } catch (Exception ignored) {
                return List.of();
            }
        }
        return List.of();
    }

    private ImportExecutionResult executeProfileImport(Map<String, Object> payload, String operator) {
        List<Map<String, Object>> rows = extractRows(payload);
        if (rows.isEmpty()) {
            return new ImportExecutionResult(0, 0, 1, List.of(errorRow(0, "未读取到导入会员行", Map.of())));
        }
        List<Map<String, Object>> errors = new ArrayList<>();
        int success = 0;
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            try {
                String phone = requireText(rowText(row, "phone", "mobile", "手机号", "联系电话"), "phone");
                String phoneCountryCode = normalizePhoneCountryCode(firstText(rowText(row, "phoneCountryCode", "区号"), text(payload.get("phoneCountryCode"))));
                String memberNo = firstText(rowText(row, "memberNo", "会员编号", "会员号"), nextMemberNo());
                String cardNo = trimToNull(rowText(row, "cardNo", "primaryCardNo", "会员卡号", "卡号"));
                MemberProfileRow duplicated = memberAdminMapper.findProfileRowForLookup(
                        null,
                        memberNo,
                        phoneCountryCode,
                        phone,
                        cardNo,
                        null,
                        null
                );
                if (duplicated != null) {
                    errors.add(errorRow(i + 1, "会员已存在：" + duplicated.memberNo(), row));
                    continue;
                }
                String levelCode = defaultText(firstText(rowText(row, "levelCode", "等级编码"), text(payload.get("levelCode"))), "L1");
                MemberLevelRow level = resolveLevel(levelCode);
                OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
                memberAdminMapper.insertProfile(
                        memberNo,
                        "WECHAT",
                        "ADMIN_IMPORT",
                        "IMPORT:" + memberNo,
                        defaultText(rowText(row, "nickName", "memberName", "name", "会员姓名", "昵称"), "线下会员"),
                        phoneCountryCode,
                        phone,
                        normalizeMemberType(firstText(rowText(row, "memberType", "会员类型"), text(payload.get("memberType")))),
                        firstText(rowText(row, "memberSchemeId", "会员方案编码"), text(payload.get("memberSchemeId"))),
                        firstText(rowText(row, "memberSchemeName", "会员方案"), text(payload.get("memberSchemeName"))),
                        cardNo,
                        level.levelCode(),
                        defaultText(firstText(rowText(row, "sourceChannel", "来源渠道"), text(payload.get("sourceChannel"))), "import"),
                        firstText(rowText(row, "joinStoreId", "入会门店编码"), text(payload.get("joinStoreId"))),
                        firstText(rowText(row, "joinStoreName", "入会门店"), text(payload.get("joinStoreName"))),
                        firstText(rowText(row, "firstCardBrandName", "卡品牌"), rowText(row, "memberSchemeName", "会员方案"), level.levelName(), "会员卡"),
                        trimToNull(firstText(rowText(row, "remark", "备注"), text(payload.get("remark")))),
                        operator,
                        now
                );
                memberAdminMapper.insertMemberStatIfAbsent(memberNo, now);
                MemberProfileRow afterRow = resolveProfile(memberNo);
                memberAdminMapper.insertProfileOperationLog(
                        "MEMBER_IMPORT_" + UUID.randomUUID().toString().replace("-", ""),
                        memberNo,
                        "profileImport",
                        writeJson(profileOperationPayload(row, null, afterRow), "{}"),
                        trimToNull(text(payload.get("reason"))),
                        trimToNull(text(payload.get("remark"))),
                        operator,
                        now
                );
                success++;
            } catch (RuntimeException exception) {
                errors.add(errorRow(i + 1, exception.getMessage(), row));
            }
        }
        return new ImportExecutionResult(rows.size(), success, errors.size(), errors);
    }

    private ImportExecutionResult executeTagImport(Map<String, Object> payload, String operator) {
        List<Map<String, Object>> rows = extractRows(payload);
        if (rows.isEmpty()) {
            return new ImportExecutionResult(0, 0, 1, List.of(errorRow(0, "未读取到导入标签行", Map.of())));
        }
        List<Map<String, Object>> errors = new ArrayList<>();
        int success = 0;
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            try {
                MemberProfileRow profile = requireProfileFromRow(row);
                List<String> tags = rowTags(row);
                if (tags.isEmpty()) {
                    errors.add(errorRow(i + 1, "memberTags/tags 不能为空", row));
                    continue;
                }
                List<String> merged = new ArrayList<>(new LinkedHashSet<>(readList(profile.memberTags(), STRING_LIST_TYPE, List.of())));
                for (String tag : tags) {
                    if (!merged.contains(tag)) {
                        merged.add(tag);
                    }
                }
                OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
                memberAdminMapper.updateMemberTags(profile.memberNo(), writeJson(merged, List.of()), operator, now);
                MemberProfileRow afterRow = resolveProfile(profile.memberNo());
                memberAdminMapper.insertProfileOperationLog(
                        "MEMBER_TAG_IMPORT_" + UUID.randomUUID().toString().replace("-", ""),
                        profile.memberNo(),
                        "tagImport",
                        writeJson(profileOperationPayload(row, profile, afterRow), "{}"),
                        trimToNull(text(payload.get("reason"))),
                        trimToNull(text(payload.get("remark"))),
                        operator,
                        now
                );
                success++;
            } catch (RuntimeException exception) {
                errors.add(errorRow(i + 1, exception.getMessage(), row));
            }
        }
        return new ImportExecutionResult(rows.size(), success, errors.size(), errors);
    }

    private ImportExecutionResult executeLegacyBindImport(Map<String, Object> payload, String operator) {
        List<Map<String, Object>> rows = extractRows(payload);
        if (rows.isEmpty()) {
            return new ImportExecutionResult(0, 0, 1, List.of(errorRow(0, "未读取到老会员绑定行", Map.of())));
        }
        List<Map<String, Object>> errors = new ArrayList<>();
        int success = 0;
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            try {
                MemberProfileRow profile = requireProfileFromRow(row);
                String legacyMemberNo = requireText(rowText(row, "legacyMemberNo", "oldMemberNo", "老会员编号", "旧会员编号"), "legacyMemberNo");
                String bindPhone = requireText(firstText(profile.phone(), rowText(row, "phone", "手机号")), "phone");
                OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
                memberAdminMapper.upsertLegacyMemberBind(profile.memberNo(), bindPhone, legacyMemberNo, now);
                applyAssetChangeIfPresent(profile, row, "legacyBindAssetTransfer", operator, payload);
                MemberProfileRow afterRow = resolveProfile(profile.memberNo());
                memberAdminMapper.insertProfileOperationLog(
                        "MEMBER_LEGACY_BIND_" + UUID.randomUUID().toString().replace("-", ""),
                        profile.memberNo(),
                        "legacyBind",
                        writeJson(profileOperationPayload(row, profile, afterRow), "{}"),
                        trimToNull(text(payload.get("reason"))),
                        trimToNull(text(payload.get("remark"))),
                        operator,
                        now
                );
                success++;
            } catch (RuntimeException exception) {
                errors.add(errorRow(i + 1, exception.getMessage(), row));
            }
        }
        return new ImportExecutionResult(rows.size(), success, errors.size(), errors);
    }

    private ImportExecutionResult executeAssetAdjustment(Map<String, Object> payload, String operator) {
        List<Map<String, Object>> rows = extractRows(payload);
        if (rows.isEmpty()) {
            return new ImportExecutionResult(0, 0, 1, List.of(errorRow(0, "未读取到资产调整行", Map.of())));
        }
        List<Map<String, Object>> errors = new ArrayList<>();
        int success = 0;
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            try {
                MemberProfileRow profile = requireProfileFromRow(row);
                if (!applyAssetChangeIfPresent(profile, row, "adjustAsset", operator, payload)) {
                    errors.add(errorRow(i + 1, "未提供资产调整值", row));
                    continue;
                }
                success++;
            } catch (RuntimeException exception) {
                errors.add(errorRow(i + 1, exception.getMessage(), row));
            }
        }
        return new ImportExecutionResult(rows.size(), success, errors.size(), errors);
    }

    private BenefitGrantExecutionResult executeBenefitGrant(
            MemberBenefitRow benefit,
            BenefitGrantRequest request,
            String batchNo,
            List<Map<String, Object>> rows,
            List<BenefitClaimRecord> claimRecords,
            OffsetDateTime now
    ) {
        if (rows.isEmpty()) {
            return new BenefitGrantExecutionResult(0, 1, 0L);
        }
        String operator = normalizeOperator(request.operator());
        int success = 0;
        int fail = 0;
        long totalAmountCent = 0L;
        Set<String> alreadyClaimed = new LinkedHashSet<>();
        for (BenefitClaimRecord record : claimRecords) {
            if (normalizedEquals(record.status(), "claimed") || normalizedEquals(record.status(), "available")) {
                alreadyClaimed.add(record.memberNo());
            }
        }
        for (Map<String, Object> row : rows) {
            try {
                MemberProfileRow profile = requireProfileFromRow(row);
                if (alreadyClaimed.contains(profile.memberNo())) {
                    fail++;
                    continue;
                }
                Long amountCent = firstLong(
                        rowCent(row, "paidAmountCent", "权益金额分", "金额分"),
                        rowMoneyCent(row, "paidAmount", "amount", "权益金额", "金额")
                );
                long amount = defaultLong(amountCent, 0L);
                totalAmountCent += amount;
                claimRecords.add(new BenefitClaimRecord(
                        "BENEFIT_CLAIM_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16),
                        profile.memberNo(),
                        defaultText(profile.nickName(), "微信用户"),
                        profile.phone(),
                        profile.levelName(),
                        defaultText(firstText(rowText(row, "claimMode", "领取方式"), benefit.claimMode()), "manual"),
                        batchNo,
                        request.fileName(),
                        formatTime(now),
                        firstText(rowText(row, "validUntil", "expiredAt", "有效期至"), formatTime(benefit.expiredAt())),
                        amount,
                        "claimed",
                        operator,
                        trimToNull(firstText(rowText(row, "remark", "备注"), request.remark(), request.grantReason()))
                ));
                alreadyClaimed.add(profile.memberNo());
                success++;
            } catch (RuntimeException exception) {
                fail++;
            }
        }
        return new BenefitGrantExecutionResult(success, fail, totalAmountCent);
    }

    private boolean applyAssetChangeIfPresent(
            MemberProfileRow profile,
            Map<String, Object> row,
            String operationType,
            String operator,
            Map<String, Object> context
    ) {
        Long principalChangeCent = firstLong(
                rowCent(row, "principalChangeCent", "本金调整分", "本金变动分"),
                rowMoneyCent(row, "principalChange", "principalAmount", "本金调整", "本金金额", "amount", "调整金额")
        );
        Long giftChangeCent = firstLong(
                rowCent(row, "giftChangeCent", "赠送金调整分", "赠送金变动分"),
                rowMoneyCent(row, "giftChange", "giftAmount", "赠送金调整", "赠送金金额")
        );
        Long pointsChange = rowCent(row, "pointsChange", "points", "积分调整", "积分");
        Long growthChange = rowCent(row, "growthChange", "growth", "成长值调整", "成长值");
        if (principalChangeCent == null && giftChangeCent == null && pointsChange == null && growthChange == null) {
            return false;
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = memberAdminMapper.updateProfileOperation(
                profile.memberNo(),
                null,
                null,
                null,
                growthChange,
                pointsChange,
                principalChangeCent,
                giftChangeCent,
                null,
                null,
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在");
        }
        MemberProfileRow afterRow = resolveProfile(profile.memberNo());
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>(row);
        payload.put("operationType", operationType);
        payload.put("principalChangeCent", principalChangeCent);
        payload.put("giftChangeCent", giftChangeCent);
        payload.put("pointsChange", pointsChange);
        payload.put("growthChange", growthChange);
        memberAdminMapper.insertProfileOperationLog(
                "MEMBER_ASSET_BATCH_" + UUID.randomUUID().toString().replace("-", ""),
                profile.memberNo(),
                operationType,
                writeJson(profileOperationPayload(payload, profile, afterRow), "{}"),
                trimToNull(text(context.get("reason"))),
                trimToNull(text(context.get("remark"))),
                operator,
                now
        );
        evictMemberProfileCache(profile);
        return true;
    }

    private MemberProfileRow requireProfileFromRow(Map<String, Object> row) {
        MemberProfileRow profile = profileFromRow(row);
        if (profile == null) {
            throw new BizException("ADMIN_MEMBER_PROFILE_NOT_FOUND", "会员档案不存在");
        }
        return profile;
    }

    private MemberProfileRow profileFromRow(Map<String, Object> row) {
        String memberNo = trimToNull(rowText(row, "memberNo", "会员编号", "会员号"));
        String phone = trimToNull(rowText(row, "phone", "mobile", "手机号", "联系电话"));
        String phoneCountryCode = trimToNull(rowText(row, "phoneCountryCode", "区号"));
        String cardNo = trimToNull(rowText(row, "cardNo", "primaryCardNo", "会员卡号", "卡号"));
        if (memberNo == null && phone == null && cardNo == null) {
            return null;
        }
        return memberAdminMapper.findProfileRowForLookup(
                null,
                memberNo,
                phoneCountryCode,
                phone,
                cardNo,
                null,
                null
        );
    }

    private String rowText(Map<String, Object> row, String... aliases) {
        for (String alias : aliases) {
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                if (normalizeHeader(entry.getKey()).equals(normalizeHeader(alias))) {
                    String value = trimToNull(text(entry.getValue()));
                    if (value != null) {
                        return value;
                    }
                }
            }
        }
        return null;
    }

    private String normalizeHeader(String value) {
        return defaultText(value, "")
                .replace("\uFEFF", "")
                .replaceAll("[\\s_\\-:/：（）()]", "")
                .toLowerCase(Locale.ROOT);
    }

    private List<String> rowTags(Map<String, Object> row) {
        String text = rowText(row, "memberTags", "tags", "会员标签", "标签");
        if (text == null) {
            return List.of();
        }
        String[] parts = text.split("[,，;；|]");
        List<String> tags = new ArrayList<>();
        for (String part : parts) {
            String tag = trimToNull(part);
            if (tag != null && !tags.contains(tag)) {
                tags.add(tag);
            }
        }
        return tags;
    }

    private Long rowCent(Map<String, Object> row, String... aliases) {
        String value = rowText(row, aliases);
        return value == null ? null : optionalLong(value);
    }

    private Long rowMoneyCent(Map<String, Object> row, String... aliases) {
        String value = rowText(row, aliases);
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(value.replace(",", ""))
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new BizException("ADMIN_MEMBER_NUMBER_INVALID", "金额参数不合法：" + value);
        }
    }

    private Long firstLong(Long... values) {
        for (Long value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private Map<String, Object> errorRow(int rowNo, String reason, Map<String, Object> source) {
        LinkedHashMap<String, Object> error = new LinkedHashMap<>();
        error.put("rowNo", rowNo);
        error.put("reason", reason);
        error.put("row", source);
        return error;
    }

    private Map<String, Object> requestToMap(BenefitGrantRequest request) {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("fileName", request.fileName());
        payload.put("needRegister", request.needRegister());
        payload.put("allowRegister", request.allowRegister());
        payload.put("memberSchemeId", request.memberSchemeId());
        payload.put("memberSchemeName", request.memberSchemeName());
        payload.put("cardLevelCode", request.cardLevelCode());
        payload.put("cardLevelName", request.cardLevelName());
        payload.put("storeId", request.storeId());
        payload.put("storeName", request.storeName());
        payload.put("shopId", request.shopId());
        payload.put("shopName", request.shopName());
        payload.put("grantReason", request.grantReason());
        payload.put("operatorRemark", request.operatorRemark());
        payload.put("remark", request.remark());
        payload.put("operator", request.operator());
        return payload;
    }

    private Map<String, Object> profileOperationPayload(Object request, MemberProfileRow beforeRow, MemberProfileRow afterRow) {
        return profileOperationPayload(request, beforeRow, afterRow, null);
    }

    private Map<String, Object> profileOperationPayload(Object request, MemberProfileRow beforeRow, MemberProfileRow afterRow, String operationType) {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>(objectToMap(request));
        Map<String, Object> before = beforeRow == null ? null : profileSnapshot(beforeRow);
        Map<String, Object> after = afterRow == null ? null : profileSnapshot(afterRow);
        if (before != null) {
            payload.put("before", before);
            payload.put("beforeValue", writeJson(before, Map.of()));
        }
        if (after != null) {
            payload.put("after", after);
            payload.put("afterValue", writeJson(after, Map.of()));
        }
        if ("adjustLevel".equals(operationType) && beforeRow != null && afterRow != null) {
            payload.put("beforeLevelCode", beforeRow.levelCode());
            payload.put("beforeLevelName", beforeRow.levelName());
            payload.put("targetLevelCode", afterRow.levelCode());
            payload.put("targetLevelName", firstText(text(payload.get("targetLevelName")), afterRow.levelName()));
            payload.put("memberSchemeId", firstText(text(payload.get("memberSchemeId")), afterRow.memberSchemeId()));
            payload.put("memberSchemeName", firstText(text(payload.get("memberSchemeName")), afterRow.memberSchemeName()));
        }
        return payload;
    }

    private Map<String, Object> objectToMap(Object value) {
        if (value instanceof Map<?, ?> raw) {
            LinkedHashMap<String, Object> map = new LinkedHashMap<>();
            raw.forEach((key, item) -> map.put(String.valueOf(key), item));
            return map;
        }
        return readMap(writeJson(value, Map.of()));
    }

    private Map<String, Object> profileSnapshot(MemberProfileRow row) {
        LinkedHashMap<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("memberNo", row.memberNo());
        snapshot.put("phone", row.phone());
        snapshot.put("levelCode", row.levelCode());
        snapshot.put("levelName", row.levelName());
        snapshot.put("pointsBalance", row.pointsBalance());
        snapshot.put("growthValue", row.growthValue());
        snapshot.put("cardCoinBalanceCent", row.cardCoinBalanceCent());
        snapshot.put("activityBalanceCent", row.activityBalanceCent());
        snapshot.put("principalBalanceCent", row.principalBalanceCent());
        snapshot.put("giftBalanceCent", row.giftBalanceCent());
        snapshot.put("frozenBalanceCent", row.frozenBalanceCent());
        snapshot.put("cardBalanceCent", row.cardBalanceCent());
        snapshot.put("blacklistFlag", row.blacklistFlag());
        snapshot.put("riskFlags", readList(row.riskFlags(), STRING_LIST_TYPE, List.of()));
        snapshot.put("memberTags", readList(row.memberTags(), STRING_LIST_TYPE, List.of()));
        snapshot.put("legacyBound", row.legacyBound());
        snapshot.put("legacyMemberNo", row.legacyMemberNo());
        snapshot.put("status", row.status());
        return snapshot;
    }

    private String changeValue(Map<String, Object> payload, String key, String fallbackKey) {
        Object value = payload.get(key);
        if (value != null) {
            return value instanceof String text ? text : writeJson(value, Map.of());
        }
        Object fallback = payload.get(fallbackKey);
        if (fallback != null) {
            return fallback instanceof String text ? text : writeJson(fallback, Map.of());
        }
        return "after".equals(fallbackKey) ? writeJson(payload, Map.of()) : null;
    }

    private <T> List<T> defaultList(List<T> value, List<T> defaultValue) {
        return value == null || value.isEmpty() ? defaultValue : value;
    }

    private Map<String, Object> mutable(Map<String, Object> request) {
        return request == null ? new LinkedHashMap<>() : new LinkedHashMap<>(request);
    }

    private Map<String, Object> nestedMap(Object value) {
        if (value == null) {
            return Map.of();
        }
        if (!(value instanceof Map<?, ?> raw)) {
            throw new BizException("ADMIN_MEMBER_EXPORT_FILTERS_INVALID", "导出筛选条件必须为对象");
        }
        LinkedHashMap<String, Object> map = new LinkedHashMap<>();
        raw.forEach((key, item) -> map.put(String.valueOf(key), item));
        return map;
    }

    private Object columns(Object value) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?>)) {
            throw new BizException("ADMIN_MEMBER_EXPORT_COLUMNS_INVALID", "导出列配置必须为数组");
        }
        return value;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    public record ExportFileDownload(String fileName, String contentType, byte[] content) {
    }

    private record ExportFile(Path filePath, String downloadUrl, long fileSizeBytes, long totalCount) {
    }

    private record ImportExecutionResult(int totalCount, int successCount, int failCount, List<Map<String, Object>> errors) {
    }

    private record BenefitGrantExecutionResult(int successCount, int failCount, long totalAmountCent) {
    }

    private record PageWindow(int limit, int offset) {
    }

    private record MemberSchemeScope(
            Map<String, String> schemeNameById,
            Map<String, String> linkedGrowthSchemeIdBySchemeId,
            Map<String, List<String>> schemeLevelCodesBySchemeId,
            Map<String, List<String>> levelOwnerSchemeIds,
            Map<String, List<String>> levelOwnerSchemeNames
    ) {
    }

    private record TimeWindow(OffsetDateTime startAt, OffsetDateTime endAt) {
    }
}
