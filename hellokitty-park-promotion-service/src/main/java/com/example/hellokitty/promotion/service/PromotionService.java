package com.example.hellokitty.promotion.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.common.promotion.OrderCouponFactView;
import com.example.hellokitty.common.promotion.OrderRejectedCouponView;
import com.example.hellokitty.common.promotion.PromotionOrderCouponFactsView;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.domain.PromotionSnapshotStatus;
import com.example.hellokitty.promotion.dto.AvailableCouponsResponse;
import com.example.hellokitty.promotion.dto.PromotionConfirmRequest;
import com.example.hellokitty.promotion.dto.PromotionDiscountLine;
import com.example.hellokitty.promotion.dto.PromotionCouponAssetView;
import com.example.hellokitty.promotion.dto.PromotionCouponClaimRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponClaimResponse;
import com.example.hellokitty.promotion.dto.PromotionCouponExchangeRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponPackageItemView;
import com.example.hellokitty.promotion.dto.PromotionCouponPackageView;
import com.example.hellokitty.promotion.dto.PromotionCouponPackagesResponse;
import com.example.hellokitty.promotion.dto.PromotionCouponRefundReturnRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponRefundReturnResponse;
import com.example.hellokitty.promotion.dto.PromotionCouponTemplateView;
import com.example.hellokitty.promotion.dto.PromotionCouponView;
import com.example.hellokitty.promotion.dto.PromotionItemAllocation;
import com.example.hellokitty.promotion.dto.PromotionLockRequest;
import com.example.hellokitty.promotion.dto.PromotionLockResponse;
import com.example.hellokitty.promotion.dto.PromotionMemberCouponPackageView;
import com.example.hellokitty.promotion.dto.PromotionMemberCouponsResponse;
import com.example.hellokitty.promotion.dto.PromotionQuoteItem;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import com.example.hellokitty.promotion.dto.PromotionQuoteResponse;
import com.example.hellokitty.promotion.dto.PromotionReleaseRequest;
import com.example.hellokitty.promotion.dto.PromotionSnapshotResponse;
import com.example.hellokitty.promotion.mapper.PromotionSnapshotMapper;
import com.example.hellokitty.promotion.repository.PromotionDataRepository;
import com.example.hellokitty.promotion.repository.PromotionHolidayCache;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponClaimOperationRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponTemplateRecord;
import com.example.hellokitty.promotion.repository.model.PromotionRefundReturnOperationRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 营销促销业务入口，由 BFF 通过内部 HTTP 调用。
 */
@Service
public class PromotionService {

    private static final Logger log = LoggerFactory.getLogger(PromotionService.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final Set<String> FORCE_REFUND_RETURN_REASONS = Set.of(
            "SHENDA_ORDER_UPLOAD_FAILED",
            "POS_SHENDA_GIFT_FULL_RETURN",
            "POS_FULL_RETURN"
    );

    private enum RefundReturnPolicy {
        RETURN_ON_FULL_REFUND,
        NO_RETURN_AFTER_REDEEM,
        MANUAL_REVIEW,
        PARTIAL_RETURN
    }

    private record RefundReturnBuckets(
            List<PromotionCouponAssetRecord> returnedCoupons,
            List<PromotionCouponAssetRecord> pendingReviewCoupons,
            List<PromotionCouponAssetRecord> notReturnedCoupons
    ) {
    }

    private record PosGiftRedemption(MemberCoupon coupon, PromotionQuoteItem item) {
    }

    private final PromotionRuleEngine ruleEngine;

    private final PromotionDataRepository dataRepository;

    private final PromotionHolidayCache holidayCache;

    private final PromotionOptimizer optimizer;

    private final PromotionSnapshotMapper snapshotMapper;

    private final ObjectMapper objectMapper;

    private final Map<String, StoredPromotionSnapshot> snapshots = new ConcurrentHashMap<>();

    public PromotionService(
            PromotionRuleEngine ruleEngine,
            PromotionDataRepository dataRepository,
            PromotionHolidayCache holidayCache,
            PromotionOptimizer optimizer,
            PromotionSnapshotMapper snapshotMapper,
            ObjectMapper objectMapper
    ) {
        this.ruleEngine = ruleEngine;
        this.dataRepository = dataRepository;
        this.holidayCache = holidayCache;
        this.optimizer = optimizer;
        this.snapshotMapper = snapshotMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 返回用于聚合检查的轻量模块状态。
     */
    @RateLimited(resource = "promotion-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-promotion-service", "UP");
    }

    /**
     * 对门票、商城、餐饮、酒店统一进行促销试算。
     */
    @Transactional
    public PromotionQuoteResponse quote(PromotionQuoteRequest request) {
        assertRealScene(request.sceneType());
        LocalDate today = LocalDate.now(DEFAULT_ZONE);
        LocalDate bizDate = resolveBizDate(request);
        OffsetDateTime bizTime = bizDate.equals(today)
                ? OffsetDateTime.now(DEFAULT_ZONE)
                : bizDate.atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
        List<PromotionHolidayInfo> holidayInfos = resolveHolidayInfos(
                request.sceneType(),
                businessDates(request.sceneType(), bizDate, resolveRequestDate(request, "checkInDate"), resolveRequestDate(request, "checkOutDate"))
        );
        PromotionHolidayInfo holidayInfo = firstUnavailableHoliday(holidayInfos).orElse(null);
        if (holidayInfo != null) {
            throw new BizException("PROMOTION_HOLIDAY_UNAVAILABLE",
                    "当前日期不允许使用促销：" + holidayInfo.holidayDate() + " " + holidayInfo.holidayName());
        }
        boolean holidayMode = !holidayInfos.isEmpty();

        List<PromotionActivity> activities = dataRepository.findActivities(request.sceneType(), bizTime, holidayMode);
        List<PromotionCandidate> automaticCandidates = ruleEngine.evaluate(request, activities);
        List<String> targetIds = quoteTargetIds(request);
        log.info("promotion.quote.resolve sceneType={} userId={} orderAmountCent={} businessDate={} targetIds={} selectedCouponNos={}",
                request.sceneType(), request.userId(), itemAmount(request), bizDate, targetIds, request.selectedCouponNos());
        boolean memberCheckout = memberCheckout(request);
        List<MemberCoupon> availableCoupons = memberCheckout
                ? availableCoupons(
                        request.userId(),
                        request.sceneType(),
                        itemAmount(request),
                        bizTime,
                        holidayMode,
                        targetIds
                )
                : List.of();
        PosGiftRedemption posGiftRedemption = memberCheckout
                ? posGiftRedemption(request, availableCoupons)
                : null;
        List<PromotionCandidate> couponCandidates = memberCheckout
                ? toCouponCandidates(request, availableCoupons, posGiftRedemption)
                : List.of();

        // POS 渠道兑换商品按目录原价试算、不套会员折扣：核销与退单预览都必须显示
        // 原价（390/298），否则退单预览按会员价 370.5 显示、券卡金额也会超过行金额。
        if ("POS".equalsIgnoreCase(firstNonBlank(request.channel(), ""))) {
            Set<String> originalPriceItemIds = posOriginalPriceItemIds(request, memberCheckout ? availableCoupons : List.of());
            if (!originalPriceItemIds.isEmpty()) {
                automaticCandidates = suppressMemberDiscountForItems(request, automaticCandidates, originalPriceItemIds);
            }
        }

        List<PromotionCandidate> candidates = new ArrayList<>(automaticCandidates);
        candidates.addAll(couponCandidates);
        if (posGiftRedemption != null) {
            candidates = compatibleWithPosGift(candidates, posGiftRedemption.coupon());
        }

        PromotionPlan plan = optimizer.optimize(request, candidates);
        if (posGiftRedemption != null) {
            plan = applyPosGiftRedemption(plan, posGiftRedemption);
        }
        String quoteSnapshotNo = nextNo("QUOTE");
        PromotionQuoteResponse response = new PromotionQuoteResponse(
                request.sceneType(),
                quoteSnapshotNo,
                plan.originalAmountCent(),
                plan.freightAmountCent(),
                plan.discountAmountCent(),
                plan.freightDiscountCent(),
                plan.payableAmountCent(),
                plan.appliedDiscounts(),
                plan.itemAllocations(),
                toCouponViews(availableCoupons, request.selectedCouponNos(), plan),
                plan.mutualExclusionMessages(),
                OffsetDateTime.now()
        );
        StoredPromotionSnapshot snapshot = new StoredPromotionSnapshot(
                quoteSnapshotNo,
                PromotionSnapshotStatus.QUOTED,
                request,
                response
        );
        snapshots.put(quoteSnapshotNo, snapshot);
        persistQuoteSnapshot(snapshot);
        log.info("促销试算完成 quoteSnapshotNo={} sceneType={} userId={} discountAmountCent={} payableAmountCent={}",
                quoteSnapshotNo, request.sceneType(), request.userId(), response.discountAmountCent(), response.payableAmountCent());
        return response;
    }

    /**
     * 查询某个场景下用户可用券。
     */
    public AvailableCouponsResponse availableCoupons(
            PromotionSceneType sceneType,
            String userId,
            long orderAmountCent,
            List<String> itemIds,
            List<String> skuIds,
            LocalDate visitDate,
            LocalDate checkInDate,
            LocalDate checkOutDate
    ) {
        assertRealScene(sceneType);
        LocalDate today = LocalDate.now(DEFAULT_ZONE);
        LocalDate businessDate = firstDate(visitDate, checkInDate, today);
        OffsetDateTime bizTime = businessDate.equals(today)
                ? OffsetDateTime.now(DEFAULT_ZONE)
                : businessDate.atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
        List<PromotionHolidayInfo> holidayInfos = resolveHolidayInfos(
                sceneType,
                businessDates(sceneType, businessDate, checkInDate, checkOutDate)
        );
        if (firstUnavailableHoliday(holidayInfos).isPresent()) {
            return new AvailableCouponsResponse(sceneType, userId, List.of());
        }
        List<String> targetIds = mergeIds(itemIds, skuIds);
        log.info("promotion.coupons.available.resolve sceneType={} userId={} orderAmountCent={} businessDate={} checkOutDate={} holidayDates={} targetIds={}",
                sceneType, userId, orderAmountCent, businessDate, checkOutDate,
                holidayInfos.stream().map(PromotionHolidayInfo::holidayDate).toList(), targetIds);
        List<MemberCoupon> coupons = availableCoupons(userId, sceneType, orderAmountCent, bizTime, !holidayInfos.isEmpty(), targetIds);
        return new AvailableCouponsResponse(sceneType, userId, toCouponViews(coupons, List.of(), null));
    }

    /**
     * 查询当前用户券资产。
     */
    public PromotionMemberCouponsResponse memberCoupons(
            PromotionSceneType sceneType,
            CouponStatus status,
            String userId,
            int page,
            int size
    ) {
        OffsetDateTime bizTime = OffsetDateTime.now();
        syncMissingMemberCoupons(userId, sceneType);
        List<PromotionCouponAssetRecord> allCoupons = dataRepository.findMemberCoupons(userId, sceneType, null, bizTime);
        List<PromotionCouponAssetRecord> filtered = status == null
                ? allCoupons
                : allCoupons.stream()
                        .filter(coupon -> status.name().equals(coupon.getCouponStatus()))
                        .toList();
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        int total = filtered.size();
        int fromIndex = Math.min((safePage - 1) * safeSize, total);
        int toIndex = Math.min(fromIndex + safeSize, total);
        List<PromotionCouponAssetView> pageList = filtered.subList(fromIndex, toIndex)
                .stream()
                .map(this::toAssetView)
                .toList();
        return new PromotionMemberCouponsResponse(
                sceneType,
                status,
                pageList,
                pageList,
                total,
                safePage,
                safeSize,
                toIndex < total,
                statusCounts(allCoupons)
        );
    }

    /**
     * 查询当前用户单张券资产。
     */
    public PromotionCouponAssetView memberCoupon(String userId, String couponNo) {
        OffsetDateTime bizTime = OffsetDateTime.now();
        syncMissingMemberCoupons(userId, null);
        PromotionCouponAssetRecord record = dataRepository.findMemberCoupon(userId, couponNo, bizTime);
        return record == null ? null : toAssetView(record);
    }

    /**
     * 查询当前用户已拥有的真实券包实例，同时保留可领取模板包兼容旧领券中心。
     */
    public PromotionCouponPackagesResponse couponPackages(PromotionSceneType sceneType, String userId) {
        OffsetDateTime bizTime = OffsetDateTime.now();
        syncMissingMemberCoupons(userId, sceneType);
        List<PromotionCouponAssetRecord> allCoupons = dataRepository.findMemberCoupons(userId, sceneType, null, bizTime);
        List<PromotionMemberCouponPackageView> packages = ownedCouponPackages(allCoupons);
        List<PromotionCouponPackageView> claimablePackages = dataRepository.findClaimableTemplates(userId, sceneType, bizTime).stream()
                .map(this::toPackageView)
                .toList();
        return new PromotionCouponPackagesResponse(sceneType, packages, claimablePackages);
    }

    private List<PromotionMemberCouponPackageView> ownedCouponPackages(List<PromotionCouponAssetRecord> coupons) {
        Map<String, List<PromotionCouponAssetRecord>> grouped = coupons.stream()
                .filter(coupon -> StringUtils.hasText(coupon.getPackageNo()))
                .collect(Collectors.groupingBy(
                        PromotionCouponAssetRecord::getPackageNo,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        return grouped.entrySet().stream()
                .map(entry -> toMemberPackageView(entry.getKey(), entry.getValue()))
                .toList();
    }

    private PromotionMemberCouponPackageView toMemberPackageView(String packageNo, List<PromotionCouponAssetRecord> records) {
        List<PromotionCouponAssetRecord> ordered = records.stream()
                .sorted((left, right) -> {
                    OffsetDateTime leftTime = left.getIssuedAt();
                    OffsetDateTime rightTime = right.getIssuedAt();
                    if (!Objects.equals(leftTime, rightTime)) {
                        if (leftTime == null) {
                            return 1;
                        }
                        if (rightTime == null) {
                            return -1;
                        }
                        return leftTime.compareTo(rightTime);
                    }
                    return firstNonBlank(left.getCouponNo(), "").compareTo(firstNonBlank(right.getCouponNo(), ""));
                })
                .toList();
        List<PromotionCouponPackageItemView> items = ordered.stream()
                .map(this::toPackageItemView)
                .toList();
        return new PromotionMemberCouponPackageView(
                packageNo,
                firstNonBlank(firstValue(ordered, PromotionCouponAssetRecord::getPackageId), packageNo),
                firstNonBlank(
                        firstValue(ordered, PromotionCouponAssetRecord::getPackageName),
                        firstValue(ordered, PromotionCouponAssetRecord::getSourceName),
                        packageNo
                ),
                packageStatus(ordered),
                PromotionSceneType.valueOf(firstNonBlank(firstValue(ordered, PromotionCouponAssetRecord::getSceneType), "ALL")),
                firstValue(ordered, PromotionCouponAssetRecord::getSource),
                firstValue(ordered, PromotionCouponAssetRecord::getSourceName),
                ordered.stream().map(PromotionCouponAssetRecord::getIssuedAt).filter(Objects::nonNull).min(OffsetDateTime::compareTo).orElse(null),
                ordered.stream().map(PromotionCouponAssetRecord::getValidEndAt).filter(Objects::nonNull).max(OffsetDateTime::compareTo).orElse(null),
                ordered.size(),
                countStatus(ordered, CouponStatus.AVAILABLE, CouponStatus.LOCKED),
                countStatus(ordered, CouponStatus.USED),
                countStatus(ordered, CouponStatus.EXPIRED),
                items
        );
    }

    private PromotionCouponPackageItemView toPackageItemView(PromotionCouponAssetRecord record) {
        CouponStatus status = CouponStatus.valueOf(record.getCouponStatus());
        return new PromotionCouponPackageItemView(
                record.getCouponNo(),
                record.getTemplateNo(),
                record.getCouponName(),
                PromotionSceneType.valueOf(record.getSceneType()),
                record.getCouponType(),
                status,
                couponReason(status),
                record.getIssuedAt(),
                toShanghaiWallStart(record.getValidStartAt()),
                toShanghaiWallEnd(record.getValidEndAt()),
                record.getLockedAt(),
                record.getUsedAt(),
                record.getSource(),
                record.getSourceName(),
                firstNonBlank(record.getRefundReturnStatus(), refundReturnStatus(status))
        );
    }

    private String packageStatus(List<PromotionCouponAssetRecord> records) {
        int total = records.size();
        int active = countStatus(records, CouponStatus.AVAILABLE, CouponStatus.LOCKED);
        int used = countStatus(records, CouponStatus.USED);
        int expired = countStatus(records, CouponStatus.EXPIRED);
        if (active == total) {
            return "available";
        }
        if (active > 0) {
            return "partiallyAvailable";
        }
        if (used == total) {
            return "used";
        }
        if (expired == total) {
            return "expired";
        }
        return "unavailable";
    }

    private int countStatus(List<PromotionCouponAssetRecord> records, CouponStatus... statuses) {
        Set<String> expected = Arrays.stream(statuses).map(Enum::name).collect(Collectors.toSet());
        return (int) records.stream()
                .filter(record -> expected.contains(record.getCouponStatus()))
                .count();
    }

    private String firstValue(List<PromotionCouponAssetRecord> records, Function<PromotionCouponAssetRecord, String> extractor) {
        return records.stream()
                .map(extractor)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(null);
    }

    /**
     * 领取当前可领取券模板。
     */
    @Transactional
    public PromotionCouponClaimResponse claimCoupon(PromotionCouponClaimRequest request) {
        OffsetDateTime bizTime = OffsetDateTime.now();
        String idempotencyKey = normalizeCouponClaimIdempotencyKey(request.idempotentKey());
        String requestHash = couponClaimRequestHash(request);
        if (idempotencyKey != null) {
            PromotionCouponClaimResponse existing = findCouponClaimIdempotentResponse(
                    request,
                    idempotencyKey,
                    requestHash
            );
            if (existing != null) {
                return existing;
            }
            boolean created = dataRepository.createCouponClaimOperation(
                    request.userId(),
                    idempotencyKey,
                    request.templateNo(),
                    request.activityId(),
                    requestHash
            );
            if (!created) {
                PromotionCouponClaimResponse concurrentResult = findCouponClaimIdempotentResponse(
                        request,
                        idempotencyKey,
                        requestHash
                );
                if (concurrentResult != null) {
                    return concurrentResult;
                }
                throw new BizException("PROMOTION_COUPON_CLAIM_PROCESSING", "优惠券领取正在处理中，请稍后重试");
            }
        }
        PromotionCouponTemplateRecord template = dataRepository.lockClaimableTemplate(
                request.userId(),
                request.templateNo(),
                bizTime
        );
        if (template == null) {
            throw new BizException("PROMOTION_COUPON_NOT_CLAIMABLE", "优惠券当前不可领取");
        }
        String source = StringUtils.hasText(request.activityId()) ? "claimActivity" : "claim";
        String sourceName = firstNonBlank(request.activityName(), "领券");
        PromotionCouponAssetView coupon = issueCoupon(
                request.userId(),
                template,
                bizTime,
                source,
                sourceName,
                request.activityId(),
                request.activityName(),
                request.giftId(),
                request.giftObjectId(),
                firstNonBlank(request.issueBatchId(), request.batchId())
        );
        log.info("优惠券领取成功 userId={} templateNo={} couponNo={}",
                request.userId(), request.templateNo(), coupon.couponNo());
        PromotionCouponClaimResponse response = new PromotionCouponClaimResponse(coupon);
        completeCouponClaimIdempotency(request, idempotencyKey, response, bizTime);
        return response;
    }

    /**
     * 使用真实兑换码兑换优惠券。
     */
    @Transactional
    public PromotionCouponClaimResponse exchangeCoupon(PromotionCouponExchangeRequest request) {
        OffsetDateTime bizTime = OffsetDateTime.now();
        String exchangeCode = normalizeExchangeCode(request.exchangeCode());
        PromotionCouponTemplateRecord template = dataRepository.lockExchangeTemplate(
                request.userId(),
                exchangeCode,
                bizTime
        );
        if (template == null) {
            throw new BizException("PROMOTION_COUPON_EXCHANGE_NOT_AVAILABLE", "兑换码不存在、已使用或已过期");
        }
        PromotionCouponAssetView coupon = issueCoupon(
                request.userId(),
                template,
                bizTime,
                "exchange",
                "兑换码兑换",
                null,
                null,
                null,
                null,
                null
        );
        dataRepository.markExchangeCodeUsed(exchangeCode, request.userId(), coupon.couponNo());
        log.info("优惠券兑换成功 userId={} templateNo={} couponNo={}",
                request.userId(), template.getTemplateNo(), coupon.couponNo());
        return new PromotionCouponClaimResponse(coupon);
    }

    /**
     * 套餐支付成功后按模板发放会员券，供 POS 核销。
     * 有效期=游玩日当天 00:00 至次日 23:59（与套餐快速通一致）。
     */
    @Transactional
    public Map<String, Object> issuePackageCoupons(Map<String, Object> request) {
        String userId = textValue(request.get("userId"));
        String orderNo = textValue(request.get("orderNo"));
        String source = firstNonBlank(textValue(request.get("source")), "PACKAGE_GRANT");
        String sourceName = firstNonBlank(textValue(request.get("sourceName")), "套餐发放");
        if (!StringUtils.hasText(userId)) {
            throw new BizException("PROMOTION_PACKAGE_USER_REQUIRED", "套餐发券缺少用户");
        }
        LocalDate visitDate = parseVisitDate(request.get("visitDate"));
        if (visitDate == null) {
            throw new BizException("PROMOTION_PACKAGE_VISIT_DATE_REQUIRED", "套餐发券缺少游玩日期");
        }
        List<Map<String, Object>> items = listMapValue(request.get("items"));
        if (items.isEmpty()) {
            throw new BizException("PROMOTION_PACKAGE_ITEM_REQUIRED", "套餐发券至少需要一个子项");
        }
        OffsetDateTime bizTime = OffsetDateTime.now();
        OffsetDateTime validStartAt = visitDate.atTime(LocalTime.MIN).atZone(DEFAULT_ZONE).toOffsetDateTime();
        OffsetDateTime validEndAt = visitDate.plusDays(1).atTime(23, 59, 59).atZone(DEFAULT_ZONE).toOffsetDateTime();
        List<String> couponNos = new ArrayList<>();
        for (Map<String, Object> item : items) {
            String templateNo = firstNonBlank(textValue(item.get("templateNo")), textValue(item.get("templateId")));
            int quantity = Math.max(intValue(item.get("quantity"), 1), 1);
            if (!StringUtils.hasText(templateNo)) {
                throw new BizException("PROMOTION_PACKAGE_TEMPLATE_REQUIRED", "套餐发券缺少券模板编号");
            }
            PromotionCouponTemplateRecord template = dataRepository.lockTemplateForPackageGrant(templateNo);
            if (template == null) {
                throw new BizException("PROMOTION_PACKAGE_TEMPLATE_NOT_FOUND", "套餐券模板不存在或已停用");
            }
            for (int index = 0; index < quantity; index++) {
                PromotionCouponAssetView coupon = issueCoupon(
                        userId,
                        template,
                        bizTime,
                        source,
                        sourceName,
                        null,
                        null,
                        orderNo,
                        textValue(item.get("itemNo")),
                        orderNo,
                        validStartAt,
                        validEndAt
                );
                couponNos.add(coupon.couponNo());
            }
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("orderNo", orderNo);
        response.put("couponNos", couponNos);
        if (!couponNos.isEmpty()) {
            response.put("couponNo", couponNos.get(0));
        }
        return response;
    }

    /**
     * 下单前锁定试算快照和已选择优惠券。
     */
    @Transactional
    public PromotionLockResponse lock(PromotionLockRequest request) {
        StoredPromotionSnapshot quoteSnapshot = quoteSnapshot(request.quoteSnapshotNo());
        assertSnapshotUser(quoteSnapshot, request.userId());

        String promotionSnapshotNo = nextNo("PROMO");
        quoteSnapshot.setPromotionSnapshotNo(promotionSnapshotNo);
        quoteSnapshot.setOrderNo(request.orderNo());
        quoteSnapshot.setStatus(PromotionSnapshotStatus.LOCKED);
        snapshots.put(promotionSnapshotNo, quoteSnapshot);
        persistLockedSnapshot(quoteSnapshot, request.orderNo(), promotionSnapshotNo);

        couponNos(quoteSnapshot).forEach(couponNo ->
                dataRepository.lockCoupon(couponNo, promotionSnapshotNo, request.orderNo()));

        OffsetDateTime lockedAt = OffsetDateTime.now();
        log.info("促销优惠已锁定 promotionSnapshotNo={} quoteSnapshotNo={} orderNo={}",
                promotionSnapshotNo, request.quoteSnapshotNo(), request.orderNo());
        return new PromotionLockResponse(
                promotionSnapshotNo,
                quoteSnapshot.getQuoteSnapshotNo(),
                request.orderNo(),
                PromotionSnapshotStatus.LOCKED,
                quoteSnapshot.getResponse().discountAmountCent(),
                quoteSnapshot.getResponse().payableAmountCent(),
                lockedAt
        );
    }

    /**
     * 支付成功后核销优惠券和促销快照。
     * 已核销快照按同订单号幂等返回，避免支付成功消息重试把订单回滚到待支付。
     */
    @Transactional
    public PromotionSnapshotResponse confirm(PromotionConfirmRequest request) {
        StoredPromotionSnapshot snapshot = confirmableSnapshot(
                request.promotionSnapshotNo(), request.orderNo(), request.userId());
        if (snapshot.getStatus() == PromotionSnapshotStatus.USED) {
            return alreadyConfirmed(request);
        }
        couponNos(snapshot).forEach(couponNo -> dataRepository.useCoupon(couponNo, request.orderNo()));
        int updated = snapshotMapper.updateStatus(
                request.promotionSnapshotNo(),
                request.orderNo(),
                PromotionSnapshotStatus.LOCKED.name(),
                PromotionSnapshotStatus.USED.name(),
                null
        );
        if (updated <= 0) {
            StoredPromotionSnapshot latest = confirmableSnapshot(
                    request.promotionSnapshotNo(), request.orderNo(), request.userId());
            if (latest.getStatus() == PromotionSnapshotStatus.USED) {
                return alreadyConfirmed(request);
            }
            throw new BizException("PROMOTION_SNAPSHOT_NOT_LOCKED", "促销快照不存在或未锁定");
        }
        snapshot.setStatus(PromotionSnapshotStatus.USED);
        OffsetDateTime operatedAt = OffsetDateTime.now();
        log.info("促销优惠已核销 promotionSnapshotNo={} orderNo={} payNo={}",
                request.promotionSnapshotNo(), request.orderNo(), request.payNo());
        return new PromotionSnapshotResponse(
                request.promotionSnapshotNo(),
                request.orderNo(),
                PromotionSnapshotStatus.USED,
                operatedAt
        );
    }

    /**
     * 订单取消或支付超时释放锁定优惠。
     */
    @Transactional
    public PromotionSnapshotResponse release(PromotionReleaseRequest request) {
        StoredPromotionSnapshot snapshot = lockedSnapshot(request.promotionSnapshotNo(), request.orderNo(), request.userId());
        couponNos(snapshot).forEach(dataRepository::releaseCoupon);
        snapshot.setStatus(PromotionSnapshotStatus.RELEASED);
        snapshotMapper.updateStatus(
                request.promotionSnapshotNo(),
                request.orderNo(),
                PromotionSnapshotStatus.LOCKED.name(),
                PromotionSnapshotStatus.RELEASED.name(),
                request.reason()
        );
        OffsetDateTime operatedAt = OffsetDateTime.now();
        log.info("促销优惠已释放 promotionSnapshotNo={} orderNo={} reason={}",
                request.promotionSnapshotNo(), request.orderNo(), request.reason());
        return new PromotionSnapshotResponse(
                request.promotionSnapshotNo(),
                request.orderNo(),
                PromotionSnapshotStatus.RELEASED,
                operatedAt
        );
    }

    /**
     * 退款成功后退回已核销券。
     */
    @Transactional
    public PromotionCouponRefundReturnResponse refundReturnCoupons(PromotionCouponRefundReturnRequest request) {
        OffsetDateTime bizTime = OffsetDateTime.now();
        syncMissingMemberCoupons(request.userId(), null);
        List<String> refundCouponNos = normalizeCouponNos(request.couponNos());
        String idempotencyKey = normalizeRefundReturnIdempotencyKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            String requestCouponNos = toJson(refundCouponNos);
            PromotionCouponRefundReturnResponse existing = findRefundReturnIdempotentResponse(
                    request,
                    idempotencyKey,
                    requestCouponNos
            );
            if (existing != null) {
                return existing;
            }
            boolean created = dataRepository.createRefundReturnOperation(
                    request.userId(),
                    idempotencyKey,
                    request.orderNo(),
                    request.refundNo(),
                    requestCouponNos
            );
            if (!created) {
                PromotionCouponRefundReturnResponse concurrentResult = findRefundReturnIdempotentResponse(
                        request,
                        idempotencyKey,
                        requestCouponNos
                );
                if (concurrentResult != null) {
                    return concurrentResult;
                }
                throw new BizException("PROMOTION_REFUND_RETURN_PROCESSING", "退款退券正在处理中，请稍后重试");
            }
        }
        List<PromotionCouponAssetRecord> usedCoupons = dataRepository.findUsedCouponsForRefund(
                request.userId(),
                request.orderNo(),
                bizTime
        ).stream()
                .filter(record -> refundCouponNos.isEmpty() || refundCouponNos.contains(record.getCouponNo()))
                .toList();
        if (usedCoupons.isEmpty()) {
            PromotionCouponRefundReturnResponse response = new PromotionCouponRefundReturnResponse(
                    request.orderNo(),
                    request.refundNo(),
                    0,
                    List.of(),
                    0,
                    List.of(),
                    0,
                    List.of(),
                    bizTime
            );
            completeRefundReturnIdempotency(request, idempotencyKey, response);
            return response;
        }

        RefundReturnBuckets buckets = resolveRefundReturnBuckets(
                usedCoupons,
                isPartialRefund(request.refundType()),
                shouldForceReturnCoupons(request)
        );
        List<String> returnedCouponNos = couponNos(buckets.returnedCoupons());
        List<String> pendingReviewCouponNos = couponNos(buckets.pendingReviewCoupons());
        List<String> notReturnedCouponNos = couponNos(buckets.notReturnedCoupons());

        int returned = returnedCouponNos.isEmpty()
                ? 0
                : dataRepository.refundReturnCoupons(request.userId(), request.orderNo(), returnedCouponNos);
        int pendingReviewCount = pendingReviewCouponNos.isEmpty()
                ? 0
                : dataRepository.markRefundReturnStatus(request.userId(), request.orderNo(), pendingReviewCouponNos, "pendingReview");
        int notReturnedCount = notReturnedCouponNos.isEmpty()
                ? 0
                : dataRepository.markRefundReturnStatus(request.userId(), request.orderNo(), notReturnedCouponNos, "notReturned");

        if (returned > 0) {
            Map<String, Long> templateCounts = buckets.returnedCoupons().stream()
                    .map(PromotionCouponAssetRecord::getTemplateNo)
                    .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));
            templateCounts.forEach(dataRepository::decreaseTemplateUsedStock);
        }
        log.info("退款退券完成 userId={} orderNo={} refundNo={} couponNos={} idempotencyKey={} returned={} pendingReview={} notReturned={}",
                request.userId(),
                request.orderNo(),
                request.refundNo(),
                refundCouponNos,
                request.idempotencyKey(),
                returned,
                pendingReviewCount,
                notReturnedCount);
        PromotionCouponRefundReturnResponse response = new PromotionCouponRefundReturnResponse(
                request.orderNo(),
                request.refundNo(),
                returned,
                returnedCouponNos,
                pendingReviewCount,
                pendingReviewCouponNos,
                notReturnedCount,
                notReturnedCouponNos,
                bizTime
        );
        completeRefundReturnIdempotency(request, idempotencyKey, response);
        return response;
    }

    /**
     * 套餐整单退款后作废未核销的 PACKAGE_GRANT 券。
     */
    @Transactional
    public Map<String, Object> voidPackageGrantCoupons(Map<String, Object> request) {
        String userId = textValue(request == null ? null : request.get("userId"));
        String orderNo = textValue(request == null ? null : request.get("orderNo"));
        if (!StringUtils.hasText(orderNo)) {
            throw new BizException("PROMOTION_PACKAGE_VOID_ORDER_REQUIRED", "作废套餐券缺少订单号");
        }
        List<String> couponNos = new ArrayList<>();
        Object rawCouponNos = request == null ? null : request.get("couponNos");
        if (rawCouponNos instanceof List<?> list) {
            for (Object item : list) {
                String couponNo = textValue(item);
                if (StringUtils.hasText(couponNo)) {
                    couponNos.add(couponNo);
                }
            }
        }
        Map<String, Object> result = dataRepository.voidPackageGrantCoupons(userId, orderNo, couponNos);
        log.info("promotion.package-grant.voided userId={} orderNo={} result={}", userId, orderNo, result);
        return result;
    }

    /**
     * 驳回套餐退款申请后，恢复此前作废的 PACKAGE_GRANT 券。
     */
    @Transactional
    public Map<String, Object> restorePackageGrantCoupons(Map<String, Object> request) {
        String userId = textValue(request == null ? null : request.get("userId"));
        String orderNo = textValue(request == null ? null : request.get("orderNo"));
        if (!StringUtils.hasText(orderNo)) {
            throw new BizException("PROMOTION_PACKAGE_RESTORE_ORDER_REQUIRED", "恢复套餐券缺少订单号");
        }
        List<String> couponNos = new ArrayList<>();
        Object rawCouponNos = request == null ? null : request.get("couponNos");
        if (rawCouponNos instanceof List<?> list) {
            for (Object item : list) {
                String couponNo = textValue(item);
                if (StringUtils.hasText(couponNo)) {
                    couponNos.add(couponNo);
                }
            }
        }
        Map<String, Object> result = dataRepository.restorePackageGrantCoupons(userId, orderNo, couponNos);
        log.info("promotion.package-grant.restored userId={} orderNo={} result={}", userId, orderNo, result);
        return result;
    }

    public PromotionOrderCouponFactsView orderCouponFacts(String userId, String orderNo, String promotionSnapshotNo) {
        if (!StringUtils.hasText(userId) || !StringUtils.hasText(orderNo)) {
            return emptyOrderCouponFacts();
        }
        StoredPromotionSnapshot snapshot = loadOrderCouponSnapshot(userId, promotionSnapshotNo);
        List<String> selectedCouponNos = snapshot == null
                ? List.of()
                : normalizeCouponNos(snapshot.getRequest().selectedCouponNos());
        List<String> snapshotCouponNos = snapshot == null
                ? List.of()
                : normalizeCouponNos(couponNos(snapshot));
        List<String> appliedCouponNos = snapshot != null && snapshot.getStatus() == PromotionSnapshotStatus.USED
                ? snapshotCouponNos
                : List.of();
        List<String> lockedCouponNos = snapshot != null && snapshot.getStatus() == PromotionSnapshotStatus.LOCKED
                ? snapshotCouponNos
                : List.of();
        List<String> releasedCouponNos = snapshot != null && snapshot.getStatus() == PromotionSnapshotStatus.RELEASED
                ? snapshotCouponNos
                : List.of();
        List<PromotionRefundReturnOperationRecord> refundOperations = dataRepository.findRefundReturnOperationsByOrderNo(userId, orderNo.trim());
        List<String> refundReturnedCouponNos = collectOperationCouponNos(refundOperations, PromotionRefundReturnOperationRecord::getReturnedCouponNos);
        List<String> pendingReviewCouponNos = collectOperationCouponNos(refundOperations, PromotionRefundReturnOperationRecord::getPendingReviewCouponNos);
        List<String> notReturnedCouponNos = collectOperationCouponNos(refundOperations, PromotionRefundReturnOperationRecord::getNotReturnedCouponNos);
        Map<String, PromotionDiscountLine> discountLines = couponDiscountLines(snapshot);
        OffsetDateTime bizTime = OffsetDateTime.now(DEFAULT_ZONE);

        LinkedHashSet<String> currentFacts = new LinkedHashSet<>();
        currentFacts.addAll(appliedCouponNos);
        currentFacts.addAll(lockedCouponNos);
        currentFacts.addAll(releasedCouponNos);
        currentFacts.addAll(refundReturnedCouponNos);

        String rejectedReason = resolveRejectedReason(snapshot);
        Map<String, OrderRejectedCouponView> rejectedCoupons = new LinkedHashMap<>();
        for (String couponNo : selectedCouponNos) {
            if (!currentFacts.contains(couponNo)) {
                putRejectedCoupon(rejectedCoupons, couponNo, rejectedReason, "rejected");
            }
        }
        for (String couponNo : pendingReviewCouponNos) {
            putRejectedCoupon(rejectedCoupons, couponNo, "退款返还待人工审核", "pendingReview");
        }
        for (String couponNo : notReturnedCouponNos) {
            putRejectedCoupon(rejectedCoupons, couponNo, "退款返还未生效", "notReturned");
        }
        return new PromotionOrderCouponFactsView(
                appliedCouponNos,
                lockedCouponNos,
                releasedCouponNos,
                refundReturnedCouponNos,
                couponFacts(userId, selectedCouponNos, discountLines, bizTime),
                couponFacts(userId, appliedCouponNos, discountLines, bizTime),
                couponFacts(userId, lockedCouponNos, discountLines, bizTime),
                couponFacts(userId, releasedCouponNos, discountLines, bizTime),
                couponFacts(userId, refundReturnedCouponNos, discountLines, bizTime),
                List.copyOf(rejectedCoupons.values())
        );
    }

    private Map<String, PromotionDiscountLine> couponDiscountLines(StoredPromotionSnapshot snapshot) {
        if (snapshot == null || snapshot.getResponse() == null || snapshot.getResponse().appliedDiscounts() == null) {
            return Map.of();
        }
        Map<String, PromotionDiscountLine> result = new LinkedHashMap<>();
        for (PromotionDiscountLine discount : snapshot.getResponse().appliedDiscounts()) {
            String couponNo = normalizeText(discount.couponNo());
            if (StringUtils.hasText(couponNo) && !result.containsKey(couponNo)) {
                result.put(couponNo, discount);
            }
        }
        return result;
    }

    private List<OrderCouponFactView> couponFacts(
            String userId,
            List<String> couponNos,
            Map<String, PromotionDiscountLine> discountLines,
            OffsetDateTime bizTime
    ) {
        return normalizeCouponNos(couponNos).stream()
                .map(couponNo -> couponFact(userId, couponNo, discountLines, bizTime))
                .toList();
    }

    private OrderCouponFactView couponFact(
            String userId,
            String couponNo,
            Map<String, PromotionDiscountLine> discountLines,
            OffsetDateTime bizTime
    ) {
        PromotionDiscountLine discount = discountLines.get(couponNo);
        String discountName = discount == null ? null : normalizeText(discount.discountName());
        String couponName = null;
        if (!StringUtils.hasText(discountName)) {
            PromotionCouponAssetRecord asset = dataRepository.findMemberCoupon(userId, couponNo, bizTime);
            couponName = asset == null ? null : normalizeText(asset.getCouponName());
        } else {
            couponName = discountName;
        }
        String displayName = StringUtils.hasText(discountName)
                ? discountName
                : StringUtils.hasText(couponName) ? couponName : couponNo;
        return new OrderCouponFactView(couponNo, couponName, displayName);
    }

    private PromotionCouponRefundReturnResponse findRefundReturnIdempotentResponse(
            PromotionCouponRefundReturnRequest request,
            String idempotencyKey,
            String requestCouponNos
    ) {
        PromotionRefundReturnOperationRecord operation = dataRepository.findRefundReturnOperation(
                request.userId(),
                idempotencyKey
        );
        if (operation == null) {
            return null;
        }
        assertSameRefundReturnRequest(operation, request, requestCouponNos);
        if (!"completed".equals(operation.getStatus())) {
            throw new BizException("PROMOTION_REFUND_RETURN_PROCESSING", "退款退券正在处理中，请稍后重试");
        }
        return new PromotionCouponRefundReturnResponse(
                operation.getOrderNo(),
                operation.getRefundNo(),
                operation.getReturnedCount() == null ? 0 : operation.getReturnedCount(),
                readCouponNos(operation.getReturnedCouponNos()),
                operation.getPendingReviewCount() == null ? 0 : operation.getPendingReviewCount(),
                readCouponNos(operation.getPendingReviewCouponNos()),
                operation.getNotReturnedCount() == null ? 0 : operation.getNotReturnedCount(),
                readCouponNos(operation.getNotReturnedCouponNos()),
                operation.getOperatedAt()
        );
    }

    private PromotionCouponClaimResponse findCouponClaimIdempotentResponse(
            PromotionCouponClaimRequest request,
            String idempotencyKey,
            String requestHash
    ) {
        PromotionCouponClaimOperationRecord operation = dataRepository.findCouponClaimOperation(
                request.userId(),
                idempotencyKey
        );
        if (operation == null) {
            return null;
        }
        assertSameCouponClaimRequest(operation, request, requestHash);
        if (!"completed".equals(operation.getStatus())) {
            throw new BizException("PROMOTION_COUPON_CLAIM_PROCESSING", "优惠券领取正在处理中，请稍后重试");
        }
        if (!StringUtils.hasText(operation.getResponsePayload())) {
            throw new BizException("PROMOTION_COUPON_CLAIM_IDEMPOTENCY_PAYLOAD_MISSING", "领券幂等记录缺少响应内容");
        }
        try {
            return objectMapper.readValue(operation.getResponsePayload(), PromotionCouponClaimResponse.class);
        } catch (JacksonException exception) {
            throw new BizException("PROMOTION_COUPON_CLAIM_IDEMPOTENCY_PAYLOAD_INVALID", "领券幂等记录解析失败");
        }
    }

    private void completeCouponClaimIdempotency(
            PromotionCouponClaimRequest request,
            String idempotencyKey,
            PromotionCouponClaimResponse response,
            OffsetDateTime operatedAt
    ) {
        if (idempotencyKey == null || response == null || response.coupon() == null) {
            return;
        }
        dataRepository.completeCouponClaimOperation(
                request.userId(),
                idempotencyKey,
                response.coupon().couponNo(),
                toJson(response),
                operatedAt
        );
    }

    private void assertSameCouponClaimRequest(
            PromotionCouponClaimOperationRecord operation,
            PromotionCouponClaimRequest request,
            String requestHash
    ) {
        if (!Objects.equals(operation.getTemplateNo(), request.templateNo())
                || !Objects.equals(operation.getActivityId(), request.activityId())
                || !Objects.equals(operation.getRequestHash(), requestHash)) {
            throw new BizException("PROMOTION_COUPON_CLAIM_IDEMPOTENCY_CONFLICT", "领券幂等键已被不同请求使用");
        }
    }

    private String normalizeCouponClaimIdempotencyKey(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String key = value.trim();
        if (key.length() > 128) {
            throw new BizException("PROMOTION_COUPON_CLAIM_IDEMPOTENCY_KEY_TOO_LONG", "领券幂等键长度不能超过 128");
        }
        return key;
    }

    private String couponClaimRequestHash(PromotionCouponClaimRequest request) {
        String fingerprint = String.join("|",
                firstNonBlank(request.userId(), ""),
                firstNonBlank(request.templateNo(), ""),
                firstNonBlank(request.activityId(), ""),
                firstNonBlank(request.activityName(), ""),
                firstNonBlank(request.giftId(), ""),
                firstNonBlank(request.giftObjectId(), ""),
                firstNonBlank(request.issueBatchId(), request.batchId(), "")
        );
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(fingerprint.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                builder.append(String.format("%02x", value));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("PROMOTION_COUPON_CLAIM_HASH_FAILED", "领券幂等请求摘要生成失败");
        }
    }

    private void completeRefundReturnIdempotency(
            PromotionCouponRefundReturnRequest request,
            String idempotencyKey,
            PromotionCouponRefundReturnResponse response
    ) {
        if (idempotencyKey == null) {
            return;
        }
        dataRepository.completeRefundReturnOperation(
                request.userId(),
                idempotencyKey,
                response.returnedCount(),
                toJson(response.returnedCouponNos() == null ? List.of() : response.returnedCouponNos()),
                response.pendingReviewCount(),
                toJson(response.pendingReviewCouponNos() == null ? List.of() : response.pendingReviewCouponNos()),
                response.notReturnedCount(),
                toJson(response.notReturnedCouponNos() == null ? List.of() : response.notReturnedCouponNos()),
                response.operatedAt()
        );
    }

    private RefundReturnBuckets resolveRefundReturnBuckets(
            List<PromotionCouponAssetRecord> usedCoupons,
            boolean partialRefund,
            boolean forceReturn
    ) {
        List<PromotionCouponAssetRecord> returnedCoupons = new ArrayList<>();
        List<PromotionCouponAssetRecord> pendingReviewCoupons = new ArrayList<>();
        List<PromotionCouponAssetRecord> notReturnedCoupons = new ArrayList<>();
        for (PromotionCouponAssetRecord coupon : usedCoupons) {
            if (forceReturn) {
                returnedCoupons.add(coupon);
                continue;
            }
            RefundReturnPolicy policy = normalizeRefundReturnPolicy(coupon.getRefundReturnPolicy());
            switch (policy) {
                case RETURN_ON_FULL_REFUND -> {
                    if (partialRefund) {
                        notReturnedCoupons.add(coupon);
                    } else {
                        returnedCoupons.add(coupon);
                    }
                }
                case PARTIAL_RETURN -> returnedCoupons.add(coupon);
                case MANUAL_REVIEW -> pendingReviewCoupons.add(coupon);
                case NO_RETURN_AFTER_REDEEM -> notReturnedCoupons.add(coupon);
            }
        }
        return new RefundReturnBuckets(returnedCoupons, pendingReviewCoupons, notReturnedCoupons);
    }

    private boolean shouldForceReturnCoupons(PromotionCouponRefundReturnRequest request) {
        if (request == null || !StringUtils.hasText(request.reason())) {
            return false;
        }
        String reason = request.reason().trim().toUpperCase(Locale.ROOT);
        if (!FORCE_REFUND_RETURN_REASONS.contains(reason)) {
            return false;
        }
        if ("POS_SHENDA_GIFT_FULL_RETURN".equals(reason)) {
            return !isPartialRefund(request.refundType())
                    && request.couponNos() != null
                    && !request.couponNos().isEmpty();
        }
        if ("POS_FULL_RETURN".equals(reason)) {
            return !isPartialRefund(request.refundType());
        }
        return true;
    }

    private RefundReturnPolicy normalizeRefundReturnPolicy(String value) {
        if (!StringUtils.hasText(value)) {
            return RefundReturnPolicy.RETURN_ON_FULL_REFUND;
        }
        return switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "MANUAL_REVIEW", "MANUALREVIEW" -> RefundReturnPolicy.MANUAL_REVIEW;
            case "NO_RETURN_AFTER_REDEEM", "NORETURNAFTERREDEEM" -> RefundReturnPolicy.NO_RETURN_AFTER_REDEEM;
            case "PARTIAL_RETURN", "PARTIALRETURN" -> RefundReturnPolicy.PARTIAL_RETURN;
            default -> RefundReturnPolicy.RETURN_ON_FULL_REFUND;
        };
    }

    private boolean isPartialRefund(String refundType) {
        if (!StringUtils.hasText(refundType)) {
            return false;
        }
        String normalized = refundType.trim().toUpperCase(Locale.ROOT);
        return normalized.contains("PARTIAL");
    }

    private List<String> couponNos(List<PromotionCouponAssetRecord> coupons) {
        return coupons.stream()
                .map(PromotionCouponAssetRecord::getCouponNo)
                .filter(StringUtils::hasText)
                .toList();
    }

    private void assertSameRefundReturnRequest(
            PromotionRefundReturnOperationRecord operation,
            PromotionCouponRefundReturnRequest request,
            String requestCouponNos
    ) {
        if (!Objects.equals(operation.getOrderNo(), request.orderNo())
                || !Objects.equals(operation.getRefundNo(), request.refundNo())
                || !Objects.equals(operation.getRequestCouponNos(), requestCouponNos)) {
            throw new BizException("PROMOTION_REFUND_RETURN_IDEMPOTENCY_CONFLICT", "退款退券幂等键已被不同请求使用");
        }
    }

    private String normalizeRefundReturnIdempotencyKey(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String key = value.trim();
        if (key.length() > 128) {
            throw new BizException("PROMOTION_REFUND_RETURN_IDEMPOTENCY_KEY_TOO_LONG", "退款退券幂等键长度不能超过 128");
        }
        return key;
    }

    private List<String> readCouponNos(String value) {
        if (!StringUtils.hasText(value)) {
            return List.of();
        }
        try {
            String[] couponNos = objectMapper.readValue(value, String[].class);
            return Arrays.stream(couponNos)
                    .filter(StringUtils::hasText)
                    .toList();
        } catch (JacksonException exception) {
            throw new BizException("PROMOTION_REFUND_RETURN_IDEMPOTENCY_PAYLOAD_INVALID", "退款退券幂等记录解析失败");
        }
    }

    private List<String> collectOperationCouponNos(
            List<PromotionRefundReturnOperationRecord> operations,
            Function<PromotionRefundReturnOperationRecord, String> extractor
    ) {
        if (CollectionUtils.isEmpty(operations)) {
            return List.of();
        }
        LinkedHashSet<String> couponNos = new LinkedHashSet<>();
        operations.stream()
                .map(extractor)
                .filter(StringUtils::hasText)
                .map(this::readCouponNos)
                .forEach(couponNos::addAll);
        return List.copyOf(couponNos);
    }

    private void putRejectedCoupon(
            Map<String, OrderRejectedCouponView> target,
            String couponNo,
            String reason,
            String status
    ) {
        if (!StringUtils.hasText(couponNo)) {
            return;
        }
        String normalizedCouponNo = couponNo.trim();
        String normalizedReason = StringUtils.hasText(reason) ? reason.trim() : null;
        target.putIfAbsent(
                normalizedCouponNo,
                new OrderRejectedCouponView(
                        normalizedCouponNo,
                        normalizedReason,
                        normalizedReason,
                        status
                )
        );
    }

    private String resolveRejectedReason(StoredPromotionSnapshot snapshot) {
        if (snapshot == null || CollectionUtils.isEmpty(snapshot.getResponse().mutualExclusionMessages())) {
            return "未命中后端优惠规则";
        }
        return snapshot.getResponse().mutualExclusionMessages().stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .findFirst()
                .orElse("未命中后端优惠规则");
    }

    private PromotionOrderCouponFactsView emptyOrderCouponFacts() {
        return new PromotionOrderCouponFactsView(
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        );
    }

    private List<String> normalizeCouponNos(List<String> couponNos) {
        if (couponNos == null || couponNos.isEmpty()) {
            return List.of();
        }
        return couponNos.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private StoredPromotionSnapshot quoteSnapshot(String quoteSnapshotNo) {
        StoredPromotionSnapshot snapshot = snapshots.get(quoteSnapshotNo);
        if (snapshot == null) {
            snapshot = loadSnapshot(quoteSnapshotNo).orElse(null);
            if (snapshot != null) {
                snapshots.put(quoteSnapshotNo, snapshot);
            }
        }
        if (snapshot == null || snapshot.getStatus() != PromotionSnapshotStatus.QUOTED) {
            throw new BizException("PROMOTION_QUOTE_NOT_FOUND", "促销试算快照不存在或已失效");
        }
        return snapshot;
    }

    private StoredPromotionSnapshot lockedSnapshot(String promotionSnapshotNo, String orderNo, String userId) {
        StoredPromotionSnapshot snapshot = confirmableSnapshot(promotionSnapshotNo, orderNo, userId);
        if (snapshot.getStatus() != PromotionSnapshotStatus.LOCKED) {
            throw new BizException("PROMOTION_SNAPSHOT_NOT_LOCKED", "促销快照不存在或未锁定");
        }
        return snapshot;
    }

    private StoredPromotionSnapshot confirmableSnapshot(String promotionSnapshotNo, String orderNo, String userId) {
        StoredPromotionSnapshot snapshot = snapshots.get(promotionSnapshotNo);
        if (snapshot == null) {
            snapshot = loadSnapshot(promotionSnapshotNo).orElse(null);
            if (snapshot != null) {
                snapshots.put(promotionSnapshotNo, snapshot);
            }
        }
        if (snapshot == null
                || (snapshot.getStatus() != PromotionSnapshotStatus.LOCKED
                && snapshot.getStatus() != PromotionSnapshotStatus.USED)) {
            throw new BizException("PROMOTION_SNAPSHOT_NOT_LOCKED", "促销快照不存在或未锁定");
        }
        if (snapshot.getOrderNo() == null || !snapshot.getOrderNo().equals(orderNo)) {
            throw new BizException("PROMOTION_ORDER_NOT_MATCH", "促销快照订单号不匹配");
        }
        assertSnapshotUser(snapshot, userId);
        return snapshot;
    }

    private PromotionSnapshotResponse alreadyConfirmed(PromotionConfirmRequest request) {
        log.info("促销优惠已核销（幂等） promotionSnapshotNo={} orderNo={} payNo={}",
                request.promotionSnapshotNo(), request.orderNo(), request.payNo());
        return new PromotionSnapshotResponse(
                request.promotionSnapshotNo(),
                request.orderNo(),
                PromotionSnapshotStatus.USED,
                OffsetDateTime.now()
        );
    }

    private void persistQuoteSnapshot(StoredPromotionSnapshot snapshot) {
        PromotionQuoteResponse response = snapshot.getResponse();
        PromotionQuoteRequest request = snapshot.getRequest();
        snapshotMapper.insertSnapshot(
                snapshot.getQuoteSnapshotNo(),
                null,
                null,
                request.userId(),
                request.sceneType().name(),
                PromotionSnapshotStatus.QUOTED.name(),
                response.originalAmountCent(),
                response.freightAmountCent(),
                response.discountAmountCent(),
                response.freightDiscountCent(),
                response.payableAmountCent(),
                toJson(request.selectedCouponNos() == null ? List.of() : request.selectedCouponNos()),
                toJson(response.appliedDiscounts() == null ? List.of() : response.appliedDiscounts()),
                toJson(response.itemAllocations() == null ? List.of() : response.itemAllocations()),
                toJson(response.mutualExclusionMessages() == null ? List.of() : response.mutualExclusionMessages()),
                toJson(request),
                toJson(response),
                OffsetDateTime.now().plusMinutes(30),
                null
        );
    }

    private void persistLockedSnapshot(
            StoredPromotionSnapshot snapshot,
            String orderNo,
            String promotionSnapshotNo
    ) {
        PromotionQuoteResponse response = snapshot.getResponse();
        PromotionQuoteRequest request = snapshot.getRequest();
        snapshotMapper.insertSnapshot(
                promotionSnapshotNo,
                snapshot.getQuoteSnapshotNo(),
                orderNo,
                request.userId(),
                request.sceneType().name(),
                PromotionSnapshotStatus.LOCKED.name(),
                response.originalAmountCent(),
                response.freightAmountCent(),
                response.discountAmountCent(),
                response.freightDiscountCent(),
                response.payableAmountCent(),
                toJson(request.selectedCouponNos() == null ? List.of() : request.selectedCouponNos()),
                toJson(response.appliedDiscounts() == null ? List.of() : response.appliedDiscounts()),
                toJson(response.itemAllocations() == null ? List.of() : response.itemAllocations()),
                toJson(response.mutualExclusionMessages() == null ? List.of() : response.mutualExclusionMessages()),
                toJson(request),
                toJson(response),
                null,
                OffsetDateTime.now()
        );
    }

    private Optional<StoredPromotionSnapshot> loadSnapshot(String snapshotNo) {
        PromotionSnapshotMapper.SnapshotRow row = snapshotMapper.findBySnapshotNo(snapshotNo);
        if (row == null) {
            return Optional.empty();
        }
        try {
            PromotionQuoteRequest request = objectMapper.readValue(row.requestPayload(), PromotionQuoteRequest.class);
            PromotionQuoteResponse response = objectMapper.readValue(row.responsePayload(), PromotionQuoteResponse.class);
            StoredPromotionSnapshot snapshot = new StoredPromotionSnapshot(
                    row.quoteSnapshotNo() == null ? row.snapshotNo() : row.quoteSnapshotNo(),
                    PromotionSnapshotStatus.valueOf(row.snapshotStatus()),
                    request,
                    response
            );
            if (row.quoteSnapshotNo() != null) {
                snapshot.setPromotionSnapshotNo(row.snapshotNo());
            }
            snapshot.setOrderNo(row.orderNo());
            return Optional.of(snapshot);
        } catch (JacksonException | IllegalArgumentException exception) {
            throw new BizException("PROMOTION_SNAPSHOT_PAYLOAD_INVALID", "促销快照内容解析失败");
        }
    }

    private StoredPromotionSnapshot loadOrderCouponSnapshot(String userId, String promotionSnapshotNo) {
        if (!StringUtils.hasText(promotionSnapshotNo)) {
            return null;
        }
        String snapshotNo = promotionSnapshotNo.trim();
        StoredPromotionSnapshot snapshot = snapshots.get(snapshotNo);
        if (snapshot == null) {
            snapshot = loadSnapshot(snapshotNo).orElse(null);
            if (snapshot != null) {
                snapshots.put(snapshotNo, snapshot);
            }
        }
        if (snapshot != null) {
            assertSnapshotUser(snapshot, userId);
        }
        return snapshot;
    }

    private void assertSnapshotUser(StoredPromotionSnapshot snapshot, String userId) {
        if (!snapshot.getRequest().userId().equals(userId)) {
            throw new BizException("PROMOTION_SNAPSHOT_USER_NOT_MATCH", "促销快照不属于当前用户");
        }
    }

    private List<MemberCoupon> availableCoupons(
            String userId,
            PromotionSceneType sceneType,
            long orderAmountCent,
            OffsetDateTime bizTime,
            boolean holidayMode,
            List<String> targetIds
    ) {
        syncMissingMemberCoupons(userId, sceneType);
        return dataRepository.findCoupons(userId, sceneType, orderAmountCent, bizTime, holidayMode, targetIds);
    }

    private void syncMissingMemberCoupons(String userId, PromotionSceneType sceneType) {
        int repaired = dataRepository.backfillMemberCoupons(userId, sceneType);
        if (repaired > 0) {
            log.info("promotion.member-coupons.backfilled userId={} sceneType={} repaired={}", userId, sceneType, repaired);
        }
    }

    private PromotionCouponAssetView issueCoupon(
            String userId,
            PromotionCouponTemplateRecord template,
            OffsetDateTime bizTime,
            String source,
            String sourceName,
            String activityId,
            String activityName,
            String giftId,
            String giftObjectId,
            String batchId
    ) {
        return issueCoupon(
                userId,
                template,
                bizTime,
                source,
                sourceName,
                activityId,
                activityName,
                giftId,
                giftObjectId,
                batchId,
                null,
                null
        );
    }

    private PromotionCouponAssetView issueCoupon(
            String userId,
            PromotionCouponTemplateRecord template,
            OffsetDateTime bizTime,
            String source,
            String sourceName,
            String activityId,
            String activityName,
            String giftId,
            String giftObjectId,
            String batchId,
            OffsetDateTime validStartAt,
            OffsetDateTime validEndAt
    ) {
        if (!"PACKAGE_GRANT".equals(source)) {
            requireClaimable(template);
        }
        String couponNo = nextNo("CP");
        dataRepository.issueCoupon(
                couponNo,
                template,
                userId,
                source,
                sourceName,
                activityId,
                activityName,
                giftId,
                giftObjectId,
                batchId,
                validStartAt,
                validEndAt
        );
        PromotionCouponAssetRecord asset = dataRepository.findMemberCoupon(userId, couponNo, bizTime);
        if (asset != null) {
            return toAssetView(asset);
        }
        return new PromotionCouponAssetView(
                couponNo,
                template.getTemplateNo(),
                template.getTemplateName(),
                PromotionSceneType.valueOf(template.getSceneType()),
                template.getCouponType(),
                value(template.getThresholdAmountCent()),
                value(template.getDiscountAmountCent()),
                template.getDiscountPercent(),
                template.getMaxDiscountCent(),
                CouponStatus.AVAILABLE,
                "可用",
                bizTime,
                validStartAt != null ? validStartAt : template.getValidStartAt(),
                validEndAt != null ? validEndAt : template.getValidEndAt(),
                null,
                null,
                source,
                sourceName,
                null,
                null,
                null,
                "none",
                template.getUsageThresholdText(),
                template.getApplicableScopeText(),
                template.getClaimSourceText(),
                template.getUsageInstructionHtml()
        );
    }

    private LocalDate parseVisitDate(Object raw) {
        String text = textValue(raw);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim().substring(0, Math.min(10, text.trim().length())));
        } catch (DateTimeParseException | StringIndexOutOfBoundsException exception) {
            throw new BizException("PROMOTION_PACKAGE_VISIT_DATE_INVALID", "套餐发券游玩日期不合法");
        }
    }

    private void requireClaimable(PromotionCouponTemplateRecord template) {
        Integer perUserLimit = template.getPerUserLimit();
        long claimedCount = template.getClaimedCount() == null ? 0 : template.getClaimedCount();
        if (perUserLimit != null && perUserLimit > 0 && claimedCount >= perUserLimit) {
            throw new BizException("PROMOTION_COUPON_CLAIM_LIMIT_REACHED", "已达到该优惠券领取上限");
        }
        Integer totalStock = template.getTotalStock();
        int issuedStock = template.getIssuedStock() == null ? 0 : template.getIssuedStock();
        if (totalStock != null && issuedStock >= totalStock) {
            throw new BizException("PROMOTION_COUPON_STOCK_EMPTY", "优惠券库存不足");
        }
    }

    private PromotionCouponPackageView toPackageView(PromotionCouponTemplateRecord template) {
        PromotionCouponTemplateView coupon = toTemplateView(template);
        return new PromotionCouponPackageView(
                template.getTemplateNo(),
                template.getTemplateName() + "券包",
                PromotionSceneType.valueOf(template.getSceneType()),
                List.of(coupon),
                coupon.claimable(),
                coupon.reason()
        );
    }

    private PromotionCouponTemplateView toTemplateView(PromotionCouponTemplateRecord template) {
        long claimedCount = template.getClaimedCount() == null ? 0 : template.getClaimedCount();
        Integer remainingStock = remainingStock(template);
        boolean limitReached = template.getPerUserLimit() != null
                && template.getPerUserLimit() > 0
                && claimedCount >= template.getPerUserLimit();
        boolean stockEmpty = remainingStock != null && remainingStock <= 0;
        boolean claimable = !limitReached && !stockEmpty;
        return new PromotionCouponTemplateView(
                template.getTemplateNo(),
                template.getTemplateName(),
                PromotionSceneType.valueOf(template.getSceneType()),
                template.getCouponType(),
                value(template.getThresholdAmountCent()),
                value(template.getDiscountAmountCent()),
                template.getDiscountPercent(),
                template.getMaxDiscountCent(),
                template.getIssueStartAt(),
                template.getIssueEndAt(),
                template.getValidStartAt(),
                template.getValidEndAt(),
                template.getTotalStock(),
                template.getIssuedStock() == null ? 0 : template.getIssuedStock(),
                remainingStock,
                template.getPerUserLimit(),
                claimedCount,
                claimable,
                claimable ? "可领取" : claimBlockedReason(limitReached, stockEmpty)
        );
    }

    private Integer remainingStock(PromotionCouponTemplateRecord template) {
        if (template.getTotalStock() == null) {
            return null;
        }
        int issuedStock = template.getIssuedStock() == null ? 0 : template.getIssuedStock();
        return Math.max(template.getTotalStock() - issuedStock, 0);
    }

    private String claimBlockedReason(boolean limitReached, boolean stockEmpty) {
        if (limitReached) {
            return "已领取";
        }
        if (stockEmpty) {
            return "库存不足";
        }
        return "不可领取";
    }

    private PromotionCouponAssetView toAssetView(PromotionCouponAssetRecord record) {
        CouponStatus status = CouponStatus.valueOf(record.getCouponStatus());
        return new PromotionCouponAssetView(
                record.getCouponNo(),
                record.getTemplateNo(),
                record.getCouponName(),
                PromotionSceneType.valueOf(record.getSceneType()),
                record.getCouponType(),
                value(record.getThresholdAmountCent()),
                value(record.getDiscountAmountCent()),
                record.getDiscountPercent(),
                record.getMaxDiscountCent(),
                status,
                couponReason(status),
                record.getIssuedAt(),
                toShanghaiWallStart(record.getValidStartAt()),
                toShanghaiWallEnd(record.getValidEndAt()),
                record.getLockedAt(),
                record.getUsedAt(),
                record.getSource(),
                record.getSourceName(),
                record.getPackageNo(),
                record.getLockOrderNo(),
                record.getUsedOrderNo(),
                firstNonBlank(record.getRefundReturnStatus(), refundReturnStatus(status)),
                record.getUsageThresholdText(),
                record.getApplicableScopeText(),
                record.getClaimSourceText(),
                record.getUsageInstructionHtml()
        );
    }

    /** 对外展示有效期起：东八区自然日 00:00（避免 UTC 序列化后前端截成前一天）。 */
    private OffsetDateTime toShanghaiWallStart(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        LocalDate date = value.atZoneSameInstant(DEFAULT_ZONE).toLocalDate();
        return date.atTime(LocalTime.MIN).atZone(DEFAULT_ZONE).toOffsetDateTime();
    }

    /** 对外展示有效期止：东八区自然日 23:59:59。 */
    private OffsetDateTime toShanghaiWallEnd(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        LocalDate date = value.atZoneSameInstant(DEFAULT_ZONE).toLocalDate();
        return date.atTime(23, 59, 59).atZone(DEFAULT_ZONE).toOffsetDateTime();
    }

    private Map<CouponStatus, Long> statusCounts(List<PromotionCouponAssetRecord> records) {
        Map<CouponStatus, Long> counts = new EnumMap<>(CouponStatus.class);
        for (CouponStatus status : CouponStatus.values()) {
            counts.put(status, 0L);
        }
        records.stream()
                .map(record -> CouponStatus.valueOf(record.getCouponStatus()))
                .forEach(status -> counts.put(status, counts.get(status) + 1));
        return counts;
    }

    private String couponReason(CouponStatus status) {
        return switch (status) {
            case AVAILABLE -> "可用";
            case LOCKED -> "已锁定";
            case USED -> "已使用";
            case EXPIRED -> "已失效";
            case VOIDED -> "已作废";
            case RETURNED -> "已返还";
            case DISABLED -> "已停用";
            case FROZEN -> "已冻结";
        };
    }

    private String refundReturnStatus(CouponStatus status) {
        return switch (status) {
            case RETURNED -> "returned";
            case VOIDED -> "voided";
            default -> "none";
        };
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private String textValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private int intValue(Object value, int defaultValue) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listMapValue(Object value) {
        if (value instanceof List<?> list) {
            List<Map<String, Object>> items = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    items.add((Map<String, Object>) map);
                }
            }
            return items;
        }
        return List.of();
    }

    private String normalizeExchangeCode(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        return value.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
    }

    private long value(Long value) {
        return value == null ? 0 : value;
    }

    private List<PromotionCandidate> toCouponCandidates(
            PromotionQuoteRequest request,
            List<MemberCoupon> availableCoupons,
            PosGiftRedemption posGiftRedemption
    ) {
        List<String> selectedCouponNos = CollectionUtils.isEmpty(request.selectedCouponNos())
                ? List.of()
                : request.selectedCouponNos();
        for (String couponNo : selectedCouponNos) {
            boolean exists = availableCoupons.stream().anyMatch(coupon -> coupon.getCouponNo().equals(couponNo));
            if (!exists) {
                throw new BizException("PROMOTION_COUPON_NOT_AVAILABLE", "选择的优惠券不可用");
            }
        }
        return availableCoupons.stream()
                .filter(coupon -> selectedCouponNos.contains(coupon.getCouponNo()))
                .filter(coupon -> posGiftRedemption == null
                        || !coupon.getCouponNo().equals(posGiftRedemption.coupon().getCouponNo()))
                .map(coupon -> {
                    List<String> affectedLineNos = couponAffectedLineNos(coupon, request);
                    return new PromotionCandidate(
                            coupon.getCouponNo(),
                            coupon.getCouponName(),
                            percentCoupon(coupon) ? "COUPON_PERCENT" : "COUPON_AMOUNT",
                            couponDiscountAmountCent(coupon, request, affectedLineNos),
                            false,
                            true,
                            coupon.getCouponNo(),
                            coupon.getMutualGroupCode(),
                            coupon.isStackable(),
                            false,
                            60,
                            affectedLineNos
                    );
                })
                .toList();
    }

    private boolean percentCoupon(MemberCoupon coupon) {
        return "PERCENT".equalsIgnoreCase(firstNonBlank(coupon.getCouponType(), ""));
    }

    private List<String> couponAffectedLineNos(MemberCoupon coupon, PromotionQuoteRequest request) {
        String scope = firstNonBlank(coupon.getTargetScope(), "ORDER");
        Set<String> targetIds = coupon.getTargetIds().stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (targetIds.isEmpty() || !("ITEM".equalsIgnoreCase(scope) || "SKU".equalsIgnoreCase(scope))) {
            return List.of();
        }
        return request.items().stream()
                .filter(item -> couponTargetsItem(item, targetIds))
                .map(PromotionQuoteItem::lineNo)
                .toList();
    }

    private boolean couponTargetsItem(PromotionQuoteItem item, Set<String> targetIds) {
        if (targetIds.contains(item.itemId())) {
            return true;
        }
        if (item.attributes() == null || item.attributes().isEmpty()) {
            return false;
        }
        return item.attributes().values().stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .anyMatch(targetIds::contains);
    }

    private long couponDiscountAmountCent(
            MemberCoupon coupon,
            PromotionQuoteRequest request,
            List<String> affectedLineNos
    ) {
        if (!percentCoupon(coupon)) {
            return coupon.getDiscountAmountCent();
        }
        List<PromotionQuoteItem> matchedItems = request.items().stream()
                .filter(item -> affectedLineNos.isEmpty() || affectedLineNos.contains(item.lineNo()))
                .toList();
        // 指定商品的折扣券（如"单人门票5折券"）只折一件：按命中行中最高单价计一次；
        // 未指定商品的全场类折扣券仍按命中总额计。买多张票时只有一张享受折扣。
        long baseAmount = affectedLineNos.isEmpty()
                ? matchedItems.stream().mapToLong(PromotionQuoteItem::amountCent).sum()
                : matchedItems.stream().mapToLong(PromotionQuoteItem::unitPriceCent).max().orElse(0L);
        return percentCouponDiscount(baseAmount, coupon.getDiscountPercent(), coupon.getMaxDiscountCent());
    }

    private long percentCouponDiscount(long amountCent, BigDecimal discountPercent, Long maxDiscountCent) {
        int payPercent = normalizedPayPercent(discountPercent);
        if (amountCent <= 0 || payPercent <= 0 || payPercent >= 100) {
            return 0;
        }
        long discount = amountCent * (100L - payPercent) / 100L;
        if (maxDiscountCent != null && maxDiscountCent > 0) {
            return Math.min(discount, maxDiscountCent);
        }
        return discount;
    }

    private int normalizedPayPercent(BigDecimal discountPercent) {
        if (discountPercent == null || discountPercent.signum() <= 0) {
            return 0;
        }
        BigDecimal normalized = discountPercent.compareTo(BigDecimal.TEN) <= 0
                ? discountPercent.multiply(BigDecimal.TEN)
                : discountPercent;
        return normalized.setScale(0, RoundingMode.HALF_UP).intValue();
    }

    /**
     * 旧 POS 的礼品兑换券以 0 元券面额表示“兑换一件目标商品”，不能按 0 元优惠处理。
     * 仅 POS 唯一已选、目标为单件商品的 0 元 GIFT 券启用该语义；其他券保持原规则。
     */
    private PosGiftRedemption posGiftRedemption(
            PromotionQuoteRequest request,
            List<MemberCoupon> availableCoupons
    ) {
        if (!"POS".equalsIgnoreCase(firstNonBlank(request.channel(), ""))
                || request.selectedCouponNos() == null
                || request.selectedCouponNos().size() != 1) {
            return null;
        }
        String selectedCouponNo = request.selectedCouponNos().getFirst();
        MemberCoupon coupon = availableCoupons.stream()
                .filter(item -> item.getCouponNo().equals(selectedCouponNo))
                .findFirst()
                .orElse(null);
        if (coupon == null
                || !"GIFT".equalsIgnoreCase(firstNonBlank(coupon.getCouponType(), ""))
                || coupon.getDiscountAmountCent() != 0L
                || !"ITEM".equalsIgnoreCase(firstNonBlank(coupon.getTargetScope(), ""))) {
            return null;
        }
        Set<String> targetIds = coupon.getTargetIds().stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (targetIds.isEmpty()) {
            return null;
        }
        List<PromotionQuoteItem> giftItems = request.items().stream()
                .filter(item -> targetIds.contains(item.itemId()))
                .toList();
        if (giftItems.isEmpty()) {
            throw new BizException(
                        "PROMOTION_GIFT_TARGET_NOT_FOUND",
                        "礼品兑换券未匹配到目标商品"
            );
        }
        PromotionQuoteItem giftItem = giftItems.stream()
                .filter(item -> item.quantity() == 1)
                .findFirst()
                .orElseThrow(() -> new BizException(
                        "PROMOTION_GIFT_QUANTITY_INVALID",
                        "礼品兑换券目标商品数量必须为1"
                ));
        return new PosGiftRedemption(coupon, giftItem);
    }

    private List<PromotionCandidate> compatibleWithPosGift(
            List<PromotionCandidate> candidates,
            MemberCoupon coupon
    ) {
        if (!coupon.isStackable()) {
            return List.of();
        }
        String mutualGroupCode = firstNonBlank(coupon.getMutualGroupCode(), "");
        return candidates.stream()
                .filter(PromotionCandidate::stackable)
                .filter(candidate -> mutualGroupCode.isBlank()
                        || !mutualGroupCode.equals(candidate.mutualGroupCode()))
                .toList();
    }

    private PromotionPlan applyPosGiftRedemption(PromotionPlan plan, PosGiftRedemption redemption) {
        PromotionItemAllocation target = plan.itemAllocations().stream()
                .filter(item -> item.lineNo().equals(redemption.item().lineNo()))
                .findFirst()
                .orElseThrow(() -> new BizException(
                        "PROMOTION_GIFT_TARGET_NOT_FOUND",
                        "礼品兑换券未匹配到优惠分摊商品"
                ));
        // 兑换券按目录原价全额兑换，不与会员折扣叠加：剔除目标行上的其他优惠
        // （如初级会员餐饮9.5折），券抵扣金额=行原价。否则 POS 抵扣券金额与深大
        // 账单会显示折后价（390 变 370.5），与"账单=原价、优惠=原价、应收=0"不符。
        long giftDiscountCent = target.originalAmountCent();
        long targetPriorDiscount = target.discountAmountCent();
        List<PromotionItemAllocation> allocations = plan.itemAllocations().stream()
                .map(item -> item.lineNo().equals(target.lineNo())
                        ? redeemedAllocation(item, redemption.coupon().getCouponNo())
                        : item)
                .toList();
        List<PromotionDiscountLine> discounts = new ArrayList<>();
        for (PromotionDiscountLine line : plan.appliedDiscounts()) {
            boolean touchesTarget = line.affectedLineNos() != null
                    && line.affectedLineNos().contains(target.lineNo());
            if (!touchesTarget) {
                discounts.add(line);
                continue;
            }
            boolean onlyTarget = line.affectedLineNos() == null || line.affectedLineNos().size() <= 1;
            if (onlyTarget) {
                continue;
            }
            // 跨行优惠：剔除目标行份额后保留其余行（份额按目标行原分摊优惠计）。
            long remaining = line.discountAmountCent() - targetPriorDiscount;
            if (remaining > 0) {
                discounts.add(new PromotionDiscountLine(
                        line.discountCode(),
                        line.discountName(),
                        line.discountType(),
                        line.couponNo(),
                        remaining,
                        line.affectedLineNos().stream()
                                .filter(lineNo -> !lineNo.equals(target.lineNo()))
                                .toList()
                ));
            }
        }
        discounts.add(new PromotionDiscountLine(
                redemption.coupon().getCouponNo(),
                redemption.coupon().getCouponName(),
                "COUPON_GIFT",
                redemption.coupon().getCouponNo(),
                giftDiscountCent,
                List.of(target.lineNo())
        ));
        long discountAmountCent = allocations.stream()
                .mapToLong(PromotionItemAllocation::discountAmountCent)
                .sum();
        long payableAmountCent = Math.max(0L, plan.originalAmountCent() - discountAmountCent);
        return new PromotionPlan(
                plan.originalAmountCent(),
                plan.freightAmountCent(),
                discountAmountCent,
                plan.freightDiscountCent(),
                payableAmountCent,
                List.copyOf(discounts),
                allocations,
                plan.mutualExclusionMessages()
        );
    }

    private PromotionItemAllocation redeemedAllocation(PromotionItemAllocation item, String couponNo) {
        List<String> discountCodes = new ArrayList<>(item.discountCodes());
        if (!discountCodes.contains(couponNo)) {
            discountCodes.add(couponNo);
        }
        return new PromotionItemAllocation(
                item.lineNo(),
                item.itemId(),
                item.itemName(),
                item.originalAmountCent(),
                item.originalAmountCent(),
                0L,
                List.copyOf(discountCodes)
        );
    }

    /**
     * POS 渠道"按原价试算"的商品：写死的兑换商品（城堡餐厅套餐/亲子旅拍），
     * 以及会员名下可用 0 元 GIFT 定向券命中的商品（核销前原价展示）。
     */
    private static final Set<String> POS_ORIGINAL_PRICE_ITEM_IDS = Set.of(
            "20100073929",
            "11406073736"
    );

    private Set<String> posOriginalPriceItemIds(PromotionQuoteRequest request, List<MemberCoupon> availableCoupons) {
        Set<String> ids = new LinkedHashSet<>();
        for (PromotionQuoteItem item : request.items()) {
            if (POS_ORIGINAL_PRICE_ITEM_IDS.contains(item.itemId())) {
                ids.add(item.itemId());
            }
        }
        for (MemberCoupon coupon : availableCoupons) {
            if (!"GIFT".equalsIgnoreCase(firstNonBlank(coupon.getCouponType(), ""))
                    || coupon.getDiscountAmountCent() != 0L
                    || !"ITEM".equalsIgnoreCase(firstNonBlank(coupon.getTargetScope(), ""))) {
                continue;
            }
            for (String targetId : coupon.getTargetIds()) {
                if (StringUtils.hasText(targetId)
                        && request.items().stream().anyMatch(item -> item.itemId().equals(targetId.trim()))) {
                    ids.add(targetId.trim());
                }
            }
        }
        return ids;
    }

    /**
     * 会员级折扣（xxx_MEMBER_xx 活动）命中原价商品的行剔除；跨行活动按剩余行重算金额。
     */
    private List<PromotionCandidate> suppressMemberDiscountForItems(
            PromotionQuoteRequest request,
            List<PromotionCandidate> automaticCandidates,
            Set<String> originalPriceItemIds
    ) {
        Set<String> originalPriceLineNos = request.items().stream()
                .filter(item -> originalPriceItemIds.contains(item.itemId()))
                .map(PromotionQuoteItem::lineNo)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<PromotionCandidate> adjusted = new ArrayList<>();
        for (PromotionCandidate candidate : automaticCandidates) {
            boolean memberLevel = StringUtils.hasText(candidate.discountCode())
                    && candidate.discountCode().contains("_MEMBER_");
            if (!memberLevel || candidate.affectedLineNos() == null
                    || candidate.affectedLineNos().stream().noneMatch(originalPriceLineNos::contains)) {
                adjusted.add(candidate);
                continue;
            }
            List<String> remaining = candidate.affectedLineNos().stream()
                    .filter(lineNo -> !originalPriceLineNos.contains(lineNo))
                    .toList();
            if (remaining.isEmpty()) {
                continue;
            }
            long remainingAmount = request.items().stream()
                    .filter(item -> remaining.contains(item.lineNo()))
                    .mapToLong(item -> item.unitPriceCent() * item.quantity())
                    .sum();
            long totalAmount = request.items().stream()
                    .filter(item -> candidate.affectedLineNos().contains(item.lineNo()))
                    .mapToLong(item -> item.unitPriceCent() * item.quantity())
                    .sum();
            // 按剩余行金额占比折算会员折扣（98 折 456 分摊到 6900 行即 138）。
            long recomputed = totalAmount > 0
                    ? BigDecimal.valueOf(candidate.discountAmountCent())
                            .multiply(BigDecimal.valueOf(remainingAmount))
                            .divide(BigDecimal.valueOf(totalAmount), 0, RoundingMode.DOWN)
                            .longValue()
                    : 0L;
            if (recomputed > 0) {
                adjusted.add(new PromotionCandidate(
                        candidate.discountCode(),
                        candidate.discountName(),
                        candidate.discountType(),
                        recomputed,
                        candidate.freightDiscount(),
                        candidate.coupon(),
                        candidate.couponNo(),
                        candidate.mutualGroupCode(),
                        candidate.stackable(),
                        candidate.itemOccupy(),
                        candidate.priority(),
                        remaining
                ));
            }
        }
        return adjusted;
    }

    private boolean memberCheckout(PromotionQuoteRequest request) {
        if (request.context() == null) {
            return true;        }
        String value = request.context().get("memberCheckout");
        return value == null || !"false".equalsIgnoreCase(value.trim());
    }

    private List<PromotionCouponView> toCouponViews(
            List<MemberCoupon> coupons,
            List<String> selectedCouponNos,
            PromotionPlan plan
    ) {
        List<String> selected = CollectionUtils.isEmpty(selectedCouponNos)
                ? appliedCouponNos(plan)
                : selectedCouponNos;
        return coupons.stream()
                .map(coupon -> new PromotionCouponView(
                        coupon.getCouponNo(),
                        coupon.getTemplateNo(),
                        coupon.getCouponName(),
                        coupon.getSceneType(),
                        coupon.getCouponType(),
                        coupon.getThresholdAmountCent(),
                        coupon.getDiscountAmountCent(),
                        coupon.getDiscountPercent(),
                        coupon.getMaxDiscountCent(),
                        coupon.getTargetScope(),
                        coupon.getTargetIds(),
                        coupon.getStatus(),
                        selected.contains(coupon.getCouponNo()),
                        coupon.getStatus() == CouponStatus.AVAILABLE ? "可用" : "当前状态不可用",
                        coupon.getValidEndAt(),
                        coupon.getStatus() == CouponStatus.AVAILABLE,
                        coupon.getStatus() == CouponStatus.AVAILABLE ? "" : "当前状态不可用",
                        coupon.getDiscountAmountCent(),
                        60,
                        coupon.getMutualGroupCode()
                ))
                .toList();
    }

    private List<String> appliedCouponNos(PromotionPlan plan) {
        if (plan == null) {
            return List.of();
        }
        return plan.appliedDiscounts().stream()
                .map(discount -> discount.couponNo() == null ? "" : discount.couponNo())
                .filter(couponNo -> !couponNo.isBlank())
                .toList();
    }

    private List<String> couponNos(StoredPromotionSnapshot snapshot) {
        return snapshot.getResponse().appliedDiscounts().stream()
                .map(discount -> discount.couponNo() == null ? "" : discount.couponNo())
                .filter(couponNo -> !couponNo.isBlank())
                .toList();
    }

    private long itemAmount(PromotionQuoteRequest request) {
        return request.items().stream().mapToLong(item -> item.unitPriceCent() * item.quantity()).sum();
    }

    private Optional<PromotionHolidayInfo> resolveHolidayInfo(PromotionSceneType sceneType, LocalDate bizDate) {
        Optional<PromotionHolidayInfo> cacheValue = holidayCache.find(sceneType, bizDate);
        if (cacheValue.isPresent()) {
            return cacheValue;
        }
        return dataRepository.findHoliday(sceneType, bizDate);
    }

    private List<PromotionHolidayInfo> resolveHolidayInfos(PromotionSceneType sceneType, List<LocalDate> bizDates) {
        return bizDates.stream()
                .map(date -> resolveHolidayInfo(sceneType, date))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<PromotionHolidayInfo> firstUnavailableHoliday(List<PromotionHolidayInfo> holidayInfos) {
        return holidayInfos.stream()
                .filter(info -> !info.promotionAvailable())
                .findFirst();
    }

    private List<LocalDate> businessDates(
            PromotionSceneType sceneType,
            LocalDate businessDate,
            LocalDate checkInDate,
            LocalDate checkOutDate
    ) {
        if (sceneType == PromotionSceneType.HOTEL
                && checkInDate != null
                && checkOutDate != null
                && checkOutDate.isAfter(checkInDate)) {
            List<LocalDate> dates = new ArrayList<>();
            LocalDate cursor = checkInDate;
            while (cursor.isBefore(checkOutDate) && dates.size() < 62) {
                dates.add(cursor);
                cursor = cursor.plusDays(1);
            }
            return dates;
        }
        return List.of(businessDate);
    }

    private LocalDate resolveBizDate(PromotionQuoteRequest request) {
        LocalDate contextDate = parseDate(request.context());
        if (contextDate != null) {
            return contextDate;
        }
        return request.items().stream()
                .map(item -> parseDate(item.attributes()))
                .filter(date -> date != null)
                .findFirst()
                .orElse(LocalDate.now());
    }

    private LocalDate resolveRequestDate(PromotionQuoteRequest request, String key) {
        LocalDate contextDate = parseDate(request.context(), key);
        if (contextDate != null) {
            return contextDate;
        }
        return request.items().stream()
                .map(item -> parseDate(item.attributes(), key))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private LocalDate firstDate(LocalDate... values) {
        for (LocalDate value : values) {
            if (value != null) {
                return value;
            }
        }
        return LocalDate.now(DEFAULT_ZONE);
    }

    private List<String> mergeIds(List<String> itemIds, List<String> skuIds) {
        return java.util.stream.Stream.of(itemIds, skuIds)
                .filter(list -> list != null && !list.isEmpty())
                .flatMap(List::stream)
                .flatMap(value -> java.util.Arrays.stream(value.split(",")))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
    }

    private List<String> quoteTargetIds(PromotionQuoteRequest request) {
        Set<String> result = new LinkedHashSet<>();
        if (request == null) {
            return List.of();
        }
        if (!CollectionUtils.isEmpty(request.items())) {
            for (PromotionQuoteItem item : request.items()) {
                addTargetId(result, item.itemId());
                addTargetId(result, item.categoryId());
                addTargetId(result, item.brandId());
                addTargetIds(result, item.attributes(),
                        "itemId",
                        "productId",
                        "productCode",
                        "spuId",
                        "skuId",
                        "sku_id",
                        "variantCode",
                        "roomTypeId",
                        "ratePlanId",
                        "hotelId",
                        "ticketProductCode",
                        "goodsCode"
                );
            }
        }
        addTargetIds(result, request.context(),
                "itemId",
                "productId",
                "productCode",
                "spuId",
                "skuId",
                "roomTypeId",
                "ratePlanId",
                "hotelId",
                "ticketProductCode"
        );
        return List.copyOf(result);
    }

    private void addTargetIds(Set<String> result, Map<String, String> values, String... keys) {
        if (CollectionUtils.isEmpty(values)) {
            return;
        }
        for (String key : keys) {
            addTargetId(result, values.get(key));
        }
    }

    private void addTargetId(Set<String> result, String value) {
        if (!StringUtils.hasText(value)) {
            return;
        }
        for (String item : value.split(",")) {
            if (StringUtils.hasText(item)) {
                result.add(item.trim());
            }
        }
    }

    private LocalDate parseDate(Map<String, String> context) {
        return parseDate(context, "visitDate", "checkInDate", "bizDate", "orderDate", "useDate");
    }

    private LocalDate parseDate(Map<String, String> context, String... keys) {
        if (CollectionUtils.isEmpty(context)) {
            return null;
        }
        for (String key : keys) {
            String value = context.get(key);
            if (value == null || value.isBlank()) {
                continue;
            }
            try {
                return LocalDate.parse(value);
            } catch (DateTimeParseException ex) {
                throw new BizException("PROMOTION_DATE_FORMAT_ERROR", "促销业务日期格式必须为 yyyy-MM-dd");
            }
        }
        return null;
    }

    private void assertRealScene(PromotionSceneType sceneType) {
        if (sceneType == PromotionSceneType.ALL) {
            throw new BizException("PROMOTION_SCENE_NOT_SUPPORTED", "ALL 仅用于控制台配置，不能用于促销试算");
        }
    }

    private String nextNo(String prefix) {
        if ("CP".equalsIgnoreCase(prefix)) {
            return BusinessNoGenerator.nextCouponNo();
        }
        return BusinessNoGenerator.nextTimeRandomNo(prefix);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("PROMOTION_SNAPSHOT_SERIALIZE_FAILED", "促销快照内容序列化失败");
        }
    }
}
