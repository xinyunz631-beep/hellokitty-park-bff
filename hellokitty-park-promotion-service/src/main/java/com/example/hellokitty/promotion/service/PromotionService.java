package com.example.hellokitty.promotion.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.domain.PromotionSnapshotStatus;
import com.example.hellokitty.promotion.dto.AvailableCouponsResponse;
import com.example.hellokitty.promotion.dto.PromotionConfirmRequest;
import com.example.hellokitty.promotion.dto.PromotionCouponView;
import com.example.hellokitty.promotion.dto.PromotionLockRequest;
import com.example.hellokitty.promotion.dto.PromotionLockResponse;
import com.example.hellokitty.promotion.dto.PromotionQuoteRequest;
import com.example.hellokitty.promotion.dto.PromotionQuoteResponse;
import com.example.hellokitty.promotion.dto.PromotionReleaseRequest;
import com.example.hellokitty.promotion.dto.PromotionSnapshotResponse;
import com.example.hellokitty.promotion.mapper.PromotionSnapshotMapper;
import com.example.hellokitty.promotion.repository.PromotionDataRepository;
import com.example.hellokitty.promotion.repository.PromotionHolidayCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 营销促销业务入口，由 BFF 通过内部 HTTP 调用。
 */
@Service
public class PromotionService {

    private static final Logger log = LoggerFactory.getLogger(PromotionService.class);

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
        OffsetDateTime bizTime = OffsetDateTime.now();
        LocalDate bizDate = resolveBizDate(request);
        PromotionHolidayInfo holidayInfo = resolveHolidayInfo(request.sceneType(), bizDate).orElse(null);
        if (holidayInfo != null && !holidayInfo.promotionAvailable()) {
            throw new BizException("PROMOTION_HOLIDAY_UNAVAILABLE",
                    "当前日期不允许使用促销：" + holidayInfo.holidayDate() + " " + holidayInfo.holidayName());
        }
        boolean holidayMode = holidayInfo != null;

        List<PromotionActivity> activities = dataRepository.findActivities(request.sceneType(), bizTime, holidayMode);
        List<PromotionCandidate> automaticCandidates = ruleEngine.evaluate(request, activities);
        List<MemberCoupon> availableCoupons = availableCoupons(
                request.userId(),
                request.sceneType(),
                itemAmount(request),
                bizTime,
                holidayMode
        );
        List<PromotionCandidate> couponCandidates = toCouponCandidates(request, availableCoupons);

        List<PromotionCandidate> candidates = new ArrayList<>(automaticCandidates);
        candidates.addAll(couponCandidates);

        PromotionPlan plan = optimizer.optimize(request, candidates);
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
    public AvailableCouponsResponse availableCoupons(PromotionSceneType sceneType, String userId, long orderAmountCent) {
        assertRealScene(sceneType);
        OffsetDateTime bizTime = OffsetDateTime.now();
        PromotionHolidayInfo holidayInfo = resolveHolidayInfo(sceneType, LocalDate.now()).orElse(null);
        if (holidayInfo != null && !holidayInfo.promotionAvailable()) {
            return new AvailableCouponsResponse(sceneType, userId, List.of());
        }
        List<MemberCoupon> coupons = availableCoupons(userId, sceneType, orderAmountCent, bizTime, holidayInfo != null);
        return new AvailableCouponsResponse(sceneType, userId, toCouponViews(coupons, List.of(), null));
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
     */
    @Transactional
    public PromotionSnapshotResponse confirm(PromotionConfirmRequest request) {
        StoredPromotionSnapshot snapshot = lockedSnapshot(request.promotionSnapshotNo(), request.orderNo(), request.userId());
        couponNos(snapshot).forEach(couponNo -> dataRepository.useCoupon(couponNo, request.orderNo()));
        snapshot.setStatus(PromotionSnapshotStatus.USED);
        snapshotMapper.updateStatus(
                request.promotionSnapshotNo(),
                request.orderNo(),
                PromotionSnapshotStatus.LOCKED.name(),
                PromotionSnapshotStatus.USED.name(),
                null
        );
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
        StoredPromotionSnapshot snapshot = snapshots.get(promotionSnapshotNo);
        if (snapshot == null) {
            snapshot = loadSnapshot(promotionSnapshotNo).orElse(null);
            if (snapshot != null) {
                snapshots.put(promotionSnapshotNo, snapshot);
            }
        }
        if (snapshot == null || snapshot.getStatus() != PromotionSnapshotStatus.LOCKED) {
            throw new BizException("PROMOTION_SNAPSHOT_NOT_LOCKED", "促销快照不存在或未锁定");
        }
        if (!snapshot.getOrderNo().equals(orderNo)) {
            throw new BizException("PROMOTION_ORDER_NOT_MATCH", "促销快照订单号不匹配");
        }
        assertSnapshotUser(snapshot, userId);
        return snapshot;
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
            boolean holidayMode
    ) {
        return dataRepository.findCoupons(userId, sceneType, orderAmountCent, bizTime, holidayMode);
    }

    private List<PromotionCandidate> toCouponCandidates(PromotionQuoteRequest request, List<MemberCoupon> availableCoupons) {
        List<String> selectedCouponNos = CollectionUtils.isEmpty(request.selectedCouponNos())
                ? availableCoupons.stream().map(MemberCoupon::getCouponNo).toList()
                : request.selectedCouponNos();
        if (!CollectionUtils.isEmpty(request.selectedCouponNos())) {
            for (String couponNo : selectedCouponNos) {
                boolean exists = availableCoupons.stream().anyMatch(coupon -> coupon.getCouponNo().equals(couponNo));
                if (!exists) {
                    throw new BizException("PROMOTION_COUPON_NOT_AVAILABLE", "选择的优惠券不可用");
                }
            }
        }
        return availableCoupons.stream()
                .filter(coupon -> selectedCouponNos.contains(coupon.getCouponNo()))
                .map(coupon -> new PromotionCandidate(
                        coupon.getCouponNo(),
                        coupon.getCouponName(),
                        "COUPON_AMOUNT",
                        coupon.getDiscountAmountCent(),
                        false,
                        true,
                        coupon.getCouponNo(),
                        coupon.getMutualGroupCode(),
                        coupon.isStackable(),
                        false,
                        60,
                        List.of()
                ))
                .toList();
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
                        coupon.getThresholdAmountCent(),
                        coupon.getDiscountAmountCent(),
                        coupon.getStatus(),
                        selected.contains(coupon.getCouponNo()),
                        coupon.getStatus() == CouponStatus.AVAILABLE ? "可用" : "当前状态不可用",
                        coupon.getValidEndAt()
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

    private LocalDate parseDate(Map<String, String> context) {
        if (CollectionUtils.isEmpty(context)) {
            return null;
        }
        for (String key : List.of("visitDate", "checkInDate", "bizDate", "orderDate", "useDate")) {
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
        String date = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        return prefix + date + random;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("PROMOTION_SNAPSHOT_SERIALIZE_FAILED", "促销快照内容序列化失败");
        }
    }
}
