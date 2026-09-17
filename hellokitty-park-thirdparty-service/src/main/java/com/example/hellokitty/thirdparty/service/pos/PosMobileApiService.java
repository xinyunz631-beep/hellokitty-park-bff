package com.example.hellokitty.thirdparty.service.pos;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveRequest;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionRequest;
import com.example.hellokitty.common.crm.CrmPosKcoinTransactionView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.PosReturnConfirmedMessage;
import com.example.hellokitty.common.order.PosSaleConfirmedMessage;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import com.example.hellokitty.thirdparty.client.member.PosMemberClient;
import com.example.hellokitty.thirdparty.client.promotion.PosPromotionClient;
import com.example.hellokitty.thirdparty.client.shenda.ShendaMobileApiClient;
import com.example.hellokitty.thirdparty.config.pos.PosMobileApiProperties;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.thirdparty.mq.PosOrderSyncPublisher;
import com.example.hellokitty.thirdparty.repository.PosGoodsCatalogRepository;
import com.example.hellokitty.thirdparty.repository.PosMobileApiSessionRepository;
import com.example.hellokitty.thirdparty.repository.PosMobileOrderRecord;
import com.example.hellokitty.thirdparty.repository.PosMobileOrderRepository;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundStage;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundTask;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundTaskRepository;
import com.example.hellokitty.thirdparty.repository.PosShendaRefundTaskStatus;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.Duration;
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
import java.util.UUID;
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

    private static final String POS_SHENDA_GIFT_FULL_RETURN_REASON = "POS_SHENDA_GIFT_FULL_RETURN";

    private static final String POS_FULL_RETURN_REASON = "POS_FULL_RETURN";

    private static final String SHENDA_ORDER_UPLOAD_FAILED_REASON = "SHENDA_ORDER_UPLOAD_FAILED";

    private static final String RETURN_MATCH_MODE_ADJACENT = "ADJACENT";

    private static final String RETURN_MATCH_MODE_RETRY = "RETRY";

    private static final String INTERNAL_COUPON_ALLOCATION_KEY = "_couponPaymentAllocations";

    private static final List<String> INTERNAL_CONFIRM_RESPONSE_KEYS = List.of(
            "shendaBillPayload",
            "shendaGiftCouponNo",
            "shendaGiftRefundTask"
    );

    private final PosMobileApiProperties properties;

    private final PosMobileApiSessionRepository sessionRepository;

    private final PosMobileOrderRepository orderRepository;

    private final PosShendaRefundTaskRepository shendaRefundTaskRepository;

    private final PosMemberClient memberClient;

    private final PosPromotionClient promotionClient;

    private final ShendaMobileApiClient shendaMobileApiClient;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final PosMobileRequestMapper requestMapper;

    private final PosMemberClientExceptionTranslator memberExceptionTranslator;

    private final PosOrderSyncPublisher posOrderSyncPublisher;

    private final PosGoodsCatalogRepository goodsCatalogRepository;

    private final String shendaRefundWorkerId = "thirdparty-" + UUID.randomUUID();

    public PosMobileApiService(
            PosMobileApiProperties properties,
            PosMobileApiSessionRepository sessionRepository,
            PosMobileOrderRepository orderRepository,
            PosShendaRefundTaskRepository shendaRefundTaskRepository,
            PosMemberClient memberClient,
            PosPromotionClient promotionClient,
            ShendaMobileApiClient shendaMobileApiClient,
            ThirdPartyApiCallLogRepository callLogRepository,
            PosMobileRequestMapper requestMapper,
            PosMemberClientExceptionTranslator memberExceptionTranslator,
            PosOrderSyncPublisher posOrderSyncPublisher,
            PosGoodsCatalogRepository goodsCatalogRepository
    ) {
        this.properties = properties;
        this.sessionRepository = sessionRepository;
        this.orderRepository = orderRepository;
        this.shendaRefundTaskRepository = shendaRefundTaskRepository;
        this.memberClient = memberClient;
        this.promotionClient = promotionClient;
        this.shendaMobileApiClient = shendaMobileApiClient;
        this.callLogRepository = callLogRepository;
        this.requestMapper = requestMapper;
        this.memberExceptionTranslator = memberExceptionTranslator;
        this.posOrderSyncPublisher = posOrderSyncPublisher;
        this.goodsCatalogRepository = goodsCatalogRepository;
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
        return overlayWhitelistedGiftReceiptOriginalAmounts(quoteResponse(form, member, quote, true));
    }

    public Map<String, Object> confirmOrder(MultiValueMap<String, String> form) {
        authenticate(form);
        String orderId = requireText(first(form, "billNum"), "billNum 不能为空");
        Map<String, Object> existingResponse = orderRepository.findOrder(orderId)
                .map(PosMobileOrderRecord::confirmResponse)
                .orElse(Map.of());
        if (!existingResponse.isEmpty()) {
            return publicConfirmResponse(existingResponse);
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
        Optional<PosBillSequence> returnBill = positiveQuantityReturnBillSequence(orderId);
        if (returnBill.isPresent()) {
            Optional<Map<String, Object>> completedReturn =
                    orderRepository.findReturnResponseBySourceReturnBillNo(orderId);
            if (completedReturn.isPresent()) {
                log.info("thirdparty.pos.mobileapi.return.positive-quantity.skip returnBillNo={} reason=completed",
                        orderId);
                return completedReturn.get();
            }
            CrmMemberCodeResolveView member = resolveMember(first(form, "partyId"));
            Optional<PosMobileOrderRecord> originalOrder = findPositiveQuantityReturnOrder(
                    form,
                    member,
                    lines,
                    returnBill.get()
            );
            if (originalOrder.isPresent()) {
                return confirmPositiveQuantityReturn(form, orderId, originalOrder.get(), RETURN_MATCH_MODE_ADJACENT);
            }
            originalOrder = findRetriedPositiveQuantityReturnOrder(form, member, lines, orderId);
            if (originalOrder.isPresent()) {
                return confirmPositiveQuantityReturn(form, orderId, originalOrder.get(), RETURN_MATCH_MODE_RETRY);
            }
            return confirmNewOrder(form, orderId, member);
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
                .orElseGet(() -> confirmNewReturn(orderId, productInfo, requestHash, null));
    }

    private Map<String, Object> confirmNewOrder(MultiValueMap<String, String> form, String orderId) {
        return confirmNewOrder(form, orderId, resolveMember(first(form, "partyId")));
    }

    private Map<String, Object> confirmNewOrder(MultiValueMap<String, String> form,
                                                String orderId,
                                                CrmMemberCodeResolveView member) {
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
        PosShendaBillUpload shendaBillUpload = null;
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
            shendaBillUpload = uploadPosRedemptionCouponBillIfNecessary(form, member, quote, orderId);
        } catch (RuntimeException exception) {
            compensatePosRedemptionCouponAfterShendaFailure(
                    member,
                    quote,
                    orderId,
                    promotionSnapshotNo,
                    exception
            );
            if (kcoinDebit != null) {
                compensateKcoinAfterConfirmFailure(member, orderId, quoteSnapshotNo, usedCardCoinCent, exception);
            }
            throw exception;
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("_EVENT_MESSAGE_", "下单成功");
        response.put("orderId", orderId);
        response.put("cardCoin", yuan(usedCardCoinCent));
        if (shendaBillUpload != null) {
            response.put("shendaBillUploaded", true);
            response.put("shendaBillPayload", shendaBillPayload(shendaBillUpload.request()));
            response.put("shendaGiftCouponNo", shendaBillUpload.couponNo());
        }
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
        publishPosSaleConfirmed(orderId, member, form, posQuote, quoteSnapshotNo, promotionSnapshotNo);
        log.info("thirdparty.pos.mobileapi.confirm-order.success orderId={}", orderId);
        return publicConfirmResponse(response);
    }

    private Map<String, Object> confirmNewReturn(String orderId,
                                                  String productInfo,
                                                  String requestHash,
                                                  String sourceReturnBillNo) {
        PosMobileOrderRecord order = orderRepository.findOrder(orderId)
                .orElseThrow(() -> new BizException("POS_ORDER_NOT_FOUND", "订单不存在"));
        Map<String, Object> response = returnQuoteResponse(order, productInfo);
        boolean fullReturn = "Y".equals(response.get("isFull"));
        String operationHash = fullReturn ? fullReturnOperationHash(orderId) : requestHash;
        if (!operationHash.equals(requestHash)) {
            Optional<Map<String, Object>> canonicalReturn = orderRepository.findReturnResponse(operationHash);
            if (canonicalReturn.isPresent()) {
                return canonicalReturn.get();
            }
        }
        if (fullReturn) {
            Optional<Map<String, Object>> completedReturn = orderRepository.findFullReturnResponse(orderId);
            if (completedReturn.isPresent()) {
                log.info("thirdparty.pos.mobileapi.return.skip orderId={} reason=full-return-exists", orderId);
                return completedReturn.get();
            }
        }
        String returnId = stableReturnId(operationHash);
        Optional<ShendaBillUploadRequest> originalShendaBill = fullReturn
                ? originalShendaBill(order)
                : Optional.empty();
        if (originalShendaBill.isPresent()) {
            PosShendaRefundTask task = prepareShendaRefundTask(
                    order,
                    originalShendaBill.get(),
                    sourceReturnBillNo,
                    operationHash,
                    returnId,
                    productInfo,
                    response,
                    shendaGiftCouponNos(order)
            );
            PosShendaRefundTask claimedTask = shendaRefundTaskRepository.claimByOrderId(
                    orderId,
                    shendaRefundWorkerId,
                    properties.getShendaRefundRetryLeaseDuration()
            ).orElseThrow(() -> unavailableShendaRefundTask(task));
            return resumeClaimedShendaGiftRefund(claimedTask);
        }
        if (StringUtils.hasText(sourceReturnBillNo)) {
            response.put("sourceReturnBillNo", sourceReturnBillNo);
        }
        Map<String, Object> refundRequest = new LinkedHashMap<>();
        refundRequest.put("userId", order.userId());
        refundRequest.put("orderNo", orderId);
        refundRequest.put("refundNo", returnId);
        refundRequest.put("refundAmountCent", amountCent(response.get("nowReturnAmount")));
        refundRequest.put("refundType", fullReturn ? "FULL" : "PARTIAL");
        refundRequest.put("idempotencyKey", operationHash);
        refundRequest.put("reason", fullReturn ? POS_FULL_RETURN_REASON : "POS 退货");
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
        orderRepository.saveReturn(returnId, orderId, operationHash, productInfo, response);
        publishPosReturnConfirmed(orderId, response);
        log.info("thirdparty.pos.mobileapi.return.success orderId={} returnId={}", orderId, returnId);
        return response;
    }

    /**
     * 组装并发布 POS 销售成交同步事件，order-service 消费后落 park_order 线下已履约单；
     * 任何异常都只告警，不影响已成交的 POS 收银响应。
     */
    private void publishPosSaleConfirmed(String orderId,
                                         CrmMemberCodeResolveView member,
                                         MultiValueMap<String, String> form,
                                         Map<String, Object> posQuote,
                                         String quoteSnapshotNo,
                                         String promotionSnapshotNo) {
        try {
            String storeType = first(form, "storeType");
            boolean dining = "dinRoom".equalsIgnoreCase(String.valueOf(storeType));
            String itemType = dining ? "DISH" : "SKU";
            List<PosSaleConfirmedMessage.Item> items = listValue(posQuote.get("productList")).stream()
                    .map(line -> {
                        long unitPriceCent = amountCentOrZero(line.get("price"));
                        int quantity = intValue(line.get("quantity"), 0);
                        // 礼品券全额兑换后 itemAmount=0；同步 park_order_item 需用原价展示商品行。
                        long amountCent = amountCentOrZero(line.get("itemAmount"));
                        if (amountCent <= 0L && unitPriceCent > 0L && quantity != 0) {
                            amountCent = unitPriceCent * Math.abs((long) quantity);
                        }
                        return new PosSaleConfirmedMessage.Item(
                                text(line.get("shendaRowNo")),
                                text(line.get("productId")),
                                itemType,
                                text(line.get("productName")),
                                unitPriceCent,
                                quantity,
                                amountCent,
                                text(line.get("shendaRowNo"))
                        );
                    })
                    .toList();
            long kcoinCent = amountCentOrZero(posQuote.get("yetCardCoin"));
            long actCoinCent = amountCentOrZero(posQuote.get("yetActCoin"));
            long cashCent = amountCentOrZero(posQuote.get("amount"));
            String couponNo = first(form, "productPromoCodeId");
            posOrderSyncPublisher.publishSale(new PosSaleConfirmedMessage(
                    orderId,
                    member.memberNo(),
                    member.externalUserId(),
                    member.levelCode(),
                    dining ? "DINING" : "MALL",
                    first(form, "productStoreId"),
                    storeType,
                    amountCentOrZero(posQuote.get("productAmount")),
                    amountCentOrZero(posQuote.get("favorable")),
                    kcoinCent + actCoinCent + cashCent,
                    kcoinCent,
                    actCoinCent,
                    cashCent,
                    "POS",
                    text(posQuote.get("checkOutPaymentId")),
                    quoteSnapshotNo,
                    promotionSnapshotNo,
                    StringUtils.hasText(couponNo) ? List.of(couponNo.trim()) : List.of(),
                    items,
                    OffsetDateTime.now().toString(),
                    MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY)
            ));
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.order.sync.sale.failed orderId={} stage=build errorType={} error={}",
                    orderId, exception.getClass().getSimpleName(), exception.getMessage());
        }
    }

    /**
     * 组装并发布 POS 退货成交同步事件，order-service 消费后落 park_order_refund 退款台账；
     * 任何异常都只告警，不影响已完成的 POS 退货响应。
     */
    private void publishPosReturnConfirmed(String orderId, Map<String, Object> response) {
        try {
            List<PosReturnConfirmedMessage.RefundItem> refundItems = listValue(response.get("refundList")).stream()
                    .map(line -> new PosReturnConfirmedMessage.RefundItem(
                            text(line.get("shendaRowNo")),
                            text(line.get("productId")),
                            Math.abs(intValue(line.get("quantity"), 0)),
                            amountCentOrZero(line.get("amount"))
                    ))
                    .toList();
            posOrderSyncPublisher.publishReturn(new PosReturnConfirmedMessage(
                    text(response.get("returnId")),
                    orderId,
                    amountCentOrZero(response.get("nowReturnAmount")),
                    amountCentOrZero(response.get("totalAmount")),
                    text(response.get("isFull")),
                    text(response.get("sourceReturnBillNo")),
                    amountCentOrZero(response.get("cardCoin")),
                    amountCentOrZero(response.get("actCoin")),
                    refundItems,
                    OffsetDateTime.now().toString(),
                    MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY),
                    stringListValue(response.get("returnedCouponNos"))
            ));
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.order.sync.return.failed orderId={} stage=build errorType={} error={}",
                    orderId, exception.getClass().getSimpleName(), exception.getMessage());
        }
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
                .orElseGet(() -> confirmNewReturn(originalOrderId, productInfo, requestHash, returnBillNo));
    }

    /**
     * 城堡餐厅 POS 本地按负数打印退单，但旧 HTTP 协议仍以正数量调用 confirmOrder。
     */
    private Map<String, Object> confirmPositiveQuantityReturn(MultiValueMap<String, String> form,
                                                               String returnBillNo,
                                                               PosMobileOrderRecord originalOrder,
                                                               String matchMode) {
        String productInfo = requireText(first(form, "productInfo"), "productInfo 不能为空");
        String requestHash = PosMobileHash.sha256(
                "positive-quantity-confirm-order|" + returnBillNo + "|" + originalOrder.orderId() + "|" + productInfo
        );
        log.info("thirdparty.pos.mobileapi.return.positive-quantity.match returnBillNo={} originalOrderId={} matchMode={}",
                returnBillNo, originalOrder.orderId(), matchMode);
        Optional<Map<String, Object>> completed = orderRepository.findReturnResponse(requestHash);
        if (completed.isPresent()) {
            return completed.get();
        }
        // 先落尝试记录：若本次退货失败，收银员换单号重试时仍能在重试窗口内匹配到同一原单。
        recordReturnAttempt(() -> orderRepository.recordReturnAttempt(
                returnBillNo,
                originalOrder.orderId(),
                originalOrder.userId(),
                defaultText(first(form, "productStoreId")),
                defaultText(first(form, "storeType")),
                productInfo,
                matchMode
        ), returnBillNo, originalOrder.orderId());
        try {
            Map<String, Object> response = confirmNewReturn(
                    originalOrder.orderId(),
                    productInfo,
                    requestHash,
                    returnBillNo
            );
            recordReturnAttempt(() -> orderRepository.completeReturnAttempt(returnBillNo, originalOrder.orderId()),
                    returnBillNo, originalOrder.orderId());
            return response;
        } catch (RuntimeException exception) {
            String errorCode = exception instanceof BizException bizException
                    ? bizException.code()
                    : exception.getClass().getSimpleName();
            recordReturnAttempt(() -> orderRepository.failReturnAttempt(
                    returnBillNo,
                    originalOrder.orderId(),
                    errorCode,
                    exception.getMessage()
            ), returnBillNo, originalOrder.orderId());
            throw exception;
        }
    }

    /**
     * 尝试记录只是辅助匹配，写库失败不能影响退货主流程。
     */
    private void recordReturnAttempt(Runnable action, String returnBillNo, String originalOrderId) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.mobileapi.return.attempt.persist-failed returnBillNo={} originalOrderId={} errorType={} error={}",
                    returnBillNo, originalOrderId, exception.getClass().getSimpleName(), exception.getMessage());
        }
    }

    /**
     * 正数量退单首次被拒后，收银员会用新单号重试，此时通常已超出紧邻窗口和单号间隔
     * （生产案例：CYPOS-…8118 三次失败，17 分钟后以 …8120 重试被记成 390 元现金销售）。
     * 只要原单曾被识别为退货目标且尚未退成，就在更长的重试窗口内继续按同一原单退货。
     */
    private Optional<PosMobileOrderRecord> findRetriedPositiveQuantityReturnOrder(
            MultiValueMap<String, String> form,
            CrmMemberCodeResolveView member,
            List<PosMobileProductLine> returnLines,
            String returnBillNo) {
        Duration retryWindow = properties.getPositiveQuantityReturnRetryWindow();
        if (retryWindow == null || retryWindow.isZero() || retryWindow.isNegative()) {
            return Optional.empty();
        }
        Optional<PosMobileOrderRecord> matched = orderRepository.findRecentUnreturnedOrders(
                        member.externalUserId(),
                        defaultText(first(form, "productStoreId")),
                        defaultText(first(form, "storeType")),
                        retryWindow
                ).stream()
                .filter(order -> matchesExactReturnProducts(order, returnLines))
                .filter(order -> orderRepository.hasUncompletedReturnAttempt(order.orderId()))
                .findFirst();
        if (matched.isEmpty()) {
            log.info("thirdparty.pos.mobileapi.return.positive-quantity.retry-match.miss returnBillNo={}", returnBillNo);
        }
        return matched;
    }

    private Optional<PosMobileOrderRecord> findPositiveQuantityReturnOrder(
            MultiValueMap<String, String> form,
            CrmMemberCodeResolveView member,
            List<PosMobileProductLine> returnLines,
            PosBillSequence returnBill) {
        return orderRepository.findRecentUnreturnedOrders(
                        member.externalUserId(),
                        defaultText(first(form, "productStoreId")),
                        defaultText(first(form, "storeType")),
                        properties.getPositiveQuantityReturnWindow()
                ).stream()
                .filter(order -> matchesExactReturnProducts(order, returnLines))
                .filter(order -> isPositiveQuantityReturnPair(order.orderId(), returnBill))
                .findFirst();
    }

    private boolean matchesExactReturnProducts(PosMobileOrderRecord order,
                                                List<PosMobileProductLine> returnLines) {
        List<PosMobileProductLine> originalLines;
        try {
            originalLines = requestMapper.parseProductInfo(order.productInfo(), order.storeType());
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.mobileapi.return.match.skip orderId={} reason=invalid-original-product-info",
                    order.orderId());
            return false;
        }
        return productQuantities(originalLines, false).equals(productQuantities(returnLines, false));
    }

    private boolean isPositiveQuantityReturnPair(String originalOrderId, PosBillSequence returnBill) {
        Optional<PosBillSequence> originalBill = positiveQuantityReturnBillSequence(originalOrderId);
        if (originalBill.isEmpty() || !originalBill.get().batchNo().equals(returnBill.batchNo())) {
            return false;
        }
        int sequenceGap = returnBill.sequence() - originalBill.get().sequence();
        return sequenceGap > 0 && sequenceGap <= properties.getPositiveQuantityReturnMaxBillGap();
    }

    private Optional<PosBillSequence> positiveQuantityReturnBillSequence(String billNo) {
        if (!properties.isPositiveQuantityReturnCompatibilityEnabled()
                || !StringUtils.hasText(properties.getPositiveQuantityReturnBillPattern())) {
            return Optional.empty();
        }
        try {
            Matcher matcher = Pattern.compile(properties.getPositiveQuantityReturnBillPattern()).matcher(billNo);
            if (!matcher.matches() || matcher.groupCount() < 2) {
                return Optional.empty();
            }
            return Optional.of(new PosBillSequence(matcher.group(1), Integer.parseInt(matcher.group(2))));
        } catch (RuntimeException exception) {
            log.warn("thirdparty.pos.mobileapi.return.positive-quantity.pattern-invalid");
            return Optional.empty();
        }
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
        Map<String, Object> storedCouponAllocations = mapValue(response.remove(INTERNAL_COUPON_ALLOCATION_KEY));
        boolean giftOrder = hasGiftPromoCode(order.quoteResponse());
        // GIFT 原单 itemAmount 已是 0；退货不能再把券额加回，否则 POS 按 itemAmount 弹出应退现金。
        Map<String, Long> selectedCouponPaymentAmounts = giftOrder || storedCouponAllocations.isEmpty()
                ? Map.of()
                : selectedCouponPaymentAmounts(order.quoteResponse().get("productPromoCode"));
        response.put("productPromoCodeList", normalizeCouponCodeProtocol(
                order.quoteResponse().get("productPromoCodeList"),
                false,
                selectedCouponPaymentAmounts
        ));
        response.put("productPromoCode", normalizeCouponCodeProtocol(
                order.quoteResponse().get("productPromoCode"),
                true,
                selectedCouponPaymentAmounts
        ));
        List<Map<String, Object>> productList = new ArrayList<>();
        for (Map<String, Object> original : listValue(order.quoteResponse().get("productList"))) {
            Map<String, Object> item = new LinkedHashMap<>(original);
            item.put("quantity", -Math.abs(intValue(original.get("quantity"), 0)));
            long couponAmountCent = giftOrder
                    ? 0L
                    : Math.abs(amountCentOrZero(storedCouponAllocations.get(text(original.get("shendaRowNo")))));
            item.put("itemAmount", yuan(-Math.abs(
                    amountCentOrZero(original.get("itemAmount")) + couponAmountCent
            )));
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
     * price 会让旧 POS 在商品净额上再次扣券，因此始终移除；
     * 带券支付分摊标记的新快照按原订单已选券 amount 恢复退单 value/amount，历史快照仍保持归零。
     */
    private List<Map<String, Object>> normalizeCouponCodeProtocol(
            Object value,
            boolean selectedCoupons,
            Map<String, Long> selectedCouponPaymentAmounts
    ) {
        List<Map<String, Object>> coupons = new ArrayList<>();
        for (Map<String, Object> original : listValue(value)) {
            Map<String, Object> coupon = new LinkedHashMap<>(original);
            coupon.put("productPromoRuleId", "00001");
            coupon.put("promoCodeType", intValue(original.get("promoCodeType"), 2));
            coupon.remove("price");
            String couponNo = text(original.get("productPromoCodeId"));
            long selectedPaymentCent = selectedCouponPaymentAmounts.getOrDefault(couponNo, 0L);
            long couponValueCent = selectedPaymentCent > 0L
                    ? selectedPaymentCent
                    : selectedCouponPaymentAmounts.isEmpty()
                            ? 0L
                            : Math.abs(amountCentOrZero(original.get("value")));
            coupon.put("value", yuan(-Math.abs(couponValueCent)));
            if (selectedCoupons && selectedPaymentCent > 0L) {
                coupon.put("amount", yuan(-selectedPaymentCent));
            } else {
                coupon.remove("amount");
            }
            coupons.add(coupon);
        }
        return coupons;
    }

    private Map<String, Long> selectedCouponPaymentAmounts(Object value) {
        Map<String, Long> couponAmounts = new LinkedHashMap<>();
        for (Map<String, Object> coupon : listValue(value)) {
            String couponNo = text(coupon.get("productPromoCodeId"));
            long amountCent = Math.abs(amountCentOrZero(coupon.get("amount")));
            if (StringUtils.hasText(couponNo) && amountCent > 0L) {
                couponAmounts.put(couponNo, amountCent);
            }
        }
        return couponAmounts;
    }

    private Map<String, Object> quote(MultiValueMap<String, String> form, CrmMemberCodeResolveView member) {
        return quote(form, member, false);
    }

    private Map<String, Object> quote(MultiValueMap<String, String> form, CrmMemberCodeResolveView member,
                                      boolean normalizeReturnQuantity) {
        Map<String, Object> payload = normalizeReturnQuantity
                ? requestMapper.toTryCalcQuotePayload(form, member)
                : requestMapper.toQuotePayload(form, member);
        // 餐饮成交价由 POS 菜单确定；目录价可能不同，不能扫码后抬高折扣及券门槛的基数。
        if (!"dinRoom".equalsIgnoreCase(first(form, "storeType"))) {
            overlayCatalogUnitPrices(payload);
        }
        return requireOk(promotionClient.quote(payload), "POS_PROMOTION_QUOTE_FAILED");
    }

    /**
     * 礼品兑换对齐 10816033345 / 新人礼-小礼物：试算单价以我们维护的目录价为准，不改 POS 入参。
     */
    private void overlayCatalogUnitPrices(Map<String, Object> payload) {
        for (Map<String, Object> item : listValue(payload.get("items"))) {
            String itemId = text(item.get("itemId"));
            long catalogCent = goodsCatalogRepository.findSellPriceCent(itemId);
            if (catalogCent > 0L) {
                item.put("unitPriceCent", catalogCent);
            }
        }
    }

    private PosShendaBillUpload uploadPosRedemptionCouponBillIfNecessary(
            MultiValueMap<String, String> form,
            CrmMemberCodeResolveView member,
            Map<String, Object> quote,
            String orderId
    ) {
        // 餐饮单由餐饮系统处理，销售及退货均不向深大进销存重复记账。
        if ("dinRoom".equalsIgnoreCase(first(form, "storeType"))) {
            log.info("thirdparty.pos.mobileapi.shenda.skip orderId={} reason=dining-order", orderId);
            return null;
        }
        Map<String, Object> coupon = selectedPosRedemptionCoupon(quote);
        if (coupon == null) {
            return null;
        }
        PosMobileProductLine productLine = redemptionProductLine(form, coupon);
        String goodsCode = productLine == null ? "" : normalizeShendaGoodsCode(productLine.productId());
        long amountCent = productLine == null ? 0L : productLine.unitPriceCent();
        long catalogCent = goodsCatalogRepository.findSellPriceCent(goodsCode);
        if (catalogCent > 0L) {
            amountCent = catalogCent;
        }
        if (!StringUtils.hasText(goodsCode) || amountCent <= 0L) {
            log.warn("thirdparty.pos.mobileapi.shenda.skip orderId={} memberNo={} couponNo={} reason=missing-product-or-original-price",
                    orderId, member.memberNo(), text(coupon.get("couponNo")));
            return null;
        }
        ShendaBillUploadRequest request = shendaBillRequest(form, orderId, goodsCode, amountCent);
        ShendaMobileApiResponse response = shendaMobileApiClient.uploadBill(request);
        if (shendaAccepted(response)) {
            log.info("thirdparty.pos.mobileapi.shenda.upload.success orderId={} billNo={} couponNo={} goodsCode={} amountCent={}",
                    orderId, request.billNo(), text(coupon.get("couponNo")), goodsCode, amountCent);
            return new PosShendaBillUpload(request, text(coupon.get("couponNo")));
        }
        if (shendaDuplicate(response)) {
            Optional<ShendaBillUploadRequest> existingBill = callLogRepository
                    .findSuccessfulShendaBillPayload(orderId)
                    .flatMap(this::shendaBillFromPayload)
                    .filter(savedBill -> orderId.equals(savedBill.billNo()) && positivePosGiftBill(savedBill));
            if (existingBill.isPresent()) {
                log.info("thirdparty.pos.mobileapi.shenda.upload.skip orderId={} billNo={} reason=local-success-log",
                        orderId, orderId);
                return new PosShendaBillUpload(existingBill.get(), text(coupon.get("couponNo")));
            }
            String fallbackBillNo = stableShendaSaleBillNo(orderId);
            ShendaBillUploadRequest fallbackRequest = shendaBillRequest(form, fallbackBillNo, goodsCode, amountCent);
            ShendaMobileApiResponse fallbackResponse = shendaMobileApiClient.uploadBill(fallbackRequest);
            if (shendaAccepted(fallbackResponse)) {
                log.warn("thirdparty.pos.mobileapi.shenda.upload.fallback-success orderId={} originalBillNo={} fallbackBillNo={}",
                        orderId, orderId, fallbackBillNo);
                return new PosShendaBillUpload(fallbackRequest, text(coupon.get("couponNo")));
            }
            throw new BizException("POS_SHENDA_BILL_UPLOAD_FAILED", shendaErrorMessage(fallbackResponse));
        }
        throw new BizException("POS_SHENDA_BILL_UPLOAD_FAILED", shendaErrorMessage(response));
    }

    private String stableShendaSaleBillNo(String orderId) {
        return "POSP" + PosMobileHash.sha256(orderId).substring(0, 28).toUpperCase(Locale.ROOT);
    }

    /**
     * 查深大码表：返回 [locationCode, storageCode]，未命中返回 [null, null]。
     */
    private String[] shendaGoodsLocationMapping(String goodsCode) {
        String mapped = goodsCode == null ? null
                : properties.getShendaGoodsLocationMapping().get(goodsCode.trim());
        if (!StringUtils.hasText(mapped) || !mapped.contains("|")) {
            return new String[]{null, null};
        }
        String[] parts = mapped.split("\\|", 2);
        return new String[]{StringUtils.hasText(parts[0]) ? parts[0].trim() : null,
                StringUtils.hasText(parts[1]) ? parts[1].trim() : null};
    }

    private ShendaBillUploadRequest shendaBillRequest(MultiValueMap<String, String> form,
                                                      String orderId,
                                                      String goodsCode,
                                                      long amountCent) {
        String timestamp = SHENDA_TIME_FORMATTER.format(LocalDateTime.now());
        // 码表优先：兑换商品在深大码表（商品→点位|仓库）中命中时按映射上报，
        // 例如城堡餐厅兑换券必须挂 002001，营业数据才能进餐饮；未命中沿用门店透传。
        String[] mapped = shendaGoodsLocationMapping(goodsCode);
        String locationCode = mapped[0] != null ? mapped[0] : firstNonBlank(
                first(form, "shendaLocationCode"),
                first(form, "locationCode"),
                first(form, "storeCode"),
                first(form, "merchantId"),
                first(form, "productStoreId"),
                properties.getShendaLocationCode()
        );
        String storageCode = mapped[1] != null ? mapped[1] : firstNonBlank(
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
        // 码表命中的兑换商品按"全额优惠"口径上报：行卖价=目录原价（账单金额），
        // 行实收=0（=优惠额）；深大餐饮模块把 PayTypeCode 25 当红字冲抵记账，
        // 货款与支付同额对传会被记成数量-1、金额-390 的退款单。
        String goodsPaySum = mapped[0] != null ? "0.00" : amount;
        goods.put("PaySum", goodsPaySum);
        Map<String, Object> pay = new LinkedHashMap<>();
        pay.put("PayTypeCode", "25");
        pay.put("PaySum", goodsPaySum);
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

    private Map<String, Object> shendaBillPayload(ShendaBillUploadRequest request) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timeStamp", request.timeStamp());
        payload.put("billNo", request.billNo());
        payload.put("tradeDate", request.tradeDate());
        payload.put("locationCode", request.locationCode());
        payload.put("storageCode", request.storageCode());
        payload.put("GoodsInfo", request.goodsInfo());
        payload.put("PayInfo", request.payInfo());
        return payload;
    }

    private Optional<ShendaBillUploadRequest> originalShendaBill(PosMobileOrderRecord order) {
        if ("dinRoom".equalsIgnoreCase(order.storeType())) {
            return Optional.empty();
        }
        Map<String, Object> confirmResponse = order.confirmResponse();
        if (booleanValue(confirmResponse.get("shendaBillUploaded"))) {
            Optional<ShendaBillUploadRequest> saved = shendaBillFromPayload(
                    mapValue(confirmResponse.get("shendaBillPayload"))
            ).filter(this::positivePosGiftBill);
            if (saved.isPresent()) {
                return saved;
            }
            log.warn("thirdparty.pos.mobileapi.shenda.snapshot.invalid orderId={}", order.orderId());
        }
        Optional<Map<String, Object>> historicalPayload =
                callLogRepository.findSuccessfulShendaBillPayload(order.orderId());
        if (historicalPayload.isEmpty()) {
            return Optional.empty();
        }
        Optional<ShendaBillUploadRequest> historicalBill = historicalPayload
                .flatMap(this::shendaBillFromPayload)
                .filter(this::positivePosGiftBill);
        if (historicalBill.isEmpty()) {
            throw new BizException("POS_SHENDA_ORDER_LOG_INVALID", "POS 深大原单成功日志缺少有效正单快照");
        }
        return historicalBill;
    }

    private PosShendaRefundTask prepareShendaRefundTask(PosMobileOrderRecord order,
                                                        ShendaBillUploadRequest originalBill,
                                                        String sourceReturnBillNo,
                                                        String requestHash,
                                                        String returnId,
                                                        String productInfo,
                                                        Map<String, Object> returnResponse,
                                                        List<String> couponNos) {
        // 有 POS 退货单号时，深大退单复用该单号（与销售 uploadBill 复用 POS 销售单号一致），
        // 避免再生成 POSR 导致 POS 列表出现「营销系统退单 + POS 本机 0 元退单」两行。
        String refundBillNo = resolveShendaRefundBillNo(originalBill.billNo(), sourceReturnBillNo);
        ShendaBillUploadRequest candidateRefundBill = shendaRefundBillRequest(originalBill, refundBillNo);
        String payloadHash = shendaRefundPayloadHash(candidateRefundBill);
        Map<String, Object> context = new LinkedHashMap<>();
        context.put(PosShendaRefundTask.CONTEXT_PRODUCT_INFO, productInfo);
        context.put(PosShendaRefundTask.CONTEXT_RETURN_RESPONSE, returnResponse);
        context.put(PosShendaRefundTask.CONTEXT_COUPON_NOS, couponNos);
        context.put(PosShendaRefundTask.CONTEXT_SOURCE_RETURN_BILL_NO, defaultText(sourceReturnBillNo));
        PosShendaRefundTask task = shendaRefundTaskRepository.prepare(new PosShendaRefundTask.Draft(
                order.orderId(),
                originalBill.billNo(),
                refundBillNo,
                requestHash,
                returnId,
                payloadHash,
                context,
                shendaBillPayload(candidateRefundBill),
                properties.getShendaRefundRetryMaxAttempts()
        )).task();
        ShendaBillUploadRequest persistedRefundBill = shendaBillFromPayload(task.requestPayload()
        ).orElseThrow(() -> new BizException(
                "POS_SHENDA_REFUND_TASK_INVALID",
                "POS 深大退单任务缺少有效请求快照"
        ));
        String actualPayloadHash = shendaRefundPayloadHash(persistedRefundBill);
        if (!originalBill.billNo().equals(task.originalBillNo())
                || !refundBillNo.equals(task.refundBillNo())
                || !requestHash.equals(task.canonicalRequestHash())
                || !returnId.equals(task.returnId())
                || !payloadHash.equals(task.payloadHash())
                || !task.payloadHash().equals(actualPayloadHash)
                || !negativePosGiftBill(persistedRefundBill)) {
            throw new BizException("POS_SHENDA_REFUND_TASK_CONFLICT", "POS 深大退单任务与原单不一致");
        }
        return task;
    }

    public void retryPendingShendaGiftRefunds() {
        if (!properties.isShendaRefundRetryEnabled()) {
            return;
        }
        List<PosShendaRefundTask> tasks = shendaRefundTaskRepository.claimDue(
                shendaRefundWorkerId,
                properties.getShendaRefundRetryBatchSize(),
                properties.getShendaRefundRetryLeaseDuration()
        );
        for (PosShendaRefundTask task : tasks) {
            try {
                resumeClaimedShendaGiftRefund(task);
            } catch (RuntimeException exception) {
                log.warn("thirdparty.pos.shenda.refund.compensation.retry-failed orderId={} refundBillNo={} error={}",
                        task.orderId(), task.refundBillNo(), exception.getMessage());
            }
        }
    }

    private Map<String, Object> resumeClaimedShendaGiftRefund(PosShendaRefundTask claimedTask) {
        PosShendaRefundTask task = shendaRefundTaskRepository.renewLease(
                claimedTask.orderId(),
                claimedTask.leaseToken(),
                properties.getShendaRefundRetryLeaseDuration()
        ).orElseThrow(() -> new BizException(
                "POS_SHENDA_REFUND_LEASE_LOST",
                "POS 深大退单任务执行权已转移，请稍后重试"
        ));
        try {
            if (task.stage().rank() < PosShendaRefundStage.SHENDA_CONFIRMED.rank()) {
                uploadShendaRefundBill(task);
                task = advanceClaimedShendaRefundTask(task, PosShendaRefundStage.SHENDA_CONFIRMED);
            }
            PosMobileOrderRecord order = orderRepository.findOrder(task.orderId())
                    .orElseThrow(() -> new BizException("POS_ORDER_NOT_FOUND", "订单不存在"));
            Map<String, Object> response = new LinkedHashMap<>(mapValue(
                    task.contextPayload().get(PosShendaRefundTask.CONTEXT_RETURN_RESPONSE)
            ));
            List<String> couponNos = stringListValue(
                    task.contextPayload().get(PosShendaRefundTask.CONTEXT_COUPON_NOS)
            );
            if (couponNos.isEmpty()) {
                throw new BizException("POS_SHENDA_REFUND_COUPON_MISSING", "POS 深大退单任务缺少礼品券号");
            }
            Map<String, Object> refundResult;
            if (task.stage().rank() >= PosShendaRefundStage.COUPON_RETURNED.rank()) {
                refundResult = returnedCouponResult(couponNos);
            } else {
                Map<String, Object> refundRequest = new LinkedHashMap<>();
                refundRequest.put("userId", order.userId());
                refundRequest.put("orderNo", task.orderId());
                refundRequest.put("refundNo", task.returnId());
                refundRequest.put("refundAmountCent", amountCent(response.get("nowReturnAmount")));
                refundRequest.put("refundType", "FULL");
                refundRequest.put("idempotencyKey", task.canonicalRequestHash());
                refundRequest.put("couponNos", couponNos);
                refundRequest.put("reason", POS_SHENDA_GIFT_FULL_RETURN_REASON);
                refundResult = requireOk(
                        promotionClient.refundReturnCoupons(refundRequest),
                        "POS_PROMOTION_REFUND_RETURN_FAILED"
                );
                List<String> returnedCouponNos = stringListValue(refundResult.get("returnedCouponNos"));
                if (!returnedCouponNos.containsAll(couponNos)) {
                    throw new BizException(
                            "POS_SHENDA_GIFT_COUPON_RETURN_FAILED",
                            "POS 深大兑换退单已确认，但礼品券未全部退回"
                    );
                }
                task = advanceClaimedShendaRefundTask(task, PosShendaRefundStage.COUPON_RETURNED);
            }
            applyRefundReturnResult(response, refundResult);
            if (!"dinRoom".equalsIgnoreCase(order.storeType())) {
                response.put("shendaRefundBillUploaded", true);
                response.put("shendaRefundBillNo", task.refundBillNo());
            } else {
                response.remove("shendaRefundBillUploaded");
                response.remove("shendaRefundBillNo");
            }
            String sourceReturnBillNo = text(
                    task.contextPayload().get(PosShendaRefundTask.CONTEXT_SOURCE_RETURN_BILL_NO)
            );
            if (StringUtils.hasText(sourceReturnBillNo)) {
                response.put("sourceReturnBillNo", sourceReturnBillNo);
            }
            long returnedCardCoinCent = amountCentOrZero(response.get("cardCoin"));
            if (returnedCardCoinCent > 0L) {
                CrmPosKcoinTransactionView kcoinRefund = refundKcoin(
                        order,
                        task.returnId(),
                        returnedCardCoinCent
                );
                response.put("kcoinBalanceAfter", yuan(kcoinRefund.afterBalanceCent()));
            }
            response.put("returnId", task.returnId());
            response.put("_EVENT_MESSAGE_", "退货成功！");
            shendaRefundTaskRepository.saveReturnAndComplete(
                    task.orderId(),
                    task.leaseToken(),
                    response
            );
            publishPosReturnConfirmed(task.orderId(), response);
            log.info("thirdparty.pos.mobileapi.return.success orderId={} returnId={} recovery=true",
                    task.orderId(), task.returnId());
            return response;
        } catch (RuntimeException exception) {
            Optional<PosShendaRefundTask> failedTask = shendaRefundTaskRepository.recordFailureAndRelease(
                    task.orderId(),
                    task.leaseToken(),
                    exception instanceof BizException bizException
                            ? bizException.code()
                            : exception.getClass().getSimpleName(),
                    exception.getMessage(),
                    properties.getShendaRefundRetryInitialBackoff(),
                    properties.getShendaRefundRetryMaxBackoff()
            );
            if (failedTask.isEmpty()) {
                log.error("thirdparty.pos.shenda.refund.compensation.failure-not-recorded orderId={} "
                                + "refundBillNo={} error={}",
                        task.orderId(), task.refundBillNo(), exception.getMessage());
            }
            throw exception;
        }
    }

    private PosShendaRefundTask advanceClaimedShendaRefundTask(PosShendaRefundTask task,
                                                               PosShendaRefundStage targetStage) {
        return shendaRefundTaskRepository.advanceStage(
                task.orderId(),
                task.leaseToken(),
                targetStage
        ).orElseThrow(() -> new BizException(
                "POS_SHENDA_REFUND_LEASE_LOST",
                "POS 深大退单任务状态未推进，请稍后重试"
        ));
    }

    private Map<String, Object> returnedCouponResult(List<String> couponNos) {
        return Map.of(
                "returnedCount", couponNos.size(),
                "returnedCouponNos", couponNos,
                "pendingReviewCount", 0,
                "pendingReviewCouponNos", List.of(),
                "notReturnedCount", 0,
                "notReturnedCouponNos", List.of()
        );
    }

    private BizException unavailableShendaRefundTask(PosShendaRefundTask task) {
        if (task.taskStatus() == PosShendaRefundTaskStatus.FAILED) {
            return new BizException(
                    "POS_SHENDA_REFUND_MANUAL_REQUIRED",
                    "POS 深大退单自动重试已达上限，请人工核对后重开任务"
            );
        }
        return new BizException(
                "POS_SHENDA_REFUND_PROCESSING",
                "POS 深大退单正在处理或等待重试，请稍后查询"
        );
    }

    private void uploadShendaRefundBill(PosShendaRefundTask task) {
        PosMobileOrderRecord order = orderRepository.findOrder(task.orderId())
                .orElseThrow(() -> new BizException("POS_ORDER_NOT_FOUND", "订单不存在"));
        // 已建立的餐饮退款补偿任务也跳过进销存，继续执行退券及本地退货流程。
        if ("dinRoom".equalsIgnoreCase(order.storeType())) {
            log.info("thirdparty.pos.mobileapi.shenda.refund.skip orderId={} reason=dining-order", task.orderId());
            return;
        }
        ShendaBillUploadRequest refundBill = shendaBillFromPayload(task.requestPayload())
                .orElseThrow(() -> new BizException(
                        "POS_SHENDA_REFUND_TASK_INVALID",
                        "POS 深大退单任务缺少有效请求快照"
                ));
        if (!task.payloadHash().equals(shendaRefundPayloadHash(refundBill))
                || !negativePosGiftBill(refundBill)) {
            throw new BizException("POS_SHENDA_REFUND_TASK_CONFLICT", "POS 深大退单任务请求快照不一致");
        }
        String refundBillNo = refundBill.billNo();
        Optional<Map<String, Object>> successfulPayload =
                callLogRepository.findSuccessfulShendaBillPayload(refundBillNo);
        if (successfulPayload.isPresent()) {
            boolean successfulRefund = successfulPayload
                    .flatMap(this::shendaBillFromPayload)
                    .filter(request -> task.payloadHash().equals(shendaRefundPayloadHash(request)))
                    .filter(this::negativePosGiftBill)
                    .isPresent();
            if (!successfulRefund) {
                throw new BizException("POS_SHENDA_REFUND_LOG_INVALID", "POS 深大退单成功日志与退款结构不一致");
            }
            log.info("thirdparty.pos.mobileapi.shenda.refund.skip billNo={} reason=local-success-log",
                    refundBillNo);
            return;
        }
        ShendaMobileApiResponse response = shendaMobileApiClient.uploadBill(refundBill);
        if (shendaAccepted(response)) {
            log.info("thirdparty.pos.mobileapi.shenda.refund.success refundBillNo={}", refundBillNo);
            return;
        }
        if (shendaDuplicate(response)) {
            log.warn("thirdparty.pos.mobileapi.shenda.refund.duplicate.accepted billNo={} reason=durable-task-match",
                    refundBillNo);
            return;
        }
        String errorMessage = shendaErrorMessage(response);
        throw new BizException("POS_SHENDA_REFUND_BILL_UPLOAD_FAILED", errorMessage);
    }

    private boolean shendaDuplicate(ShendaMobileApiResponse response) {
        if (response == null || shendaAccepted(response)) {
            return false;
        }
        String message = shendaErrorMessage(response);
        return message.contains("单号") && (message.contains("已存在") || message.contains("重复"));
    }

    private String shendaRefundPayloadHash(ShendaBillUploadRequest request) {
        StringBuilder canonical = new StringBuilder();
        canonical.append(defaultText(request.billNo())).append('|')
                .append(defaultText(request.locationCode())).append('|')
                .append(defaultText(request.storageCode()));
        for (Map<String, Object> goods : request.goodsInfo()) {
            canonical.append("|G:")
                    .append(text(goods.get("goodscode"))).append(':')
                    .append(intValue(goods.get("GoodsCount"), 0)).append(':')
                    .append(amountCentOrZero(goods.get("sellprice"))).append(':')
                    .append(amountCentOrZero(goods.get("rebate"))).append(':')
                    .append(amountCentOrZero(goods.get("PaySum")));
        }
        for (Map<String, Object> pay : request.payInfo()) {
            canonical.append("|P:")
                    .append(text(pay.get("PayTypeCode"))).append(':')
                    .append(amountCentOrZero(pay.get("PaySum")));
        }
        return PosMobileHash.sha256(canonical.toString());
    }

    private ShendaBillUploadRequest shendaRefundBillRequest(ShendaBillUploadRequest originalBill,
                                                            String refundBillNo) {
        String timestamp = SHENDA_TIME_FORMATTER.format(LocalDateTime.now());
        List<Map<String, Object>> goodsInfo = originalBill.goodsInfo().stream()
                .map(this::negativeShendaGoods)
                .toList();
        long originalPayCent = originalBill.payInfo().stream()
                .mapToLong(pay -> Math.abs(amountCentOrZero(pay.get("PaySum"))))
                .sum();
        if (originalPayCent == 0L) {
            // 全额优惠口径销售单实收为 0，红字冲销按货款原价取负，
            // 否则金额变 -0.00 会被退单任务校验拒绝（与原单不一致）。
            originalPayCent = originalBill.goodsInfo().stream()
                    .mapToLong(goods -> Math.abs(amountCentOrZero(goods.get("sellprice")))
                            * Math.abs(intValue(goods.get("GoodsCount"), 0)))
                    .sum();
        }
        Map<String, Object> pay = new LinkedHashMap<>();
        pay.put("PayTypeCode", "25");
        pay.put("PaySum", yuan(-originalPayCent).toPlainString());
        return new ShendaBillUploadRequest(
                timestamp,
                refundBillNo,
                timestamp,
                originalBill.locationCode(),
                originalBill.storageCode(),
                goodsInfo,
                List.of(pay)
        );
    }

    private Map<String, Object> negativeShendaGoods(Map<String, Object> original) {
        Map<String, Object> goods = new LinkedHashMap<>();
        long sellpriceCent = Math.abs(amountCentOrZero(original.get("sellprice")));
        int count = Math.abs(intValue(original.get("GoodsCount"), 0));
        long goodsPayCent = Math.abs(amountCentOrZero(original.get("PaySum")));
        if (goodsPayCent == 0L) {
            goodsPayCent = sellpriceCent * count;
        }
        goods.put("goodscode", text(original.get("goodscode")));
        goods.put("GoodsCount", -count);
        goods.put("sellprice", yuan(sellpriceCent).toPlainString());
        goods.put("rebate", "0.00");
        goods.put("PaySum", yuan(-goodsPayCent).toPlainString());
        return goods;
    }

    private Optional<ShendaBillUploadRequest> shendaBillFromPayload(Map<String, Object> payload) {
        if (payload.isEmpty()) {
            return Optional.empty();
        }
        List<Map<String, Object>> goodsInfo = listValue(firstNonNull(
                payload.get("GoodsInfo"),
                payload.get("goodsInfo")
        ));
        List<Map<String, Object>> payInfo = listValue(firstNonNull(
                payload.get("PayInfo"),
                payload.get("payInfo")
        ));
        String billNo = text(payload.get("billNo"));
        if (!StringUtils.hasText(billNo) || goodsInfo.isEmpty() || payInfo.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new ShendaBillUploadRequest(
                text(payload.get("timeStamp")),
                billNo,
                text(payload.get("tradeDate")),
                text(payload.get("locationCode")),
                text(payload.get("storageCode")),
                goodsInfo,
                payInfo
        ));
    }

    private boolean positivePosGiftBill(ShendaBillUploadRequest request) {
        // 全额优惠口径（码表商品）行实收/支付为 0，仍是有效销售单，判重需放行 PaySum>=0。
        return request.goodsInfo().size() == 1
                && request.payInfo().size() == 1
                && request.goodsInfo().stream().allMatch(goods ->
                        intValue(goods.get("GoodsCount"), 0) > 0
                                && amountCentOrZero(goods.get("sellprice")) > 0L
                                && amountCentOrZero(goods.get("rebate")) == 0L
                                && amountCentOrZero(goods.get("PaySum")) >= 0L
                ) && request.payInfo().stream().allMatch(pay ->
                        "25".equals(text(pay.get("PayTypeCode")))
                                && amountCentOrZero(pay.get("PaySum")) >= 0L
                );
    }

    private boolean negativePosGiftBill(ShendaBillUploadRequest request) {
        return request.goodsInfo().size() == 1
                && request.payInfo().size() == 1
                && request.goodsInfo().stream().allMatch(goods ->
                        intValue(goods.get("GoodsCount"), 0) < 0
                                && amountCentOrZero(goods.get("sellprice")) > 0L
                                && amountCentOrZero(goods.get("rebate")) == 0L
                                && amountCentOrZero(goods.get("PaySum")) < 0L
                ) && request.payInfo().stream().allMatch(pay ->
                        "25".equals(text(pay.get("PayTypeCode")))
                                && amountCentOrZero(pay.get("PaySum")) < 0L
                );
    }

    private List<String> shendaGiftCouponNos(PosMobileOrderRecord order) {
        String savedCouponNo = text(order.confirmResponse().get("shendaGiftCouponNo"));
        if (StringUtils.hasText(savedCouponNo)) {
            return List.of(savedCouponNo);
        }
        List<String> selectedCouponNos = selectedOrderCouponNos(order);
        if (selectedCouponNos.size() == 1) {
            return selectedCouponNos;
        }
        if (selectedCouponNos.isEmpty()) {
            throw new BizException("POS_SHENDA_REFUND_COUPON_MISSING", "POS 深大兑换原单缺少已核销礼品券号");
        }
        throw new BizException("POS_SHENDA_REFUND_COUPON_AMBIGUOUS", "POS 深大兑换原单无法唯一识别礼品券号");
    }

    private List<String> selectedOrderCouponNos(PosMobileOrderRecord order) {
        LinkedHashSet<String> couponNos = new LinkedHashSet<>();
        for (Map<String, Object> coupon : listValue(order.quoteResponse().get("productPromoCode"))) {
            String couponNo = text(coupon.get("productPromoCodeId"));
            if (StringUtils.hasText(couponNo)) {
                couponNos.add(couponNo);
            }
        }
        return List.copyOf(couponNos);
    }

    private String resolveShendaRefundBillNo(String originalShendaBillNo, String sourceReturnBillNo) {
        if (StringUtils.hasText(sourceReturnBillNo)) {
            return sourceReturnBillNo.trim();
        }
        return stableShendaRefundBillNo(originalShendaBillNo);
    }

    private String stableShendaRefundBillNo(String originalShendaBillNo) {
        String billHash = PosMobileHash.sha256(originalShendaBillNo);
        return "POSR" + billHash.substring(0, Math.min(28, billHash.length())).toUpperCase(Locale.ROOT);
    }

    private String stableReturnId(String requestHash) {
        return "RET" + requestHash.substring(0, Math.min(24, requestHash.length())).toUpperCase(Locale.ROOT);
    }

    private String fullReturnOperationHash(String orderId) {
        return PosMobileHash.sha256("pos-full-return|" + orderId);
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
                                                                 String promotionSnapshotNo,
                                                                 RuntimeException cause) {
        List<String> couponNos = selectedCouponNos(quote);
        if (couponNos.isEmpty()) {
            return;
        }
        String compensationAttemptNo = orderId + "-" + promotionSnapshotNo + "-SHENDA-FAILED";
        Map<String, Object> refundRequest = new LinkedHashMap<>();
        refundRequest.put("userId", member.externalUserId());
        refundRequest.put("orderNo", orderId);
        refundRequest.put("refundNo", compensationAttemptNo);
        refundRequest.put("couponNos", couponNos);
        refundRequest.put("refundAmountCent", quote == null ? 0L : longValue(quote.get("discountAmountCent"), 0L));
        refundRequest.put("refundType", "FULL");
        refundRequest.put("idempotencyKey", compensationAttemptNo.toLowerCase(Locale.ROOT));
        refundRequest.put("reason", SHENDA_ORDER_UPLOAD_FAILED_REASON);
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
        boolean publicSaleQuote = preserveReturnSign && !returnCalculation;
        Map<String, Long> selectedCouponAllocations = selectedCouponAllocations(quote);
        // 旧 POS 付款/退款页直接按 productList.itemAmount 收退款。金额券可把券额加回商品行再靠
        // productPromoCode.amount 拆支付；GIFT 全额兑换销售和退货都不能加回，否则现场仍会弹出剩余应收/应退。
        Map<String, Long> displayCouponAmounts = Map.of();
        if (preserveReturnSign && !hasSelectedGiftCoupon(quote)) {
            displayCouponAmounts = selectedCouponAllocations;
        }
        Map<String, Allocation> allocations = allocations(quote, displayCouponAmounts);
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
        response.put("favorable", publicSaleQuote
                ? yuan(0L)
                : yuan(signedAmount(discountAmountCent, returnCalculation)));
        response.put("checkOutPaymentId", paymentMethodId(usedActCoinCent, usedCardCoinCent));
        response.put("availActCoin", yuan(availableActCoinCent));
        response.put("availCardCoin", yuan(availableCardCoinCent));
        response.put("yetActCoin", yuan(signedAmount(usedActCoinCent, returnCalculation)));
        response.put("yetCardCoin", yuan(signedAmount(usedCardCoinCent, returnCalculation)));
        response.put("amount", yuan(signedAmount(cashPayableAmountCent, returnCalculation)));
        response.put("paymentMethodList", paymentMethodList());
        response.put("paymentMethod", paymentMethod(usedActCoinCent, usedCardCoinCent));
        response.put("productPromoCodeList", couponList(quote, false, returnCalculation));
        response.put("usePromoList", publicSaleQuote ? List.of() : usePromoList(quote));
        response.put("partyMessage", partyMessage(member));
        response.put("productPromoCode", couponList(quote, true, returnCalculation));
        response.put("canUseKCoin", yuan(usableCardCoinCent));
        response.put("productAmount", yuan(signedAmount(productAmountCent, returnCalculation)));
        response.put("KCoinOffsetAmount", yuan(signedAmount(usedCardCoinCent, returnCalculation)));
        response.put("actCoin", yuan(signedAmount(usedActCoinCent, returnCalculation)));
        response.put("cardCoin", yuan(signedAmount(usedCardCoinCent, returnCalculation)));
        response.put("productList", productList(lines, allocations));
        if (!preserveReturnSign && !selectedCouponAllocations.isEmpty()) {
            Map<String, Object> storedCouponAllocations = new LinkedHashMap<>();
            selectedCouponAllocations.forEach(
                    (lineNo, amountCent) -> storedCouponAllocations.put(lineNo, yuan(amountCent))
            );
            response.put(INTERNAL_COUPON_ALLOCATION_KEY, storedCouponAllocations);
        }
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


    private List<Map<String, Object>> productList(List<PosMobileProductLine> lines,
                                                   Map<String, Allocation> allocations) {
        return lines.stream()
                .map(line -> {
                    Allocation allocation = allocations.get(line.lineNo());
                    long displayItemAmountCent = allocation == null
                            ? line.amountCent()
                            : allocation.payableAmountCent();
                    long itemAmountCent = line.quantity() < 0
                            ? -Math.abs(displayItemAmountCent)
                            : Math.abs(displayItemAmountCent);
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
                    item.put("productName", resolveProductName(line.productId(), allocation == null ? "" : allocation.itemName()));
                    return item;
                })
                .toList();
    }

    /**
     * POS productInfo 不带名称。优先用促销分摊名，否则回填商城/深大主数据，避免 productName=商品编码。
     */
    private String resolveProductName(String productId, String allocationName) {
        String normalizedId = text(productId);
        String normalizedName = text(allocationName);
        if (StringUtils.hasText(normalizedName) && !normalizedName.equals(normalizedId)) {
            return normalizedName;
        }
        String catalogName = goodsCatalogRepository.findItemName(normalizedId);
        if (StringUtils.hasText(catalogName) && !catalogName.equals(normalizedId)) {
            return catalogName;
        }
        return StringUtils.hasText(normalizedId) ? normalizedId : normalizedName;
    }

    private long signedAmount(long amountCent, boolean returnCalculation) {
        return returnCalculation ? -Math.abs(amountCent) : Math.abs(amountCent);
    }

    private Map<String, Allocation> allocations(Map<String, Object> quote,
                                                Map<String, Long> couponAmountsByLine) {
        Map<String, Allocation> result = new LinkedHashMap<>();
        for (Map<String, Object> item : listValue(quote.get("itemAllocations"))) {
            String lineNo = text(item.get("lineNo"));
            if (StringUtils.hasText(lineNo)) {
                result.put(lineNo, new Allocation(
                        text(item.get("itemName")),
                        longValue(item.get("payableAmountCent"), longValue(item.get("originalAmountCent"), 0L))
                                + couponAmountsByLine.getOrDefault(lineNo, 0L)
                ));
            }
        }
        return result;
    }

    /**
     * 按 promotion 的分摊顺序重放优惠，恢复已选券在各商品行承担的金额。
     * POS 商品行展示券前结算基数，productPromoCode.amount 再单列券支付，避免把券重复扣减。
     */
    private Map<String, Long> selectedCouponAllocations(Map<String, Object> quote) {
        LinkedHashSet<String> selectedCouponNos = new LinkedHashSet<>(selectedCouponNos(quote));
        if (selectedCouponNos.isEmpty()) {
            return Map.of();
        }
        Map<String, Long> remainingByLine = new LinkedHashMap<>();
        for (Map<String, Object> item : listValue(quote.get("itemAllocations"))) {
            String lineNo = text(item.get("lineNo"));
            if (StringUtils.hasText(lineNo)) {
                remainingByLine.put(lineNo, Math.max(0L, longValue(item.get("originalAmountCent"), 0L)));
            }
        }
        Map<String, Long> couponAmountsByLine = new LinkedHashMap<>();
        for (Map<String, Object> discount : listValue(quote.get("appliedDiscounts"))) {
            List<String> affectedLineNos = stringListValue(discount.get("affectedLineNos")).stream()
                    .filter(remainingByLine::containsKey)
                    .toList();
            if (affectedLineNos.isEmpty()) {
                affectedLineNos = new ArrayList<>(remainingByLine.keySet());
            }
            long availableTotal = affectedLineNos.stream()
                    .mapToLong(lineNo -> Math.max(0L, remainingByLine.getOrDefault(lineNo, 0L)))
                    .sum();
            if (availableTotal <= 0L) {
                continue;
            }
            long discountAmountCent = Math.min(
                    Math.abs(longValue(discount.get("discountAmountCent"), 0L)),
                    availableTotal
            );
            String couponNo = text(discount.get("couponNo"));
            if (!selectedCouponNos.contains(couponNo)) {
                String discountCode = text(discount.get("discountCode"));
                couponNo = selectedCouponNos.contains(discountCode) ? discountCode : "";
            }
            long allocatedCent = 0L;
            for (int index = 0; index < affectedLineNos.size(); index++) {
                String lineNo = affectedLineNos.get(index);
                long availableCent = Math.max(0L, remainingByLine.getOrDefault(lineNo, 0L));
                long lineDiscountCent = index == affectedLineNos.size() - 1
                        ? discountAmountCent - allocatedCent
                        : discountAmountCent * availableCent / availableTotal;
                lineDiscountCent = Math.min(lineDiscountCent, availableCent);
                allocatedCent += lineDiscountCent;
                remainingByLine.put(lineNo, availableCent - lineDiscountCent);
                if (StringUtils.hasText(couponNo) && lineDiscountCent > 0L) {
                    couponAmountsByLine.merge(lineNo, lineDiscountCent, Long::sum);
                }
            }
        }
        return couponAmountsByLine;
    }

    private List<Map<String, Object>> couponList(Map<String, Object> quote,
                                                 boolean selectedOnly,
                                                 boolean returnCalculation) {
        Map<String, Long> selectedCouponAmounts = selectedCouponAmounts(quote);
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
            item.put("promoCodeType", promoCodeType(coupon));
            item.put("isOfflinePromo", "Y");
            String couponNo = text(coupon.get("couponNo"));
            // 深大选券窗读 value 作“价值金额”；0 元 GIFT 面额为 0，需回落兑换商品原价，否则现场显示 0.00。
            long faceValueCent = Math.max(0L, longValue(coupon.get("discountAmountCent"), 0L));
            if (faceValueCent <= 0L && isGiftCoupon(coupon)) {
                faceValueCent = giftCouponDisplayValueCent(quote, coupon);
            }
            long appliedValueCent = selectedCouponAmounts.getOrDefault(couponNo, faceValueCent);
            long couponValueCent = selected ? appliedValueCent : faceValueCent;
            item.put("value", yuan(returnCalculation
                    ? -Math.abs(couponValueCent)
                    : couponValueCent));
            if (selectedOnly) {
                long couponAmountCent = selectedCouponAmounts.getOrDefault(couponNo, 0L);
                item.put("amount", yuan(signedAmount(couponAmountCent, returnCalculation)));
            }
            item.put("tag", text(coupon.get("reason")));
            coupons.add(item);
        }
        return coupons;
    }

    private boolean isGiftCoupon(Map<String, Object> coupon) {
        return "GIFT".equalsIgnoreCase(text(coupon.get("couponType")).trim());
    }

    private boolean hasSelectedGiftCoupon(Map<String, Object> quote) {
        for (Map<String, Object> coupon : listValue(quote.get("availableCoupons"))) {
            if (Boolean.TRUE.equals(coupon.get("selected")) && isGiftCoupon(coupon)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasGiftPromoCode(Map<String, Object> quoteResponse) {
        for (Map<String, Object> coupon : listValue(quoteResponse.get("productPromoCode"))) {
            if (intValue(coupon.get("promoCodeType"), 0) == 4
                    || "GIFT".equalsIgnoreCase(text(coupon.get("couponType")).trim())) {
                return true;
            }
        }
        for (Map<String, Object> coupon : listValue(quoteResponse.get("productPromoCodeList"))) {
            if (intValue(coupon.get("promoCodeType"), 0) == 4
                    || "GIFT".equalsIgnoreCase(text(coupon.get("couponType")).trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 0 元礼品券没有券面额，选券列表用兑换目标商品原价展示价值金额（对齐金额券返回券面的口径）。
     */
    private long giftCouponDisplayValueCent(Map<String, Object> quote, Map<String, Object> coupon) {
        List<String> targetIds = stringListValue(firstNonNull(
                coupon.get("targetIds"),
                coupon.get("applicableObjectIds"),
                coupon.get("applicableProductIds"),
                coupon.get("productIds")
        )).stream()
                .map(this::normalizeShendaGoodsCode)
                .filter(StringUtils::hasText)
                .toList();
        long matchedOriginalCent = 0L;
        for (Map<String, Object> item : listValue(quote.get("itemAllocations"))) {
            String itemId = normalizeShendaGoodsCode(text(item.get("itemId")));
            if (!StringUtils.hasText(itemId)) {
                continue;
            }
            if (targetIds.isEmpty() || targetIds.contains(itemId)) {
                matchedOriginalCent += Math.max(0L, longValue(item.get("originalAmountCent"), 0L));
            }
        }
        if (matchedOriginalCent > 0L) {
            return matchedOriginalCent;
        }
        return Math.max(0L, longValue(quote.get("originalAmountCent"), 0L));
    }

    private int promoCodeType(Map<String, Object> coupon) {
        return switch (text(coupon.get("couponType")).trim().toUpperCase(Locale.ROOT)) {
            case "AMOUNT", "CASH", "MONEY" -> 1;
            case "SPECIAL", "SPECIAL_PRICE", "FIXED_PRICE" -> 3;
            case "GIFT" -> 4;
            default -> 2;
        };
    }

    /**
     * 深大 mobileapi 的 paymentMethod 表示券后剩余款；已选券金额通过 productPromoCode.amount 单列。
     * 必须取实际应用优惠明细，不能取券面额：0 元 GIFT 券的实际支付金额来自 COUPON_GIFT 优惠行。
     */
    private Map<String, Long> selectedCouponAmounts(Map<String, Object> quote) {
        List<String> couponNos = selectedCouponNos(quote);
        if (couponNos.isEmpty()) {
            return Map.of();
        }
        long allocatedAmountCent = selectedCouponAllocations(quote).values().stream()
                .mapToLong(Long::longValue)
                .sum();
        return Map.of(couponNos.getFirst(), allocatedAmountCent);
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

    private Map<String, Object> publicConfirmResponse(Map<String, Object> persistedResponse) {
        Map<String, Object> response = new LinkedHashMap<>(persistedResponse);
        INTERNAL_CONFIRM_RESPONSE_KEYS.forEach(response::remove);
        return overlayWhitelistedGiftReceiptOriginalAmounts(response);
    }

    /**
     * 白名单内大额兑换券（餐饮/旅拍）对外回原价行金额，小票合计按目录原价展示；
     * 现金应付仍是 amount=0，落库快照保持 0。白名单外礼品券（新人礼小礼物等）
     * 保持 itemAmount=0——旧 POS 付款页按 itemAmount 收款，回原价会导致 0 元兑换无法结账。
     */
    private Map<String, Object> overlayWhitelistedGiftReceiptOriginalAmounts(Map<String, Object> response) {
        if (response == null || response.isEmpty() || amountCentOrZero(response.get("amount")) > 0L) {
            return response;
        }
        if (whitelistedGiftCouponTemplate(response) == null) {
            return response;
        }
        List<Map<String, Object>> originalList = listValue(response.get("productList"));
        if (originalList.isEmpty()) {
            return response;
        }
        List<Map<String, Object>> productList = new ArrayList<>();
        boolean changed = false;
        for (Map<String, Object> item : originalList) {
            Map<String, Object> copy = new LinkedHashMap<>(item);
            if (amountCentOrZero(copy.get("itemAmount")) <= 0L) {
                long catalogCent = goodsCatalogRepository.findSellPriceCent(text(copy.get("productId")));
                long unit = catalogCent > 0L ? catalogCent : amountCentOrZero(copy.get("price"));
                int qty = Math.max(Math.abs(intValue(copy.get("quantity"), 1)), 1);
                if (unit > 0L) {
                    copy.put("itemAmount", yuan(unit * (long) qty));
                    changed = true;
                }
            }
            productList.add(copy);
        }
        if (!changed) {
            return response;
        }
        Map<String, Object> overlaid = new LinkedHashMap<>(response);
        overlaid.put("productList", productList);
        return overlaid;
    }

    /**
     * 命中白名单的礼品券返回其模板号（productPromoId 即券模板），否则 null。
     */
    private String whitelistedGiftCouponTemplate(Map<String, Object> response) {
        List<String> whitelist = properties.getReceiptOriginalAmountCouponTemplates();
        if (whitelist == null || whitelist.isEmpty()) {
            return null;
        }
        for (String key : List.of("productPromoCode", "productPromoCodeList")) {
            for (Map<String, Object> coupon : listValue(response.get(key))) {
                boolean gift = intValue(coupon.get("promoCodeType"), 0) == 4
                        || "GIFT".equalsIgnoreCase(text(coupon.get("couponType")).trim());
                String template = text(coupon.get("productPromoId")).trim();
                if (gift && whitelist.contains(template)) {
                    return template;
                }
            }
        }
        return null;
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

    private boolean booleanValue(Object value) {
        return value instanceof Boolean bool
                ? bool
                : "true".equalsIgnoreCase(text(value));
    }

    private Map<String, Object> mapValue(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, item) -> result.put(String.valueOf(key), item));
        return result;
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
        if (response.text("success").map("false"::equalsIgnoreCase).orElse(false)) {
            return false;
        }
        return response.text("errCode")
                .or(() -> response.text("code"))
                .map(value -> List.of("0", "0000", "SUCCESS").contains(value.toUpperCase(Locale.ROOT)))
                .orElse(false);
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

    private record PosShendaBillUpload(ShendaBillUploadRequest request, String couponNo) {
    }

    private record PosBillSequence(String batchNo, int sequence) {
    }

}
