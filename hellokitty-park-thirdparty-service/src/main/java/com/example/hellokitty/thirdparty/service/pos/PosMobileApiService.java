package com.example.hellokitty.thirdparty.service.pos;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveRequest;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionRequest;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.client.member.PosMemberClient;
import com.example.hellokitty.thirdparty.client.promotion.PosPromotionClient;
import com.example.hellokitty.thirdparty.client.shenda.ShendaMobileApiClient;
import com.example.hellokitty.thirdparty.config.pos.PosMobileApiProperties;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.thirdparty.repository.PosMobileApiSessionRepository;
import com.example.hellokitty.thirdparty.repository.PosMobileOrderRecord;
import com.example.hellokitty.thirdparty.repository.PosMobileOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * POS 旧 CRM mobileapi 兼容服务。
 */
@Service
public class PosMobileApiService {

    private static final Logger log = LoggerFactory.getLogger(PosMobileApiService.class);

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final DateTimeFormatter SHENDA_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final Pattern LEGACY_RETURN_BILL_PATTERN = Pattern.compile("^(.+)_([2-9]\\d*)$");

    private final PosMobileApiProperties properties;

    private final PosMobileApiSessionRepository sessionRepository;

    private final PosMobileOrderRepository orderRepository;

    private final PosMemberClient memberClient;

    private final PosPromotionClient promotionClient;

    private final ShendaMobileApiClient shendaMobileApiClient;

    private final PosMobileRequestMapper requestMapper;

    private final PosMemberClientExceptionTranslator memberExceptionTranslator;

    public PosMobileApiService(
            PosMobileApiProperties properties,
            PosMobileApiSessionRepository sessionRepository,
            PosMobileOrderRepository orderRepository,
            PosMemberClient memberClient,
            PosPromotionClient promotionClient,
            ShendaMobileApiClient shendaMobileApiClient,
            PosMobileRequestMapper requestMapper,
            PosMemberClientExceptionTranslator memberExceptionTranslator
    ) {
        this.properties = properties;
        this.sessionRepository = sessionRepository;
        this.orderRepository = orderRepository;
        this.memberClient = memberClient;
        this.promotionClient = promotionClient;
        this.shendaMobileApiClient = shendaMobileApiClient;
        this.requestMapper = requestMapper;
        this.memberExceptionTranslator = memberExceptionTranslator;
    }

    public Map<String, Object> login(MultiValueMap<String, String> form) {
        ensureEnabled();
        String username = requireText(first(form, "USERNAME"), "USERNAME 不能为空");
        String password = requireText(first(form, "PASSWORD"), "PASSWORD 不能为空");
        if (!username.equals(properties.getUsername())
                || !PosMobileHash.sha256(password).equalsIgnoreCase(defaultText(properties.getPasswordSha256()))) {
            throw new BizException("POS_LOGIN_FAILED", "用户名或密码错误");
        }
        String token = nextExternalLoginKey();
        sessionRepository.save(
                PosMobileHash.sha256(token),
                username,
                OffsetDateTime.now().plus(properties.getTokenTtl())
        );
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("cors.isCorsRequest", false);
        response.put("_TOKEN_", token);
        response.put("_AUTO_LOGIN_LOGOUT_", true);
        response.put("externalLoginKey", token);
        response.put("_LOGIN_PASSED_", "TRUE");
        log.info("thirdparty.pos.mobileapi.login.success username={}", username);
        return response;
    }

    public Map<String, Object> tryCalcOrder(MultiValueMap<String, String> form) {
        authenticate(form);
        CrmMemberCodeResolveView member = resolveMember(first(form, "partyId"));
        List<PosMobileProductLine> lines = requestMapper.parseTryCalcResponseProductInfo(
                first(form, "productInfo"),
                first(form, "storeType")
        );
        if (lines.stream().allMatch(line -> line.quantity() < 0)) {
            Optional<PosMobileOrderRecord> originalOrder = findLegacyReturnOrder(form, member, lines);
            if (originalOrder.isPresent()) {
                return legacyReturnQuoteResponse(originalOrder.get());
            }
        }
        Map<String, Object> quote = quote(form, member, true);
        return quoteResponse(form, member, quote, true);
    }

    public Map<String, Object> confirmOrder(MultiValueMap<String, String> form) {
        authenticate(form);
        String orderId = requireText(first(form, "billNum"), "billNum 不能为空");
        Map<String, Object> existingResponse = orderRepository.findOrder(orderId)
                .map(PosMobileOrderRecord::confirmResponse)
                .orElse(Map.of());
        if (!existingResponse.isEmpty()) {
            return existingResponse;
        }
        List<PosMobileProductLine> lines = requestMapper.parseTryCalcResponseProductInfo(
                first(form, "productInfo"),
                first(form, "storeType")
        );
        if (lines.stream().anyMatch(line -> line.quantity() < 0)) {
            if (lines.stream().anyMatch(line -> line.quantity() > 0)) {
                throw new BizException("POS_PRODUCT_INFO_INVALID", "退单商品数量必须全部小于 0");
            }
            return confirmLegacyReturn(form, orderId);
        }
        return confirmNewOrder(form, orderId);
    }

    public Map<String, Object> tryCalcReturnGoods(MultiValueMap<String, String> form) {
        authenticate(form);
        String orderId = requireText(first(form, "orderId"), "orderId 不能为空");
        PosMobileOrderRecord order = orderRepository.findOrder(orderId)
                .orElseThrow(() -> new BizException("POS_ORDER_NOT_FOUND", "订单不存在"));
        return returnQuoteResponse(order, first(form, "productInfo"));
    }

    public Map<String, Object> confirmReturnGoods(MultiValueMap<String, String> form) {
        authenticate(form);
        String orderId = requireText(first(form, "orderId"), "orderId 不能为空");
        String productInfo = requireText(first(form, "productInfo"), "productInfo 不能为空");
        String requestHash = PosMobileHash.sha256(orderId + "|" + productInfo);
        return orderRepository.findReturnResponse(requestHash)
                .orElseGet(() -> confirmNewReturn(orderId, productInfo, requestHash));
    }

    private Map<String, Object> confirmNewOrder(MultiValueMap<String, String> form, String orderId) {
        CrmMemberCodeResolveView member = resolveMember(first(form, "partyId"));
        Map<String, Object> quote = quote(form, member);
        Map<String, Object> posQuote = quoteResponse(form, member, quote);
        long usedCardCoinCent = amountCentOrZero(posQuote.get("yetCardCoin"));
        String quoteSnapshotNo = requireText(text(quote.get("quoteSnapshotNo")), "促销试算快照为空");
        Map<String, Object> lock = requireOk(promotionClient.lock(Map.of(
                "userId", member.externalUserId(),
                "quoteSnapshotNo", quoteSnapshotNo,
                "orderNo", orderId
        )), "POS_PROMOTION_LOCK_FAILED");
        String promotionSnapshotNo = requireText(text(lock.get("promotionSnapshotNo")), "促销锁定快照为空");
        CrmPosKcoinTransactionView kcoinDebit = null;
        try {
            if (usedCardCoinCent > 0L) {
                kcoinDebit = debitKcoin(member, orderId, quoteSnapshotNo, usedCardCoinCent);
            }
            requireOk(promotionClient.confirm(Map.of(
                    "userId", member.externalUserId(),
                    "promotionSnapshotNo", promotionSnapshotNo,
                    "orderNo", orderId,
                    "payNo", orderId
            )), "POS_PROMOTION_CONFIRM_FAILED");
            uploadPosRedemptionCouponBillIfNecessary(form, member, quote, orderId);
        } catch (RuntimeException exception) {
            compensatePosRedemptionCouponAfterShendaFailure(member, quote, orderId, exception);
            if (kcoinDebit != null) {
                compensateKcoinAfterConfirmFailure(member, orderId, quoteSnapshotNo, usedCardCoinCent, exception);
            }
            throw exception;
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("_EVENT_MESSAGE_", "下单成功");
        response.put("orderId", orderId);
        response.put("cardCoin", yuan(usedCardCoinCent));
        if (kcoinDebit != null) {
            response.put("kcoinBalanceAfter", yuan(kcoinDebit.afterBalanceCent()));
        }
        orderRepository.saveOrder(new PosMobileOrderRecord(
                orderId,
                member.memberNo(),
                member.externalUserId(),
                first(form, "partyId"),
                first(form, "productStoreId"),
                first(form, "storeType"),
                quoteSnapshotNo,
                promotionSnapshotNo,
                first(form, "productInfo"),
                posQuote,
                response
        ));
        log.info("thirdparty.pos.mobileapi.confirm-order.success orderId={}", orderId);
        return response;
    }

    private Map<String, Object> confirmNewReturn(String orderId, String productInfo, String requestHash) {
        PosMobileOrderRecord order = orderRepository.findOrder(orderId)
                .orElseThrow(() -> new BizException("POS_ORDER_NOT_FOUND", "订单不存在"));
        Map<String, Object> response = returnQuoteResponse(order, productInfo);
        String returnId = "RET" + System.currentTimeMillis();
        Map<String, Object> refundRequest = new LinkedHashMap<>();
        refundRequest.put("userId", order.userId());
        refundRequest.put("orderNo", orderId);
        refundRequest.put("refundNo", returnId);
        refundRequest.put("refundAmountCent", amountCent(response.get("nowReturnAmount")));
        refundRequest.put("refundType", "Y".equals(response.get("isFull")) ? "FULL" : "PARTIAL");
        refundRequest.put("idempotencyKey", requestHash);
        refundRequest.put("reason", "POS 退货");
        Map<String, Object> refundResult = requireOk(
                promotionClient.refundReturnCoupons(refundRequest),
                "POS_PROMOTION_REFUND_RETURN_FAILED"
        );
        applyRefundReturnResult(response, refundResult);
        long returnedCardCoinCent = amountCentOrZero(response.get("cardCoin"));
        if (returnedCardCoinCent > 0L) {
            CrmPosKcoinTransactionView kcoinRefund = refundKcoin(
                    order,
                    returnId,
                    returnedCardCoinCent
            );
            response.put("kcoinBalanceAfter", yuan(kcoinRefund.afterBalanceCent()));
        }
        response.put("returnId", returnId);
        response.put("_EVENT_MESSAGE_", "退货成功！");
        orderRepository.saveReturn(returnId, orderId, requestHash, productInfo, response);
        log.info("thirdparty.pos.mobileapi.return.success orderId={} returnId={}", orderId, returnId);
        return response;
    }

    /**
     * 老 POS 不调用 confirmReturnGoods，而是用新流水号继续调用 confirmOrder，
     * 并以负数量表示对同一笔原单做退货。
     */
    private Map<String, Object> confirmLegacyReturn(MultiValueMap<String, String> form, String returnBillNo) {
        String productInfo = requireText(first(form, "productInfo"), "productInfo 不能为空");
        CrmMemberCodeResolveView member = resolveMember(first(form, "partyId"));
        List<PosMobileProductLine> lines = requestMapper.parseTryCalcResponseProductInfo(
                productInfo,
                first(form, "storeType")
        );
        String originalOrderId = legacyOriginalOrderId(form, returnBillNo, member, lines);
        String requestHash = PosMobileHash.sha256(
                "legacy-confirm-order|" + returnBillNo + "|" + originalOrderId + "|" + productInfo
        );
        return orderRepository.findReturnResponse(requestHash)
                .orElseGet(() -> confirmNewReturn(originalOrderId, productInfo, requestHash));
    }

    private String legacyOriginalOrderId(MultiValueMap<String, String> form,
                                         String returnBillNo,
                                         CrmMemberCodeResolveView member,
                                         List<PosMobileProductLine> lines) {
        String explicitOrderId = firstNonBlank(
                first(form, "orderId"),
                first(form, "originalOrderId"),
                first(form, "sourceOrderId")
        );
        if (StringUtils.hasText(explicitOrderId)) {
            return explicitOrderId;
        }
        Optional<PosMobileOrderRecord> originalOrder = findLegacyReturnOrder(form, member, lines);
        if (originalOrder.isPresent()) {
            return originalOrder.get().orderId();
        }
        Matcher matcher = LEGACY_RETURN_BILL_PATTERN.matcher(returnBillNo);
        if (matcher.matches()) {
            return matcher.group(1) + "_1";
        }
        throw new BizException("POS_ORIGINAL_ORDER_ID_REQUIRED", "旧 POS 退单无法识别原订单号");
    }

    private Optional<PosMobileOrderRecord> findLegacyReturnOrder(MultiValueMap<String, String> form,
                                                                  CrmMemberCodeResolveView member,
                                                                  List<PosMobileProductLine> returnLines) {
        return orderRepository.findRecentUnreturnedOrders(
                        member.externalUserId(),
                        defaultText(first(form, "productStoreId")),
                        defaultText(first(form, "storeType"))
                ).stream()
                .filter(order -> matchesLegacyReturnProducts(order, returnLines))
                .findFirst();
    }

    private boolean matchesLegacyReturnProducts(PosMobileOrderRecord order,
                                                List<PosMobileProductLine> returnLines) {
        List<PosMobileProductLine> originalLines;
        try {
            originalLines = requestMapper.parseProductInfo(order.productInfo(), order.storeType());
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.mobileapi.return.match.skip orderId={} reason=invalid-original-product-info",
                    order.orderId());
            return false;
        }
        Map<String, Integer> originalQuantities = productQuantities(originalLines, false);
        Map<String, Integer> returnQuantities = productQuantities(returnLines, true);
        return returnQuantities.entrySet().stream()
                .allMatch(entry -> originalQuantities.getOrDefault(entry.getKey(), 0) >= entry.getValue());
    }

    private Map<String, Integer> productQuantities(List<PosMobileProductLine> lines, boolean absoluteQuantity) {
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (PosMobileProductLine line : lines) {
            int quantity = absoluteQuantity && line.quantity() < 0
                    ? Math.negateExact(line.quantity())
                    : line.quantity();
            String key = normalizeShendaGoodsCode(line.productId()) + "|" + line.unitPriceCent();
            quantities.merge(key, quantity, Math::addExact);
        }
        return quantities;
    }

    private Map<String, Object> legacyReturnQuoteResponse(PosMobileOrderRecord order) {
        Map<String, Object> response = new LinkedHashMap<>(order.quoteResponse());
        long legacyActualPaidCent = legacyDuplicateCouponActualPaidCent(order);
        for (String field : List.of(
                "productAmount",
                "favorable",
                "amount",
                "yetActCoin",
                "yetCardCoin",
                "KCoinOffsetAmount",
                "actCoin",
                "cardCoin"
        )) {
            if (response.containsKey(field)) {
                response.put(field, yuan(-Math.abs(amountCentOrZero(response.get(field)))));
            }
        }
        if (legacyActualPaidCent >= 0L) {
            long productAmountCent = Math.abs(amountCentOrZero(order.quoteResponse().get("productAmount")));
            response.put("favorable", yuan(-Math.max(0L, productAmountCent - legacyActualPaidCent)));
            response.put("amount", yuan(-legacyActualPaidCent));
        }
        Map<String, Long> originalUnitPriceByLine = originalUnitPriceByLine(order);
        response.put("productPromoCodeList", normalizeCouponCodeProtocol(
                order.quoteResponse().get("productPromoCodeList")
        ));
        response.put("productPromoCode", normalizeCouponCodeProtocol(
                order.quoteResponse().get("productPromoCode")
        ));
        List<Map<String, Object>> productList = new ArrayList<>();
        for (Map<String, Object> original : listValue(order.quoteResponse().get("productList"))) {
            Map<String, Object> item = new LinkedHashMap<>(original);
            item.put("quantity", -Math.abs(intValue(original.get("quantity"), 0)));
            item.put("itemAmount", yuan(-Math.abs(amountCentOrZero(original.get("itemAmount")))));
            Long originalUnitPriceCent = originalUnitPriceByLine.get(text(original.get("shendaRowNo")));
            if (originalUnitPriceCent != null) {
                item.put("price", yuan(Math.abs(originalUnitPriceCent)));
            }
            productList.add(item);
        }
        if (legacyActualPaidCent >= 0L) {
            redistributeAmounts(productList, "itemAmount", legacyActualPaidCent, true);
            log.info("thirdparty.pos.mobileapi.return.legacy-duplicate-coupon orderId={} actualPaidCent={}",
                    order.orderId(), legacyActualPaidCent);
        }
        response.put("productList", productList);
        return response;
    }

    /**
     * 历史订单的商品快照曾把折后单价写入 price，退款展示时从原始 productInfo 恢复商品原单价。
     */
    private Map<String, Long> originalUnitPriceByLine(PosMobileOrderRecord order) {
        Map<String, Long> prices = new LinkedHashMap<>();
        try {
            for (PosMobileProductLine line : requestMapper.parseProductInfo(order.productInfo(), order.storeType())) {
                prices.put(line.lineNo(), line.unitPriceCent());
            }
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.mobileapi.return.price.skip orderId={} reason=invalid-original-product-info",
                    order.orderId());
        }
        return prices;
    }

    /**
     * 券优惠已包含在 amount/itemAmount 中，已选券只保留券码身份信息，避免 POS 再作为线上优惠支付一次。
     */
    private List<Map<String, Object>> normalizeCouponCodeProtocol(Object value) {
        List<Map<String, Object>> coupons = new ArrayList<>();
        for (Map<String, Object> original : listValue(value)) {
            Map<String, Object> coupon = new LinkedHashMap<>(original);
            coupon.put("productPromoRuleId", "00001");
            coupon.put("promoCodeType", 2);
            coupon.remove("price");
            coupon.put("value", yuan(0L));
            coupons.add(coupon);
        }
        return coupons;
    }

    private Map<String, Object> quote(MultiValueMap<String, String> form, CrmMemberCodeResolveView member) {
        return quote(form, member, false);
    }

    private Map<String, Object> quote(MultiValueMap<String, String> form, CrmMemberCodeResolveView member,
                                      boolean normalizeReturnQuantity) {
        return requireOk(
                promotionClient.quote(normalizeReturnQuantity
                        ? requestMapper.toTryCalcQuotePayload(form, member)
                        : requestMapper.toQuotePayload(form, member)),
                "POS_PROMOTION_QUOTE_FAILED"
        );
    }

    private void uploadPosRedemptionCouponBillIfNecessary(MultiValueMap<String, String> form,
                                                           CrmMemberCodeResolveView member,
                                                           Map<String, Object> quote,
                                                           String orderId) {
        Map<String, Object> coupon = selectedPosRedemptionCoupon(quote);
        if (coupon == null) {
            return;
        }
        PosMobileProductLine productLine = redemptionProductLine(form, coupon);
        String goodsCode = productLine == null ? "" : normalizeShendaGoodsCode(productLine.productId());
        long amountCent = productLine == null ? 0L : productLine.unitPriceCent();
        if (!StringUtils.hasText(goodsCode) || amountCent <= 0L) {
            log.warn("thirdparty.pos.mobileapi.shenda.skip orderId={} memberNo={} couponNo={} reason=missing-product-or-original-price",
                    orderId, member.memberNo(), text(coupon.get("couponNo")));
            return;
        }
        ShendaBillUploadRequest request = shendaBillRequest(form, orderId, goodsCode, amountCent);
        ShendaMobileApiResponse response = shendaMobileApiClient.uploadBill(request);
        if (!shendaAccepted(response)) {
            throw new BizException("POS_SHENDA_BILL_UPLOAD_FAILED", shendaErrorMessage(response));
        }
        log.info("thirdparty.pos.mobileapi.shenda.upload.success orderId={} couponNo={} goodsCode={} amountCent={}",
                orderId, text(coupon.get("couponNo")), goodsCode, amountCent);
    }

    private ShendaBillUploadRequest shendaBillRequest(MultiValueMap<String, String> form,
                                                      String orderId,
                                                      String goodsCode,
                                                      long amountCent) {
        String timestamp = SHENDA_TIME_FORMATTER.format(LocalDateTime.now());
        String locationCode = firstNonBlank(
                first(form, "shendaLocationCode"),
                first(form, "locationCode"),
                first(form, "storeCode"),
                first(form, "merchantId"),
                first(form, "productStoreId"),
                properties.getShendaLocationCode()
        );
        String storageCode = firstNonBlank(
                first(form, "shendaStorageCode"),
                first(form, "storageCode"),
                first(form, "warehouseId"),
                properties.getShendaStorageCode(),
                locationCode
        );
        String amount = yuan(amountCent).toPlainString();
        Map<String, Object> goods = new LinkedHashMap<>();
        goods.put("goodscode", goodsCode);
        goods.put("GoodsCount", 1);
        goods.put("sellprice", amount);
        goods.put("rebate", "0.00");
        goods.put("PaySum", amount);
        Map<String, Object> pay = new LinkedHashMap<>();
        pay.put("PayTypeCode", "25");
        pay.put("PaySum", amount);
        return new ShendaBillUploadRequest(
                timestamp,
                orderId,
                timestamp,
                locationCode,
                storageCode,
                List.of(goods),
                List.of(pay)
        );
    }

    private Map<String, Object> selectedPosRedemptionCoupon(Map<String, Object> quote) {
        for (Map<String, Object> coupon : listValue(quote.get("availableCoupons"))) {
            if (Boolean.TRUE.equals(coupon.get("selected"))
                    && "GIFT".equalsIgnoreCase(text(coupon.get("couponType")))) {
                return coupon;
            }
        }
        return null;
    }

    private PosMobileProductLine redemptionProductLine(MultiValueMap<String, String> form,
                                                        Map<String, Object> coupon) {
        List<PosMobileProductLine> lines = requestMapper.parseProductInfo(
                first(form, "productInfo"),
                first(form, "storeType")
        );
        List<String> targetIds = stringListValue(firstNonNull(
                coupon.get("targetIds"),
                coupon.get("applicableObjectIds"),
                coupon.get("applicableProductIds"),
                coupon.get("productIds")
        ));
        return lines.stream()
                .filter(line -> targetIds.stream().map(this::normalizeShendaGoodsCode)
                        .anyMatch(targetId -> targetId.equals(normalizeShendaGoodsCode(line.productId()))))
                .findFirst()
                .orElseGet(() -> lines.stream().findFirst().orElse(null));
    }

    private void compensatePosRedemptionCouponAfterShendaFailure(CrmMemberCodeResolveView member,
                                                                 Map<String, Object> quote,
                                                                 String orderId,
                                                                 RuntimeException cause) {
        List<String> couponNos = selectedCouponNos(quote);
        if (couponNos.isEmpty()) {
            return;
        }
        Map<String, Object> refundRequest = new LinkedHashMap<>();
        refundRequest.put("userId", member.externalUserId());
        refundRequest.put("orderNo", orderId);
        refundRequest.put("refundNo", orderId + "-SHENDA-FAILED");
        refundRequest.put("couponNos", couponNos);
        refundRequest.put("refundAmountCent", quote == null ? 0L : longValue(quote.get("discountAmountCent"), 0L));
        refundRequest.put("refundType", "FULL");
        refundRequest.put("idempotencyKey", orderId + "-shenda-failed");
        refundRequest.put("reason", "POS 兑换券深大上报失败自动退券");
        try {
            ApiResponse<Map<String, Object>> response = promotionClient.refundReturnCoupons(refundRequest);
            if (response == null || !response.success()) {
                log.warn("thirdparty.pos.mobileapi.shenda.compensate-coupon.failed orderId={} couponNos={} message={} cause={}",
                        orderId, couponNos, response == null ? "empty response" : response.message(), cause.getMessage());
            }
        } catch (RuntimeException compensationException) {
            log.warn("thirdparty.pos.mobileapi.shenda.compensate-coupon.exception orderId={} couponNos={} cause={} error={}",
                    orderId, couponNos, cause.getMessage(), compensationException.getMessage(), compensationException);
        }
    }

    private List<String> selectedCouponNos(Map<String, Object> quote) {
        List<String> couponNos = new ArrayList<>();
        for (Map<String, Object> coupon : listValue(quote.get("availableCoupons"))) {
            if (Boolean.TRUE.equals(coupon.get("selected")) && StringUtils.hasText(text(coupon.get("couponNo")))) {
                couponNos.add(text(coupon.get("couponNo")));
            }
        }
        return couponNos;
    }

    private Map<String, Object> quoteResponse(MultiValueMap<String, String> form,
                                              CrmMemberCodeResolveView member,
                                              Map<String, Object> quote) {
        return quoteResponse(form, member, quote, false);
    }

    private Map<String, Object> quoteResponse(MultiValueMap<String, String> form,
                                              CrmMemberCodeResolveView member,
                                              Map<String, Object> quote,
                                              boolean preserveReturnSign) {
        List<PosMobileProductLine> lines = preserveReturnSign
                ? requestMapper.parseTryCalcResponseProductInfo(first(form, "productInfo"), first(form, "storeType"))
                : requestMapper.parseProductInfo(first(form, "productInfo"), first(form, "storeType"));
        boolean returnCalculation = lines.stream().anyMatch(line -> line.quantity() < 0);
        Map<String, Allocation> allocations = allocations(quote);
        Map<String, Object> response = new LinkedHashMap<>();
        long productAmountCent = Math.abs(longValue(
                quote.get("originalAmountCent"),
                Math.abs(sumOriginalAmount(lines))
        ));
        long discountAmountCent = Math.abs(longValue(quote.get("discountAmountCent"), 0L));
        long payableAmountCent = Math.abs(longValue(
                quote.get("payableAmountCent"),
                Math.max(0, productAmountCent - discountAmountCent)
        ));
        Map<String, Object> balance = kcoinBalance(member);
        long availableCardCoinCent = availableCardCoinCent(balance);
        long availableActCoinCent = availableActivityCoinCent(balance);
        long usableCardCoinCent = Math.min(Math.max(0L, payableAmountCent), availableCardCoinCent);
        long usedCardCoinCent = Math.min(
                requestedAmountCent(form, "cardCoin", "yetCardCoin", "KCoinOffsetAmount", "useCardCoin"),
                usableCardCoinCent
        );
        long usedActCoinCent = Math.min(
                requestedAmountCent(form, "actCoin", "yetActCoin", "useActCoin"),
                Math.min(availableActCoinCent, Math.max(0L, payableAmountCent - usedCardCoinCent))
        );
        long cashPayableAmountCent = Math.max(0L, payableAmountCent - usedCardCoinCent - usedActCoinCent);
        response.put("cors.isCorsRequest", false);
        response.put("favorable", yuan(signedAmount(discountAmountCent, returnCalculation)));
        response.put("checkOutPaymentId", paymentMethodId(usedActCoinCent, usedCardCoinCent));
        response.put("availActCoin", yuan(availableActCoinCent));
        response.put("availCardCoin", yuan(availableCardCoinCent));
        response.put("yetActCoin", yuan(signedAmount(usedActCoinCent, returnCalculation)));
        response.put("yetCardCoin", yuan(signedAmount(usedCardCoinCent, returnCalculation)));
        response.put("amount", yuan(signedAmount(cashPayableAmountCent, returnCalculation)));
        response.put("paymentMethodList", paymentMethodList());
        response.put("paymentMethod", paymentMethod(usedActCoinCent, usedCardCoinCent));
        response.put("productPromoCodeList", couponList(quote, false));
        response.put("usePromoList", usePromoList(quote));
        response.put("partyMessage", partyMessage(member));
        response.put("productPromoCode", couponList(quote, true));
        response.put("canUseKCoin", yuan(usableCardCoinCent));
        response.put("productAmount", yuan(signedAmount(productAmountCent, returnCalculation)));
        response.put("KCoinOffsetAmount", yuan(signedAmount(usedCardCoinCent, returnCalculation)));
        response.put("actCoin", yuan(signedAmount(usedActCoinCent, returnCalculation)));
        response.put("cardCoin", yuan(signedAmount(usedCardCoinCent, returnCalculation)));
        response.put("productList", productList(lines, allocations));
        return response;
    }

    private Map<String, Object> returnQuoteResponse(PosMobileOrderRecord order, String productInfo) {
        List<ReturnLine> returnLines = parseReturnLines(productInfo);
        List<Map<String, Object>> productList = listValue(order.quoteResponse().get("productList"));
        long orderPayableCent = productList.stream()
                .mapToLong(item -> amountCentOrZero(item.get("itemAmount")))
                .sum();
        Map<String, Map<String, Object>> originalByLine = new LinkedHashMap<>();
        for (Map<String, Object> item : productList) {
            originalByLine.put(text(item.get("shendaRowNo")), item);
        }
        long exactCent = 0L;
        List<Map<String, Object>> refundList = new ArrayList<>();
        Map<String, Integer> returnedQuantityByLine = new LinkedHashMap<>();
        for (ReturnLine returnLine : returnLines) {
            Map<String, Object> original = originalByLine.get(returnLine.lineNo());
            if (original == null) {
                original = productList.stream()
                        .filter(item -> returnLine.productId().equals(text(item.get("productId"))))
                        .findFirst()
                            .orElseThrow(() -> new BizException("POS_RETURN_PRODUCT_NOT_FOUND", "退货商品不存在"));
            }
            if (returnLine.quantity() <= 0) {
                throw new BizException("POS_RETURN_PRODUCT_INFO_INVALID", "退货数量必须大于 0");
            }
            String originalLineNo = text(original.get("shendaRowNo"));
            int originalQuantity = intValue(original.get("quantity"), returnLine.quantity());
            long lineAmountCent = amountCent(original.get("itemAmount"));
            long refundCent = BigDecimal.valueOf(lineAmountCent)
                    .divide(BigDecimal.valueOf(originalQuantity), 0, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(returnLine.quantity()))
                    .longValue();
            exactCent += refundCent;
            returnedQuantityByLine.merge(originalLineNo, returnLine.quantity(), Integer::sum);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("shendaRowNo", originalLineNo);
            item.put("amount", yuan(refundCent));
            item.put("quantity", returnLine.quantity());
            item.put("productId", returnLine.productId());
            refundList.add(item);
        }
        boolean full = !originalByLine.isEmpty() && originalByLine.entrySet().stream()
                .allMatch(entry -> returnedQuantityByLine.getOrDefault(entry.getKey(), 0)
                        >= intValue(entry.getValue().get("quantity"), 0));
        long roundedCent = full
                ? exactCent
                : BigDecimal.valueOf(exactCent)
                        .movePointLeft(2)
                        .setScale(0, RoundingMode.DOWN)
                        .movePointRight(2)
                        .longValue();
        long legacyActualPaidCent = legacyDuplicateCouponActualPaidCent(order);
        if (full && legacyActualPaidCent >= 0L) {
            roundedCent = legacyActualPaidCent;
            redistributeAmounts(refundList, "amount", roundedCent, false);
            log.info("thirdparty.pos.mobileapi.return.legacy-duplicate-coupon orderId={} actualPaidCent={}",
                    order.orderId(), roundedCent);
        }
        long returnedActCoinCent = proportionalAmountCent(
                roundedCent,
                amountCentOrZero(order.quoteResponse().get("yetActCoin")),
                orderPayableCent
        );
        long returnedCardCoinCent = proportionalAmountCent(
                roundedCent,
                amountCentOrZero(order.quoteResponse().get("yetCardCoin")),
                orderPayableCent
        );
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("cors.isCorsRequest", false);
        response.put("nowReturnAmount", yuan(roundedCent));
        response.put("coupon", BigDecimal.ZERO);
        response.put("orderId", order.orderId());
        response.put("refundList", refundList);
        response.put("actCoin", yuan(returnedActCoinCent));
        response.put("totalAmount", yuan(roundedCent));
        response.put("adjustment", yuan(exactCent - roundedCent));
        response.put("cardCoin", yuan(returnedCardCoinCent));
        response.put("isFull", full ? "Y" : "N");
        return response;
    }

    /**
     * 2026-07-13 之前的 POS 返回同时在 amount 中计入券优惠、又在 productPromoCode.price 中返回券金额，
     * 旧 POS 会再次扣减并向下抹到整元。仅识别带该旧快照痕迹且未使用卡币/活动币的订单。
     */
    private long legacyDuplicateCouponActualPaidCent(PosMobileOrderRecord order) {
        Map<String, Object> quoteResponse = order.quoteResponse();
        if (amountCentOrZero(quoteResponse.get("yetActCoin")) != 0L
                || amountCentOrZero(quoteResponse.get("yetCardCoin")) != 0L) {
            return -1L;
        }
        long duplicateCouponCent = listValue(quoteResponse.get("productPromoCode")).stream()
                .mapToLong(coupon -> Math.max(0L, amountCentOrZero(coupon.get("price"))))
                .sum();
        if (duplicateCouponCent <= 0L) {
            return -1L;
        }
        if (!quoteResponse.containsKey("amount")) {
            return -1L;
        }
        long quotedPayableCent = Math.abs(amountCentOrZero(quoteResponse.get("amount")));
        return Math.max(0L, quotedPayableCent - duplicateCouponCent) / 100L * 100L;
    }

    private void redistributeAmounts(
            List<Map<String, Object>> items,
            String amountField,
            long totalCent,
            boolean negative
    ) {
        if (items.isEmpty()) {
            return;
        }
        long totalWeight = items.stream()
                .mapToLong(item -> Math.abs(amountCentOrZero(item.get(amountField))))
                .sum();
        long allocatedCent = 0L;
        for (int index = 0; index < items.size(); index++) {
            Map<String, Object> item = items.get(index);
            long amountCent;
            if (index == items.size() - 1) {
                amountCent = totalCent - allocatedCent;
            } else if (totalWeight > 0L) {
                long weight = Math.abs(amountCentOrZero(item.get(amountField)));
                amountCent = totalCent * weight / totalWeight;
            } else {
                amountCent = 0L;
            }
            allocatedCent += amountCent;
            item.put(amountField, yuan(negative ? -amountCent : amountCent));
        }
    }

    private void authenticate(MultiValueMap<String, String> form) {
        ensureEnabled();
        String externalLoginKey = requireText(first(form, "externalLoginKey"), "externalLoginKey 不能为空");
        if (!sessionRepository.touchIfValid(PosMobileHash.sha256(externalLoginKey))) {
            throw new BizException("POS_SESSION_INVALID", "登录已过期，请重新登录");
        }
    }

    private CrmMemberCodeResolveView resolveMember(String partyId) {
        try {
            return requireOk(
                    memberClient.resolveMemberCode(new CrmMemberCodeResolveRequest(requireText(partyId, "partyId 不能为空"))),
                    "POS_MEMBER_CODE_RESOLVE_FAILED"
            );
        } catch (RuntimeException exception) {
            throw memberExceptionTranslator.translate(exception);
        }
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "内部服务调用失败" : response.message());
        }
        return response.data();
    }

    private Map<String, Object> partyMessage(CrmMemberCodeResolveView member) {
        Map<String, Object> party = new LinkedHashMap<>();
        party.put("partyId", member.memberNo());
        party.put("memberNo", member.memberNo());
        party.put("partyIdNumber", maskIdCard(member.idCardNo()));
        party.put("partyName", member.memberName());
        party.put("contactNumber", maskPhone(member.phone()));
        return party;
    }

    private CrmPosKcoinTransactionView debitKcoin(CrmMemberCodeResolveView member,
                                                   String orderId,
                                                   String quoteSnapshotNo,
                                                   long amountCent) {
        return requireOk(memberClient.debitPosKcoin(new CrmPosKcoinTransactionRequest(
                memberIdentity(member),
                orderId,
                "POSPAY_" + orderId + "_" + quoteSnapshotNo,
                amountCent
        )), "POS_KCOIN_DEBIT_FAILED");
    }

    private CrmPosKcoinTransactionView refundKcoin(PosMobileOrderRecord order,
                                                    String returnId,
                                                    long amountCent) {
        return requireOk(memberClient.refundPosKcoin(new CrmPosKcoinTransactionRequest(
                memberIdentity(resolveMember(order.memberNo())),
                order.orderId(),
                "POSREF_" + returnId,
                amountCent
        )), "POS_KCOIN_REFUND_FAILED");
    }

    private void compensateKcoinAfterConfirmFailure(CrmMemberCodeResolveView member,
                                                     String orderId,
                                                     String quoteSnapshotNo,
                                                     long amountCent,
                                                     RuntimeException cause) {
        if (amountCent <= 0L) {
            return;
        }
        try {
            requireOk(memberClient.refundPosKcoin(new CrmPosKcoinTransactionRequest(
                    memberIdentity(member),
                    orderId,
                    "POSCOMP_" + orderId + "_" + quoteSnapshotNo,
                    amountCent
            )), "POS_KCOIN_COMPENSATE_FAILED");
        } catch (RuntimeException compensationException) {
            log.error("thirdparty.pos.mobileapi.kcoin.compensate.failed orderId={} amountCent={} cause={} error={}",
                    orderId, amountCent, cause.getMessage(), compensationException.getMessage(), compensationException);
        }
    }

    private CrmMemberIdentity memberIdentity(CrmMemberCodeResolveView member) {
        return new CrmMemberIdentity(member.platform(), member.appId(), member.externalUserId());
    }


    private List<Map<String, Object>> productList(List<PosMobileProductLine> lines, Map<String, Allocation> allocations) {
        return lines.stream()
                .map(line -> {
                    Allocation allocation = allocations.get(line.lineNo());
                    long originalItemAmountCent = allocation == null
                            ? line.amountCent()
                            : allocation.payableAmountCent();
                    long itemAmountCent = line.quantity() < 0
                            ? -Math.abs(originalItemAmountCent)
                            : Math.abs(originalItemAmountCent);
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("shendaRowNo", line.lineNo());
                    item.put("quantity", line.quantity());
                    item.put("parentProductId", "");
                    item.put("productId", line.productId());
                    item.put("productFeatureList", List.of());
                    item.put("itemAmount", yuan(itemAmountCent));
                    item.put("price", yuan(Math.abs(line.unitPriceCent())));
                    item.put("imageUrl", "");
                    item.put("isPromo", "N");
                    item.put("productName", allocation == null || !StringUtils.hasText(allocation.itemName())
                            ? line.productId()
                            : allocation.itemName());
                    return item;
                })
                .toList();
    }

    private long signedAmount(long amountCent, boolean returnCalculation) {
        return returnCalculation ? -Math.abs(amountCent) : Math.abs(amountCent);
    }

    private Map<String, Allocation> allocations(Map<String, Object> quote) {
        Map<String, Allocation> result = new LinkedHashMap<>();
        for (Map<String, Object> item : listValue(quote.get("itemAllocations"))) {
            String lineNo = text(item.get("lineNo"));
            if (StringUtils.hasText(lineNo)) {
                result.put(lineNo, new Allocation(
                        text(item.get("itemName")),
                        longValue(item.get("payableAmountCent"), longValue(item.get("originalAmountCent"), 0L))
                ));
            }
        }
        return result;
    }

    private List<Map<String, Object>> couponList(Map<String, Object> quote, boolean selectedOnly) {
        List<Map<String, Object>> coupons = new ArrayList<>();
        for (Map<String, Object> coupon : listValue(quote.get("availableCoupons"))) {
            boolean selected = Boolean.TRUE.equals(coupon.get("selected"));
            if (selectedOnly && !selected) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("productPromoRuleId", "00001");
            item.put("productPromoCodeId", text(coupon.get("couponNo")));
            item.put("description", text(coupon.get("couponName")));
            item.put("productPromoId", text(coupon.get("templateNo")));
            item.put("type", "discount");
            item.put("useTimeIn", Boolean.TRUE.equals(coupon.get("available")) ? "Y" : "N");
            item.put("productPromoName", text(coupon.get("couponName")));
            item.put("promoCodeType", 2);
            item.put("isOfflinePromo", "Y");
            item.put("value", yuan(0L));
            item.put("tag", text(coupon.get("reason")));
            coupons.add(item);
        }
        return coupons;
    }

    private List<Map<String, Object>> usePromoList(Map<String, Object> quote) {
        List<Map<String, Object>> discounts = new ArrayList<>();
        for (Map<String, Object> discount : listValue(quote.get("appliedDiscounts"))) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("description", text(discount.get("discountName")));
            item.put("favorable", yuan(-longValue(discount.get("discountAmountCent"), 0L)));
            item.put("productPromoId", text(discount.get("discountCode")));
            discounts.add(item);
        }
        return discounts;
    }

    private List<Map<String, Object>> paymentMethodList() {
        return List.of(
                Map.of("description", "活动币支付", "paymentMethodTypeId", "ACTCOIN_PAY"),
                Map.of("description", "卡币支付", "paymentMethodTypeId", "CARDCOIN_PAY"),
                Map.of("description", "现金", "paymentMethodTypeId", "CASH")
        );
    }

    private Map<String, Object> paymentMethod(long usedActCoinCent, long usedCardCoinCent) {
        String paymentMethodId = paymentMethodId(usedActCoinCent, usedCardCoinCent);
        if ("ACTCOIN_PAY".equals(paymentMethodId)) {
            return Map.of("paymentMethodId", paymentMethodId, "description", "活动币支付");
        }
        if ("CARDCOIN_PAY".equals(paymentMethodId)) {
            return Map.of("paymentMethodId", paymentMethodId, "description", "卡币支付");
        }
        return Map.of("paymentMethodId", paymentMethodId, "description", "现金");
    }

    private String paymentMethodId(long usedActCoinCent, long usedCardCoinCent) {
        if (usedActCoinCent > 0L) {
            return "ACTCOIN_PAY";
        }
        if (usedCardCoinCent > 0L) {
            return "CARDCOIN_PAY";
        }
        return "CASH";
    }

    private long availableCardCoinCent(Map<String, Object> balance) {
        if (balance == null || balance.isEmpty()) {
            return 0L;
        }
        if (balance.containsKey("availableCardCoinCent")) {
            return Math.max(0L, longValue(balance.get("availableCardCoinCent"), 0L));
        }
        Object availablePoints = balance.containsKey("availablePoints")
                ? balance.get("availablePoints")
                : balance.get("pointsBalance");
        return Math.max(0L, amountCentOrZero(availablePoints));
    }

    private long availableActivityCoinCent(Map<String, Object> balance) {
        if (balance == null || balance.isEmpty()) {
            return 0L;
        }
        return Math.max(0L, longValue(balance.get("availableActivityCoinCent"), 0L));
    }

    private Map<String, Object> kcoinBalance(CrmMemberCodeResolveView member) {
        if (member == null
                || !StringUtils.hasText(member.platform())
                || !StringUtils.hasText(member.appId())
                || !StringUtils.hasText(member.externalUserId())) {
            return Map.of();
        }
        try {
            ApiResponse<Map<String, Object>> response = memberClient.kcoinBalance(new CrmMemberIdentity(
                    member.platform(),
                    member.appId(),
                    member.externalUserId()
            ));
            if (response != null && response.success() && response.data() != null) {
                return response.data();
            }
            log.warn("thirdparty.pos.mobileapi.kcoin-balance.unavailable memberNo={} message={}",
                    member.memberNo(),
                    response == null ? "empty response" : response.message());
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.mobileapi.kcoin-balance.failed memberNo={} error={}",
                    member.memberNo(),
                    exception.getMessage());
        }
        return Map.of();
    }

    private long requestedAmountCent(MultiValueMap<String, String> form, String... keys) {
        for (String key : keys) {
            String value = first(form, key);
            if (StringUtils.hasText(value)) {
                return Math.max(0L, amountCent(value));
            }
        }
        return 0L;
    }

    private long proportionalAmountCent(long returnCent, long originalCoinCent, long originalTotalCent) {
        if (returnCent <= 0L || originalCoinCent <= 0L || originalTotalCent <= 0L) {
            return 0L;
        }
        if (returnCent >= originalTotalCent) {
            return Math.min(originalCoinCent, returnCent);
        }
        long result = BigDecimal.valueOf(returnCent)
                .multiply(BigDecimal.valueOf(originalCoinCent))
                .divide(BigDecimal.valueOf(originalTotalCent), 0, RoundingMode.HALF_UP)
                .longValue();
        return Math.min(originalCoinCent, Math.min(returnCent, result));
    }

    private void applyRefundReturnResult(Map<String, Object> response, Map<String, Object> refundResult) {
        int returnedCount = intValue(refundResult.get("returnedCount"), 0);
        int pendingReviewCount = intValue(refundResult.get("pendingReviewCount"), 0);
        int notReturnedCount = intValue(refundResult.get("notReturnedCount"), 0);
        response.put("coupon", returnedCount);
        response.put("returnedCouponNos", rawListValue(refundResult.get("returnedCouponNos")));
        response.put("pendingReviewCouponCount", pendingReviewCount);
        response.put("pendingReviewCouponNos", rawListValue(refundResult.get("pendingReviewCouponNos")));
        response.put("notReturnedCouponCount", notReturnedCount);
        response.put("notReturnedCouponNos", rawListValue(refundResult.get("notReturnedCouponNos")));
        response.put("couponReturnStatus", couponReturnStatus(returnedCount, pendingReviewCount, notReturnedCount));
    }

    private String couponReturnStatus(int returnedCount, int pendingReviewCount, int notReturnedCount) {
        if (returnedCount > 0) {
            return "returned";
        }
        if (pendingReviewCount > 0) {
            return "pendingReview";
        }
        if (notReturnedCount > 0) {
            return "notReturned";
        }
        return "none";
    }

    private List<ReturnLine> parseReturnLines(String productInfo) {
        String text = requireText(productInfo, "productInfo 不能为空");
        List<ReturnLine> lines = new ArrayList<>();
        for (String rawLine : text.split("@@")) {
            if (!StringUtils.hasText(rawLine)) {
                continue;
            }
            String[] parts = rawLine.split(",");
            if (parts.length < 2) {
                throw new BizException("POS_RETURN_PRODUCT_INFO_INVALID", "退货 productInfo 明细格式错误");
            }
            int rawQuantity = parseReturnQuantity(parts[1]);
            int quantity = rawQuantity < 0 ? Math.negateExact(rawQuantity) : rawQuantity;
            String lineNo = returnLineNo(parts, rawQuantity, lines.size() + 1);
            lines.add(new ReturnLine(
                    requireText(parts[0], "退货商品 ID 不能为空"),
                    quantity,
                    lineNo
            ));
        }
        if (lines.isEmpty()) {
            throw new BizException("POS_RETURN_PRODUCT_INFO_INVALID", "退货 productInfo 明细不能为空");
        }
        return lines;
    }

    private int parseReturnQuantity(String value) {
        try {
            int quantity = new BigDecimal(requireText(value, "退货数量不能为空")).intValueExact();
            if (quantity == 0 || quantity == Integer.MIN_VALUE) {
                throw new ArithmeticException("return quantity must not be zero");
            }
            return quantity;
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new BizException("POS_RETURN_PRODUCT_INFO_INVALID", "退货数量格式错误");
        }
    }

    private String returnLineNo(String[] parts, int rawQuantity, int defaultLineNo) {
        if (rawQuantity < 0) {
            return parts.length >= 4 && StringUtils.hasText(parts[3])
                    ? parts[3].trim()
                    : String.valueOf(defaultLineNo);
        }
        return parts.length >= 3 && StringUtils.hasText(parts[2])
                ? parts[2].trim()
                : String.valueOf(defaultLineNo);
    }

    private long sumOriginalAmount(List<PosMobileProductLine> lines) {
        return lines.stream().mapToLong(PosMobileProductLine::amountCent).sum();
    }

    private void ensureEnabled() {
        if (!properties.isEnabled()) {
            throw new BizException("POS_MOBILE_API_DISABLED", "POS mobileapi 兼容接口未启用");
        }
        if (!StringUtils.hasText(properties.getUsername()) || !StringUtils.hasText(properties.getPasswordSha256())) {
            throw new BizException("POS_MOBILE_API_NOT_CONFIGURED", "POS mobileapi 登录配置不完整");
        }
    }

    private String nextExternalLoginKey() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return "EL" + HexFormat.of().formatHex(bytes);
    }

    private String first(MultiValueMap<String, String> form, String key) {
        return form == null ? null : form.getFirst(key);
    }

    private String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("POS_MOBILE_API_REQUEST_INVALID", message);
        }
        return value.trim();
    }

    private String defaultText(String value) {
        return value == null ? "" : value.trim();
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private long longValue(Object value, long fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (StringUtils.hasText(String.valueOf(value))) {
            return new BigDecimal(String.valueOf(value)).longValue();
        }
        return fallback;
    }

    private int intValue(Object value, int fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (StringUtils.hasText(String.valueOf(value))) {
            return new BigDecimal(String.valueOf(value)).intValue();
        }
        return fallback;
    }

    private BigDecimal yuan(long cent) {
        return BigDecimal.valueOf(cent, 2).setScale(2, RoundingMode.HALF_UP);
    }

    private long amountCent(Object amount) {
        if (amount instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue()).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue();
        }
        return new BigDecimal(text(amount)).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    private long amountCentOrZero(Object amount) {
        if (amount == null) {
            return 0L;
        }
        try {
            return amountCent(amount);
        } catch (RuntimeException exception) {
            return 0L;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listValue(Object value) {
        if (value instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        return List.of();
    }

    private List<?> rawListValue(Object value) {
        if (value instanceof List<?> list) {
            return list;
        }
        return List.of();
    }

    private List<String> stringListValue(Object value) {
        if (value instanceof List<?> list) {
            LinkedHashSet<String> values = new LinkedHashSet<>();
            for (Object item : list) {
                String text = text(item);
                if (StringUtils.hasText(text)) {
                    values.add(text.trim());
                }
            }
            return new ArrayList<>(values);
        }
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return List.of();
        }
        String normalized = text.trim();
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String item : normalized.split(",")) {
            String candidate = item.trim();
            if (candidate.startsWith("\"") && candidate.endsWith("\"") && candidate.length() >= 2) {
                candidate = candidate.substring(1, candidate.length() - 1);
            }
            candidate = candidate.replace("\\\"", "\"").trim();
            if (StringUtils.hasText(candidate)) {
                values.add(candidate);
            }
        }
        return new ArrayList<>(values);
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private Object firstNonNull(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String normalizeShendaGoodsCode(String goodsCode) {
        String normalized = defaultText(goodsCode);
        for (String prefix : List.of("H5MALL_CODE_", "H5MALL_PRODUCT_", "H5DINING_CODE_", "H5DINING_PRODUCT_")) {
            if (normalized.startsWith(prefix)) {
                return normalized.substring(prefix.length());
            }
        }
        return normalized;
    }

    private boolean shendaAccepted(ShendaMobileApiResponse response) {
        if (response == null) {
            return false;
        }
        if (response.errorMessage().filter(StringUtils::hasText).isPresent()) {
            return false;
        }
        return response.text("success")
                .map(value -> !"false".equalsIgnoreCase(value))
                .orElseGet(() -> response.text("errCode")
                        .map(value -> List.of("0", "0000", "SUCCESS").contains(value.toUpperCase(Locale.ROOT)))
                        .orElse(true));
    }

    private String shendaErrorMessage(ShendaMobileApiResponse response) {
        if (response == null) {
            return "深大单据上报失败";
        }
        return firstNonBlank(
                response.errorMessage().orElse(""),
                response.text("msg").orElse(""),
                response.text("message").orElse(""),
                response.text("v_sMsg").orElse(""),
                response.text("errMsg").orElse(""),
                "深大单据上报失败"
        );
    }

    private String maskPhone(String phone) {
        if (!StringUtils.hasText(phone) || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private String maskIdCard(String idCardNo) {
        if (!StringUtils.hasText(idCardNo) || idCardNo.length() < 8) {
            return idCardNo;
        }
        return idCardNo.substring(0, 3)
                + "***********"
                + idCardNo.substring(idCardNo.length() - 4).toUpperCase(Locale.ROOT);
    }

    private record Allocation(String itemName, long payableAmountCent) {
    }

    private record ReturnLine(String productId, int quantity, String lineNo) {
    }
}
