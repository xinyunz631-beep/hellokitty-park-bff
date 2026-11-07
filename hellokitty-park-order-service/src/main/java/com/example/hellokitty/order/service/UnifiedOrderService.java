package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import com.example.hellokitty.common.order.OrderAutoRefundFailure;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.common.order.OrderAggregateCountsView;
import com.example.hellokitty.common.order.OrderCancelRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderCreateResult;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderPaymentStartedRequest;
import com.example.hellokitty.common.order.OrderRefundItemRequest;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderRefundSource;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.common.order.OrderSceneType;
import com.example.hellokitty.common.order.OrderSelectionItem;
import com.example.hellokitty.common.order.OrderStatusCountsView;
import com.example.hellokitty.common.order.OrderSubmitItem;
import com.example.hellokitty.common.order.OrderTabCountView;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.order.PosReturnConfirmedMessage;
import com.example.hellokitty.common.order.PosSaleConfirmedMessage;
import com.example.hellokitty.common.order.ZhiyoubaoCallbackBusinessType;
import com.example.hellokitty.order.client.OrderPayClient;
import com.example.hellokitty.order.client.OrderPromotionClient;
import com.example.hellokitty.order.dto.OrderPaymentPaidMessage;
import com.example.hellokitty.order.dto.OrderRefundSucceededMessage;
import com.example.hellokitty.order.dto.thirdparty.chuanglan.ChuanglanTicketIssueFailedSmsRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMethodCallRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoCodeImageItem;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoCodeImagesResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoOrderStatusCallbackRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoCredential;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketItem;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoReturnTicketRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoSendCodeRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoTicketOrder;
import com.example.hellokitty.order.mapper.OrderCatalogMapper;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import com.example.hellokitty.order.mq.OrderRefundPublisher;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 酒店、商城和票务统一订单生命周期。
 */
@Service
public class UnifiedOrderService {

    private static final Logger log = LoggerFactory.getLogger(UnifiedOrderService.class);

    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<Map<String, Object>>> OBJECT_MAP_LIST_TYPE = new TypeReference<>() {
    };

    private static final DateTimeFormatter SHENDA_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final DateTimeFormatter DAILY_SALE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final DateTimeFormatter ORDER_LIST_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final Set<String> REFUNDABLE_ORDER_STATUSES = Set.of(
            "PAID", "WAIT_USE", "FULFILLING", "FULFILLED", "PART_USED", "USED", "PART_REFUNDED"
    );

    private static final Set<String> ADMIN_REFUNDABLE_ORDER_STATUSES = Set.of("COMPLETED", "PART_REFUNDED");

    private static final Set<String> ACTIVE_REFUND_APPLICATION_STATUSES = Set.of(
            "pendingreview", "pending_review", "processing", "approved"
    );

    private static final List<String> ORDER_SCENES = List.of("TICKET", "MALL", "HOTEL");

    private static final List<String> ORDER_TAB_KEYS = List.of("all", "pendingPay", "pendingReceive", "pendingReview", "aftersale");

    private static final Map<String, String> ORDER_TAB_TEXTS = Map.of(
            "all", "全部",
            "pendingPay", "待付款",
            "pendingReceive", "待使用",
            "pendingReview", "待评价",
            "aftersale", "退款/售后"
    );

    private static final String BYPASS_PAYMENT_PAY_NO_PREFIX = "BYPASS";

    private static final ZoneOffset DEFAULT_ZONE_OFFSET = ZoneOffset.ofHours(8);

    private static final String DEFAULT_DAILY_SALE_START_TIME = "00:00";

    private static final String DEFAULT_DAILY_SALE_END_TIME = "16:00";

    private static final List<String> TICKET_ISSUE_FAILURE_ACTIVE_STATUSES = List.of(
            "PAID",
            "FULFILLING",
            "WAIT_USE",
            "REFUNDING"
    );

    /** 跨业态套餐 2 大 1 小门票子项：目录仍按成人/儿童票查找，传智游宝时统一用会员1088套餐编码。 */
    private static final String PACKAGE_ADULT_TICKET_PRODUCT_CODE = "10940";

    private static final String PACKAGE_CHILD_TICKET_PRODUCT_CODE = "10941";

    /** 当日成人票目录，仅用于当天可售校验；传智游宝编码不再使用该商品自己的编码。 */
    private static final String PACKAGE_ADULT_TICKET_SAMEDAY_PRODUCT_CODE = "10943";

    /** 当日儿童票目录，仅用于当天可售校验；传智游宝编码不再使用该商品自己的编码。 */
    private static final String PACKAGE_CHILD_TICKET_SAMEDAY_PRODUCT_CODE = "10944";

    private static final String PACKAGE_MEMBER_ADULT_GOODS_CODE = "PST202606241171824";

    private static final String PACKAGE_MEMBER_CHILD_GOODS_CODE = "PST202606241171826";

    private static final String PACKAGE_MEMBER_ADULT_GOODS_NAME = "会员1088套餐成人票";

    private static final String PACKAGE_MEMBER_CHILD_GOODS_NAME = "会员1088套餐儿童票";

    private static final long PACKAGE_MEMBER_ADULT_PRICE_CENT = 15000L;

    private static final long PACKAGE_MEMBER_CHILD_PRICE_CENT = 10000L;

    private static final List<String> MALL_SHENDA_FAILURE_ACTIVE_STATUSES = List.of(
            "PAID",
            "FULFILLING"
    );

    private final OrderCatalogMapper catalogMapper;

    private final OrderLifecycleMapper lifecycleMapper;

    private final OrderPromotionClient promotionClient;

    private final OrderPayClient payClient;

    private final OrderThirdPartyService thirdPartyService;

    private final ObjectMapper objectMapper;

    private final String zhiyoubaoOrderStatusCallbackUrl;

    private final String shendaDefaultLocationCode;

    private final String shendaDefaultStorageCode;

    private static final String DEFAULT_SHENDA_FREIGHT_GOODS_CODE = "HKP_MALL_FREIGHT";

    private static final String SHENDA_FREIGHT_GOODS_NAME = "线上快递费";

    private final String shendaFreightGoodsCode;

    private final boolean hotelPackageTicketOrderEnabled;

    private final Clock clock;

    private OrderRefundPublisher orderRefundPublisher;

    private PackageOrderFulfillmentService packageOrderFulfillmentService;

    private UnifiedOrderService self;

    @Autowired
    public UnifiedOrderService(
            OrderCatalogMapper catalogMapper,
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderPayClient payClient,
            OrderThirdPartyService thirdPartyService,
            ObjectMapper objectMapper,
            @Value("${hellokitty.order.zhiyoubao.order-status-callback-url:}") String zhiyoubaoOrderStatusCallbackUrl,
            @Value("${hellokitty.order.hotel-package.ticket-order-enabled:false}") boolean hotelPackageTicketOrderEnabled,
            @Value("${hellokitty.order.shenda.default-location-code:PARK}") String shendaDefaultLocationCode,
            @Value("${hellokitty.order.shenda.default-storage-code:PARK}") String shendaDefaultStorageCode,
            @Value("${hellokitty.order.shenda.freight-goods-code:}") String shendaFreightGoodsCode
    ) {
        this(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                objectMapper,
                zhiyoubaoOrderStatusCallbackUrl,
                hotelPackageTicketOrderEnabled,
                shendaDefaultLocationCode,
                shendaDefaultStorageCode,
                shendaFreightGoodsCode,
                Clock.system(DEFAULT_ZONE_OFFSET)
        );
    }

    UnifiedOrderService(
            OrderCatalogMapper catalogMapper,
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderPayClient payClient,
            OrderThirdPartyService thirdPartyService,
            ObjectMapper objectMapper,
            String zhiyoubaoOrderStatusCallbackUrl,
            boolean hotelPackageTicketOrderEnabled,
            String shendaDefaultLocationCode,
            String shendaDefaultStorageCode
    ) {
        this(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                objectMapper,
                zhiyoubaoOrderStatusCallbackUrl,
                hotelPackageTicketOrderEnabled,
                shendaDefaultLocationCode,
                shendaDefaultStorageCode,
                "",
                Clock.system(DEFAULT_ZONE_OFFSET)
        );
    }

    UnifiedOrderService(
            OrderCatalogMapper catalogMapper,
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderPayClient payClient,
            OrderThirdPartyService thirdPartyService,
            ObjectMapper objectMapper,
            String zhiyoubaoOrderStatusCallbackUrl,
            boolean hotelPackageTicketOrderEnabled,
            String shendaDefaultLocationCode,
            String shendaDefaultStorageCode,
            Clock clock
    ) {
        this(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                objectMapper,
                zhiyoubaoOrderStatusCallbackUrl,
                hotelPackageTicketOrderEnabled,
                shendaDefaultLocationCode,
                shendaDefaultStorageCode,
                "",
                clock
        );
    }

    UnifiedOrderService(
            OrderCatalogMapper catalogMapper,
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderPayClient payClient,
            OrderThirdPartyService thirdPartyService,
            ObjectMapper objectMapper,
            String zhiyoubaoOrderStatusCallbackUrl,
            boolean hotelPackageTicketOrderEnabled,
            String shendaDefaultLocationCode,
            String shendaDefaultStorageCode,
            String shendaFreightGoodsCode,
            Clock clock
    ) {
        this.catalogMapper = catalogMapper;
        this.lifecycleMapper = lifecycleMapper;
        this.promotionClient = promotionClient;
        this.payClient = payClient;
        this.thirdPartyService = thirdPartyService;
        this.objectMapper = objectMapper;
        this.zhiyoubaoOrderStatusCallbackUrl = zhiyoubaoOrderStatusCallbackUrl;
        this.hotelPackageTicketOrderEnabled = hotelPackageTicketOrderEnabled;
        this.shendaDefaultLocationCode = shendaDefaultLocationCode;
        this.shendaDefaultStorageCode = shendaDefaultStorageCode;
        this.shendaFreightGoodsCode = shendaFreightGoodsCode == null ? "" : shendaFreightGoodsCode.trim();
        this.clock = clock;
    }

    @Autowired(required = false)
    public void setOrderRefundPublisher(OrderRefundPublisher orderRefundPublisher) {
        this.orderRefundPublisher = orderRefundPublisher;
    }

    @Autowired(required = false)
    public void setPackageOrderFulfillmentService(PackageOrderFulfillmentService packageOrderFulfillmentService) {
        this.packageOrderFulfillmentService = packageOrderFulfillmentService;
    }

    @Autowired
    @Lazy
    public void setSelf(UnifiedOrderService self) {
        this.self = self;
    }

    public OrderConfirmResponse confirm(String userId, OrderUnifiedRequest request) {
        return prepare(userId, request, false).confirmation();
    }

    @Transactional
    public OrderCreateResult create(
            String userId,
            String platform,
            String appId,
            String externalUserId,
            OrderUnifiedRequest request
    ) {
        PreparedOrder prepared = prepare(userId, request, true);
        String orderNo = nextOrderNo(prepared.sceneType());
        Map<String, Object> promotionLock = Map.of();
        String promotionSnapshotNo = null;
        try {
            promotionLock = callPromotionLock(userId, prepared.confirmation().quoteSnapshotNo(), orderNo);
            promotionSnapshotNo = text(promotionLock, "promotionSnapshotNo");
            insertOrder(orderNo, userId, platform, appId, externalUserId, prepared, promotionSnapshotNo);
            lifecycleMapper.insertStatusEvent(
                    orderNo,
                    "CREATE",
                    null,
                    "PENDING_PAYMENT",
                    "USER",
                    userId,
                    toJson(Map.of("sceneType", prepared.sceneType(), "channel", prepared.channel()))
            );
            bypassPaymentWhenPayableZero(orderNo, userId, prepared, promotionSnapshotNo);
            return new OrderCreateResult(
                    loadOrder(userId, orderNo, false),
                    withPromotionSnapshot(prepared.confirmation(), promotionSnapshotNo),
                    promotionLock
            );
        } catch (RuntimeException exception) {
            releasePromotionQuietly(userId, promotionSnapshotNo, orderNo, "ORDER_CREATE_FAILED");
            throw exception;
        }
    }

    private void bypassPaymentWhenPayableZero(
            String orderNo,
            String userId,
            PreparedOrder prepared,
            String promotionSnapshotNo
    ) {
        long payableAmountCent = prepared.confirmation().payableAmountCent();
        if (payableAmountCent > 0) {
            return;
        }
        String paymentChannel = normalizeDefault(prepared.paymentChannel(), "WECHAT");
        String payNo = nextBusinessNo(BYPASS_PAYMENT_PAY_NO_PREFIX + "ZERO");
        int started = lifecycleMapper.updatePaymentStarted(
                orderNo,
                userId,
                payNo,
                paymentChannel,
                payableAmountCent
        );
        if (started <= 0) {
            throw new BizException("ORDER_ZERO_PAYMENT_START_FAILED", "免支付订单状态初始化失败");
        }
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "PAYMENT_STARTED",
                "PENDING_PAYMENT",
                "PAYING",
                "SYSTEM",
                "order-service",
                toJson(jsonPayload(
                        "payNo", payNo,
                        "amountCent", payableAmountCent,
                        "bypassed", true,
                        "reason", "ZERO_PAY_ORDER"
                ))
        );
        OffsetDateTime paidAt = OffsetDateTime.now(clock);
        int paid = lifecycleMapper.updatePaid(orderNo, payNo, paymentChannel, paidAt);
        if (paid <= 0) {
            throw new BizException("ORDER_ZERO_PAYMENT_PAID_FAILED", "免支付订单确认失败");
        }
        lifecycleMapper.updateInventoryLocks(orderNo, List.of("LOCKED"), "CONFIRMED", "ZERO_PAYMENT_BYPASSED");
        confirmPromotion(userId, promotionSnapshotNo, orderNo, payNo, false);
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "PAYMENT_PAID",
                "PAYING",
                "PAID",
                "SYSTEM",
                "order-service",
                toJson(jsonPayload(
                        "payNo", payNo,
                        "amountCent", payableAmountCent,
                        "bypassed", true,
                        "reason", "ZERO_PAY_ORDER"
                ))
        );
        increaseMallProductSalesIfNeeded(orderNo, prepared.sceneType());
        fulfillAfterPaid(orderNo, prepared.sceneType());
    }

    @Transactional
    public OrderView detail(String userId, String orderNo) {
        return loadOrder(userId, orderNo, true);
    }

    @Transactional
    public OrderView detailForScope(
            String userId,
            String memberNo,
            String phone,
            String idCard,
            boolean includeNonMemberOrders,
            String orderNo
    ) {
        String normalizedUserId = required(userId, "userId");
        String normalizedOrderNo = required(orderNo, "orderNo");
        String normalizedMemberNo = normalizeText(memberNo);
        String normalizedPhone = normalizeText(phone);
        String normalizedIdCard = normalizeText(idCard);
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findScopedOrder(
                normalizedUserId,
                normalizedMemberNo,
                normalizedPhone,
                normalizedIdCard,
                includeNonMemberOrders,
                normalizedOrderNo
        );
        if (row == null) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
        return loadOrder(row, true, viewerIdentity(normalizedUserId, normalizedMemberNo, normalizedPhone, normalizedIdCard));
    }

    public Map<String, Object> packageItemDetail(
            String userId,
            String memberNo,
            String phone,
            String idCard,
            boolean includeNonMemberOrders,
            String orderNo,
            String itemNo
    ) {
        String normalizedUserId = required(userId, "userId");
        String normalizedOrderNo = required(orderNo, "orderNo");
        String normalizedItemNo = required(itemNo, "itemNo");
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findScopedOrder(
                normalizedUserId,
                normalizeText(memberNo),
                normalizeText(phone),
                normalizeText(idCard),
                includeNonMemberOrders,
                normalizedOrderNo
        );
        if (row == null) {
            row = lifecycleMapper.findOrder(normalizedUserId, normalizedOrderNo);
        }
        if (row == null) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
        if (packageOrderFulfillmentService == null) {
            throw new BizException("ORDER_PACKAGE_ITEM_NOT_FOUND", "套餐子项不存在");
        }
        return packageOrderFulfillmentService.itemDetail(row, normalizedItemNo);
    }

    public OrderPageResult<OrderView> list(String userId, String sceneType, int page, int size) {
        return list(userId, sceneType, null, null, page, size);
    }

    public OrderPageResult<OrderView> list(String userId, String sceneType, String startAt, String endAt, int page, int size) {
        String normalizedUserId = required(userId, "userId");
        String normalizedSceneType = normalizeListSceneType(sceneType);
        OrderListTimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
        int resolvedPage = resolvePage(page);
        int resolvedSize = resolvePageSize(size);
        int offset = (resolvedPage - 1) * resolvedSize;
        long total = lifecycleMapper.countUserOrders(
                normalizedUserId,
                normalizedSceneType,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<String> orderNos = lifecycleMapper.findUserOrderNos(
                normalizedUserId,
                normalizedSceneType,
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                resolvedSize,
                offset
        )
                .stream()
                .toList();
        List<OrderView> orders = orderNos.stream()
                .map(orderNo -> loadOrder(normalizedUserId, orderNo, false))
                .toList();
        return new OrderPageResult<>(total, orders, resolvedPage, resolvedSize);
    }

    public OrderPageResult<OrderView> listForScope(
            String userId,
            String memberNo,
            String phone,
            String idCard,
            boolean includeNonMemberOrders,
            String sceneType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        String normalizedUserId = required(userId, "userId");
        String normalizedMemberNo = normalizeText(memberNo);
        String normalizedPhone = normalizeText(phone);
        String normalizedIdCard = normalizeText(idCard);
        String normalizedSceneType = normalizeListSceneType(sceneType);
        OrderListTimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
        int resolvedPage = resolvePage(page);
        int resolvedSize = resolvePageSize(size);
        int offset = (resolvedPage - 1) * resolvedSize;
        long total = lifecycleMapper.countScopedUserOrders(
                normalizedUserId,
                normalizedMemberNo,
                normalizedPhone,
                normalizedIdCard,
                includeNonMemberOrders,
                normalizedSceneType,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<String> orderNos = lifecycleMapper.findScopedUserOrderNos(
                        normalizedUserId,
                        normalizedMemberNo,
                        normalizedPhone,
                        normalizedIdCard,
                        includeNonMemberOrders,
                        normalizedSceneType,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        resolvedSize,
                        offset
                )
                .stream()
                .toList();
        ViewerIdentity viewer = viewerIdentity(normalizedUserId, normalizedMemberNo, normalizedPhone, normalizedIdCard);
        List<OrderView> orders = orderNos.stream()
                .map(orderNo -> loadOrderByOrderNo(orderNo, false, viewer))
                .toList();
        return new OrderPageResult<>(total, orders, resolvedPage, resolvedSize);
    }

    public OrderPageResult<OrderView> listForScope(
            String userId,
            String memberNo,
            String phone,
            String idCard,
            boolean includeNonMemberOrders,
            String sceneType,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        String normalizedUserId = required(userId, "userId");
        String normalizedMemberNo = normalizeText(memberNo);
        String normalizedPhone = normalizeText(phone);
        String normalizedIdCard = normalizeText(idCard);
        String normalizedSceneType = normalizeListSceneType(sceneType);
        String normalizedStatus = normalizeOrderListStatus(status);
        OrderListTimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
        int resolvedPage = resolvePage(page);
        int resolvedSize = resolvePageSize(size);
        int offset = (resolvedPage - 1) * resolvedSize;
        long total = lifecycleMapper.countScopedUserOrdersByStatus(
                normalizedUserId,
                normalizedMemberNo,
                normalizedPhone,
                normalizedIdCard,
                includeNonMemberOrders,
                normalizedSceneType,
                normalizedStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<String> orderNos = lifecycleMapper.findScopedUserOrderNosByStatus(
                        normalizedUserId,
                        normalizedMemberNo,
                        normalizedPhone,
                        normalizedIdCard,
                        includeNonMemberOrders,
                        normalizedSceneType,
                        normalizedStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        resolvedSize,
                        offset
                )
                .stream()
                .toList();
        ViewerIdentity viewer = viewerIdentity(normalizedUserId, normalizedMemberNo, normalizedPhone, normalizedIdCard);
        List<OrderView> orders = orderNos.stream()
                .map(orderNo -> loadOrderByOrderNo(orderNo, false, viewer))
                .toList();
        return new OrderPageResult<>(total, orders, resolvedPage, resolvedSize);
    }

    public OrderAggregateCountsView aggregateCountsForScope(
            String userId,
            String memberNo,
            String phone,
            String idCard,
            boolean includeNonMemberOrders,
            String sceneType,
            String startAt,
            String endAt
    ) {
        String normalizedUserId = required(userId, "userId");
        String normalizedMemberNo = normalizeText(memberNo);
        String normalizedPhone = normalizeText(phone);
        String normalizedIdCard = normalizeText(idCard);
        String normalizedSceneType = normalizeListSceneType(sceneType);
        OrderListTimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
        List<OrderLifecycleMapper.OrderAggregateCountRow> rows = lifecycleMapper.aggregateScopedOrderCounts(
                normalizedUserId,
                normalizedMemberNo,
                normalizedPhone,
                normalizedIdCard,
                includeNonMemberOrders,
                normalizedSceneType,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        return aggregateCounts(rows);
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private OrderAggregateCountsView aggregateCounts(List<OrderLifecycleMapper.OrderAggregateCountRow> rows) {
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        Map<String, Long> tabCounts = defaultTabCounts();
        Map<String, Long> sceneCounts = defaultSceneCounts();
        long total = 0L;
        for (OrderLifecycleMapper.OrderAggregateCountRow row : rows == null ? List.<OrderLifecycleMapper.OrderAggregateCountRow>of() : rows) {
            if (row == null || row.count() <= 0) {
                continue;
            }
            long count = row.count();
            total += count;
            String status = StringUtils.hasText(row.orderStatus()) ? row.orderStatus().trim().toUpperCase(Locale.ROOT) : "UNKNOWN";
            String sceneType = StringUtils.hasText(row.sceneType()) ? row.sceneType().trim().toUpperCase(Locale.ROOT) : "UNKNOWN";
            String tabKey = StringUtils.hasText(row.tabKey()) ? row.tabKey().trim() : "all";
            statusCounts.merge(status, count, Long::sum);
            sceneCounts.merge(sceneType, count, Long::sum);
            if (!"all".equals(tabKey)) {
                tabCounts.merge(tabKey, count, Long::sum);
            }
        }
        tabCounts.put("all", total);
        sceneCounts.put("ALL", total);
        List<OrderTabCountView> tabs = ORDER_TAB_KEYS.stream()
                .map(key -> new OrderTabCountView(key, ORDER_TAB_TEXTS.get(key), tabCounts.getOrDefault(key, 0L)))
                .toList();
        return new OrderAggregateCountsView(total, statusCounts, tabCounts, sceneCounts, tabs);
    }

    private Map<String, Long> defaultTabCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String key : ORDER_TAB_KEYS) {
            counts.put(key, 0L);
        }
        return counts;
    }

    private Map<String, Long> defaultSceneCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", 0L);
        for (String scene : ORDER_SCENES) {
            counts.put(scene, 0L);
        }
        return counts;
    }

    public OrderStatusCountsView statusCounts(String userId) {
        String normalizedUserId = required(userId, "userId");
        OrderLifecycleMapper.OrderStatusCountsRow counts = lifecycleMapper.countUserOrderStatusSummary(normalizedUserId);
        if (counts == null) {
            return new OrderStatusCountsView(0, 0, 0, 0);
        }
        return new OrderStatusCountsView(
                toCount(counts.pendingPayCount()),
                toCount(counts.pendingReceiveCount()),
                toCount(counts.pendingReviewCount()),
                toCount(counts.aftersaleCount())
        );
    }

    @Transactional
    public OrderConfirmReceiveResponse confirmReceive(String userId, String orderNo, OrderConfirmReceiveRequest request) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(required(orderNo, "orderNo"));
        ensureOwned(row, userId);
        if (!"MALL".equalsIgnoreCase(row.sceneType())) {
            throw new BizException("ORDER_CONFIRM_RECEIVE_SCENE_INVALID", "当前订单不是商城订单");
        }
        OffsetDateTime now = request == null || request.receivedAt() == null ? OffsetDateTime.now() : request.receivedAt();
        String status = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        if ("COMPLETED".equals(status)) {
            return new OrderConfirmReceiveResponse(
                    row.orderNo(),
                    "COMPLETED",
                    "FULFILLED",
                    resolveCompletedMallReviewStatus(lifecycleMapper.findLatestReviewStatus(row.orderNo())),
                    now
            );
        }
        if (!List.of("FULFILLING", "WAIT_USE", "FULFILLED", "USED", "PART_USED").contains(status)) {
            throw new BizException("ORDER_CONFIRM_RECEIVE_NOT_ALLOWED", "当前订单状态不允许确认收货");
        }
        int updated = lifecycleMapper.updateStatus(
                row.orderNo(),
                List.of("FULFILLING", "WAIT_USE", "FULFILLED", "USED", "PART_USED"),
                "COMPLETED",
                "FULFILLED",
                null,
                null
        );
        if (updated <= 0) {
            throw new BizException("ORDER_CONFIRM_RECEIVE_NOT_ALLOWED", "当前订单状态不允许确认收货");
        }
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "CONFIRM_RECEIVE",
                row.orderStatus(),
                "COMPLETED",
                "USER",
                row.userId(),
                toJson(jsonPayload(
                        "receivedAt", now,
                        "remark", request == null ? "" : firstNonBlank(request.remark())
                ))
        );
        return new OrderConfirmReceiveResponse(
                row.orderNo(),
                "COMPLETED",
                "FULFILLED",
                resolveCompletedMallReviewStatus(lifecycleMapper.findLatestReviewStatus(row.orderNo())),
                now
        );
    }

    @Transactional
    public OrderStatusSnapshotView statusSnapshot(String userId, String orderNo) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrder(required(userId, "userId"), required(orderNo, "orderNo"));
        ensureOwned(row, userId);
        row = syncProcessingRefundStatus(row);
        OrderLifecycleMapper.AuxiliaryStatusRow aftersale = lifecycleMapper.findLatestAftersaleStatus(row.orderNo());
        OrderLifecycleMapper.AuxiliaryStatusRow logistics = lifecycleMapper.findLatestLogisticsStatus(row.orderNo());
        OrderLifecycleMapper.AuxiliaryStatusRow review = lifecycleMapper.findLatestReviewStatus(row.orderNo());
        OffsetDateTime updatedAt = latestUpdatedAt(row.updatedAt(), aftersale, logistics, review);
        long version = snapshotVersion(updatedAt);
        List<OrderStatusSnapshotView.TicketVoucherSummary> ticketSummaries = ticketVoucherSummaries(row);
        OrderStatusSnapshotView.PackageSummary packageSummary = null;
        String orderType = row.orderType();
        String qrDisplayStatus = null;
        if (packageOrderFulfillmentService != null) {
            orderType = packageOrderFulfillmentService.orderType(row);
            qrDisplayStatus = packageOrderFulfillmentService.qrDisplayStatus(row);
            int itemCount = packageOrderFulfillmentService.packageItemCount(row);
            int fulfilledCount = packageOrderFulfillmentService.packageFulfilledCount(row);
            if (itemCount > 0) {
                packageSummary = new OrderStatusSnapshotView.PackageSummary(
                        fulfilledCount == itemCount,
                        fulfilledCount,
                        itemCount
                );
            }
        }
        return new OrderStatusSnapshotView(
                row.orderNo(),
                row.sceneType(),
                firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT),
                paymentStatus(row),
                resolveFulfillmentStatus(row),
                resolveRefundStatus(row),
                resolveAftersaleStatus(row, aftersale),
                resolveLogisticsStatus(row, logistics),
                resolveReviewStatus(row, review),
                firstNonBlank(row.payNo()),
                version,
                updatedAt,
                "TICKET".equalsIgnoreCase(row.sceneType()) ? version : 0L,
                ticketSummaries,
                orderType,
                qrDisplayStatus,
                packageSummary
        );
    }

    @Transactional
    public OrderView markPaymentStarted(String userId, String orderNo, OrderPaymentStartedRequest request) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(required(orderNo, "orderNo"));
        ensureOwned(row, userId);
        if (request.amountCent() != row.payableAmountCent()) {
            throw new BizException("ORDER_PAYMENT_START_FAILED", "订单状态或支付金额不匹配");
        }
        if ("PAYING".equals(row.orderStatus())) {
            if (Objects.equals(row.payNo(), required(request.payNo(), "payNo"))) {
                log.info("order.payment.started.idempotent orderNo={} payNo={}", row.orderNo(), row.payNo());
                return loadOrder(userId, orderNo, false);
            }
            throw new BizException("ORDER_PAYMENT_ALREADY_STARTED", "订单已有支付流水，请刷新后继续支付");
        }
        if (!"PENDING_PAYMENT".equals(row.orderStatus())) {
            throw new BizException("ORDER_PAYMENT_START_FAILED", "订单状态或支付金额不匹配");
        }
        int updated = lifecycleMapper.updatePaymentStarted(
                required(orderNo, "orderNo"),
                required(userId, "userId"),
                required(request.payNo(), "payNo"),
                normalizeDefault(request.paymentChannel(), "WECHAT"),
                request.amountCent()
        );
        if (updated <= 0) {
            throw new BizException("ORDER_PAYMENT_START_FAILED", "订单状态或支付金额不匹配");
        }
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "PAYMENT_STARTED",
                null,
                "PAYING",
                "SYSTEM",
                "pay-service",
                toJson(Map.of("payNo", request.payNo(), "amountCent", request.amountCent()))
        );
        return loadOrder(userId, orderNo, false);
    }

    @Transactional
    public void handlePaymentPaid(OrderPaymentPaidMessage message) {
        if (message == null || !StringUtils.hasText(message.orderNo())) {
            throw new BizException("ORDER_PAYMENT_MESSAGE_INVALID", "支付成功消息缺少订单号");
        }
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(message.orderNo());
        if (row == null) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
        if (List.of("WAIT_USE", "FULFILLED", "USED", "COMPLETED").contains(row.orderStatus())) {
            log.info("order.payment.paid.idempotent orderNo={} status={}", row.orderNo(), row.orderStatus());
            return;
        }
        if ("FULFILLING".equals(row.orderStatus()) && !"FAILED".equals(row.fulfillmentStatus())) {
            log.info("order.payment.paid.idempotent orderNo={} status={} fulfillment={}",
                    row.orderNo(), row.orderStatus(), row.fulfillmentStatus());
            return;
        }
        if ("FULFILLING".equals(row.orderStatus()) && "FAILED".equals(row.fulfillmentStatus())) {
            log.info("order.payment.paid.retryFailedFulfillment orderNo={}", row.orderNo());
            scheduleFulfillAfterPaid(row.orderNo(), row.sceneType());
            return;
        }
        if ("PAID".equals(row.orderStatus())) {
            log.info("order.payment.paid.alreadyPaid orderNo={} fulfillment={}",
                    row.orderNo(), row.fulfillmentStatus());
            scheduleFulfillAfterPaid(row.orderNo(), row.sceneType());
            return;
        }
        if (isRefundingOrRefunded(row)) {
            log.info(
                    "order.payment.paid.ignored.refund orderNo={} payNo={} status={} refundStatus={}",
                    row.orderNo(),
                    message.payNo(),
                    row.orderStatus(),
                    row.refundStatus()
            );
            return;
        }
        if (message.amountCent() != row.payableAmountCent()) {
            throw new BizException("ORDER_PAYMENT_AMOUNT_NOT_MATCH", "支付金额与订单应付金额不一致");
        }
        boolean latePaidBeforeClose = isLatePaidBeforeClose(row, message);
        if (!List.of("PENDING_PAYMENT", "PAYING", "PAID").contains(row.orderStatus()) && !latePaidBeforeClose) {
            throw new BizException("ORDER_PAYMENT_STATUS_INVALID", "订单状态不允许确认支付");
        }
        if (latePaidBeforeClose) {
            log.warn(
                    "order.payment.paid.recover.closed orderNo={} payNo={} currentStatus={} paidAt={} closedAt={}",
                    row.orderNo(),
                    message.payNo(),
                    row.orderStatus(),
                    message.paidAt(),
                    row.updatedAt()
            );
        }
        int paid = lifecycleMapper.updatePaid(
                row.orderNo(),
                required(message.payNo(), "payNo"),
                normalizeDefault(message.channel(), row.paymentChannel()),
                message.paidAt() == null ? OffsetDateTime.now() : message.paidAt()
        );
        if (paid <= 0 && !"PAID".equals(row.orderStatus())) {
            throw new BizException("ORDER_PAYMENT_STATUS_INVALID", "订单状态不允许确认支付");
        }
        lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("LOCKED"), "CONFIRMED", "PAYMENT_PAID");
        confirmPromotion(row, message, latePaidBeforeClose);
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "PAYMENT_PAID",
                row.orderStatus(),
                "PAID",
                "SYSTEM",
                "pay-service",
                toJson(Map.of("payNo", message.payNo(), "amountCent", message.amountCent()))
        );
        if (paid > 0) {
            increaseMallProductSalesIfNeeded(row.orderNo(), row.sceneType());
        }
        scheduleFulfillAfterPaid(row.orderNo(), row.sceneType());
    }

    /**
     * 支付确认事务提交后再履约，避免拆单/出票失败把已支付回滚成 PAYING。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void fulfillPaidOrder(String orderNo, String sceneType) {
        fulfillAfterPaid(orderNo, sceneType);
    }

    @Transactional
    public OrderOperationResponse cancel(String userId, String orderNo, OrderCancelRequest request) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(required(orderNo, "orderNo"));
        ensureOwned(row, userId);
        if (!List.of("PENDING_PAYMENT", "PAYING").contains(row.orderStatus())) {
            throw new BizException("ORDER_CANCEL_NOT_ALLOWED", "当前订单状态不允许取消");
        }
        lifecycleMapper.updateStatus(
                row.orderNo(),
                List.of("PENDING_PAYMENT", "PAYING"),
                "CANCELED",
                "CANCELED",
                null,
                OffsetDateTime.now()
        );
        lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("LOCKED"), "RELEASED", reason(request.reason()));
        releasePromotionQuietly(row.userId(), row.promotionSnapshotNo(), row.orderNo(), reason(request.reason()));
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "CANCEL",
                row.orderStatus(),
                "CANCELED",
                "USER",
                row.userId(),
                toJson(Map.of("reason", reason(request.reason())))
        );
        return new OrderOperationResponse(
                row.orderNo(),
                "CANCEL",
                "CANCELED",
                "订单已取消",
                Map.of("reason", reason(request.reason())),
                OffsetDateTime.now()
        );
    }

    @Transactional
    public OrderOperationResponse refund(String userId, String orderNo, OrderRefundRequest request) {
        return refund(userId, orderNo, request, "USER", null);
    }

    @Transactional
    public OrderOperationResponse refund(
            String userId,
            String orderNo,
            OrderRefundRequest request,
            String operatorType,
            String operatorId
    ) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(required(orderNo, "orderNo"));
        ensureOwned(row, userId);
        String resolvedOperatorType = refundOperatorType(operatorType);
        return refundLockedOrder(
                row,
                request == null ? new OrderRefundRequest(null, null, null) : request,
                resolvedOperatorType,
                firstNonBlank(operatorId, "ADMIN".equals(resolvedOperatorType) ? "admin-config" : row.userId())
        );
    }

    @Transactional
    public OrderOperationResponse createRefundApplication(
            String userId,
            String orderNo,
            OrderRefundRequest request,
            String source
    ) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(required(orderNo, "orderNo"));
        ensureOwned(row, userId);
        OrderRefundSource refundSource = resolveRefundApplicationSource(source);
        String operatorType = refundSource == OrderRefundSource.ADMIN ? "ADMIN" : "USER";
        String operator = refundSource == OrderRefundSource.ADMIN ? "admin" : "mini-program";
        OrderLifecycleMapper.AftersaleApplicationRow existing = lifecycleMapper.findLatestRefundApplication(row.orderNo());
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
        if (isActiveRefundApplication(existing)) {
            // 已有待审申请时仍补调智游宝退票（已退则幂等跳过），修复历史误传凭证号失败的场景。
            Map<String, Object> existingPayload = payloadMapOf(existing.payload());
            Map<String, Integer> existingLineQty = refundLineQuantities(null, existingPayload);
            Map<String, Integer> existingPackageItems = packageRefundItemsFromPayload(existingPayload);
            if (existingPackageItems.isEmpty() && isWholePackageRefundPayload(existingPayload)) {
                existingPackageItems = packageOrderFulfillmentService.allRefundablePackageItems(row.orderNo(), false);
            }
            returnZhiyoubaoAfterRefundApplicationCommit(
                    row,
                    items,
                    existing.recordId(),
                    refundSource,
                    zhiyoubaoRefundQty(row.orderNo(), existingLineQty, existingPackageItems)
            );
            voidTicketsAfterRefundApplication(row, existingPackageItems, existingLineQty, existing.recordId());
            return refundApplicationResponse(
                    row,
                    existing,
                    refundApplicationAmount(row, request, existing, items),
                    OffsetDateTime.now(DEFAULT_ZONE)
            );
        }
        if (!isRefundableOrderStatus(row.orderStatus(), operatorType) || blocksNewRefundApplication(row)) {
            throw new BizException("ORDER_REFUND_APPLICATION_NOT_ALLOWED", "当前订单状态不允许申请退款");
        }
        if (shouldBlockAnnualCardRefund(operatorType) && containsAnnualCardRefundBlockedItem(row, items)) {
            throw new BizException("ORDER_ANNUAL_CARD_REFUND_NOT_SUPPORTED", "年卡类订单暂不支持在线退款，请联系客服");
        }
        Map<String, Integer> packageRefundItems = packageRefundItemsOf(row.orderNo(), request);
        Map<String, Integer> refundLineQty = validateAndNormalizeRefundItems(row, items, request, operatorType);
        long refundableAmount = Math.max(row.payableAmountCent() - Math.max(alreadyRefundedAmountCent(row), 0L), 0L);
        long amountCent = refundApplicationAmount(row, request, null, items);
        if (!packageRefundItems.isEmpty()
                && (request == null || request.refundAmountCent() == null || request.refundAmountCent() <= 0)) {
            amountCent = packageOrderFulfillmentService.suggestedRefundAmountCent(
                    row.orderNo(),
                    packageRefundItems,
                    refundableAmount
            );
            if (amountCent <= 0 && refundableAmount > 0) {
                amountCent = refundableAmount;
            }
        }
        if (amountCent < 0 || amountCent > refundableAmount
                || (amountCent == 0 && !isPackageRemainingItemZeroRefund(packageRefundItems, refundableAmount))) {
            throw new BizException("ORDER_REFUND_AMOUNT_INVALID", "退款金额不合法");
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String recordId = nextAftersaleRecordId();
        String businessType = businessType(row.sceneType());
        Map<String, Object> payload = refundApplicationPayload(
                recordId,
                row,
                businessType,
                amountCent,
                request,
                source,
                operator,
                refundSource,
                now,
                refundLineQty,
                items
        );
        appendPackageRefundItems(payload, packageRefundItems);
        appendPackageRefundDisplay(payload, packageRefundItems, operator, now);
        lifecycleMapper.insertAftersaleApplication(
                recordId,
                row.orderNo(),
                businessType,
                "refund",
                "pendingReview",
                toJson(payload),
                operator,
                now
        );
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "REFUND_APPLY",
                row.orderStatus(),
                row.orderStatus(),
                operatorType,
                firstNonBlank(userId, row.userId()),
                toJson(jsonPayload(
                        "recordId", recordId,
                        "aftersaleStatus", "pendingReview",
                        "refundAmountCent", amountCent,
                        "eventName", refundSource.displayName(),
                        "refundSource", refundSource.code(),
                        "refundSourceDisplay", refundSource.displayName(),
                        "source", firstNonBlank(source, "mini-program-order-refund")
                ))
        );
        returnZhiyoubaoAfterRefundApplicationCommit(
                row,
                items,
                recordId,
                refundSource,
                zhiyoubaoRefundQty(row.orderNo(), refundLineQty, packageRefundItems)
        );
        applyPackageItemRefundApplication(row, packageRefundItems, recordId);
        voidTicketsAfterRefundApplication(row, packageRefundItems, refundLineQty, recordId);
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                recordId,
                "pendingReview",
                toJson(payload),
                now,
                now
        );
        return refundApplicationResponse(row, application, amountCent, now);
    }

    @Transactional
    public OrderOperationResponse refundSystem(String orderNo, OrderRefundRequest request, String operatorId) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(required(orderNo, "orderNo"));
        return refundLockedOrder(
                row,
                request == null ? new OrderRefundRequest(null, null, null) : request,
                "SYSTEM",
                StringUtils.hasText(operatorId) ? operatorId : "xxl-job"
        );
    }

    private boolean isActiveRefundApplication(OrderLifecycleMapper.AftersaleApplicationRow application) {
        if (application == null) {
            return false;
        }
        return ACTIVE_REFUND_APPLICATION_STATUSES.contains(normalizeAftersaleApplicationStatus(application.aftersaleStatus()));
    }

    private String normalizeAftersaleApplicationStatus(String status) {
        return firstNonBlank(status).replace("-", "_").toLowerCase(Locale.ROOT);
    }

    private long refundApplicationAmount(
            OrderLifecycleMapper.OrderRow row,
            OrderRefundRequest request,
            OrderLifecycleMapper.AftersaleApplicationRow existing,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        Long existingAmount = existing == null ? null : longValue(payloadMapOf(existing.payload()).get("requestedAmount"));
        if (existingAmount != null && existingAmount > 0) {
            return existingAmount;
        }
        if (request != null && request.refundAmountCent() != null && request.refundAmountCent() > 0) {
            return request.refundAmountCent();
        }
        Map<String, Integer> lineQty = refundLineQuantities(request, null);
        if (!lineQty.isEmpty()) {
            return calculateRefundAmountByItems(items, lineQty);
        }
        return Math.max(row.payableAmountCent() - Math.max(alreadyRefundedAmountCent(row), 0L), 0L);
    }

    private OrderRefundSource resolveRefundApplicationSource(String source) {
        String normalized = firstNonBlank(source).toLowerCase(Locale.ROOT);
        if (normalized.contains("admin")) {
            return OrderRefundSource.ADMIN;
        }
        return OrderRefundSource.MINI_PROGRAM;
    }

    private Map<String, Object> refundApplicationPayload(
            String recordId,
            OrderLifecycleMapper.OrderRow row,
            String businessType,
            long amountCent,
            OrderRefundRequest request,
            String source,
            String operator,
            OrderRefundSource refundSource,
            OffsetDateTime now,
            Map<String, Integer> refundLineQty,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("recordId", recordId);
        payload.put("aftersaleNo", recordId);
        payload.put("orderNo", row.orderNo());
        payload.put("businessType", businessType);
        payload.put("aftersaleType", "refund");
        payload.put("aftersaleStatus", "pendingReview");
        payload.put("requestedAmount", amountCent);
        payload.put("approvedAmount", 0);
        payload.put("reason", firstNonBlank(
                request == null ? null : request.reason(),
                refundSource == OrderRefundSource.ADMIN ? "后台提交退款申请" : "小程序提交退款申请"
        ));
        payload.put("refundMethod", refundSource == OrderRefundSource.ADMIN ? "manual" : "mini-program");
        payload.put("operator", operator);
        payload.put("source", firstNonBlank(
                source,
                refundSource == OrderRefundSource.ADMIN ? "admin-manual-refund" : "mini-program-order-refund"
        ));
        payload.put("refundSource", refundSource.code());
        payload.put("refundSourceDisplay", refundSource.displayName());
        payload.put("userId", row.userId());
        payload.put("externalUserId", row.externalUserId());
        payload.put("appId", row.appId());
        payload.put("memberName", firstNonBlank(row.contactName(), ""));
        payload.put("memberPhone", firstNonBlank(row.contactPhone(), ""));
        payload.put("createdAt", now.toString());
        payload.put("updatedAt", now.toString());
        List<String> lineNos = refundLineQty == null || refundLineQty.isEmpty()
                ? (request == null || request.lineNos() == null ? List.of() : request.lineNos())
                : List.copyOf(refundLineQty.keySet());
        if (!lineNos.isEmpty()) {
            payload.put("lineNos", lineNos);
        }
        if (refundLineQty != null && !refundLineQty.isEmpty()) {
            List<Map<String, Object>> refundItems = new ArrayList<>();
            int requestedQuantity = 0;
            for (Map.Entry<String, Integer> entry : refundLineQty.entrySet()) {
                OrderLifecycleMapper.OrderItemRow item = findOrderItemByLineNo(items, entry.getKey());
                Map<String, Object> refundItem = new LinkedHashMap<>();
                refundItem.put("lineNo", entry.getKey());
                refundItem.put("quantity", entry.getValue());
                if (item != null) {
                    refundItem.put("itemName", item.itemName());
                    refundItem.put("itemId", item.itemId());
                    refundItem.put("amountCent", calculateLineRefundAmount(item, entry.getValue()));
                }
                refundItems.add(refundItem);
                requestedQuantity += Math.max(entry.getValue(), 0);
            }
            payload.put("refundItems", refundItems);
            payload.put("requestedItems", refundItems);
            payload.put("requestedQuantity", requestedQuantity);
        }
        return payload;
    }

    private OrderOperationResponse refundApplicationResponse(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.AftersaleApplicationRow application,
            long amountCent,
            OffsetDateTime operatedAt
    ) {
        Map<String, Object> aftersale = new LinkedHashMap<>(payloadMapOf(application == null ? null : application.payload()));
        String recordId = application == null ? "" : firstNonBlank(application.recordId());
        String rawStatus = application == null ? "pendingReview" : firstNonBlank(application.aftersaleStatus(), "pendingReview");
        String normalizedStatus = normalizeAuxiliaryStatus(rawStatus);
        aftersale.putIfAbsent("recordId", recordId);
        aftersale.putIfAbsent("aftersaleNo", recordId);
        aftersale.put("aftersaleStatus", rawStatus);
        aftersale.put("status", normalizedStatus);
        aftersale.putIfAbsent("orderNo", row.orderNo());
        aftersale.putIfAbsent("requestedAmount", amountCent);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("refundAmountCent", amountCent);
        data.put("aftersale", aftersale);
        return new OrderOperationResponse(
                row.orderNo(),
                "REFUND_APPLY",
                normalizedStatus,
                "退款申请已提交，等待后台审核",
                data,
                operatedAt
        );
    }

    private Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String businessType(String sceneType) {
        return switch (firstNonBlank(sceneType).toUpperCase(Locale.ROOT)) {
            case "MALL" -> "mall";
            case "HOTEL" -> "hotel";
            case "DINING" -> "dining";
            default -> "ticket";
        };
    }

    private String nextAftersaleRecordId() {
        // 待审核也直接发 RF202… 业务号，避免控制台/小程序露出 AFTERSALE_ 内部申请号。
        return nextBusinessNo("RF");
    }

    private OrderOperationResponse refundLockedOrder(
            OrderLifecycleMapper.OrderRow row,
            OrderRefundRequest request,
            String operatorType,
            String operatorId
    ) {
        return refundLockedOrder(row, request, operatorType, operatorId, null, null);
    }

    private OrderOperationResponse refundLockedOrder(
            OrderLifecycleMapper.OrderRow row,
            OrderRefundRequest request,
            String operatorType,
            String operatorId,
            String refundNoOverride,
            Map<String, Object> preprocessedThirdpartyPayload
    ) {
        if (isHotelPackageChildTicketOrder(row)) {
            throw new BizException("ORDER_REFUND_NOT_ALLOWED", "酒店套票门票请在酒店订单发起退款");
        }
        Map<String, Integer> pendingPackageRefundItems = packageRefundItemsOf(row.orderNo(), request, true);
        boolean packagePartialSelection = isPackagePartialSelection(row.orderNo(), pendingPackageRefundItems);
        if (packageOrderFulfillmentService != null) {
            if (pendingPackageRefundItems.isEmpty()) {
                packageOrderFulfillmentService.assertRefundable(row.orderNo());
            } else {
                packageOrderFulfillmentService.assertRefundable(row.orderNo(), pendingPackageRefundItems.keySet(), true);
            }
        }
        if (!isRefundableOrderStatus(row.orderStatus(), operatorType)) {
            throw new BizException("ORDER_REFUND_NOT_ALLOWED", "当前订单状态不允许退款");
        }
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
        if (shouldBlockAnnualCardRefund(operatorType) && containsAnnualCardRefundBlockedItem(row, items)) {
            throw new BizException("ORDER_ANNUAL_CARD_REFUND_NOT_SUPPORTED", "年卡类订单暂不支持在线退款，请联系客服");
        }
        OrderLifecycleMapper.OrderRow linkedTicketOrder = null;
        if ("HOTEL".equals(row.sceneType())) {
            linkedTicketOrder = lifecycleMapper.findLinkedChildOrderForUpdate(row.orderNo(), "TICKET");
            ensureHotelPackageChildRefundable(linkedTicketOrder);
        }
        Map<String, Integer> refundLineQty = validateAndNormalizeRefundItems(
                row,
                items,
                request,
                operatorType
        );
        long refundableAmount = Math.max(row.payableAmountCent() - Math.max(alreadyRefundedAmountCent(row), 0L), 0L);
        long refundAmount = request.refundAmountCent() == null || request.refundAmountCent() == 0
                ? (refundLineQty.isEmpty()
                    ? (!pendingPackageRefundItems.isEmpty()
                        ? packageOrderFulfillmentService.suggestedRefundAmountCent(
                                row.orderNo(), pendingPackageRefundItems, refundableAmount)
                        : refundableAmount)
                    : calculateRefundAmountByItems(items, refundLineQty))
                : request.refundAmountCent();
        if (!pendingPackageRefundItems.isEmpty()
                && (request.refundAmountCent() == null || request.refundAmountCent() == 0)
                && refundAmount <= 0
                && refundableAmount > 0) {
            refundAmount = refundableAmount;
        }
        if (isZeroPayBypassedOrder(row)) {
            refundAmount = 0L;
        }
        if (!isZeroPayBypassedRefund(row, refundAmount)
                && !isPackageRemainingItemZeroRefund(pendingPackageRefundItems, refundableAmount)
                && (refundAmount <= 0 || refundAmount > refundableAmount)) {
            throw new BizException("ORDER_REFUND_AMOUNT_INVALID", "退款金额不合法");
        }
        String refundNo = StringUtils.hasText(refundNoOverride) ? refundNoOverride : nextBusinessNo("RF");
        OrderRefundSource refundSource = OrderRefundSource.fromOperatorType(operatorType);
        Map<String, Integer> zhiyoubaoQty = zhiyoubaoRefundQty(row.orderNo(), refundLineQty, pendingPackageRefundItems);
        boolean packageNeedsZhiyoubao = packageOrderFulfillmentService != null
                && !pendingPackageRefundItems.isEmpty()
                && packageOrderFulfillmentService.includesZhiyoubaoTicketItem(
                        row.orderNo(), pendingPackageRefundItems.keySet());
        Map<String, Object> thirdpartyPayload;
        if (preprocessedThirdpartyPayload != null) {
            thirdpartyPayload = new LinkedHashMap<>(preprocessedThirdpartyPayload);
        } else if (packageNeedsZhiyoubao) {
            // 套餐含智游宝门票：退票失败则整笔退款失败，避免只退钱不退票。
            thirdpartyPayload = refundZhiyoubaoBeforePay(row, items, refundNo, zhiyoubaoQty);
        } else {
            thirdpartyPayload = refundZhiyoubaoIgnoringFailure(
                    row,
                    items,
                    refundNo,
                    refundSource,
                    zhiyoubaoQty
            );
        }
        thirdpartyPayload.put("refundSource", refundSource.code());
        thirdpartyPayload.put("refundSourceDisplay", refundSource.displayName());
        if (!refundLineQty.isEmpty()) {
            thirdpartyPayload.put("refundItems", refundLineQty.entrySet().stream()
                    .map(entry -> jsonPayload("lineNo", entry.getKey(), "quantity", entry.getValue()))
                    .toList());
        }
        if (!pendingPackageRefundItems.isEmpty()) {
            thirdpartyPayload.put("packageRefundItems", pendingPackageRefundItems.entrySet().stream()
                    .map(entry -> jsonPayload("itemNo", entry.getKey(), "lineNo", entry.getKey(), "quantity", entry.getValue()))
                    .toList());
            thirdpartyPayload.put("packageRefundItemNos", List.copyOf(pendingPackageRefundItems.keySet()));
        }
        if ("HOTEL".equals(row.sceneType()) && linkedTicketOrder != null) {
            Map<String, Object> childRefundPayload = refundHotelPackageChildOrder(linkedTicketOrder, reason(request.reason()));
            thirdpartyPayload = jsonPayload(
                    "vendor", "HOTEL_PACKAGE",
                    "status", "SUCCESS",
                    "hotel", thirdpartyPayload,
                    "ticketChild", childRefundPayload
            );
        }
        List<String> persistedLineNos = refundLineQty.isEmpty()
                ? (request.lineNos() == null ? List.of() : request.lineNos())
                : List.copyOf(refundLineQty.keySet());
        lifecycleMapper.insertRefund(
                refundNo,
                row.orderNo(),
                row.payNo(),
                row.sceneType(),
                refundAmount,
                "PROCESSING",
                reason(request.reason()),
                toJson(persistedLineNos),
                toJson(thirdpartyPayload)
        );
        // 老会员导入单通常无支付流水；不能再 required(payNo) 直接 500，应按线下退款收口。
        Map<String, Object> payRefund = refundPayment(
                row,
                refundNo,
                row.payNo(),
                refundAmount,
                reason(request.reason())
        );
        long nextRefundedTotal = Math.min(
                row.payableAmountCent(),
                Math.max(alreadyRefundedAmountCent(row), 0L) + Math.max(refundAmount, 0L)
        );
        String refundStatus = nextRefundedTotal >= row.payableAmountCent() && !packagePartialSelection
                ? "REFUNDED"
                : "PART_REFUNDED";
        Map<String, Object> completedPayload = jsonPayload(
                "thirdparty", thirdpartyPayload,
                "pay", payRefund
        );
        String payRefundStatus = payRefundStatus(payRefund);
        if (!payRefundSucceeded(payRefundStatus)) {
            lifecycleMapper.updateRefund(
                    refundNo,
                    payRefundFailed(payRefundStatus) ? "FAILED" : "PROCESSING",
                    textOptional(payRefund, "payRefundNo").orElse(refundNo),
                    toJson(completedPayload),
                    payRefundFailed(payRefundStatus) ? "支付退款失败" : null
            );
            lifecycleMapper.updateStatus(
                    row.orderNo(),
                    List.of(row.orderStatus()),
                    "REFUNDING",
                    null,
                    "PROCESSING",
                    null
            );
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    payRefundFailed(payRefundStatus) ? "PAY_REFUND_COMPENSATION_REQUIRED" : "REFUND_PROCESSING",
                    row.orderStatus(),
                    "REFUNDING",
                    operatorType,
                    operatorId,
                    toJson(Map.of(
                            "refundNo", refundNo,
                            "refundAmountCent", refundAmount,
                            "payRefundStatus", payRefundStatus
                    ))
            );
            if (!payRefundFailed(payRefundStatus)) {
                // 微信退款常长时间 PROCESSING，短轮询不够时异步继续查单收口，避免订单卡在退款中。
                scheduleProcessingRefundFollowUp(row.orderNo(), refundNo);
            }
            return new OrderOperationResponse(
                    row.orderNo(),
                    "REFUND",
                    "REFUNDING",
                    payRefundFailed(payRefundStatus) ? "支付退款失败，需人工补偿" : "退款处理中",
                    refundOperationData(
                            refundNo,
                            refundAmount,
                            payRefund,
                            thirdpartyPayload
                    ),
                    OffsetDateTime.now()
            );
        }
        if (requiresShendaBill(row)) {
            completedPayload.put("shenda", refundShendaAfterPay(row, items, refundNo, refundAmount));
        }
        lifecycleMapper.updateRefund(
                refundNo,
                "SUCCESS",
                textOptional(payRefund, "payRefundNo").orElse(refundNo),
                toJson(completedPayload),
                null
        );
        lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("CONFIRMED"), "REFUNDED", reason(request.reason()));
        if ("TICKET".equals(row.sceneType())) {
            updateTicketFulfillmentsAfterRefund(
                    row,
                    thirdpartyPayload,
                    "REFUNDED".equals(refundStatus),
                    ticketCloseQtyAfterPackageRefund(row, refundLineQty, pendingPackageRefundItems)
            );
        }
        lifecycleMapper.updateStatus(
                row.orderNo(),
                List.of(row.orderStatus()),
                refundStatus,
                "TICKET".equals(row.sceneType()) && "REFUNDED".equals(refundStatus) ? "REFUNDED" : null,
                refundStatus,
                null
        );
        if ("REFUNDED".equals(refundStatus)) {
            decreaseMallProductSalesIfNeeded(row, items);
            closeLeftoverRefundAftersales(row.orderNo());
        }
        refundReturnPromotionQuietly(
                row.userId(),
                row.orderNo(),
                refundNo,
                refundAmount,
                reason(request.reason()),
                "REFUNDED".equals(refundStatus)
        );
        if (!pendingPackageRefundItems.isEmpty()) {
            // 与异步收口一致：仅标记本次退款项；覆盖剩余付费项时才同步赠品
            finalizePackageItemsAfterRefundSuccess(row, refundNo, thirdpartyPayload, "REFUNDED".equals(refundStatus));
        }
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "REFUND",
                row.orderStatus(),
                refundStatus,
                operatorType,
                operatorId,
                toJson(jsonPayload(
                        "refundNo", refundNo,
                        "refundAmountCent", refundAmount,
                        "eventName", refundSource.displayName(),
                        "refundSource", refundSource.code(),
                        "refundSourceDisplay", refundSource.displayName()
                ))
        );
        publishRefundSucceededAfterCommit(row, refundNo, refundAmount, refundStatus, completedPayload);
        return new OrderOperationResponse(
                row.orderNo(),
                "REFUND",
                refundStatus,
                "退款已处理",
                refundOperationData(
                        refundNo,
                        refundAmount,
                        payRefund,
                        thirdpartyPayload
                ),
                OffsetDateTime.now()
        );
    }

    private Map<String, Object> refundOperationData(
            String refundNo,
            long refundAmount,
            Map<String, Object> payRefund,
            Map<String, Object> thirdpartyPayload
    ) {
        return jsonPayload(
                "refundNo", refundNo,
                "refundAmountCent", refundAmount,
                "payRefund", payRefund,
                "thirdparty", thirdpartyPayload
        );
    }

    private Map<String, Object> refundPayment(
            OrderLifecycleMapper.OrderRow row,
            String refundNo,
            String payNo,
            long refundAmount,
            String reason
    ) {
        if (isPaymentBypassed(row)) {
            return jsonPayload(
                    "status", "SKIPPED",
                    "reason", "PAYMENT_BYPASSED",
                    "refundNo", refundNo,
                    "orderNo", row.orderNo(),
                    "payNo", payNo,
                    "amountCent", refundAmount
            );
        }
        if (refundAmount <= 0) {
            return jsonPayload(
                    "status", "SKIPPED",
                    "reason", "ZERO_AMOUNT_CONTINUE_REFUND",
                    "refundNo", refundNo,
                    "orderNo", row.orderNo(),
                    "payNo", payNo,
                    "amountCent", refundAmount
            );
        }
        if (!StringUtils.hasText(payNo) && legacyImportedOrder(row)) {
            return jsonPayload(
                    "status", "SKIPPED",
                    "reason", "LEGACY_IMPORT_NO_PAY_CHANNEL",
                    "refundNo", refundNo,
                    "orderNo", row.orderNo(),
                    "amountCent", refundAmount
            );
        }
        if (!StringUtils.hasText(payNo)) {
            throw new BizException("ORDER_REFUND_PAY_CHANNEL_MISSING", "该订单无支付流水，无法原路退款");
        }
        Map<String, Object> payRefund = requireOk(payClient.refund(Map.of(
                "refundNo", refundNo,
                "orderNo", row.orderNo(),
                "payNo", payNo.trim(),
                "amountCent", refundAmount,
                "reason", reason
        )), "PAY_REFUND_FAILED");
        return confirmPayRefundIfProcessing(refundNo, payRefund);
    }

    private Map<String, Object> confirmPayRefundIfProcessing(String refundNo, Map<String, Object> payRefund) {
        return confirmPayRefundIfProcessing(refundNo, payRefund, 3, 1000L);
    }

    /**
     * 微信支付退款常先返回 PROCESSING，短轮询等待终态。
     * 出票失败自动退款场景应拉长等待，避免订单长期卡在 REFUNDING。
     */
    private Map<String, Object> confirmPayRefundIfProcessing(
            String refundNo,
            Map<String, Object> payRefund,
            int maxAttempts,
            long sleepMillis
    ) {
        String refundStatus = payRefundStatus(payRefund);
        if (payRefundSucceeded(refundStatus) || payRefundFailed(refundStatus)) {
            return payRefund;
        }
        Map<String, Object> latest = payRefund;
        int attempts = Math.max(maxAttempts, 0);
        long sleepMs = Math.max(sleepMillis, 0L);
        for (int attempt = 0; attempt < attempts; attempt++) {
            try {
                Map<String, Object> queried = requireOk(payClient.queryRefund(refundNo), "PAY_REFUND_QUERY_FAILED");
                if (queried != null) {
                    latest = queried;
                }
                String latestStatus = payRefundStatus(latest);
                if (payRefundSucceeded(latestStatus) || payRefundFailed(latestStatus)) {
                    return latest;
                }
                if (sleepMs > 0L && attempt + 1 < attempts) {
                    Thread.sleep(sleepMs);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return latest;
            } catch (RuntimeException exception) {
                log.warn("order.pay.refund.query.failed refundNo={} attempt={} error={}",
                        refundNo, attempt + 1, exception.getMessage());
                return latest;
            }
        }
        return latest;
    }

    private OrderLifecycleMapper.OrderRow syncProcessingRefundStatus(OrderLifecycleMapper.OrderRow row) {
        if (!shouldSyncProcessingRefund(row)) {
            return row;
        }
        OrderLifecycleMapper.RefundRow refund = lifecycleMapper.findLatestRefund(row.orderNo());
        if (refund == null || !StringUtils.hasText(refund.refundNo())) {
            return row;
        }
        if ("SUCCESS".equalsIgnoreCase(refund.refundStatus())) {
            completeProcessingRefund(row, refund, null);
            return reloadOrder(row);
        }
        if (!List.of("REQUESTED", "PROCESSING").contains(firstNonBlank(refund.refundStatus()).toUpperCase(Locale.ROOT))) {
            return row;
        }
        try {
            Map<String, Object> payRefund = requireOk(payClient.queryRefund(refund.refundNo()), "PAY_REFUND_QUERY_FAILED");
            String payRefundStatus = payRefundStatus(payRefund);
            if (!payRefundSucceeded(payRefundStatus)) {
                if (payRefundFailed(payRefundStatus)) {
                    Map<String, Object> payload = payloadMapOf(refund.thirdpartyPayload());
                    payload.put("payQuery", payRefund);
                    lifecycleMapper.updateRefund(
                            refund.refundNo(),
                            "FAILED",
                            textOptional(payRefund, "payRefundNo").orElse(refund.refundNo()),
                            toJson(payload),
                            "支付退款失败"
                    );
                    lifecycleMapper.insertStatusEvent(
                            row.orderNo(),
                            "PAY_REFUND_COMPENSATION_REQUIRED",
                            row.orderStatus(),
                            row.orderStatus(),
                            "SYSTEM",
                            "pay-service",
                            toJson(jsonPayload(
                                    "refundNo", refund.refundNo(),
                                    "payRefundStatus", payRefundStatus
                            ))
                    );
                }
                return row;
            }
            completeProcessingRefund(row, refund, payRefund);
            return reloadOrder(row);
        } catch (RuntimeException exception) {
            log.warn("order.refund.status.sync.skipped orderNo={} refundNo={} error={}",
                    row.orderNo(), refund.refundNo(), exception.getMessage());
            return row;
        }
    }

    private boolean shouldSyncProcessingRefund(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return false;
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        return List.of("REFUND_REQUESTED", "REFUNDING").contains(orderStatus)
                || List.of("REQUESTED", "PROCESSING").contains(refundStatus);
    }

    private void completeProcessingRefund(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.RefundRow refund,
            Map<String, Object> payRefund
    ) {
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
        long settledBefore = Math.max(alreadyRefundedAmountCent(row), 0L);
        long thisAmount = Math.max(refund.refundAmountCent(), 0L);
        boolean currentAlreadyCounted = "SUCCESS".equalsIgnoreCase(firstNonBlank(refund.refundStatus()));
        long cumulativeRefunded = currentAlreadyCounted ? settledBefore : settledBefore + thisAmount;
        String refundStatus = cumulativeRefunded >= row.payableAmountCent() ? "REFUNDED" : "PART_REFUNDED";
        Map<String, Object> payload = payloadMapOf(refund.thirdpartyPayload());
        payload.put("pay", payRefund == null ? Map.of() : payRefund);
        if (requiresShendaBill(row)) {
            payload.put("shenda", refundShendaAfterPay(row, items, refund.refundNo(), refund.refundAmountCent()));
        }
        lifecycleMapper.updateRefund(
                refund.refundNo(),
                "SUCCESS",
                payRefund == null ? refund.refundNo() : textOptional(payRefund, "payRefundNo").orElse(refund.refundNo()),
                toJson(payload),
                null
        );
        lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("CONFIRMED"), "REFUNDED", reason(refund.reason()));
        if ("TICKET".equals(row.sceneType())) {
            updateTicketFulfillmentsAfterRefund(row, payloadMapOf(refund.thirdpartyPayload()), "REFUNDED".equals(refundStatus));
        }
        int updated = lifecycleMapper.updateStatus(
                row.orderNo(),
                processingRefundCompletionFromStatuses(row.orderStatus()),
                refundStatus,
                "TICKET".equals(row.sceneType()) && "REFUNDED".equals(refundStatus) ? "REFUNDED" : null,
                refundStatus,
                null
        );
        if (updated <= 0) {
            lifecycleMapper.updateStatus(
                    row.orderNo(),
                    List.of(),
                    refundStatus,
                    "TICKET".equals(row.sceneType()) && "REFUNDED".equals(refundStatus) ? "REFUNDED" : null,
                    refundStatus,
                    null
            );
        }
        if ("REFUNDED".equals(refundStatus)) {
            decreaseMallProductSalesIfNeeded(row, items);
            closeLeftoverRefundAftersales(row.orderNo());
        }
        refundReturnPromotionQuietly(
                row.userId(),
                row.orderNo(),
                refund.refundNo(),
                refund.refundAmountCent(),
                reason(refund.reason()),
                "REFUNDED".equals(refundStatus)
        );
        // 微信异步退款成功收口时，补齐套餐子项 REFUNDED + 作废券（含赠品）。
        finalizePackageItemsAfterRefundSuccess(row, refund.refundNo(), payload, "REFUNDED".equals(refundStatus));
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "PAY_REFUND_STATUS_SYNCED",
                row.orderStatus(),
                refundStatus,
                "SYSTEM",
                "pay-service",
                toJson(jsonPayload(
                        "refundNo", refund.refundNo(),
                        "refundAmountCent", refund.refundAmountCent()
                ))
        );
        publishRefundSucceededAfterCommit(row, refund.refundNo(), refund.refundAmountCent(), refundStatus, payload);
    }

    private void closeLeftoverRefundAftersales(String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            return;
        }
        int closed = lifecycleMapper.completePendingRefundAftersales(orderNo, OffsetDateTime.now(clock));
        if (closed > 0) {
            log.info("order.aftersale.auto-closed-after-refund orderNo={} closedCount={}", orderNo, closed);
        }
    }

    private void publishRefundSucceededAfterCommit(
            OrderLifecycleMapper.OrderRow row,
            String refundNo,
            long refundAmountCent,
            String refundStatus,
            Map<String, Object> payload
    ) {
        if (orderRefundPublisher == null || row == null || !StringUtils.hasText(refundNo)) {
            return;
        }
        Map<String, String> rawPayload = new LinkedHashMap<>();
        rawPayload.put("source", "order-service");
        rawPayload.put("refundStatus", firstNonBlank(refundStatus, ""));
        rawPayload.put("payload", toJson(payload == null ? Map.of() : payload));
        OrderRefundSucceededMessage message = new OrderRefundSucceededMessage(
                refundNo,
                row.orderNo(),
                row.sceneType(),
                Math.max(0L, refundAmountCent),
                Math.max(0L, row.payableAmountCent()),
                firstNonBlank(refundStatus, row.refundStatus(), "REFUNDED"),
                OffsetDateTime.now(clock),
                rawPayload
        );
        Runnable publish = () -> {
            try {
                orderRefundPublisher.publishRefundSucceeded(message);
            } catch (RuntimeException exception) {
                log.warn("order.refund.succeeded.publish.failed refundNo={} orderNo={} message={}",
                        refundNo, row.orderNo(), exception.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish.run();
                }
            });
            return;
        }
        publish.run();
    }

    private OrderLifecycleMapper.OrderRow reloadOrder(OrderLifecycleMapper.OrderRow row) {
        OrderLifecycleMapper.OrderRow refreshed = lifecycleMapper.findOrder(row.userId(), row.orderNo());
        return refreshed == null ? row : refreshed;
    }

    private String payRefundStatus(Map<String, Object> payRefund) {
        if (payRefund == null) {
            return "PROCESSING";
        }
        Optional<String> status = textOptional(payRefund, "refundStatus")
                .or(() -> textOptional(payRefund, "status"));
        if (status.isPresent()) {
            return normalizeDefault(status.get(), "PROCESSING").toUpperCase(Locale.ROOT);
        }
        Object rawPayload = payRefund.get("rawPayload");
        if (rawPayload instanceof Map<?, ?> rawPayloadMap) {
            Optional<String> rawStatus = textOptional(rawPayloadMap, "refundStatus")
                    .or(() -> textOptional(rawPayloadMap, "channelRefundStatus"))
                    .or(() -> textOptional(rawPayloadMap, "status"));
            if (rawStatus.isPresent()) {
                return normalizeDefault(rawStatus.get(), "PROCESSING").toUpperCase(Locale.ROOT);
            }
        }
        return "PROCESSING";
    }

    private boolean payRefundSucceeded(String refundStatus) {
        return "SUCCESS".equalsIgnoreCase(refundStatus)
                || "SUCCEEDED".equalsIgnoreCase(refundStatus)
                || "SKIPPED".equalsIgnoreCase(refundStatus);
    }

    private boolean payRefundFailed(String refundStatus) {
        String normalized = normalizeDefault(refundStatus, "PROCESSING").toUpperCase(Locale.ROOT);
        return List.of("FAILED", "FAIL", "REJECTED", "CLOSED", "ABNORMAL").contains(normalized);
    }

    private void updateTicketFulfillmentsAfterRefund(
            OrderLifecycleMapper.OrderRow row,
            Map<String, Object> thirdpartyPayload,
            boolean fullRefund
    ) {
        updateTicketFulfillmentsAfterRefund(row, thirdpartyPayload, fullRefund, Map.of());
    }

    private void updateTicketFulfillmentsAfterRefund(
            OrderLifecycleMapper.OrderRow row,
            Map<String, Object> thirdpartyPayload,
            boolean fullRefund,
            Map<String, Integer> refundLineQty
    ) {
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                row.orderNo(),
                "TICKET",
                null
        );
        Map<String, Integer> remainingByLine = new LinkedHashMap<>(
                refundLineQty == null ? Map.of() : refundLineQty
        );
        boolean selective = remainingByLine.values().stream().anyMatch(qty -> qty != null && qty > 0);
        OffsetDateTime now = OffsetDateTime.now();
        Set<String> refundedLineNos = new LinkedHashSet<>();
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            if (fulfillment == null || isFailedTicketFulfillment(fulfillment)) {
                continue;
            }
            if ("REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus()))) {
                continue;
            }
            String lineNo = firstNonBlank(fulfillment.lineNo());
            if (selective) {
                int remaining = remainingByLine.getOrDefault(lineNo, 0);
                // 全额退款时本地快速通常不在智游宝 lineNos 里，不能因 selective 漏关。
                if (remaining <= 0 && !(fullRefund && isLocalFastPassFulfillment(fulfillment))) {
                    continue;
                }
                if (remaining > 0) {
                    remainingByLine.put(lineNo, remaining - 1);
                }
            } else if (!fullRefund && !remainingByLine.isEmpty()) {
                continue;
            }
            // 智游宝退票被忽略/失败时，不能把本地履约标成 REFUNDED，否则会出现“已退款但闸机仍可验”。
            if ("ZHIYOUBAO".equalsIgnoreCase(fulfillment.vendor()) && isZhiyoubaoRefundIgnoredOrFailed(thirdpartyPayload)) {
                continue;
            }
            String fulfillmentStatus = "REFUNDED";
            Map<String, Object> voucherPayload = payloadMapOf(fulfillment.voucherPayload());
            Map<String, String> fields = voucherFields(voucherPayload);
            fields.put("status", fulfillmentStatus);
            fields.put("ticketStatus", fulfillmentStatus);
            if ("ZHIYOUBAO".equalsIgnoreCase(fulfillment.vendor())) {
                Object responseFields = thirdpartyPayload == null ? null : thirdpartyPayload.get("fields");
                if (responseFields instanceof Map<?, ?> responseFieldMap) {
                    Object retreatBatchNo = responseFieldMap.get("retreatBatchNo");
                    if (retreatBatchNo != null) {
                        fields.put("retreatBatchNo", String.valueOf(retreatBatchNo));
                    }
                }
            }
            voucherPayload.put("fields", fields);
            voucherPayload.put("refund", thirdpartyPayload == null ? Map.of() : thirdpartyPayload);
            voucherPayload.put("refundStatus", "SUCCESS");
            voucherPayload.put("ticketStatus", fulfillmentStatus);
            lifecycleMapper.updateFulfillmentFromCallback(
                    fulfillment.fulfillmentNo(),
                    fulfillmentStatus,
                    normalizeBlank(fulfillment.voucherCode()),
                    toJson(voucherPayload),
                    null
            );
            if (StringUtils.hasText(lineNo)) {
                refundedLineNos.add(lineNo);
            }
        }
        boolean closeFastPassInstances = fullRefund
                || (!selective && useLocalFastPassFulfillmentRows(lifecycleMapper.findOrderItems(row.orderNo())))
                || (selective && refundedLineNos.stream().anyMatch(lineNo -> {
                    OrderLifecycleMapper.OrderItemRow item = findOrderItemByLineNo(
                            lifecycleMapper.findOrderItems(row.orderNo()),
                            lineNo
                    );
                    return item != null && isLocalFastPassItem(item);
                }));
        if (closeFastPassInstances) {
            for (OrderLifecycleMapper.TicketInstanceRow ticketInstance : lifecycleMapper.findTicketInstancesByOrderNo(row.orderNo())) {
                if (ticketInstance.usedTimes() > 0 || "refunded".equalsIgnoreCase(firstNonBlank(ticketInstance.status()))) {
                    continue;
                }
                lifecycleMapper.updateTicketInstanceRefunded(ticketInstance.ticketNo(), "order-service", now);
                lifecycleMapper.insertTicketInstanceOperationLog(
                        nextBusinessNo("TL"),
                        ticketInstance.ticketNo(),
                        row.orderNo(),
                        "refund",
                        "success",
                        "system",
                        "order-service",
                        "",
                        ticketInstance.status(),
                        "refunded",
                        "ORDER_REFUND",
                        "快速通票码退款关闭",
                        toJson(jsonPayload("orderNo", row.orderNo(), "ticketNo", ticketInstance.ticketNo())),
                        toJson(jsonPayload("status", "refunded", "refundStatus", "succeeded")),
                        now
                );
            }
        }
        if (fullRefund || (!selective && containsAnnualCardRefundBlockedItem(row, lifecycleMapper.findOrderItems(row.orderNo())))) {
            lifecycleMapper.updateAnnualCardsRefunded(row.orderNo(), "order-service", now);
        } else if (selective) {
            List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
            boolean refundAnnual = refundedLineNos.stream().anyMatch(lineNo -> {
                OrderLifecycleMapper.OrderItemRow item = findOrderItemByLineNo(items, lineNo);
                return item != null && isAnnualCardItem(item);
            });
            if (refundAnnual) {
                lifecycleMapper.updateAnnualCardsRefunded(row.orderNo(), "order-service", now);
            }
        }
    }

    @Transactional
    public ZhiyoubaoGatewayResponse syncZhiyoubaoCheckStatus(String orderCode) {
        String queryOrderCode = required(orderCode, "orderCode");
        ZhiyoubaoGatewayResponse response = thirdPartyService.queryZhiyoubaoOrder(queryOrderCode);
        if (response == null || !response.success()) {
            return response;
        }
        Map<String, String> responseFields = sanitizedZhiyoubaoStatusFields(response.fields());
        if (response.scenicOrdersOrEmpty().isEmpty()) {
            syncZhiyoubaoResponseUnit(queryOrderCode, responseFields);
            return response;
        }
        for (Map<String, String> scenicOrder : response.scenicOrdersOrEmpty()) {
            Map<String, String> unitFields = new LinkedHashMap<>(responseFields);
            unitFields.putAll(sanitizedZhiyoubaoStatusFields(scenicOrder));
            syncZhiyoubaoResponseUnit(queryOrderCode, unitFields);
        }
        return response;
    }

    private Map<String, String> sanitizedZhiyoubaoStatusFields(Map<String, String> fields) {
        Map<String, String> sanitized = fields == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(fields);
        sanitized.keySet().removeIf(key -> List.of(
                "linkName",
                "linkMobile",
                "certificateNo",
                "idCard",
                "mobile",
                "tel"
        ).contains(key));
        return sanitized;
    }

    private void syncZhiyoubaoResponseUnit(String queryOrderCode, Map<String, String> responseFields) {
        int usedNum = parseNonNegativeInt(firstField(responseFields, "alreadyCheckNum", "usedNum", "useNum",
                "checkedNum", "checkNum"), 0);
        int totalNum = parseNonNegativeInt(firstField(responseFields, "needCheckNum", "totalNum", "total",
                "quantity", "totalQuantity"), 0);
        int returnNum = parseNonNegativeInt(firstField(responseFields, "returnNum", "retreatNum", "refundNum"), 0);
        String status = zhiyoubaoActiveQueryStatus(responseFields, usedNum, totalNum, returnNum);
        String vendorOrderCode = firstField(responseFields, "scenicThirdCode", "subOrderCode", "ticketCode",
                "voucherCode", "couponCode", "orderCode");
        Map<String, String> callbackFields = new LinkedHashMap<>(responseFields);
        callbackFields.put("source", "ACTIVE_QUERY");
        callbackFields.put("orderCode", queryOrderCode);
        putIfText(callbackFields, "subOrderCode", vendorOrderCode);
        putIfText(callbackFields, "voucherCode", vendorOrderCode);
        callbackFields.put("status", status);
        callbackFields.put("orderStatus", status);
        callbackFields.put("ticketStatus", status);
        callbackFields.put("usedNum", String.valueOf(usedNum));
        callbackFields.put("totalNum", String.valueOf(totalNum));
        callbackFields.put("returnNum", String.valueOf(returnNum));
        ZhiyoubaoCallbackBusinessType callbackType = ZhiyoubaoCallbackBusinessType.resolve(
                returnNum,
                usedNum,
                status
        );
        handleZhiyoubaoOrderStatusCallback(new ZhiyoubaoOrderStatusCallbackRequest(
                queryOrderCode,
                normalizeBlank(vendorOrderCode),
                null,
                normalizeBlank(vendorOrderCode),
                status,
                status,
                status,
                usedNum,
                totalNum,
                returnNum,
                callbackType,
                callbackFields
        ));
    }

    @Transactional
    public OrderOperationResponse handleZhiyoubaoOrderStatusCallback(ZhiyoubaoOrderStatusCallbackRequest request) {
        if (request == null) {
            throw new BizException("ORDER_ZHIYOUBAO_CALLBACK_INVALID", "智游宝订单状态回调为空");
        }
        Map<String, String> callbackFields = callbackFields(request);
        String orderCode = firstNonBlank(request.orderCode(), callbackFields.get("orderCode"), callbackFields.get("orderNo"));
        String subOrderCode = firstNonBlank(request.subOrderCode(), callbackFields.get("subOrderCode"),
                callbackFields.get("subOrderNo"));
        String ticketCode = firstNonBlank(request.ticketCode(), request.voucherCode(), callbackFields.get("ticketCode"),
                callbackFields.get("voucherCode"), callbackFields.get("couponCode"));
        if (!StringUtils.hasText(orderCode) && !StringUtils.hasText(subOrderCode) && !StringUtils.hasText(ticketCode)) {
            throw new BizException("ORDER_ZHIYOUBAO_CALLBACK_IDENTIFIER_MISSING", "智游宝回调缺少订单号、子订单号或票码");
        }
        OrderLifecycleMapper.FulfillmentRow fulfillment = lifecycleMapper.findTicketFulfillmentForCallback(
                normalizeBlank(orderCode),
                normalizeBlank(subOrderCode),
                normalizeBlank(ticketCode)
        );
        if (fulfillment == null) {
            throw new BizException("ORDER_ZHIYOUBAO_CALLBACK_ORDER_NOT_FOUND", "智游宝回调未匹配到本地票务履约记录");
        }
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(fulfillment.orderNo());
        if (row == null) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
        int totalNum = callbackTotalNum(request, callbackFields, row);
        int usedNum = callbackUsedNum(request, callbackFields);
        int returnNum = callbackReturnNum(request, callbackFields);
        ZhiyoubaoCallbackBusinessType callbackType = request.callbackType() == null
                ? ZhiyoubaoCallbackBusinessType.resolve(
                        returnNum,
                        usedNum,
                        request.status(),
                        request.ticketStatus(),
                        request.orderStatus()
                )
                : request.callbackType();
        if (ZhiyoubaoCallbackBusinessType.auditRejected(
                request.status(),
                request.ticketStatus(),
                request.orderStatus(),
                callbackFields.get("status"),
                callbackFields.get("ticketStatus"),
                callbackFields.get("orderStatus"),
                callbackFields.get("auditStatus")
        )) {
            return rejectZhiyoubaoAuditCallback(row, callbackFields);
        }
        int[] effectiveReturn = effectiveZhiyoubaoReturnCounts(row, returnNum, totalNum);
        int effectiveReturnNum = effectiveReturn[0];
        int effectiveTotalNum = effectiveReturn[1];
        StatusTransition transition = zhiyoubaoStatusTransition(
                callbackFields,
                callbackType,
                usedNum,
                effectiveTotalNum,
                effectiveReturnNum
        );
        String voucherCode = firstNonBlank(ticketCode, request.voucherCode(), fulfillment.voucherCode());
        // 智游宝履约已 REFUNDED 时：核销类回调仍忽略；退票回调若门票资金尚未退到账，只补退门票（不含本地快速通）。
        if (zhiyoubaoRefundedTerminal(row, fulfillment)) {
            if (callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                    && !isZhiyoubaoActiveQuery(callbackFields)) {
                return autoApproveAndRefundZhiyoubaoReturn(
                        row,
                        callbackFields,
                        effectiveReturnNum,
                        effectiveTotalNum,
                        StringUtils.hasText(fulfillment.lineNo()) ? List.of(fulfillment.lineNo()) : List.of(),
                        jsonPayload(
                                "fulfillmentNo", fulfillment.fulfillmentNo(),
                                "fulfillmentStatus", fulfillment.fulfillmentStatus(),
                                "orderCode", orderCode,
                                "subOrderCode", subOrderCode,
                                "ticketCode", ticketCode,
                                "voucherCode", voucherCode,
                                "resumeAfterTerminalFulfillment", true
                        )
                );
            }
            if (!"REFUNDED".equals(transition.orderStatus())) {
                if (!isZhiyoubaoActiveQuery(callbackFields)) {
                    lifecycleMapper.insertStatusEvent(
                            row.orderNo(),
                            "ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED",
                            row.orderStatus(),
                            row.orderStatus(),
                            "SYSTEM",
                            "thirdparty-service",
                            toJson(jsonPayload(
                                    "vendor", "ZHIYOUBAO",
                                    "reason", "REFUNDED_ORDER_TERMINAL",
                                    "orderCode", orderCode,
                                    "subOrderCode", subOrderCode,
                                    "ticketCode", ticketCode,
                                    "voucherCode", voucherCode,
                                    "usedNum", usedNum,
                                    "totalNum", totalNum,
                                    "returnNum", returnNum,
                                    "callbackType", callbackType.code(),
                                    "callbackTypeDisplay", callbackType.displayName(),
                                    "incomingStatus", firstNonBlank(request.status(), request.ticketStatus(), request.orderStatus()),
                                    "incomingFulfillmentStatus", transition.fulfillmentStatus()
                            ))
                    );
                }
                return new OrderOperationResponse(
                        row.orderNo(),
                        "ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED",
                        row.orderStatus(),
                        "已退票订单忽略智游宝后续核销/取消回调",
                        jsonPayload(
                                "fulfillmentNo", fulfillment.fulfillmentNo(),
                                "fulfillmentStatus", fulfillment.fulfillmentStatus(),
                                "usedNum", usedNum,
                                "totalNum", totalNum,
                                "ignored", true
                        ),
                        OffsetDateTime.now()
                );
            }
        }
        List<OrderLifecycleMapper.FulfillmentRow> aggregateFulfillments = zhiyoubaoAggregateFulfillments(fulfillment);
        if (aggregateFulfillments.size() > 1) {
            return handleZhiyoubaoAggregateCallback(
                    row,
                    fulfillment,
                    aggregateFulfillments,
                    callbackFields,
                    orderCode,
                    subOrderCode,
                    ticketCode,
                    callbackType,
                    transition,
                    usedNum,
                    totalNum,
                    returnNum
            );
        }
        if (zhiyoubaoUsageRegression(fulfillment, transition, usedNum)) {
            if (!isZhiyoubaoActiveQuery(callbackFields)) {
                lifecycleMapper.insertStatusEvent(
                        row.orderNo(),
                        "ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED",
                        row.orderStatus(),
                        row.orderStatus(),
                        "SYSTEM",
                        "thirdparty-service",
                        toJson(jsonPayload(
                                "vendor", "ZHIYOUBAO",
                                "reason", "USAGE_STATUS_REGRESSION",
                                "orderCode", orderCode,
                                "subOrderCode", subOrderCode,
                                "ticketCode", ticketCode,
                                "voucherCode", voucherCode,
                                "usedNum", usedNum,
                                "totalNum", totalNum,
                                "returnNum", returnNum,
                                "incomingStatus", firstNonBlank(request.status(), request.ticketStatus(), request.orderStatus()),
                                "incomingFulfillmentStatus", transition.fulfillmentStatus()
                        ))
                );
            }
            return new OrderOperationResponse(
                    row.orderNo(),
                    "ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED",
                    row.orderStatus(),
                    "智游宝回调状态低于本地已核销进度，已忽略",
                    jsonPayload(
                            "fulfillmentNo", fulfillment.fulfillmentNo(),
                            "fulfillmentStatus", fulfillment.fulfillmentStatus(),
                            "usedNum", usedNum,
                            "totalNum", totalNum,
                            "ignored", true
                    ),
                    OffsetDateTime.now()
            );
        }
        Map<String, Object> voucherPayload = payloadMapOf(fulfillment.voucherPayload());
        Map<String, String> mergedFields = voucherFields(voucherPayload);
        mergedFields.putAll(callbackFields);
        putIfText(mergedFields, "orderCode", orderCode);
        putIfText(mergedFields, "subOrderCode", subOrderCode);
        putIfText(mergedFields, "ticketCode", ticketCode);
        putIfText(mergedFields, "voucherCode", voucherCode);
        voucherPayload.put("fields", mergedFields);
        voucherPayload.put("callback", jsonPayload(
                "orderCode", orderCode,
                "subOrderCode", subOrderCode,
                "ticketCode", ticketCode,
                "voucherCode", voucherCode,
                "usedNum", usedNum,
                "totalNum", totalNum,
                "returnNum", returnNum,
                "callbackType", callbackType.code(),
                "callbackTypeDisplay", callbackType.displayName(),
                "status", firstNonBlank(request.status(), request.ticketStatus(), request.orderStatus()),
                "fields", callbackFields
        ));
        voucherPayload.put("usedNum", usedNum);
        voucherPayload.put("totalNum", totalNum);
        voucherPayload.put("returnNum", returnNum);
        voucherPayload.put("callbackType", callbackType.code());
        voucherPayload.put("callbackTypeDisplay", callbackType.displayName());
        if (callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                && "REFUNDED".equals(transition.fulfillmentStatus())) {
            voucherPayload.put("refundSource", OrderRefundSource.ZHIYOUBAO.code());
            voucherPayload.put("refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName());
        }
        voucherPayload.put("ticketStatus", transition.fulfillmentStatus());
        if (callbackType == ZhiyoubaoCallbackBusinessType.TICKET_VERIFY && usedNum > 0) {
            markShortLinkItemVerified(voucherPayload, mergedFields, voucherCode);
        }
        lifecycleMapper.updateFulfillmentFromCallback(
                fulfillment.fulfillmentNo(),
                transition.fulfillmentStatus(),
                normalizeBlank(voucherCode),
                toJson(voucherPayload),
                null
        );
        syncZhiyoubaoTicketInstance(
                row,
                lifecycleMapper.findOrderItems(row.orderNo()),
                fulfillment.fulfillmentNo(),
                voucherCode,
                transition.orderStatus(),
                usedNum,
                totalNum,
                mergedFields,
                callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                        ? callbackType.code()
                        : firstNonBlank(callbackFields.get("source"), "CALLBACK")
        );
        syncPackageTicketFulfillmentAfterZhiyoubao(row.orderNo());
        StatusTransition orderTransition = callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                ? new StatusTransition(
                        row.orderStatus(),
                        transition.fulfillmentStatus(),
                        transition.orderFulfillmentStatus(),
                        null,
                        null
                )
                : aggregateZhiyoubaoUsageTransition(
                        row.orderNo(),
                        fulfillment.fulfillmentNo(),
                        transition
                );
        lifecycleMapper.updateStatus(
                row.orderNo(),
                List.of(row.orderStatus()),
                orderTransition.orderStatus(),
                orderTransition.orderFulfillmentStatus(),
                orderTransition.refundStatus(),
                orderTransition.canceledAt()
        );
        boolean changed = !Objects.equals(row.orderStatus(), orderTransition.orderStatus())
                || !Objects.equals(fulfillment.fulfillmentStatus(), transition.fulfillmentStatus())
                || (StringUtils.hasText(voucherCode) && !Objects.equals(voucherCode, fulfillment.voucherCode()));
        // 主动查询只同步履约状态，不写订单时间线；时间线仅保留真实智游宝回调。
        if (changed && !isZhiyoubaoActiveQuery(callbackFields)) {
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                    row.orderStatus(),
                    orderTransition.orderStatus(),
                    "THIRDPARTY",
                    "zhiyoubao",
                    toJson(jsonPayload(
                            "vendor", "ZHIYOUBAO",
                            "eventName", callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                                    ? OrderRefundSource.ZHIYOUBAO.displayName()
                                    : callbackType.displayName(),
                            "source", firstNonBlank(callbackFields.get("source"), "CALLBACK"),
                            "refundSource", callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                                    ? OrderRefundSource.ZHIYOUBAO.code()
                                    : null,
                            "refundSourceDisplay", callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                                    ? OrderRefundSource.ZHIYOUBAO.displayName()
                                    : null,
                            "callbackType", callbackType.code(),
                            "callbackTypeDisplay", callbackType.displayName(),
                            "orderCode", orderCode,
                            "subOrderCode", subOrderCode,
                            "ticketCode", ticketCode,
                            "voucherCode", voucherCode,
                            "usedNum", usedNum,
                            "totalNum", totalNum,
                            "returnNum", returnNum,
                            "fulfillmentStatus", transition.fulfillmentStatus(),
                            "orderFulfillmentStatus", orderTransition.orderFulfillmentStatus()
                    ))
            );
        }
        // 主动查询 QUERY_ORDER 的 returnNum 不能当作退票成功依据，只有智游宝真实推送回调才自动退款。
        if (callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                && !isZhiyoubaoActiveQuery(callbackFields)) {
            return autoApproveAndRefundZhiyoubaoReturn(
                    row,
                    callbackFields,
                    effectiveReturnNum,
                    effectiveTotalNum,
                    StringUtils.hasText(fulfillment.lineNo()) ? List.of(fulfillment.lineNo()) : List.of(),
                    jsonPayload(
                            "fulfillmentNo", fulfillment.fulfillmentNo(),
                            "fulfillmentStatus", transition.fulfillmentStatus(),
                            "orderCode", orderCode,
                            "subOrderCode", subOrderCode,
                            "ticketCode", ticketCode,
                            "voucherCode", voucherCode
                    )
            );
        }
        return new OrderOperationResponse(
                row.orderNo(),
                "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                orderTransition.orderStatus(),
                callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                        ? (isZhiyoubaoActiveQuery(callbackFields)
                        ? "智游宝主动查询仅同步退票状态，不自动退款"
                        : "智游宝退票状态已同步")
                        : "智游宝订单状态已同步",
                jsonPayload(
                        "fulfillmentNo", fulfillment.fulfillmentNo(),
                        "fulfillmentStatus", transition.fulfillmentStatus(),
                        "usedNum", usedNum,
                        "totalNum", totalNum,
                        "returnNum", returnNum,
                        "callbackType", callbackType.code(),
                        "callbackTypeDisplay", callbackType.displayName(),
                        "autoRefundSkipped", isZhiyoubaoActiveQuery(callbackFields)
                                && callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                ),
                OffsetDateTime.now()
        );
    }

    private List<OrderLifecycleMapper.FulfillmentRow> zhiyoubaoAggregateFulfillments(
            OrderLifecycleMapper.FulfillmentRow fulfillment
    ) {
        Map<String, String> anchorFields = voucherFields(payloadMapOf(fulfillment.voucherPayload()));
        int aggregateQuantity = parseNonNegativeInt(firstField(anchorFields, "aggregateQuantity"), 1);
        if (aggregateQuantity <= 1) {
            return List.of(fulfillment);
        }
        String aggregateOrderCode = firstNonBlank(
                firstField(anchorFields, "subOrderCode", "scenicThirdCode"),
                fulfillment.vendorOrderNo()
        );
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                fulfillment.orderNo(),
                "TICKET",
                "ZHIYOUBAO"
        );
        if (fulfillments == null || fulfillments.isEmpty()) {
            return List.of(fulfillment);
        }
        return fulfillments.stream()
                .filter(candidate -> {
                    Map<String, String> fields = voucherFields(payloadMapOf(candidate.voucherPayload()));
                    String candidateOrderCode = firstNonBlank(
                            firstField(fields, "subOrderCode", "scenicThirdCode"),
                            candidate.vendorOrderNo()
                    );
                    return Objects.equals(aggregateOrderCode, candidateOrderCode)
                            && parseNonNegativeInt(firstField(fields, "aggregateQuantity"), 1) > 1;
                })
                .sorted(Comparator.comparingInt(candidate -> parseNonNegativeInt(
                        firstField(voucherFields(payloadMapOf(candidate.voucherPayload())), "ticketIndex"),
                        Integer.MAX_VALUE
                )))
                .limit(aggregateQuantity)
                .toList();
    }

    private OrderOperationResponse handleZhiyoubaoAggregateCallback(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.FulfillmentRow anchor,
            List<OrderLifecycleMapper.FulfillmentRow> fulfillments,
            Map<String, String> callbackFields,
            String orderCode,
            String subOrderCode,
            String ticketCode,
            ZhiyoubaoCallbackBusinessType callbackType,
            StatusTransition transition,
            int usedNum,
            int totalNum,
            int returnNum
    ) {
        int aggregateQuantity = fulfillments.size();
        AggregateCallbackUsage aggregateUsage = resolveAggregateCallbackUsage(
                fulfillments,
                callbackFields,
                callbackType,
                usedNum,
                aggregateQuantity
        );
        int resolvedUsedNum = aggregateUsage.usedNum();
        int resolvedReturnNum = callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                ? Math.min(returnNum > 0 ? returnNum : aggregateQuantity - resolvedUsedNum,
                        aggregateQuantity - resolvedUsedNum)
                : 0;
        int currentUsedNum = currentAggregateZhiyoubaoUsedNum(fulfillments);
        String aggregateDisplayTicketCode = zhiyoubaoTimelineTicketCode(anchor, ticketCode, callbackFields);
        if (callbackType != ZhiyoubaoCallbackBusinessType.TICKET_RETURN && currentUsedNum > resolvedUsedNum) {
            if (!isZhiyoubaoActiveQuery(callbackFields)) {
                lifecycleMapper.insertStatusEvent(
                        row.orderNo(),
                        "ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED",
                        row.orderStatus(),
                        row.orderStatus(),
                        "SYSTEM",
                        "thirdparty-service",
                        toJson(jsonPayload(
                                "vendor", "ZHIYOUBAO",
                                "reason", "USAGE_STATUS_REGRESSION",
                                "orderCode", orderCode,
                                "subOrderCode", subOrderCode,
                                "ticketCode", ticketCode,
                                "localTicketCode", aggregateDisplayTicketCode,
                                "voucherCode", aggregateDisplayTicketCode,
                                "usedNum", usedNum,
                                "totalNum", totalNum,
                                "aggregateQuantity", aggregateQuantity
                        ))
                );
            }
            return new OrderOperationResponse(
                    row.orderNo(),
                    "ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED",
                    row.orderStatus(),
                    "智游宝回调状态低于本地已核销进度，已忽略",
                    jsonPayload(
                            "fulfillmentNo", anchor.fulfillmentNo(),
                            "fulfillmentStatus", anchor.fulfillmentStatus(),
                            "usedNum", usedNum,
                            "totalNum", totalNum,
                            "ignored", true
                    ),
                    OffsetDateTime.now()
            );
        }

        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
        Map<String, String> updatedStatuses = new LinkedHashMap<>();
        for (int index = 0; index < fulfillments.size(); index++) {
            OrderLifecycleMapper.FulfillmentRow fulfillment = fulfillments.get(index);
            boolean unitUsed = index < resolvedUsedNum;
            boolean unitReturned = !unitUsed
                    && index < resolvedUsedNum + resolvedReturnNum;
            String unitFulfillmentStatus;
            String unitOrderStatus;
            if (unitUsed) {
                unitFulfillmentStatus = "FULFILLED";
                unitOrderStatus = "USED";
            } else if (unitReturned) {
                unitFulfillmentStatus = "REFUNDED";
                unitOrderStatus = "REFUNDED";
            } else if ("CANCELED".equals(transition.fulfillmentStatus())) {
                unitFulfillmentStatus = "CANCELED";
                unitOrderStatus = "CANCELED";
            } else {
                unitFulfillmentStatus = "WAIT_USE";
                unitOrderStatus = "WAIT_USE";
            }
            updatedStatuses.put(fulfillment.fulfillmentNo(), unitFulfillmentStatus);

            Map<String, Object> voucherPayload = payloadMapOf(fulfillment.voucherPayload());
            Map<String, String> mergedFields = voucherFields(voucherPayload);
            String localTicketCode = firstNonBlank(
                    firstField(mergedFields, "localTicketCode"),
                    fulfillment.voucherCode()
            );
            mergedFields.putAll(callbackFields);
            putIfText(mergedFields, "orderCode", orderCode);
            putIfText(mergedFields, "subOrderCode", subOrderCode);
            putIfText(mergedFields, "vendorTicketCode", ticketCode);
            putIfText(mergedFields, "ticketCode", localTicketCode);
            putIfText(mergedFields, "voucherCode", localTicketCode);
            mergedFields.put("localTicketCode", localTicketCode);
            mergedFields.put("usedNum", unitUsed ? "1" : "0");
            mergedFields.put("totalNum", "1");
            mergedFields.put("groupUsedNum", String.valueOf(resolvedUsedNum));
            mergedFields.put("groupTotalNum", String.valueOf(Math.max(totalNum, aggregateQuantity)));
            mergedFields.put("groupReturnNum", String.valueOf(resolvedReturnNum));
            putIfText(mergedFields, "processedCheckBatchNos", aggregateUsage.processedCheckBatchNos());
            mergedFields.put("ticketStatus", unitFulfillmentStatus);
            voucherPayload.put("fields", mergedFields);
            voucherPayload.put("callback", jsonPayload(
                    "orderCode", orderCode,
                    "subOrderCode", subOrderCode,
                    "ticketCode", ticketCode,
                    "usedNum", resolvedUsedNum,
                    "checkNum", aggregateUsage.incremental() ? usedNum : null,
                    "totalNum", totalNum,
                    "returnNum", returnNum,
                    "checkBatchNo", aggregateUsage.checkBatchNo(),
                    "callbackType", callbackType.code(),
                    "callbackTypeDisplay", callbackType.displayName(),
                    "fields", callbackFields
            ));
            voucherPayload.put("usedNum", unitUsed ? 1 : 0);
            voucherPayload.put("totalNum", 1);
            voucherPayload.put("returnNum", unitReturned ? 1 : 0);
            voucherPayload.put("groupUsedNum", resolvedUsedNum);
            voucherPayload.put("groupTotalNum", Math.max(totalNum, aggregateQuantity));
            voucherPayload.put("groupReturnNum", resolvedReturnNum);
            voucherPayload.put("callbackType", callbackType.code());
            voucherPayload.put("callbackTypeDisplay", callbackType.displayName());
            if (unitReturned) {
                voucherPayload.put("refundSource", OrderRefundSource.ZHIYOUBAO.code());
                voucherPayload.put("refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName());
            }
            voucherPayload.put("ticketStatus", unitFulfillmentStatus);
            if (unitUsed) {
                markShortLinkItemVerified(voucherPayload, mergedFields, localTicketCode);
            }
            lifecycleMapper.updateFulfillmentFromCallback(
                    fulfillment.fulfillmentNo(),
                    unitFulfillmentStatus,
                    normalizeBlank(localTicketCode),
                    toJson(voucherPayload),
                    null
            );
            syncZhiyoubaoTicketInstance(
                    row,
                    items,
                    fulfillment.fulfillmentNo(),
                    localTicketCode,
                    unitOrderStatus,
                    unitUsed ? 1 : 0,
                    1,
                    mergedFields,
                    unitReturned
                            ? callbackType.code()
                            : firstNonBlank(callbackFields.get("source"), "CALLBACK")
            );
        }
        syncPackageTicketFulfillmentAfterZhiyoubao(row.orderNo());

        StatusTransition orderTransition;
        if (callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN) {
            String fulfillmentStatus = resolvedReturnNum + resolvedUsedNum >= aggregateQuantity
                    ? "REFUNDED"
                    : "PROCESSING";
            orderTransition = new StatusTransition(
                    row.orderStatus(),
                    fulfillmentStatus,
                    fulfillmentStatus,
                    null,
                    null
            );
        } else {
            orderTransition = aggregateZhiyoubaoUsageTransition(row.orderNo(), updatedStatuses, transition);
        }
        lifecycleMapper.updateStatus(
                row.orderNo(),
                List.of(row.orderStatus()),
                orderTransition.orderStatus(),
                orderTransition.orderFulfillmentStatus(),
                orderTransition.refundStatus(),
                orderTransition.canceledAt()
        );
        boolean aggregateChanged = !Objects.equals(row.orderStatus(), orderTransition.orderStatus())
                || currentUsedNum != resolvedUsedNum
                || resolvedReturnNum > 0;
        // 主动查询只同步履约状态，不写订单时间线；聚合单同样仅记录真实回调。
        if (aggregateChanged && !isZhiyoubaoActiveQuery(callbackFields)) {
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                    row.orderStatus(),
                    orderTransition.orderStatus(),
                    "THIRDPARTY",
                    "zhiyoubao",
                    toJson(jsonPayload(
                            "vendor", "ZHIYOUBAO",
                            "eventName", callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                                    ? OrderRefundSource.ZHIYOUBAO.displayName()
                                    : callbackType.displayName(),
                            "source", firstNonBlank(callbackFields.get("source"), "CALLBACK"),
                            "callbackType", callbackType.code(),
                            "callbackTypeDisplay", callbackType.displayName(),
                            "orderCode", orderCode,
                            "subOrderCode", subOrderCode,
                            "ticketCode", ticketCode,
                            "localTicketCode", aggregateDisplayTicketCode,
                            "voucherCode", aggregateDisplayTicketCode,
                            "usedNum", resolvedUsedNum,
                            "checkNum", aggregateUsage.incremental() ? usedNum : null,
                            "totalNum", totalNum,
                            "returnNum", returnNum,
                            "checkBatchNo", aggregateUsage.checkBatchNo(),
                            "aggregateQuantity", aggregateQuantity,
                            "orderFulfillmentStatus", orderTransition.orderFulfillmentStatus()
                    ))
            );
        }
        // 主动查询 QUERY_ORDER 的 returnNum 不能当作退票成功依据，只有智游宝真实推送回调才自动退款。
        if (callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                && !isZhiyoubaoActiveQuery(callbackFields)
                && resolvedUsedNum == 0
                && resolvedReturnNum >= aggregateQuantity) {
            List<String> returnedLineNos = fulfillments.stream()
                    .skip(resolvedUsedNum)
                    .limit(resolvedReturnNum)
                    .map(OrderLifecycleMapper.FulfillmentRow::lineNo)
                    .filter(StringUtils::hasText)
                    .distinct()
                    .toList();
            return autoApproveAndRefundZhiyoubaoReturn(
                    row,
                    callbackFields,
                    resolvedReturnNum,
                    aggregateQuantity,
                    returnedLineNos,
                    jsonPayload(
                            "fulfillmentNo", anchor.fulfillmentNo(),
                            "fulfillmentStatus", orderTransition.orderFulfillmentStatus(),
                            "orderCode", orderCode,
                            "subOrderCode", subOrderCode,
                            "ticketCode", ticketCode,
                            "aggregateQuantity", aggregateQuantity
                    )
            );
        }
        return new OrderOperationResponse(
                row.orderNo(),
                "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                orderTransition.orderStatus(),
                callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                        ? (isZhiyoubaoActiveQuery(callbackFields)
                        ? "智游宝主动查询仅同步退票状态，不自动退款"
                        : "智游宝退票状态已同步")
                        : "智游宝订单状态已同步",
                jsonPayload(
                        "fulfillmentNo", anchor.fulfillmentNo(),
                        "fulfillmentStatus", orderTransition.orderFulfillmentStatus(),
                        "usedNum", resolvedUsedNum,
                        "checkNum", aggregateUsage.incremental() ? usedNum : null,
                        "totalNum", totalNum,
                        "returnNum", returnNum,
                        "checkBatchNo", aggregateUsage.checkBatchNo(),
                        "aggregateQuantity", aggregateQuantity,
                        "callbackType", callbackType.code(),
                        "callbackTypeDisplay", callbackType.displayName(),
                        "autoRefundSkipped", isZhiyoubaoActiveQuery(callbackFields)
                                && callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN
                ),
                OffsetDateTime.now()
        );
    }

    /**
     * 智游宝主动查询返回的是累计核销数；真实核销回调中的 checkNum 是本次核销数。
     *
     * <p>聚合出票时同一子订单包含多张本地票，必须按不同 checkBatchNo 累加 checkNum。
     * 已处理批次随履约快照持久化，配合订单行锁抵御 RabbitMQ/智游宝重复投递。</p>
     */
    private AggregateCallbackUsage resolveAggregateCallbackUsage(
            List<OrderLifecycleMapper.FulfillmentRow> fulfillments,
            Map<String, String> callbackFields,
            ZhiyoubaoCallbackBusinessType callbackType,
            int incomingUsedNum,
            int aggregateQuantity
    ) {
        int clampedIncoming = Math.min(Math.max(incomingUsedNum, 0), aggregateQuantity);
        boolean incremental = callbackType == ZhiyoubaoCallbackBusinessType.TICKET_VERIFY
                && !isZhiyoubaoActiveQuery(callbackFields)
                && StringUtils.hasText(callbackFields.get("checkNum"));
        if (!incremental) {
            return new AggregateCallbackUsage(clampedIncoming, null, null, false);
        }

        String checkBatchNo = firstNonBlank(
                callbackFields.get("checkBatchNo"),
                callbackFields.get("oAssistCheckNo")
        );
        if (!StringUtils.hasText(checkBatchNo)) {
            log.warn("order.zhiyoubao.aggregate.callback.incremental.batch-missing orderNo={} checkNum={}",
                    fulfillments.isEmpty() ? null : fulfillments.get(0).orderNo(), incomingUsedNum);
            return new AggregateCallbackUsage(clampedIncoming, null, null, false);
        }

        LinkedHashSet<String> processedBatchNos = new LinkedHashSet<>();
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            Map<String, String> fields = voucherFields(payloadMapOf(fulfillment.voucherPayload()));
            addProcessedCheckBatchNos(processedBatchNos, fields.get("processedCheckBatchNos"));
            putProcessedCheckBatchNo(processedBatchNos, fields.get("checkBatchNo"));
            if (!StringUtils.hasText(fields.get("checkBatchNo"))) {
                putProcessedCheckBatchNo(processedBatchNos, fields.get("oAssistCheckNo"));
            }
        }

        int currentUsedNum = currentAggregateZhiyoubaoUsedNum(fulfillments);
        boolean duplicate = processedBatchNos.contains(checkBatchNo);
        if (!duplicate) {
            processedBatchNos.add(checkBatchNo);
        }
        int resolvedUsedNum = duplicate
                ? currentUsedNum
                : Math.min(currentUsedNum + clampedIncoming, aggregateQuantity);
        return new AggregateCallbackUsage(
                resolvedUsedNum,
                checkBatchNo,
                String.join(",", processedBatchNos),
                true
        );
    }

    private void addProcessedCheckBatchNos(Set<String> target, String batchNos) {
        if (!StringUtils.hasText(batchNos)) {
            return;
        }
        for (String batchNo : batchNos.split(",")) {
            putProcessedCheckBatchNo(target, batchNo);
        }
    }

    private void putProcessedCheckBatchNo(Set<String> target, String batchNo) {
        if (StringUtils.hasText(batchNo)) {
            target.add(batchNo.trim());
        }
    }

    /**
     * 智游宝退票审核驳回：不退款，待审申请改为驳回，并恢复申请时冻结的票码和套餐子项。
     */
    private OrderOperationResponse rejectZhiyoubaoAuditCallback(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> callbackFields
    ) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        if ("REFUNDED".equalsIgnoreCase(firstNonBlank(row.orderStatus()))
                || "REFUNDED".equalsIgnoreCase(firstNonBlank(row.refundStatus()))) {
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "ZHIYOUBAO_REFUND_AUDIT_REJECTED_IGNORED",
                    row.orderStatus(),
                    row.orderStatus(),
                    "THIRDPARTY",
                    "zhiyoubao",
                    toJson(jsonPayload(
                            "eventName", "智游宝退票审核驳回",
                            "ignored", true,
                            "reason", "订单已退款",
                            "auditStatus", callbackFields.get("auditStatus"),
                            "status", firstNonBlank(callbackFields.get("status"), callbackFields.get("orderStatus"))
                    ))
            );
            return new OrderOperationResponse(
                    row.orderNo(),
                    "ZHIYOUBAO_REFUND_AUDIT_REJECTED",
                    row.orderStatus(),
                    "智游宝退票审核驳回，订单已退款不再处理",
                    jsonPayload("ignored", true),
                    now
            );
        }
        OrderLifecycleMapper.AftersaleApplicationRow application =
                lifecycleMapper.findLatestRefundApplication(row.orderNo());
        String recordId = null;
        if (application != null && isOpenRefundApplication(application.aftersaleStatus())) {
            recordId = application.recordId();
            Map<String, Object> payload = payloadMapOf(application.payload());
            Set<String> itemNos = packageRefundItemNosFromPayload(payload);
            if (itemNos.isEmpty() && packageOrderFulfillmentService != null) {
                itemNos = packageOrderFulfillmentService.refundingItemNos(row.orderNo());
            } else if (packageOrderFulfillmentService != null && !itemNos.isEmpty()) {
                Set<String> refunding = packageOrderFulfillmentService.refundingItemNos(row.orderNo());
                for (String giftItemNo : packageOrderFulfillmentService.giftItemNos(row.orderNo())) {
                    if (refunding.contains(giftItemNo)) {
                        itemNos.add(giftItemNo);
                    }
                }
            }
            if (packageOrderFulfillmentService != null && !itemNos.isEmpty()) {
                packageOrderFulfillmentService.markItemsStatus(row.orderNo(), itemNos, "UNUSED");
                restoreSelectedPackageCouponsQuietly(row.userId(), row.orderNo(), recordId, itemNos);
            }
            restoreVoidedTicketsAfterAuditReject(row.orderNo(), recordId);
            payload.put("aftersaleStatus", "rejected");
            payload.put("rejectRemark", "智游宝退票审核驳回");
            payload.put("reviewedAt", now.toString());
            payload.put("reviewedBy", "zhiyoubao-callback");
            payload.put("updatedAt", now.toString());
            payload.put("callback", callbackFields);
            lifecycleMapper.updateAftersaleApplication(
                    recordId,
                    "rejected",
                    toJson(payload),
                    "zhiyoubao-callback",
                    now
            );
        }
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "ZHIYOUBAO_REFUND_AUDIT_REJECTED",
                row.orderStatus(),
                row.orderStatus(),
                "THIRDPARTY",
                "zhiyoubao",
                toJson(jsonPayload(
                        "recordId", recordId,
                        "eventName", "智游宝退票审核驳回",
                        "aftersaleStatus", "rejected",
                        "auditStatus", callbackFields.get("auditStatus"),
                        "status", firstNonBlank(callbackFields.get("status"), callbackFields.get("orderStatus"))
                ))
        );
        return new OrderOperationResponse(
                row.orderNo(),
                "ZHIYOUBAO_REFUND_AUDIT_REJECTED",
                row.orderStatus(),
                "智游宝退票审核驳回，未退款",
                jsonPayload("recordId", recordId, "aftersaleStatus", recordId == null ? null : "rejected"),
                now
        );
    }

    private boolean isOpenRefundApplication(String aftersaleStatus) {
        String normalized = firstNonBlank(aftersaleStatus).toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return List.of("pendingreview", "processing").contains(normalized);
    }

    private void restoreVoidedTicketsAfterAuditReject(String orderNo, String recordId) {
        List<OrderLifecycleMapper.TicketInstanceRow> instances = lifecycleMapper.findTicketInstancesByOrderNo(orderNo);
        if (instances == null || instances.isEmpty()) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        for (OrderLifecycleMapper.TicketInstanceRow instance : instances) {
            if (instance == null || !StringUtils.hasText(instance.ticketNo())) {
                continue;
            }
            if (!"voided".equalsIgnoreCase(firstNonBlank(instance.status()))) {
                continue;
            }
            int affected = lifecycleMapper.restoreTicketInstanceAfterRefundReject(
                    instance.ticketNo(),
                    "order-service",
                    now
            );
            if (affected <= 0) {
                continue;
            }
            lifecycleMapper.insertTicketInstanceOperationLog(
                    nextBusinessNo("TL"),
                    instance.ticketNo(),
                    orderNo,
                    "restore",
                    "success",
                    "system",
                    "order-service",
                    "",
                    "voided",
                    "unused",
                    "REFUND_REJECT",
                    "智游宝退票审核驳回恢复票码",
                    toJson(jsonPayload("orderNo", orderNo, "ticketNo", instance.ticketNo(), "recordId", recordId)),
                    toJson(jsonPayload("status", "unused", "refundStatus", "none")),
                    now
            );
        }
    }

    private OrderOperationResponse autoApproveAndRefundZhiyoubaoReturn(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> callbackFields,
            int returnNum,
            int totalNum,
            List<String> lineNos,
            Map<String, Object> callbackData
    ) {
        // REFUNDING 补同步；已整单退完才幂等返回。PART_REFUNDED 且仍有可退金额时允许继续退后续智游宝行。
        if (shouldSyncProcessingRefund(row)) {
            OrderLifecycleMapper.OrderRow synced = syncProcessingRefundStatus(row);
            if (synced != null) {
                row = synced;
            }
        }
        if (remainingRefundableAmountCent(row) <= 0
                || "REFUNDED".equalsIgnoreCase(firstNonBlank(row.orderStatus()))) {
            return new OrderOperationResponse(
                    row.orderNo(),
                    "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                    row.orderStatus(),
                    "智游宝退票回调已处理",
                    jsonPayload(
                            "refundSource", OrderRefundSource.ZHIYOUBAO.code(),
                            "refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName(),
                            "alreadyProcessed", true,
                            "callback", callbackData
                    ),
                    OffsetDateTime.now(DEFAULT_ZONE)
            );
        }
        if ("REFUNDING".equalsIgnoreCase(firstNonBlank(row.orderStatus()))
                && "PROCESSING".equalsIgnoreCase(firstNonBlank(row.refundStatus()))) {
            return new OrderOperationResponse(
                    row.orderNo(),
                    "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                    row.orderStatus(),
                    "智游宝退票回调已处理，退款处理中",
                    jsonPayload(
                            "refundSource", OrderRefundSource.ZHIYOUBAO.code(),
                            "refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName(),
                            "alreadyProcessed", true,
                            "callback", callbackData
                    ),
                    OffsetDateTime.now(DEFAULT_ZONE)
            );
        }

        OrderLifecycleMapper.AftersaleApplicationRow application =
                lifecycleMapper.findLatestRefundApplication(row.orderNo());
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
        List<String> resolvedLineNos = lineNos == null ? List.of() : lineNos.stream()
                .filter(StringUtils::hasText)
                .distinct()
                .filter(lineNo -> {
                    OrderLifecycleMapper.OrderItemRow item = findOrderItemByLineNo(items, lineNo);
                    // 智游宝回调只退智游宝门票行，绝不带上本地快速通。
                    return item != null && !isLocalFastPassItem(item);
                })
                .toList();
        long refundAmount = zhiyoubaoReturnRefundAmount(row, application, items, resolvedLineNos, returnNum, totalNum);
        if (refundAmount <= 0L) {
            return new OrderOperationResponse(
                    row.orderNo(),
                    "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                    row.orderStatus(),
                    "智游宝退票回调已处理",
                    jsonPayload(
                            "refundSource", OrderRefundSource.ZHIYOUBAO.code(),
                            "refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName(),
                            "alreadyProcessed", true,
                            "skipped", "NO_REFUNDABLE_TICKET_AMOUNT",
                            "callback", callbackData
                    ),
                    OffsetDateTime.now(DEFAULT_ZONE)
            );
        }
        String refundNo = zhiyoubaoCallbackRefundNo(row, callbackFields);
        Map<String, Object> thirdpartyPayload = new LinkedHashMap<>(callbackData);
        thirdpartyPayload.put("vendor", "ZHIYOUBAO");
        thirdpartyPayload.put("status", "SUCCESS");
        thirdpartyPayload.put("success", true);
        thirdpartyPayload.put("callbackType", ZhiyoubaoCallbackBusinessType.TICKET_RETURN.code());
        thirdpartyPayload.put("callbackTypeDisplay", ZhiyoubaoCallbackBusinessType.TICKET_RETURN.displayName());
        thirdpartyPayload.put("fields", callbackFields);

        OrderOperationResponse refundResponse = refundLockedOrder(
                row,
                new OrderRefundRequest(refundAmount, resolvedLineNos, "智游宝退票回调自动退款"),
                OrderRefundSource.ZHIYOUBAO.code(),
                "zhiyoubao-callback",
                refundNo,
                thirdpartyPayload
        );
        ZhiyoubaoAftersaleResult aftersaleResult = approveZhiyoubaoAftersale(
                row,
                application,
                items,
                refundAmount,
                returnNum,
                callbackFields,
                refundResponse
        );
        log.info("order.zhiyoubao.return.auto-refund.success orderNo={} aftersaleNo={} refundNo={} status={}",
                row.orderNo(), aftersaleResult.recordId(), refundNo, refundResponse.status());

        String message;
        if ("REFUNDED".equals(refundResponse.status())) {
            message = "智游宝退票回调已自动审核并退款";
        } else if ("PART_REFUNDED".equals(refundResponse.status())) {
            message = "智游宝退票回调已自动退门票，订单部分退款（本地快速通需另行退款）";
        } else {
            message = "智游宝退票回调已自动审核，退款处理中";
        }
        return new OrderOperationResponse(
                row.orderNo(),
                "ZHIYOUBAO_ORDER_STATUS_CALLBACK",
                refundResponse.status(),
                message,
                jsonPayload(
                        "aftersaleNo", aftersaleResult.recordId(),
                        "aftersaleStatus", aftersaleResult.aftersaleStatus(),
                        "refundSource", OrderRefundSource.ZHIYOUBAO.code(),
                        "refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName(),
                        "callback", callbackData,
                        "refund", refundResponse.data()
                ),
                OffsetDateTime.now(DEFAULT_ZONE)
        );
    }

    /**
     * 智游宝退票只按门票行退款。混合单含本地快速通时，不能用售后整单申请金额或订单应付全额去退。
     */
    private long zhiyoubaoReturnRefundAmount(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.AftersaleApplicationRow application,
            List<OrderLifecycleMapper.OrderItemRow> items,
            List<String> lineNos,
            int returnNum,
            int totalNum
    ) {
        long remaining = remainingRefundableAmountCent(row);
        if (remaining <= 0L) {
            return 0L;
        }
        if (lineNos != null && !lineNos.isEmpty()) {
            Map<String, Integer> lineQty = new LinkedHashMap<>();
            for (String lineNo : lineNos) {
                OrderLifecycleMapper.OrderItemRow item = findOrderItemByLineNo(items, lineNo);
                if (item == null || isLocalFastPassItem(item)) {
                    continue;
                }
                lineQty.put(lineNo, Math.max(item.quantity(), 1));
            }
            long lineAmount = calculateRefundAmountByItems(items, lineQty);
            return Math.min(Math.max(lineAmount, 0L), remaining);
        }
        boolean hasLocalFastPass = items != null && items.stream().anyMatch(this::isLocalFastPassItem);
        if (hasLocalFastPass) {
            Map<String, Integer> ticketQty = new LinkedHashMap<>();
            for (OrderLifecycleMapper.OrderItemRow item : items) {
                if (item == null || isLocalFastPassItem(item) || !StringUtils.hasText(item.lineNo())) {
                    continue;
                }
                ticketQty.put(item.lineNo(), Math.max(item.quantity(), 1));
            }
            long ticketAmount = calculateRefundAmountByItems(items, ticketQty);
            if (returnNum > 0 && totalNum > 0 && returnNum < totalNum && ticketAmount > 0) {
                long proportionalTicket = BigDecimal.valueOf(ticketAmount)
                        .multiply(BigDecimal.valueOf(returnNum))
                        .divide(BigDecimal.valueOf(totalNum), 0, RoundingMode.DOWN)
                        .longValue();
                return Math.min(Math.max(proportionalTicket, 1L), remaining);
            }
            return Math.min(Math.max(ticketAmount, 0L), remaining);
        }
        if (returnNum > 0 && totalNum > 0 && returnNum < totalNum) {
            long proportionalAmount = BigDecimal.valueOf(row.payableAmountCent())
                    .multiply(BigDecimal.valueOf(returnNum))
                    .divide(BigDecimal.valueOf(totalNum), 0, RoundingMode.DOWN)
                    .longValue();
            return Math.min(Math.max(proportionalAmount, 1L), remaining);
        }
        Long requestedAmount = application == null
                ? null
                : longValue(payloadMapOf(application.payload()).get("requestedAmount"));
        if (requestedAmount != null && requestedAmount > 0) {
            return Math.min(requestedAmount, remaining);
        }
        return remaining;
    }

    private String zhiyoubaoCallbackRefundNo(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> callbackFields
    ) {
        if (row == null || !StringUtils.hasText(row.orderNo())) {
            throw new IllegalArgumentException("order row required");
        }
        // 与普通退款一致使用 RF + 时间序业务号，避免 RFZ+订单号/UUID 过长不便展示。
        return nextBusinessNo("RF");
    }

    private ZhiyoubaoAftersaleResult approveZhiyoubaoAftersale(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.AftersaleApplicationRow application,
            List<OrderLifecycleMapper.OrderItemRow> items,
            long refundAmount,
            int returnNum,
            Map<String, String> callbackFields,
            OrderOperationResponse refundResponse
    ) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String recordId = application == null ? nextAftersaleRecordId() : application.recordId();
        Map<String, Object> payload = application == null
                ? new LinkedHashMap<>()
                : payloadMapOf(application.payload());
        Long requestedRaw = longValue(payload.get("requestedAmount"));
        long requestedAmount = requestedRaw == null ? refundAmount : Math.max(requestedRaw, 0L);
        boolean hasOpenLocalFastPass = hasOpenLocalFastPassFulfillment(row.orderNo(), items);
        boolean partialTicketOnly = hasOpenLocalFastPass
                && (List.of("PART_REFUNDED", "REFUNDING").contains(firstNonBlank(refundResponse.status()))
                || (requestedAmount > 0 && refundAmount < requestedAmount));
        // 混合单仅退门票时：售后仍挂着快速通，保持待审，等快速通退完再完结。
        String aftersaleStatus = partialTicketOnly ? "pendingReview" : "completed";
        payload.put("recordId", recordId);
        payload.put("aftersaleNo", recordId);
        payload.put("orderNo", row.orderNo());
        payload.put("businessType", businessType(row.sceneType()));
        payload.put("aftersaleType", "refund");
        payload.put("aftersaleStatus", aftersaleStatus);
        payload.putIfAbsent("requestedAmount", requestedAmount > 0 ? requestedAmount : refundAmount);
        payload.put("approvedAmount", refundAmount);
        payload.put("ticketRefundAmountCent", refundAmount);
        payload.put("approvedQuantity", Math.max(returnNum, 1));
        payload.putIfAbsent("reason", "智游宝退票回调");
        payload.put("remark", partialTicketOnly
                ? "智游宝退票回调已退门票，本地快速通待另行退款"
                : "智游宝退票回调自动审核通过并完结");
        payload.put("refundMethod", "zhiyoubao");
        payload.put("operator", "zhiyoubao-callback");
        payload.put("processor", "zhiyoubao-callback");
        payload.put("source", "zhiyoubao-order-status-callback");
        payload.put("refundSource", OrderRefundSource.ZHIYOUBAO.code());
        payload.put("refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName());
        payload.put("reviewedAt", now.toString());
        payload.put("reviewedBy", "zhiyoubao-callback");
        payload.put("updatedAt", now.toString());
        payload.put("callback", callbackFields);
        payload.put("orderRefundResult", refundResponse.data());
        String backendRefundNo = textValue(refundResponse.data().get("refundNo"));
        if (StringUtils.hasText(backendRefundNo)) {
            payload.put("backendRefundNo", backendRefundNo);
        }

        if (application == null) {
            lifecycleMapper.insertAftersaleApplication(
                    recordId,
                    row.orderNo(),
                    businessType(row.sceneType()),
                    "refund",
                    aftersaleStatus,
                    toJson(payload),
                    "zhiyoubao-callback",
                    now
            );
        } else {
            int affected = lifecycleMapper.updateAftersaleApplication(
                    recordId,
                    aftersaleStatus,
                    toJson(payload),
                    "zhiyoubao-callback",
                    now
            );
            if (affected <= 0) {
                throw new BizException("ORDER_AFTERSALE_AUTO_APPROVE_FAILED", "智游宝退票回调自动审核售后失败");
            }
        }
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                partialTicketOnly ? "REFUND_APPLICATION_TICKET_PARTIAL_APPROVED" : "REFUND_APPLICATION_AUTO_APPROVED",
                row.orderStatus(),
                refundResponse.status(),
                "THIRDPARTY",
                "zhiyoubao",
                toJson(jsonPayload(
                        "recordId", recordId,
                        "aftersaleStatus", aftersaleStatus,
                        "refundAmountCent", refundAmount,
                        "eventName", OrderRefundSource.ZHIYOUBAO.displayName(),
                        "refundSource", OrderRefundSource.ZHIYOUBAO.code(),
                        "refundSourceDisplay", OrderRefundSource.ZHIYOUBAO.displayName(),
                        "source", "zhiyoubao-order-status-callback",
                        "refundNo", backendRefundNo
                ))
        );
        return new ZhiyoubaoAftersaleResult(recordId, aftersaleStatus);
    }

    private boolean hasOpenLocalFastPassFulfillment(
            String orderNo,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        if (!StringUtils.hasText(orderNo) || items == null || items.stream().noneMatch(this::isLocalFastPassItem)) {
            return false;
        }
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                null
        );
        if (fulfillments == null || fulfillments.isEmpty()) {
            return items.stream().anyMatch(this::isLocalFastPassItem);
        }
        return fulfillments.stream().anyMatch(fulfillment ->
                isLocalFastPassFulfillment(fulfillment)
                        && !"REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus()))
                        && !isFailedTicketFulfillment(fulfillment));
    }

    private StatusTransition aggregateZhiyoubaoUsageTransition(
            String orderNo,
            Map<String, String> updatedStatuses,
            StatusTransition incoming
    ) {
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                "ZHIYOUBAO"
        );
        if (fulfillments == null || fulfillments.isEmpty()) {
            fulfillments = List.of();
        }
        int activeCount = 0;
        int usedCount = 0;
        boolean partlyUsed = false;
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            String status = updatedStatuses.getOrDefault(fulfillment.fulfillmentNo(), fulfillment.fulfillmentStatus());
            if (List.of("REFUNDED", "CANCELED").contains(status)) {
                continue;
            }
            activeCount++;
            if (List.of("FULFILLED", "USED").contains(status)) {
                usedCount++;
            } else if ("PART_USED".equals(status)) {
                partlyUsed = true;
            }
        }
        LocalTicketUsage localUsage = summarizeLocalTicketUsage(orderNo);
        int totalActive = activeCount + localUsage.activeCount();
        int totalUsed = usedCount + localUsage.usedCount();
        boolean anyPartial = partlyUsed || localUsage.partlyUsed();
        if (totalActive == 0) {
            return incoming;
        }
        if (totalUsed == totalActive) {
            return new StatusTransition("USED", "FULFILLED", "FULFILLED", null, null);
        }
        if (totalUsed > 0 || anyPartial) {
            return new StatusTransition("PART_USED", "PART_USED", "PART_USED", null, null);
        }
        return new StatusTransition("WAIT_USE", "WAIT_USE", "WAIT_USE", null, null);
    }

    /**
     * 套餐单含 LOCAL 快速通时，智游宝主动查询必须合并本地履约，否则会把已核销快速通订单打回 WAIT_USE。
     */
    private LocalTicketUsage summarizeLocalTicketUsage(String orderNo) {
        List<OrderLifecycleMapper.FulfillmentRow> localFulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                "LOCAL"
        );
        if (localFulfillments == null || localFulfillments.isEmpty()) {
            return LocalTicketUsage.EMPTY;
        }
        int activeCount = 0;
        int usedCount = 0;
        boolean partlyUsed = false;
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : localFulfillments) {
            if (fulfillment == null) {
                continue;
            }
            String status = fulfillment.fulfillmentStatus();
            if (List.of("REFUNDED", "CANCELED").contains(status)) {
                continue;
            }
            activeCount++;
            if (List.of("FULFILLED", "USED").contains(status)) {
                usedCount++;
            } else if ("PART_USED".equals(status)) {
                partlyUsed = true;
            }
        }
        return new LocalTicketUsage(activeCount, usedCount, partlyUsed);
    }

    private record LocalTicketUsage(int activeCount, int usedCount, boolean partlyUsed) {
        private static final LocalTicketUsage EMPTY = new LocalTicketUsage(0, 0, false);
    }

    private String zhiyoubaoActiveQueryStatus(
            Map<String, String> fields,
            int usedNum,
            int totalNum,
            int returnNum
    ) {
        if (totalNum > 0 && returnNum >= totalNum) {
            return "RETREAT_SUCCESS";
        }
        if (returnNum > 0) {
            return "RETREAT_PART";
        }
        String checkStatus = firstField(fields, "checkStatus", "status", "ticketStatus", "orderStatus");
        if (StringUtils.hasText(checkStatus)) {
            return checkStatus;
        }
        if (totalNum > 0 && usedNum >= totalNum) {
            return "success";
        }
        if (usedNum > 0) {
            return "checking";
        }
        return "un_check";
    }

    private boolean isZhiyoubaoActiveQuery(Map<String, String> callbackFields) {
        String source = callbackFields == null ? null : callbackFields.get("source");
        return "ACTIVE_QUERY".equalsIgnoreCase(normalizeBlank(source));
    }

    /**
     * 时间线展示用券码：优先本地单位票码，便于多二维码回调互相区分。
     */
    private String zhiyoubaoTimelineTicketCode(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            String ticketCode,
            Map<String, String> callbackFields
    ) {
        Map<String, Object> payload = payloadMapOf(fulfillment == null ? null : fulfillment.voucherPayload());
        Map<String, String> unitFields = toTextMap(payload.get("fields"));
        return firstNonBlank(
                firstField(unitFields, "localTicketCode"),
                fulfillment == null ? null : fulfillment.voucherCode(),
                callbackFields == null
                        ? null
                        : firstNonBlank(
                                callbackFields.get("localTicketCode"),
                                callbackFields.get("voucherCode"),
                                callbackFields.get("ticketCode")
                        ),
                ticketCode
        );
    }

    private boolean zhiyoubaoRefundedTerminal(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.FulfillmentRow fulfillment
    ) {
        return "REFUNDED".equals(row.orderStatus())
                || "REFUNDED".equals(row.refundStatus())
                || "REFUNDED".equals(fulfillment.fulfillmentStatus());
    }

    private boolean isOrderRefundMoneySettled(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return false;
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        return "REFUNDED".equals(orderStatus)
                || "REFUNDED".equals(refundStatus);
    }

    /**
     * 智游宝回调 totalNum 有时会把本地快速通算进去，导致 returnNum&lt;totalNum 被当成部分退。
     * 混合单下只把“智游宝履约是否退完”校正为满退计数，用于履约状态流转；资金仍只按门票行退。
     */
    private int[] effectiveZhiyoubaoReturnCounts(
            OrderLifecycleMapper.OrderRow row,
            int returnNum,
            int totalNum
    ) {
        if (row == null || returnNum <= 0 || totalNum <= 0 || returnNum >= totalNum) {
            return new int[]{returnNum, totalNum};
        }
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
        if (items == null || items.stream().noneMatch(this::isLocalFastPassItem)) {
            return new int[]{returnNum, totalNum};
        }
        List<OrderLifecycleMapper.FulfillmentRow> zybFulfillments = lifecycleMapper.findFulfillments(
                row.orderNo(),
                "TICKET",
                "ZHIYOUBAO"
        );
        int zybTotal = zybFulfillments == null ? 0 : (int) zybFulfillments.stream()
                .filter(fulfillment -> fulfillment != null && !isFailedTicketFulfillment(fulfillment))
                .count();
        int openZyb = zybFulfillments == null ? 0 : (int) zybFulfillments.stream()
                .filter(fulfillment -> fulfillment != null && !isFailedTicketFulfillment(fulfillment))
                .filter(fulfillment -> !"REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus())))
                .count();
        int alreadyRefundedZyb = Math.max(zybTotal - openZyb, 0);
        if (zybTotal > 0
                && (openZyb == 0 || returnNum >= openZyb || returnNum + alreadyRefundedZyb >= zybTotal)) {
            return new int[]{zybTotal, zybTotal};
        }
        return new int[]{returnNum, totalNum};
    }

    private long remainingRefundableAmountCent(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return 0L;
        }
        return Math.max(row.payableAmountCent() - Math.max(alreadyRefundedAmountCent(row), 0L), 0L);
    }

    private boolean zhiyoubaoUsageRegression(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            StatusTransition transition,
            int usedNum
    ) {
        if ("REFUNDED".equals(transition.orderStatus())) {
            return false;
        }
        int currentUsedNum = currentZhiyoubaoUsedNum(fulfillment);
        if (currentUsedNum > usedNum) {
            return true;
        }
        if ("FULFILLED".equals(fulfillment.fulfillmentStatus())
                && !"USED".equals(transition.orderStatus())) {
            return true;
        }
        return "PART_USED".equals(fulfillment.fulfillmentStatus())
                && "WAIT_USE".equals(transition.orderStatus());
    }

    private StatusTransition aggregateZhiyoubaoUsageTransition(
            String orderNo,
            String updatedFulfillmentNo,
            StatusTransition incoming
    ) {
        if (!List.of("WAIT_USE", "PART_USED", "USED").contains(incoming.orderStatus())) {
            return incoming;
        }
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                "ZHIYOUBAO"
        );
        if (fulfillments == null) {
            fulfillments = List.of();
        }
        int activeCount = 0;
        int usedCount = 0;
        boolean partlyUsed = false;
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            String status = Objects.equals(updatedFulfillmentNo, fulfillment.fulfillmentNo())
                    ? incoming.fulfillmentStatus()
                    : fulfillment.fulfillmentStatus();
            if (List.of("REFUNDED", "CANCELED").contains(status)) {
                continue;
            }
            activeCount++;
            if (List.of("FULFILLED", "USED").contains(status)) {
                usedCount++;
            } else if ("PART_USED".equals(status)) {
                partlyUsed = true;
            }
        }
        LocalTicketUsage localUsage = summarizeLocalTicketUsage(orderNo);
        int totalActive = activeCount + localUsage.activeCount();
        int totalUsed = usedCount + localUsage.usedCount();
        boolean anyPartial = partlyUsed || localUsage.partlyUsed();
        if (totalActive == 0) {
            return incoming;
        }
        if (totalUsed == totalActive) {
            return new StatusTransition("USED", incoming.fulfillmentStatus(), "FULFILLED", null, null);
        }
        if (totalUsed > 0 || anyPartial) {
            return new StatusTransition("PART_USED", incoming.fulfillmentStatus(), "PART_USED", null, null);
        }
        return new StatusTransition("WAIT_USE", incoming.fulfillmentStatus(), "WAIT_USE", null, null);
    }

    /**
     * 读取单条智游宝履约的本地已核销数量。
     * <p>
     * 聚合出票（一单一码多张二维码）时，智游宝会按二维码重复推送，payload.callback 里的 usedNum
     * 是整单进度。若经 {@link #voucherFields} 合并 callback，会把未核销单位票也读成整单 usedNum，
     * 聚合求和后虚高，后续同进度/更高进度回调会被误判为 USAGE_STATUS_REGRESSION。
     * 因此这里只读单位票本地字段（fields / 顶层 usedNum），并与主动查询写入的 groupUsedNum 兼容。
     */
    private int currentZhiyoubaoUsedNum(OrderLifecycleMapper.FulfillmentRow fulfillment) {
        if (fulfillment == null) {
            return 0;
        }
        Map<String, Object> payload = payloadMapOf(fulfillment.voucherPayload());
        Map<String, String> unitFields = toTextMap(payload.get("fields"));
        String unitUsed = firstField(unitFields, "usedNum", "useNum");
        if (StringUtils.hasText(unitUsed)) {
            return parseNonNegativeInt(unitUsed, 0);
        }
        Object topLevelUsed = payload.get("usedNum");
        if (topLevelUsed != null && StringUtils.hasText(String.valueOf(topLevelUsed))) {
            return parseNonNegativeInt(String.valueOf(topLevelUsed), 0);
        }
        // 旧数据可能只有核销计数，仍限制在 fields，避免读到 callback 整单进度。
        int legacyChecked = parseNonNegativeInt(
                firstField(unitFields, "alreadyCheckNum", "checkedNum", "checkNum"),
                0
        );
        if (legacyChecked > 0) {
            return legacyChecked;
        }
        if (List.of("FULFILLED", "USED").contains(fulfillment.fulfillmentStatus())) {
            return 1;
        }
        return 0;
    }

    /**
     * 聚合单本地已核销张数：优先对各单位票 usedNum 求和；若单位票字段缺失则回退 groupUsedNum。
     */
    private int currentAggregateZhiyoubaoUsedNum(List<OrderLifecycleMapper.FulfillmentRow> fulfillments) {
        if (fulfillments == null || fulfillments.isEmpty()) {
            return 0;
        }
        int unitSum = fulfillments.stream().mapToInt(this::currentZhiyoubaoUsedNum).sum();
        boolean anyUnitField = fulfillments.stream().anyMatch(fulfillment -> {
            Map<String, Object> payload = payloadMapOf(fulfillment.voucherPayload());
            Map<String, String> unitFields = toTextMap(payload.get("fields"));
            return StringUtils.hasText(firstField(unitFields, "usedNum", "useNum"))
                    || payload.get("usedNum") != null;
        });
        if (anyUnitField) {
            return unitSum;
        }
        return fulfillments.stream()
                .mapToInt(fulfillment -> {
                    Map<String, Object> payload = payloadMapOf(fulfillment.voucherPayload());
                    Map<String, String> unitFields = toTextMap(payload.get("fields"));
                    int groupUsed = parseNonNegativeInt(firstField(unitFields, "groupUsedNum"), -1);
                    if (groupUsed < 0 && payload.get("groupUsedNum") != null) {
                        groupUsed = parseNonNegativeInt(String.valueOf(payload.get("groupUsedNum")), -1);
                    }
                    return Math.max(groupUsed, 0);
                })
                .max()
                .orElse(0);
    }

    private PreparedOrder prepare(String userId, OrderUnifiedRequest request, boolean validateTicketGoodsCodeBeforeQuote) {
        String sceneType = normalizeSceneType(request.sceneType());
        String channel = normalizeDefault(request.channel(), "MINI_PROGRAM");
        String paymentChannel = normalizeDefault(request.paymentChannel(), "WECHAT");
        Map<String, String> context = request.context() == null ? Map.of() : new LinkedHashMap<>(request.context());
        List<OrderSubmitItem> items = new ArrayList<>();
        List<PreparedInventoryLock> locks = new ArrayList<>();
        switch (sceneType) {
            case "TICKET" -> prepareTicket(request, context, items, locks, validateTicketGoodsCodeBeforeQuote);
            case "MALL" -> prepareMall(request, channel, items, locks);
            case "HOTEL" -> prepareHotel(request, context, items, locks);
            default -> throw new BizException("ORDER_SCENE_NOT_SUPPORTED", "暂不支持的订单场景：" + sceneType);
        }
        if (validateTicketGoodsCodeBeforeQuote) {
            validateTicketZhiyoubaoGoodsCodes(sceneType, items);
        }
        long originalAmountCent = items.stream().mapToLong(OrderSubmitItem::amountCent).sum();
        long freightAmountCent = normalizeFreight(request, sceneType);
        Map<String, Object> quote = callPromotionQuote(
                userId,
                sceneType,
                request.memberLevel(),
                channel,
                items,
                freightAmountCent,
                request.selectedCouponNos(),
                context
        );
        OrderConfirmResponse confirmation = new OrderConfirmResponse(
                sceneType,
                channel,
                paymentChannel,
                items,
                numberOrDefault(quote, "originalAmountCent", originalAmountCent),
                numberOrDefault(quote, "freightAmountCent", freightAmountCent),
                number(quote, "discountAmountCent"),
                number(quote, "freightDiscountCent"),
                number(quote, "payableAmountCent"),
                text(quote, "quoteSnapshotNo"),
                quote,
                context,
                List.of(),
                OffsetDateTime.now()
        );
        return new PreparedOrder(sceneType, channel, paymentChannel, request, confirmation, locks);
    }

    private void prepareTicket(
            OrderUnifiedRequest request,
            Map<String, String> context,
            List<OrderSubmitItem> items,
            List<PreparedInventoryLock> locks,
            boolean creating
    ) {
        for (OrderSelectionItem selection : request.items()) {
            int quantity = positiveQuantity(selection.quantity());
            LocalDate visitDate = localDate(firstText(selection.attributes(), context, "visitDate", "useDate", "bizDate"),
                    "票务订单必须提供 visitDate");
            ensureVisitDateNotBeforeToday(visitDate);
            OrderCatalogMapper.CatalogItemRow row = catalogMapper.findTicketItem(
                    required(selection.itemId(), "itemId"),
                    selection.skuId(),
                    visitDate
            );
            if (row == null) {
                throw new BizException("ORDER_TICKET_NOT_AVAILABLE", "票项不可售或库存不存在");
            }
            ensureTicketDailySaleWindow(row, visitDate);
            ensureStock(row, quantity);
            Map<String, String> attributes = attributesOf(row.attributes());
            attributes.putAll(selection.attributes() == null ? Map.of() : selection.attributes());
            attributes.put("visitDate", visitDate.toString());
            if ("package".equalsIgnoreCase(attributes.get("productType")) && packageOrderFulfillmentService != null) {
                packageOrderFulfillmentService.validatePurchase(request, visitDate, attributes, quantity, creating);
            }
            OrderSubmitItem item = new OrderSubmitItem(
                    required(selection.lineNo(), "lineNo"),
                    row.itemId(),
                    "TICKET",
                    row.itemName(),
                    row.categoryId(),
                    row.brandId(),
                    row.unitPriceCent(),
                    quantity,
                    attributes
            );
            items.add(item);
            locks.add(new PreparedInventoryLock(item.lineNo(), row.itemId(), row.skuId(), row.inventoryKey(), visitDate, quantity));
        }
        validateTicketExclusivePurchaseGroups(items);
    }

    /**
     * 套餐 / 常规两日票 / 夜游票三类不可同单提交（智游宝合单出票会丢多人码）。
     */
    private void validateTicketExclusivePurchaseGroups(List<OrderSubmitItem> items) {
        if (items == null || items.size() < 2) {
            return;
        }
        LinkedHashSet<String> groups = new LinkedHashSet<>();
        LinkedHashSet<String> groupLabels = new LinkedHashSet<>();
        for (OrderSubmitItem item : items) {
            String group = ticketExclusivePurchaseGroup(item == null ? null : item.attributes());
            if (!StringUtils.hasText(group)) {
                continue;
            }
            groups.add(group);
            groupLabels.add(ticketExclusivePurchaseGroupLabel(group));
        }
        if (groups.size() <= 1) {
            return;
        }
        throw new BizException(
                "ORDER_TICKET_MIXED_PURCHASE_TYPES",
                "套餐、常规两日票、夜游票不可同时下单，请分开提交（当前包含：" + String.join("、", groupLabels) + "）"
        );
    }

    private String ticketExclusivePurchaseGroup(Map<String, String> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return "";
        }
        String productType = firstNonBlank(attributes.get("productType"), "").trim().toLowerCase(Locale.ROOT);
        return switch (productType) {
            case "combo" -> "combo";
            case "doubleday" -> "doubleDay";
            case "night" -> "night";
            default -> "";
        };
    }

    private String ticketExclusivePurchaseGroupLabel(String group) {
        return switch (firstNonBlank(group)) {
            case "combo" -> "套餐";
            case "doubleDay" -> "常规两日票";
            case "night" -> "夜游票";
            default -> group;
        };
    }

    private void prepareMall(
            OrderUnifiedRequest request,
            String channel,
            List<OrderSubmitItem> items,
            List<PreparedInventoryLock> locks
    ) {
        for (OrderSelectionItem selection : request.items()) {
            int quantity = positiveQuantity(selection.quantity());
            OrderCatalogMapper.CatalogItemRow row = catalogMapper.findMallItem(
                    required(selection.itemId(), "itemId"),
                    selection.skuId(),
                    channel
            );
            if (row == null) {
                throw new BizException("ORDER_MALL_SKU_NOT_AVAILABLE", "商城 SKU 不可售或库存不存在");
            }
            ensureStock(row, quantity);
            Map<String, String> attributes = attributesOf(row.attributes());
            attributes.putAll(selection.attributes() == null ? Map.of() : selection.attributes());
            OrderSubmitItem item = new OrderSubmitItem(
                    required(selection.lineNo(), "lineNo"),
                    row.itemId(),
                    "SKU",
                    row.itemName(),
                    row.categoryId(),
                    row.brandId(),
                    row.unitPriceCent(),
                    quantity,
                    attributes
            );
            items.add(item);
            locks.add(new PreparedInventoryLock(item.lineNo(), row.itemId(), row.skuId(), row.inventoryKey(), null, quantity));
        }
    }

    private void prepareHotel(
            OrderUnifiedRequest request,
            Map<String, String> context,
            List<OrderSubmitItem> items,
            List<PreparedInventoryLock> locks
    ) {
        for (OrderSelectionItem selection : request.items()) {
            int rooms = positiveQuantity(selection.quantity());
            Map<String, String> selected = selection.attributes() == null ? Map.of() : selection.attributes();
            String roomTypeId = required(firstText(selected, context, "roomTypeId"), "roomTypeId");
            String ratePlanId = required(StringUtils.hasText(selection.skuId())
                    ? selection.skuId()
                    : firstText(selected, context, "ratePlanId"), "ratePlanId");
            LocalDate checkInDate = localDate(firstText(selected, context, "checkInDate"), "酒店订单必须提供 checkInDate");
            LocalDate checkOutDate = localDate(firstText(selected, context, "checkOutDate"), "酒店订单必须提供 checkOutDate");
            long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
            if (nights <= 0) {
                throw new BizException("ORDER_HOTEL_DATE_INVALID", "酒店离店日期必须晚于入住日期");
            }
            List<OrderCatalogMapper.CatalogItemRow> rows = catalogMapper.findHotelNightItems(
                    required(selection.itemId(), "hotelId"),
                    roomTypeId,
                    ratePlanId,
                    checkInDate,
                    checkOutDate
            );
            if (rows.size() != nights) {
                throw new BizException("ORDER_HOTEL_INVENTORY_NOT_AVAILABLE", "酒店连续房态不可售或库存不足");
            }
            long nightlyTotal = 0;
            for (OrderCatalogMapper.CatalogItemRow row : rows) {
                ensureStock(row, rooms);
                nightlyTotal += row.unitPriceCent();
                locks.add(new PreparedInventoryLock(
                        required(selection.lineNo(), "lineNo"),
                        row.itemId(),
                        row.skuId(),
                        row.inventoryKey(),
                        localDate(attributesOf(row.attributes()).get("inventoryDate"), "酒店房态日期无效"),
                        rooms
                ));
            }
            OrderCatalogMapper.CatalogItemRow first = rows.get(0);
            Map<String, String> attributes = attributesOf(first.attributes());
            attributes.putAll(selected);
            attributes.put("checkInDate", checkInDate.toString());
            attributes.put("checkOutDate", checkOutDate.toString());
            attributes.put("nights", String.valueOf(nights));
            attributes.put("rooms", String.valueOf(rooms));
            OrderSubmitItem item = new OrderSubmitItem(
                    required(selection.lineNo(), "lineNo"),
                    first.itemId(),
                    "HOTEL_ROOM",
                    hotelStayItemName(attributes, first.itemName().replace(" " + checkInDate, "")),
                    first.categoryId(),
                    first.brandId(),
                    nightlyTotal,
                    rooms,
                    attributes
            );
            items.add(item);
        }
    }

    /**
     * 酒店商品名按酒店、房型、价格方案去重拼接。房型标题和价格方案标题相同时只保留一遍。
     */
    static String hotelStayItemName(Map<String, String> attributes, String fallback) {
        String name = "";
        String[] parts = attributes == null
                ? new String[0]
                : new String[] {attributes.get("hotelName"), attributes.get("roomTitle"), attributes.get("ratePlanTitle")};
        for (String part : parts) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            String trimmed = part.trim();
            if (!StringUtils.hasText(name)) {
                name = trimmed;
                continue;
            }
            if (name.contains(trimmed) || trimmed.contains(name)) {
                if (trimmed.length() > name.length()) {
                    name = trimmed;
                }
                continue;
            }
            name = name + " " + trimmed;
        }
        return StringUtils.hasText(name) ? name : fallback;
    }

    private long normalizeFreight(OrderUnifiedRequest request, String sceneType) {
        if ("MALL".equals(sceneType)) {
            return Math.max(0, request.freightAmountCent());
        }
        return Math.max(0, request.freightAmountCent());
    }

    private Map<String, Object> callPromotionQuote(
            String userId,
            String sceneType,
            String memberLevel,
            String channel,
            List<OrderSubmitItem> items,
            long freightAmountCent,
            List<String> selectedCouponNos,
            Map<String, String> context
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sceneType", sceneType);
        payload.put("userId", userId);
        payload.put("memberLevel", memberLevel);
        payload.put("channel", channel);
        payload.put("items", items.stream().map(this::promotionItem).toList());
        payload.put("freightAmountCent", freightAmountCent);
        payload.put("selectedCouponNos", selectedCouponNos == null ? List.of() : selectedCouponNos);
        payload.put("context", context == null ? Map.of() : context);
        return requireOk(promotionClient.quote(payload), "PROMOTION_QUOTE_FAILED");
    }

    private Map<String, Object> callPromotionLock(String userId, String quoteSnapshotNo, String orderNo) {
        return requireOk(promotionClient.lock(Map.of(
                "userId", userId,
                "quoteSnapshotNo", quoteSnapshotNo,
                "orderNo", orderNo
        )), "PROMOTION_LOCK_FAILED");
    }

    private void confirmPromotion(
            OrderLifecycleMapper.OrderRow row,
            OrderPaymentPaidMessage message,
            boolean tolerateFailure
    ) {
        confirmPromotion(row.userId(), row.promotionSnapshotNo(), row.orderNo(), message.payNo(), tolerateFailure);
    }

    private void confirmPromotion(
            String userId,
            String promotionSnapshotNo,
            String orderNo,
            String payNo,
            boolean tolerateFailure
    ) {
        if (!StringUtils.hasText(promotionSnapshotNo)) {
            return;
        }
        try {
            requireOk(promotionClient.confirm(Map.of(
                    "userId", userId,
                    "promotionSnapshotNo", promotionSnapshotNo,
                    "orderNo", orderNo,
                    "payNo", payNo
            )), "PROMOTION_CONFIRM_FAILED");
        } catch (RuntimeException exception) {
            if (isPromotionAlreadyConsumed(exception)) {
                log.warn(
                        "order.promotion.confirm.alreadyConsumed orderNo={} snapshotNo={} payNo={} error={}",
                        orderNo,
                        promotionSnapshotNo,
                        payNo,
                        exception.getMessage()
                );
                return;
            }
            if (!tolerateFailure) {
                throw exception;
            }
            log.error(
                    "order.promotion.confirm.latePaid.failed orderNo={} snapshotNo={} payNo={} error={}",
                    orderNo,
                    promotionSnapshotNo,
                    payNo,
                    exception.getMessage(),
                    exception
            );
        }
    }

    private boolean isPromotionAlreadyConsumed(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            String message = current.getMessage();
            if (message != null
                    && (message.contains("PROMOTION_SNAPSHOT_NOT_LOCKED")
                    || message.contains("促销快照不存在或未锁定"))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private void releasePromotionQuietly(String userId, String promotionSnapshotNo, String orderNo, String reason) {
        if (!StringUtils.hasText(promotionSnapshotNo)) {
            return;
        }
        try {
            promotionClient.release(Map.of(
                    "userId", userId,
                    "promotionSnapshotNo", promotionSnapshotNo,
                    "orderNo", orderNo,
                    "reason", reason
            ));
        } catch (RuntimeException exception) {
            log.error("order.promotion.release.failed orderNo={} snapshotNo={} error={}",
                    orderNo, promotionSnapshotNo, exception.getMessage(), exception);
        }
    }

    private void refundReturnPromotionQuietly(String userId, String orderNo, String refundNo, long refundAmountCent, String reason) {
        refundReturnPromotionQuietly(userId, orderNo, refundNo, refundAmountCent, reason, true);
    }

    private void refundReturnPromotionQuietly(
            String userId,
            String orderNo,
            String refundNo,
            long refundAmountCent,
            String reason,
            boolean voidPackageGrants
    ) {
        if (!StringUtils.hasText(userId) || !StringUtils.hasText(orderNo)) {
            return;
        }
        try {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("userId", userId);
            request.put("orderNo", orderNo);
            request.put("refundAmountCent", refundAmountCent);
            request.put("reason", reason);
            request.put(
                    "idempotencyKey",
                    StringUtils.hasText(refundNo)
                            ? "order-refund-return-" + refundNo
                            : "order-refund-return-" + orderNo + "-" + normalizeDefault(reason, "UNKNOWN")
            );
            if (StringUtils.hasText(refundNo)) {
                request.put("refundNo", refundNo);
            }
            promotionClient.refundReturnCoupons(request);
        } catch (RuntimeException exception) {
            log.error("order.promotion.refund-return.failed orderNo={} refundNo={} error={}",
                    orderNo, refundNo, exception.getMessage(), exception);
        }
        if (voidPackageGrants) {
            voidPackageGrantCouponsQuietly(userId, orderNo, refundNo, reason);
        }
    }

    private void voidPackageGrantCouponsQuietly(String userId, String orderNo, String refundNo, String reason) {
        try {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("userId", userId);
            request.put("orderNo", orderNo);
            request.put("reason", firstNonBlank(reason, "ORDER_REFUNDED"));
            if (StringUtils.hasText(refundNo)) {
                request.put("refundNo", refundNo);
            }
            ApiResponse<Map<String, Object>> response = promotionClient.voidPackageGrantCoupons(request);
            log.info("order.promotion.package-grant.voided orderNo={} refundNo={} response={}",
                    orderNo, refundNo, response == null ? null : response.data());
            markPackageFulfillmentsRefunded(orderNo);
        } catch (RuntimeException exception) {
            log.error("order.promotion.package-grant.void-failed orderNo={} refundNo={} error={}",
                    orderNo, refundNo, exception.getMessage(), exception);
        }
    }

    private void markPackageFulfillmentsRefunded(String orderNo) {
        List<OrderLifecycleMapper.PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return;
        }
        for (OrderLifecycleMapper.PackageFulfillmentRow row : rows) {
            if (row == null || !StringUtils.hasText(row.itemNo())) {
                continue;
            }
            String status = firstNonBlank(row.status(), "");
            if ("REFUNDED".equalsIgnoreCase(status) || "USED".equalsIgnoreCase(status)) {
                continue;
            }
            lifecycleMapper.markPackageFulfillmentUsed(orderNo, row.itemNo(), row.usedQuantity(), "REFUNDED");
        }
    }

    private void insertOrder(
            String orderNo,
            String userId,
            String platform,
            String appId,
            String externalUserId,
            PreparedOrder prepared,
            String promotionSnapshotNo
    ) {
        OrderConfirmResponse confirmation = prepared.confirmation();
        lifecycleMapper.insertOrder(
                orderNo,
                userId,
                platform,
                appId,
                externalUserId,
                prepared.sceneType(),
                "PENDING_PAYMENT",
                prepared.paymentChannel(),
                prepared.channel(),
                prepared.request().memberLevel(),
                confirmation.originalAmountCent(),
                confirmation.freightAmountCent(),
                confirmation.discountAmountCent(),
                confirmation.freightDiscountCent(),
                confirmation.payableAmountCent(),
                confirmation.quoteSnapshotNo(),
                promotionSnapshotNo,
                toJson(prepared.request().selectedCouponNos() == null ? List.of() : prepared.request().selectedCouponNos()),
                toJson(confirmation.context() == null ? Map.of() : confirmation.context()),
                prepared.request().contactName(),
                prepared.request().contactPhone(),
                prepared.request().remark()
        );
        for (OrderSubmitItem item : confirmation.items()) {
            lifecycleMapper.insertOrderItem(
                    orderNo,
                    item.lineNo(),
                    item.itemId(),
                    item.itemType(),
                    item.itemName(),
                    item.categoryId(),
                    item.brandId(),
                    item.unitPriceCent(),
                    item.quantity(),
                    item.amountCent(),
                    toJson(item.attributes() == null ? Map.of() : item.attributes())
            );
        }
        for (PreparedInventoryLock lock : prepared.locks()) {
            lifecycleMapper.insertInventoryLock(
                    nextBusinessNo("LK"),
                    orderNo,
                    lock.lineNo(),
                    prepared.sceneType(),
                    lock.itemId(),
                    lock.skuId(),
                    lock.inventoryKey(),
                    lock.inventoryDate(),
                    lock.quantity()
            );
        }
    }

    private void scheduleFulfillAfterPaid(String orderNo, String sceneType) {
        Runnable fulfill = () -> {
            if (self != null) {
                self.fulfillPaidOrder(orderNo, sceneType);
            } else {
                fulfillAfterPaid(orderNo, sceneType);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    fulfill.run();
                }
            });
            return;
        }
        fulfill.run();
    }

    private void fulfillAfterPaid(String orderNo, String sceneType) {
        try {
            switch (sceneType) {
                case "TICKET" -> {
                    if (packageOrderFulfillmentService != null && packageOrderFulfillmentService.isPackageTicketOrder(orderNo)) {
                        packageOrderFulfillmentService.fulfillAfterPaid(
                                orderNo,
                                this::fulfillTicket,
                                this::refundAfterPackageFulfillmentFailure
                        );
                    } else {
                        fulfillTicket(orderNo);
                    }
                }
                case "HOTEL" -> fulfillHotel(orderNo);
                case "MALL" -> fulfillMall(orderNo);
                default -> lifecycleMapper.updateStatus(orderNo, List.of("PAID"), "FULFILLED", "SUCCESS", null, null);
            }
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "订单履约失败");
            lifecycleMapper.updateStatus(orderNo, List.of("PAID", "FULFILLING"), "FULFILLING", "FAILED", null, null);
            lifecycleMapper.insertStatusEvent(
                    orderNo,
                    "FULFILLMENT_FAILED",
                    "PAID",
                    "FULFILLING",
                    "SYSTEM",
                    "order-service",
                    toJson(jsonPayload("error", errorMessage))
            );
            log.error("order.fulfillment.failed orderNo={} sceneType={} error={}",
                    orderNo, sceneType, errorMessage, exception);
        }
    }

    /**
     * 记录申达 POS 线下销售成交单：促销确认、K 币扣减和收款已在 POS 链路完成，
     * 这里只做台账落库，直接落成已支付已履约的线下单，不再触发库存锁、促销和支付网关。
     */
    @Transactional
    public void recordOfflinePosSale(PosSaleConfirmedMessage message) {
        String orderNo = message.orderNo() == null ? "" : message.orderNo().trim();
        if (orderNo.isEmpty() || orderNo.length() > 64) {
            throw new BizException("POS_ORDER_NO_INVALID", "POS 订单号为空或超过 64 位");
        }
        if (!"MALL".equals(message.sceneType()) && !"DINING".equals(message.sceneType())) {
            throw new BizException("POS_SCENE_TYPE_INVALID", "POS 订单场景仅支持 MALL/DINING");
        }
        markPackageMemberCouponsUsed(message.selectedCouponNos());
        if (lifecycleMapper.findOrderByOrderNo(orderNo) != null) {
            log.info("order.pos.sale.sync.skip orderNo={} reason=exists", orderNo);
            return;
        }
        List<PosSaleConfirmedMessage.Item> items = message.items() == null ? List.of() : message.items();
        if (items.isEmpty()) {
            throw new BizException("POS_ORDER_ITEMS_EMPTY", "POS 订单明细为空");
        }
        OffsetDateTime paidAt = OffsetDateTime.now();
        if (StringUtils.hasText(message.paidAt())) {
            try {
                paidAt = OffsetDateTime.parse(message.paidAt());
            } catch (DateTimeParseException exception) {
                log.warn("order.pos.sale.sync.paid-at-invalid orderNo={} paidAt={}", orderNo, message.paidAt());
            }
        }
        String payNo = posBypassPayNo(orderNo);
        String paymentChannel = posPaymentChannel(message.checkOutPaymentId());
        Map<String, Object> context = jsonPayload(
                "storeId", message.storeId(),
                "storeType", message.storeType(),
                "source", "POS_LEGACY_MOBILEAPI",
                "checkOutPaymentId", message.checkOutPaymentId(),
                "kcoinAmountCent", message.kcoinAmountCent(),
                "actCoinAmountCent", message.actCoinAmountCent(),
                "cashAmountCent", message.cashAmountCent(),
                "memberNo", message.memberNo(),
                "traceId", message.traceId()
        );
        lifecycleMapper.insertOrder(
                orderNo,
                message.externalUserId(),
                null,
                null,
                message.externalUserId(),
                message.sceneType(),
                "PENDING_PAYMENT",
                paymentChannel,
                "OFFLINE",
                message.memberLevel(),
                Math.max(0L, message.originalAmountCent()),
                0L,
                Math.max(0L, message.discountAmountCent()),
                0L,
                Math.max(0L, message.payableAmountCent()),
                message.quoteSnapshotNo(),
                message.promotionSnapshotNo(),
                toJson(message.selectedCouponNos() == null ? List.of() : message.selectedCouponNos()),
                toJson(context),
                null,
                null,
                "申达 POS 线下收银同步"
        );
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "CREATE",
                null,
                "PENDING_PAYMENT",
                "SYSTEM",
                "pos-order-sync",
                toJson(jsonPayload("source", "POS_LEGACY_MOBILEAPI", "storeId", message.storeId()))
        );
        for (PosSaleConfirmedMessage.Item item : items) {
            // park_order_item 要求单价/金额/数量 >0。礼品券全额兑换后 POS 试算 itemAmount=0，
            // 用单价×数量回落商品行展示金额，订单应付仍以 message.payableAmountCent 为准。
            long unitPriceCent = item.unitPriceCent();
            int quantity = item.quantity();
            long amountCent = item.amountCent();
            if (amountCent <= 0L && unitPriceCent > 0L && quantity > 0) {
                amountCent = unitPriceCent * (long) quantity;
                log.info("order.pos.sale.sync.item-amount-fallback orderNo={} lineNo={} amountCent={}",
                        orderNo, item.lineNo(), amountCent);
            }
            if (unitPriceCent <= 0L || amountCent <= 0L || quantity <= 0) {
                log.warn("order.pos.sale.sync.item-skipped orderNo={} lineNo={} reason=non-positive-amount",
                        orderNo, item.lineNo());
                continue;
            }
            lifecycleMapper.insertOrderItem(
                    orderNo,
                    firstNonBlank(item.lineNo(), item.shendaRowNo()),
                    item.itemId(),
                    item.itemType(),
                    resolvePosItemName(item.itemId(), item.itemName()),
                    null,
                    null,
                    unitPriceCent,
                    quantity,
                    amountCent,
                    toJson(jsonPayload(
                            "storeType", message.storeType() == null ? "" : message.storeType(),
                            "shendaRowNo", item.shendaRowNo() == null ? "" : item.shendaRowNo()
                    ))
            );
        }
        int paid = lifecycleMapper.updatePaid(orderNo, payNo, paymentChannel, paidAt);
        if (paid != 1) {
            throw new BizException("POS_ORDER_PAID_FAILED", "POS 订单标记支付失败");
        }
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "PAID",
                "PENDING_PAYMENT",
                "PAID",
                "SYSTEM",
                "pos-order-sync",
                toJson(jsonPayload("payNo", payNo, "paymentChannel", paymentChannel))
        );
        lifecycleMapper.updateStatus(orderNo, List.of("PAID"), "FULFILLED", "FULFILLED", null, null);
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "FULFILLED",
                "PAID",
                "FULFILLED",
                "SYSTEM",
                "pos-order-sync",
                toJson(jsonPayload("fulfillmentType", "OFFLINE_POS"))
        );
        lifecycleMapper.insertFulfillment(
                nextBusinessNo("FF"),
                orderNo,
                null,
                message.sceneType(),
                "OFFLINE_POS",
                "SUCCESS",
                "SHENDA_POS",
                orderNo,
                null,
                toJson(jsonPayload(
                        "storeId", message.storeId(),
                        "storeType", message.storeType(),
                        "checkOutPaymentId", message.checkOutPaymentId()
                )),
                null
        );
    }

    /**
     * POS 核销套餐发放券后，回写对应 park_package_fulfillment，避免小程序仍显示待使用/未核销。
     */
    private void markPackageMemberCouponsUsed(List<String> selectedCouponNos) {
        if (selectedCouponNos == null || selectedCouponNos.isEmpty()) {
            return;
        }
        List<String> couponNos = selectedCouponNos.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
        if (couponNos.isEmpty()) {
            return;
        }
        List<OrderLifecycleMapper.PackageFulfillmentRow> rows =
                lifecycleMapper.findPackageFulfillmentsByCouponNos(couponNos);
        if (rows == null || rows.isEmpty()) {
            return;
        }
        for (OrderLifecycleMapper.PackageFulfillmentRow row : rows) {
            if (row == null || !"MEMBER_COUPON".equalsIgnoreCase(firstNonBlank(row.fulfillmentType(), ""))) {
                continue;
            }
            if ("REFUNDED".equalsIgnoreCase(row.status()) || "REFUNDING".equalsIgnoreCase(row.status())) {
                continue;
            }
            int usedQuantity = Math.max(row.quantity(), 1);
            if ("USED".equalsIgnoreCase(row.status()) && row.usedQuantity() >= usedQuantity) {
                continue;
            }
            lifecycleMapper.markPackageFulfillmentUsed(row.parentOrderNo(), row.itemNo(), usedQuantity, "USED");
            log.info("order.pos.sale.package-coupon.used parentOrderNo={} itemNo={} couponNo={}",
                    row.parentOrderNo(), row.itemNo(), row.couponNo());
        }
    }

    /**
     * 记录申达 POS 线下退货：退款已在线下原路完成，这里只补 park_order_refund 退款台账
     * 并推进订单退款状态；payNo 为 BYPASS 前缀，支付网关退款链路天然跳过。
     */
    @Transactional
    public void recordOfflinePosReturn(PosReturnConfirmedMessage message) {
        String orderNo = message.orderNo() == null ? "" : message.orderNo().trim();
        if (orderNo.isEmpty()) {
            throw new BizException("POS_ORDER_NO_INVALID", "POS 退货订单号为空");
        }
        if (!StringUtils.hasText(message.returnId())) {
            throw new BizException("POS_RETURN_ID_INVALID", "POS 退货流水号为空");
        }
        OrderLifecycleMapper.OrderRow order = lifecycleMapper.findOrderByOrderNo(orderNo);
        if (order == null) {
            // 销售事件可能尚未消费完成，拒绝后由 DLQ 人工重放，不在这里静默成功。
            throw new BizException("POS_ORDER_NOT_FOUND", "POS 原单尚未同步，退货无法落账");
        }
        String refundNo = "POSRET" + message.returnId().trim();
        if (refundNo.length() > 64) {
            refundNo = refundNo.substring(0, 64);
        }
        if (lifecycleMapper.findRefundByNo(refundNo) != null) {
            log.info("order.pos.return.sync.skip orderNo={} refundNo={} reason=exists", orderNo, refundNo);
            return;
        }
        boolean fullReturn = "Y".equalsIgnoreCase(message.isFull());
        List<PosReturnConfirmedMessage.RefundItem> refundList =
                message.refundList() == null ? List.of() : message.refundList();
        List<String> lineNos = refundList.stream()
                .map(PosReturnConfirmedMessage.RefundItem::shendaRowNo)
                .filter(Objects::nonNull)
                .toList();
        Map<String, Object> payload = jsonPayload(
                "vendor", "SHENDA_POS",
                "returnId", message.returnId(),
                "sourceReturnBillNo", message.sourceReturnBillNo(),
                "isFull", fullReturn ? "Y" : "N",
                "refundMethod", "OFFLINE_ORIGINAL",
                "returnedKcoinCent", message.returnedKcoinCent(),
                "returnedActCoinCent", message.returnedActCoinCent(),
                "refundList", refundList,
                "traceId", message.traceId()
        );
        lifecycleMapper.insertRefund(
                refundNo,
                orderNo,
                order.payNo(),
                order.sceneType(),
                Math.max(0L, message.refundAmountCent()),
                "PROCESSING",
                fullReturn ? "POS 线下整单退货" : "POS 线下退货",
                toJson(lineNos),
                toJson(payload)
        );
        lifecycleMapper.updateRefund(refundNo, "SUCCESS", null, toJson(payload), null);
        String toStatus = fullReturn ? "REFUNDED" : "PART_REFUNDED";
        int updated = lifecycleMapper.updateStatus(
                orderNo,
                List.of("PAID", "FULFILLED", "COMPLETED", "USED", "WAIT_USE", "PART_REFUNDED"),
                toStatus,
                null,
                toStatus,
                null
        );
        if (updated != 1) {
            throw new BizException("POS_ORDER_REFUND_STATUS_FAILED", "POS 订单当前状态不允许退货落账");
        }
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "REFUND_SUCCEEDED",
                order.orderStatus(),
                toStatus,
                "SYSTEM",
                "pos-order-sync",
                toJson(jsonPayload(
                        "refundNo", refundNo,
                        "returnId", message.returnId(),
                        "refundAmountCent", Math.max(0L, message.refundAmountCent()),
                        "refundMethod", "OFFLINE_ORIGINAL"
                ))
        );
        markPackageMemberCouponsReturned(message.returnedCouponNos());
    }

    /**
     * POS 退货返券回卡包后，对称回写 park_package_fulfillment：套餐券子项从已使用回到未使用，
     * 否则小程序套餐详情仍显示已使用，与卡包可用券自相矛盾。
     */
    private void markPackageMemberCouponsReturned(List<String> returnedCouponNos) {
        if (returnedCouponNos == null || returnedCouponNos.isEmpty()) {
            return;
        }
        List<String> couponNos = returnedCouponNos.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
        if (couponNos.isEmpty()) {
            return;
        }
        List<OrderLifecycleMapper.PackageFulfillmentRow> rows =
                lifecycleMapper.findPackageFulfillmentsByCouponNos(couponNos);
        if (rows == null || rows.isEmpty()) {
            return;
        }
        for (OrderLifecycleMapper.PackageFulfillmentRow row : rows) {
            if (row == null || !"MEMBER_COUPON".equalsIgnoreCase(firstNonBlank(row.fulfillmentType(), ""))) {
                continue;
            }
            if ("REFUNDED".equalsIgnoreCase(row.status()) || "REFUNDING".equalsIgnoreCase(row.status())) {
                continue;
            }
            int newUsed = Math.max(0, row.usedQuantity() - 1);
            String newStatus = newUsed == 0 ? "UNUSED" : "PARTIAL";
            if (newUsed == row.usedQuantity()
                    && newStatus.equalsIgnoreCase(firstNonBlank(row.status(), ""))) {
                continue;
            }
            lifecycleMapper.markPackageFulfillmentUsed(row.parentOrderNo(), row.itemNo(), newUsed, newStatus);
            log.info("order.pos.return.package-coupon.returned parentOrderNo={} itemNo={} couponNo={} used={} status={}",
                    row.parentOrderNo(), row.itemNo(), row.couponNo(), newUsed, newStatus);
        }
    }

    /**
     * POS 协议 productInfo 不带商品名，同步时若名称缺失或等于商品编码，回填商城/深大主数据名称；
     * 主数据仍缺失时按商品编码实时查询深大并补录，避免明细展示成编码本身。
     */
    private String resolvePosItemName(String itemId, String itemName) {
        String normalizedId = itemId == null ? "" : itemId.trim();
        String normalizedName = itemName == null ? "" : itemName.trim();
        if (StringUtils.hasText(normalizedName) && !normalizedName.equals(normalizedId)) {
            return normalizedName;
        }
        if (!StringUtils.hasText(normalizedId)) {
            return firstNonBlank(normalizedName, normalizedId);
        }
        String catalogName = catalogMapper.findPosCatalogItemName(normalizedId);
        if (StringUtils.hasText(catalogName) && !catalogName.equals(normalizedId)) {
            return catalogName;
        }
        String hydratedName = hydratePosItemNameFromShenda(normalizedId);
        return firstNonBlank(hydratedName, catalogName, normalizedName, normalizedId);
    }

    private String hydratePosItemNameFromShenda(String goodsCode) {
        try {
            ShendaMobileApiResponse response = thirdPartyService.callShendaMethod(new ShendaMethodCallRequest(
                    "getJxcGoodsInfoByGoodsCode",
                    Map.of("v_sGoodsCode", goodsCode)
            ));
            Map<String, Object> row = firstShendaGoodsRow(response);
            if (row == null) {
                return null;
            }
            String goodsName = firstNonBlank(
                    textValue(row.get("GOODSNAME")),
                    textValue(row.get("goodsName")),
                    textValue(row.get("productName")),
                    textValue(row.get("name"))
            );
            if (!StringUtils.hasText(goodsName) || goodsName.equals(goodsCode)) {
                return null;
            }
            Long sellPriceCent = yuanToCent(firstNonBlank(
                    textValue(row.get("SELLPRICE")),
                    textValue(row.get("sellPrice")),
                    textValue(row.get("price"))
            ));
            catalogMapper.upsertPosShendaGoodsMaster(
                    goodsCode,
                    goodsName,
                    firstNonBlank(textValue(row.get("GOODSTYPE")), textValue(row.get("goodsType"))),
                    firstNonBlank(textValue(row.get("FID")), textValue(row.get("fid")), textValue(row.get("externalFid"))),
                    firstNonBlank(textValue(row.get("MODEL")), textValue(row.get("model"))),
                    sellPriceCent,
                    firstNonBlank(textValue(row.get("BRAND")), textValue(row.get("brandName")), textValue(row.get("brand"))),
                    "MALL",
                    "getJxcGoodsInfoByGoodsCode",
                    toJson(row)
            );
            log.info("order.pos.sale.sync.item-name-hydrated goodsCode={} goodsName={}", goodsCode, goodsName);
            return goodsName;
        } catch (RuntimeException exception) {
            log.warn("order.pos.sale.sync.item-name-hydrate-failed goodsCode={} errorType={} error={}",
                    goodsCode, exception.getClass().getSimpleName(), exception.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> firstShendaGoodsRow(ShendaMobileApiResponse response) {
        if (response == null || response.fields() == null) {
            return null;
        }
        Object dataNode = response.fields().get("DATA");
        if (dataNode == null) {
            dataNode = response.fields().get("data");
        }
        if (!(dataNode instanceof Map<?, ?> dataMap)) {
            return null;
        }
        Object rowsNode = dataMap.get("DATA");
        if (rowsNode == null) {
            rowsNode = dataMap.get("data");
        }
        if (rowsNode instanceof List<?> rows) {
            for (Object row : rows) {
                if (row instanceof Map<?, ?> map && !map.isEmpty()) {
                    return (Map<String, Object>) map;
                }
            }
        }
        if (rowsNode instanceof Map<?, ?> single && !single.isEmpty()) {
            return (Map<String, Object>) single;
        }
        return null;
    }

    private Long yuanToCent(String yuanText) {
        if (!StringUtils.hasText(yuanText)) {
            return null;
        }
        try {
            return new BigDecimal(yuanText.trim())
                    .movePointRight(2)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * POS 线下单的支付单号固定取 BYPASS 前缀，标记为免支付网关单，退款链路据此跳过网关。
     */
    private String posBypassPayNo(String orderNo) {
        String payNo = "BYPASSPOS" + orderNo;
        return payNo.length() <= 64 ? payNo : payNo.substring(0, 64);
    }

    /**
     * POS 线下单的支付渠道：收银台收款无法区分现金/微信/支付宝时统一记 POS 支付；
     * 使用 K 币/活动币抵扣的按真实抵扣方式记录，供管理端展示 K币支付/活动币支付。
     */
    private String posPaymentChannel(String checkOutPaymentId) {
        String normalized = checkOutPaymentId == null ? "" : checkOutPaymentId.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "CARDCOIN_PAY" -> "KCOIN";
            case "ACTCOIN_PAY" -> "ACTCOIN";
            default -> "POS";
        };
    }

    private void fulfillTicket(String orderNo) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(orderNo);
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(orderNo);
        List<OrderLifecycleMapper.OrderItemRow> annualCardItems = items.stream()
                .filter(this::isAnnualCardItem)
                .toList();
        List<OrderLifecycleMapper.OrderItemRow> localFastPassItems = items.stream()
                .filter(this::isLocalFastPassItem)
                .toList();
        // 年卡除本地年卡资产履约外也要推送智游宝出票，仅快速通完全走本地票码。
        List<OrderLifecycleMapper.OrderItemRow> zhiyoubaoItems = items.stream()
                .filter(item -> !isLocalFastPassItem(item))
                .toList();
        if (!annualCardItems.isEmpty()) {
            fulfillAnnualCardTicket(row, annualCardItems);
        }
        if (!localFastPassItems.isEmpty()) {
            fulfillLocalFastPassTicket(row, localFastPassItems);
        }
        if (zhiyoubaoItems.isEmpty()) {
            return;
        }
        List<ZhiyoubaoTicketIssueUnit> issueUnits = zhiyoubaoTicketIssueUnits(row, zhiyoubaoItems);
        for (ZhiyoubaoTicketIssueUnit unit : issueUnits) {
            lifecycleMapper.insertFulfillment(
                    unit.fulfillmentNo(),
                    orderNo,
                    unit.item().lineNo(),
                    "TICKET",
                    "TICKET_CODE",
                    "PROCESSING",
                    "ZHIYOUBAO",
                    unit.subOrderCode(),
                    null,
                    toJson(jsonPayload(
                            "orderNo", orderNo,
                            "subOrderCode", unit.subOrderCode(),
                            "localTicketCode", unit.localTicketCode(),
                            "aggregateQuantity", unit.aggregateQuantity(),
                            "lineNo", unit.item().lineNo(),
                            "ticketIndex", unit.itemSequence()
                    )),
                    null
            );
        }
        ZhiyoubaoGatewayResponse response;
        try {
            response = thirdPartyService.sendZhiyoubaoCode(ticketSendCodeRequest(row, issueUnits));
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "智游宝出票失败");
            markTicketIssueFailed(row, issueUnits, null, errorMessage);
            refundAfterTicketIssueFailure(row, errorMessage);
            throw new BizException("ORDER_ZHIYOUBAO_ISSUE_FAILED", errorMessage);
        }
        if (!response.success()) {
            markTicketIssueFailed(row, issueUnits, response, response.description());
            refundAfterTicketIssueFailure(row, response.description());
            throw new BizException("ORDER_ZHIYOUBAO_ISSUE_FAILED", firstNonBlank(response.description(), "智游宝出票失败"));
        }
        Map<String, Map<String, String>> issuedTicketOrders = zhiyoubaoIssuedTicketOrders(response);
        boolean responseContainsTicketOrders = !response.ticketOrdersOrEmpty().isEmpty();
        List<ZhiyoubaoTicketIssueUnit> missingUnits = new ArrayList<>();
        int issuedCount = 0;
        for (ZhiyoubaoTicketIssueUnit unit : issueUnits) {
            Map<String, String> issuedFields = issuedTicketOrders.get(unit.subOrderCode());
            if (responseContainsTicketOrders && issuedFields == null) {
                missingUnits.add(unit);
                continue;
            }
            ZhiyoubaoGatewayResponse unitResponse = zhiyoubaoUnitResponse(response, issuedFields);
            String voucherCode = unit.localTicketCode();
            lifecycleMapper.updateFulfillment(
                    unit.fulfillmentNo(),
                    "WAIT_USE",
                    unit.subOrderCode(),
                    voucherCode,
                    toJson(zhiyoubaoTicketVoucherPayload(
                            row,
                            unit,
                            unitResponse,
                            voucherCode,
                            0,
                            1
                    )),
                    null
            );
            syncZhiyoubaoTicketInstance(
                    row,
                    List.of(unit.item()),
                    unit.fulfillmentNo(),
                    voucherCode,
                    "WAIT_USE",
                    0,
                    1,
                    zhiyoubaoTicketIssueFields(row, unit, unitResponse, voucherCode, 0, 1),
                    "ISSUE"
            );
            issuedCount++;
        }
        if (!missingUnits.isEmpty()) {
            String errorMessage = "智游宝出票成功响应缺少子订单: " + String.join(",", missingUnits.stream()
                    .map(ZhiyoubaoTicketIssueUnit::subOrderCode)
                    .toList());
            for (ZhiyoubaoTicketIssueUnit missingUnit : missingUnits) {
                markTicketIssueFailed(row, missingUnit.fulfillmentNo(), response, errorMessage);
            }
            notifyTicketIssueFailedQuietly(row);
            throw new BizException("ORDER_ZHIYOUBAO_ISSUE_RESPONSE_INCOMPLETE", errorMessage);
        }
        lifecycleMapper.updateStatus(
                orderNo,
                List.of("PAID", "FULFILLING"),
                "WAIT_USE",
                "WAIT_USE",
                null,
                null
        );
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "FULFILLMENT",
                "PAID",
                "WAIT_USE",
                "SYSTEM",
                "thirdparty-service",
                toJson(Map.of("vendor", "ZHIYOUBAO", "success", true, "issuedCount", issuedCount))
        );
        notifyZhiyoubaoTicketIssuedSmsAfterCommit(orderNo);
    }

    /**
     * 出票及本地履约事务提交成功后再尝试发送智游宝默认模板短信。
     * 短信属于附加通知，三方拒绝或调用异常不能回滚出票、触发退款。
     */
    private void notifyZhiyoubaoTicketIssuedSmsAfterCommit(String orderNo) {
        Runnable notify = () -> notifyZhiyoubaoTicketIssuedSmsQuietly(orderNo);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    notify.run();
                }
            });
            return;
        }
        notify.run();
    }

    private void notifyZhiyoubaoTicketIssuedSmsQuietly(String orderNo) {
        try {
            ZhiyoubaoGatewayResponse response = thirdPartyService.sendZhiyoubaoSms(orderNo, null);
            if (response == null) {
                log.warn("order.ticket.issue.sms.failed orderNo={} code=ORDER_ZHIYOUBAO_SEND_SMS_EMPTY_RESPONSE",
                        orderNo);
                return;
            }
            if (!response.success()) {
                log.warn("order.ticket.issue.sms.failed orderNo={} code=ORDER_ZHIYOUBAO_SEND_SMS_VENDOR_REJECTED vendorCode={} description={}",
                        orderNo, response.code(), response.description());
                return;
            }
            log.info("order.ticket.issue.sms.sent orderNo={} vendorCode={}", orderNo, response.code());
        } catch (RuntimeException exception) {
            log.warn("order.ticket.issue.sms.failed orderNo={} code=ORDER_ZHIYOUBAO_SEND_SMS_FAILED error={}",
                    orderNo, exception.getMessage(), exception);
        }
    }

    private Map<String, Map<String, String>> zhiyoubaoIssuedTicketOrders(ZhiyoubaoGatewayResponse response) {
        Map<String, Map<String, String>> issuedTicketOrders = new LinkedHashMap<>();
        for (Map<String, String> ticketOrder : response.ticketOrdersOrEmpty()) {
            String orderCode = firstNonBlank(
                    ticketOrder.get("orderCode"),
                    ticketOrder.get("scenicThirdCode"),
                    ticketOrder.get("subOrderCode")
            );
            if (StringUtils.hasText(orderCode)) {
                issuedTicketOrders.putIfAbsent(orderCode, ticketOrder);
            }
        }
        return issuedTicketOrders;
    }

    private ZhiyoubaoGatewayResponse zhiyoubaoUnitResponse(
            ZhiyoubaoGatewayResponse response,
            Map<String, String> unitFields
    ) {
        if (unitFields == null || unitFields.isEmpty()) {
            return response;
        }
        Map<String, String> fields = sanitizedZhiyoubaoStatusFields(response.fields());
        fields.putAll(sanitizedZhiyoubaoStatusFields(unitFields));
        return new ZhiyoubaoGatewayResponse(
                response.transactionName(),
                response.code(),
                response.description(),
                response.rawXml(),
                fields
        );
    }

    private void markTicketIssueFailed(
            OrderLifecycleMapper.OrderRow row,
            List<ZhiyoubaoTicketIssueUnit> issueUnits,
            ZhiyoubaoGatewayResponse response,
            String errorMessage
    ) {
        for (ZhiyoubaoTicketIssueUnit unit : issueUnits) {
            markTicketIssueFailed(row, unit.fulfillmentNo(), response, errorMessage);
        }
        notifyTicketIssueFailedQuietly(row);
    }

    private void notifyTicketIssueFailedQuietly(OrderLifecycleMapper.OrderRow row) {
        String phoneNumber = firstNonBlank(
                row.contactPhone(),
                valueFromContext(row, "contactPhone", ""),
                valueFromContext(row, "phone", ""),
                valueFromContext(row, "mobile", "")
        );
        if (!StringUtils.hasText(phoneNumber)) {
            log.warn("order.ticket.issue.failed.sms.skipped orderNo={} reason=no_contact_phone", row.orderNo());
            return;
        }
        try {
            thirdPartyService.sendChuanglanTicketIssueFailedSms(new ChuanglanTicketIssueFailedSmsRequest(
                    row.orderNo(),
                    phoneNumber,
                    Map.of("param1", row.orderNo())
            ));
            log.info("order.ticket.issue.failed.sms.sent orderNo={}", row.orderNo());
        } catch (RuntimeException exception) {
            log.warn("order.ticket.issue.failed.sms.failed orderNo={} error={}",
                    row.orderNo(), exception.getMessage(), exception);
        }
    }

    private List<ZhiyoubaoTicketIssueUnit> zhiyoubaoTicketIssueUnits(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        List<ZhiyoubaoTicketIssueUnit> units = new ArrayList<>();
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            Map<String, String> attributes = attributesOf(item.attributes());
            if (isPackageTicketOrderItem(attributes)) {
                units.addAll(packageZhiyoubaoTicketIssueUnits(row, item, attributes));
                continue;
            }
            LocalDate visitDate = localDate(attributes.get("visitDate"), "票务履约缺少 visitDate");
            String goodsCode = firstNonBlank(
                    attributes.get("zhiyoubaoGoodsCode"),
                    attributes.get("goodsCode"),
                    attributes.get("externalGoodsCode")
            );
            if (!StringUtils.hasText(goodsCode)) {
                throw new BizException(
                        "ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING",
                        "票务商品未配置智游宝商品编码：" + item.itemName()
                );
            }
            int purchaseQuantity = positiveQuantity(item.quantity());
            // 套票不再按 packagePersonCount 放大；智游宝出票 quantity 等于购买份数。
            int issueQuantity = purchaseQuantity;
            BigDecimal packageUnitPrice = yuan(item.unitPriceCent());
            BigDecimal lineTotalPrice = packageUnitPrice.multiply(BigDecimal.valueOf(purchaseQuantity));
            BigDecimal issueUnitPrice = packageUnitPrice;
            String subOrderCode = zhiyoubaoSubOrderCode(row.orderNo(), item.lineNo());
            for (int index = 1; index <= issueQuantity; index++) {
                units.add(new ZhiyoubaoTicketIssueUnit(
                        nextBusinessNo("FF"),
                        item,
                        index,
                        subOrderCode,
                        zhiyoubaoLocalTicketCode(subOrderCode, issueQuantity, index),
                        issueQuantity,
                        issueUnitPrice,
                        lineTotalPrice,
                        visitDate,
                        goodsCode
                ));
            }
        }
        return units;
    }

    private boolean isPackageTicketOrderItem(Map<String, String> attributes) {
        return "package".equalsIgnoreCase(firstNonBlank(attributes.get("productType"), ""));
    }

    private List<ZhiyoubaoTicketIssueUnit> packageZhiyoubaoTicketIssueUnits(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.OrderItemRow item,
            Map<String, String> attributes
    ) {
        LocalDate visitDate = localDate(attributes.get("visitDate"), "票务履约缺少 visitDate");
        List<String> roles = packageTicketIssueRoles(row.orderNo(), attributes);
        if (roles.isEmpty()) {
            throw new BizException("ORDER_PACKAGE_TICKET_ROLES_MISSING", "套餐门票出行人配置不完整");
        }
        List<Map<String, String>> travelerFields = packageTicketTravelerFields(attributes.get("travelers"), roles.size());
        List<ZhiyoubaoTicketIssueUnit> units = new ArrayList<>();
        String lineSubOrderCode = zhiyoubaoSubOrderCode(row.orderNo(), item.lineNo());
        int issueQuantity = roles.size();
        for (int index = 0; index < roles.size(); index++) {
            String role = roles.get(index);
            OrderCatalogMapper.CatalogItemRow catalogItem = resolvePackageTicketCatalog(role, visitDate);
            Map<String, String> catalogAttributes = attributesOf(catalogItem.attributes());
            String goodsCode = firstNonBlank(
                    catalogAttributes.get("zhiyoubaoGoodsCode"),
                    catalogAttributes.get("goodsCode"),
                    catalogAttributes.get("externalGoodsCode")
            );
            if (!StringUtils.hasText(goodsCode)) {
                throw new BizException(
                        "ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING",
                        "套餐门票子项未配置智游宝商品编码：" + catalogItem.itemName()
                );
            }
            boolean child = isPackageChildRole(role);
            String memberGoodsCode = child ? PACKAGE_MEMBER_CHILD_GOODS_CODE : PACKAGE_MEMBER_ADULT_GOODS_CODE;
            String memberGoodsName = child ? PACKAGE_MEMBER_CHILD_GOODS_NAME : PACKAGE_MEMBER_ADULT_GOODS_NAME;
            long memberPriceCent = child ? PACKAGE_MEMBER_CHILD_PRICE_CENT : PACKAGE_MEMBER_ADULT_PRICE_CENT;
            int sequence = index + 1;
            String subOrderCode = zhiyoubaoLocalTicketCode(lineSubOrderCode, issueQuantity, sequence);
            OrderLifecycleMapper.OrderItemRow issueItem = syntheticPackageTicketItem(
                    item,
                    catalogItem,
                    catalogAttributes,
                    travelerFields.get(index),
                    role,
                    visitDate,
                    memberGoodsCode,
                    memberGoodsName,
                    memberPriceCent
            );
            BigDecimal issueUnitPrice = yuan(memberPriceCent);
            units.add(new ZhiyoubaoTicketIssueUnit(
                    nextBusinessNo("FF"),
                    issueItem,
                    sequence,
                    subOrderCode,
                    subOrderCode,
                    1,
                    issueUnitPrice,
                    issueUnitPrice,
                    visitDate,
                    memberGoodsCode
            ));
        }
        return units;
    }

    private List<String> packageTicketIssueRoles(String orderNo, Map<String, String> attributes) {
        TicketProductView packageProduct = packageOrderFulfillmentService == null
                ? null
                : packageOrderFulfillmentService.findPackageProduct(orderNo);
        if (packageProduct != null && packageProduct.packageItems() != null) {
            for (TicketProductView.PackageItem packageItem : packageProduct.packageItems()) {
                if (!"TICKET".equalsIgnoreCase(packageItem.itemType())) {
                    continue;
                }
                List<String> parsed = parsePackageAudienceRoles(packageItem.audienceText());
                if (!parsed.isEmpty()) {
                    return parsed;
                }
            }
        }
        List<String> compositionRoles = parsePackageAudienceRoles(attributes.get("packageComposition"));
        if (!compositionRoles.isEmpty()) {
            return compositionRoles;
        }
        List<Map<String, Object>> travelers = readTravelerObjects(attributes.get("travelers"));
        if (!travelers.isEmpty()) {
            List<String> roles = new ArrayList<>();
            for (Map<String, Object> traveler : travelers) {
                roles.add(packageTicketRoleLabel(traveler));
            }
            return roles;
        }
        if (packageProduct != null) {
            if (packageProduct.skuRules() != null && !packageProduct.skuRules().isEmpty()) {
                List<String> travelerRoles = packageProduct.skuRules().get(0).travelerRoles();
                if (travelerRoles != null && !travelerRoles.isEmpty()) {
                    return travelerRoles.stream().map(this::packageTicketRoleLabelFromToken).toList();
                }
            }
        }
        return List.of("成人", "成人", "儿童");
    }

    private List<Map<String, String>> packageTicketTravelerFields(String travelersJson, int roleCount) {
        List<Map<String, Object>> travelers = readTravelerObjects(travelersJson);
        List<Map<String, String>> fields = new ArrayList<>();
        for (Map<String, Object> traveler : travelers) {
            fields.add(toTextMap(traveler));
        }
        if (fields.isEmpty()) {
            throw new BizException("ORDER_PACKAGE_TRAVELER_INVALID", "套餐出行人姓名和证件不能为空");
        }
        Map<String, String> seed = fields.get(fields.size() - 1);
        while (fields.size() < roleCount) {
            fields.add(new LinkedHashMap<>(seed));
        }
        if (fields.size() > roleCount) {
            return fields.subList(0, roleCount);
        }
        return fields;
    }

    private OrderCatalogMapper.CatalogItemRow resolvePackageTicketCatalog(String role, LocalDate visitDate) {
        boolean child = isPackageChildRole(role);
        // 套餐当天购买时预售票商品在当日不可售，子票必须切到当日票商品（智游宝当日/预售编码不同）。
        // 仅游玩日=当天时切换；早前购买、今日入园的补履约仍走预售编码，与原出票口径一致。
        boolean sameDay = visitDate.isEqual(LocalDate.now(DEFAULT_ZONE));
        String productCode = child
                ? (sameDay ? PACKAGE_CHILD_TICKET_SAMEDAY_PRODUCT_CODE : PACKAGE_CHILD_TICKET_PRODUCT_CODE)
                : (sameDay ? PACKAGE_ADULT_TICKET_SAMEDAY_PRODUCT_CODE : PACKAGE_ADULT_TICKET_PRODUCT_CODE);
        String skuId = productCode + "_standard";
        OrderCatalogMapper.CatalogItemRow catalogItem = catalogMapper.findTicketItem(productCode, skuId, visitDate);
        if (catalogItem == null) {
            throw new BizException("ORDER_TICKET_NOT_AVAILABLE", "套餐门票子项不可售：" + productCode);
        }
        return catalogItem;
    }

    private OrderLifecycleMapper.OrderItemRow syntheticPackageTicketItem(
            OrderLifecycleMapper.OrderItemRow source,
            OrderCatalogMapper.CatalogItemRow catalogItem,
            Map<String, String> catalogAttributes,
            Map<String, String> travelerFields,
            String roleLabel,
            LocalDate visitDate,
            String zhiyoubaoGoodsCode,
            String goodsName,
            long unitPriceCent
    ) {
        Map<String, Object> traveler = new LinkedHashMap<>();
        if (travelerFields != null) {
            traveler.putAll(travelerFields);
        }
        traveler.putIfAbsent("role", isPackageChildRole(roleLabel) ? "child" : "adult");
        traveler.putIfAbsent("roleText", roleLabel);
        Map<String, String> attrs = new LinkedHashMap<>(attributesOf(source.attributes()));
        attrs.put("visitDate", visitDate.toString());
        attrs.put("productType", firstNonBlank(
                catalogAttributes.get("productType"),
                catalogItem.categoryId(),
                "doubleDay"
        ));
        attrs.put("productCode", catalogItem.itemId());
        attrs.put("skuId", catalogItem.skuId());
        attrs.put("skuName", firstNonBlank(catalogAttributes.get("skuName"), "标准票"));
        attrs.put("zhiyoubaoGoodsCode", zhiyoubaoGoodsCode);
        attrs.put("comboDisplayRoleTitle", roleLabel);
        attrs.put("travelers", toJson(List.of(traveler)));
        return new OrderLifecycleMapper.OrderItemRow(
                source.lineNo(),
                catalogItem.itemId(),
                source.itemType(),
                goodsName,
                firstNonBlank(catalogAttributes.get("productType"), catalogItem.categoryId(), source.categoryId()),
                source.brandId(),
                unitPriceCent,
                1,
                unitPriceCent,
                toJson(attrs)
        );
    }

    private List<Map<String, Object>> readTravelerObjects(String travelersJson) {
        if (!StringUtils.hasText(travelersJson)) {
            return List.of();
        }
        try {
            List<Map<String, Object>> travelers = objectMapper.readValue(travelersJson, OBJECT_MAP_LIST_TYPE);
            return travelers == null ? List.of() : travelers;
        } catch (JacksonException exception) {
            return List.of();
        }
    }

    private String packageTicketRoleLabel(Map<String, Object> traveler) {
        if (traveler == null || traveler.isEmpty()) {
            return "成人";
        }
        String role = Objects.toString(traveler.get("role"), "");
        if (!StringUtils.hasText(role)) {
            role = Objects.toString(traveler.get("roleText"), "");
        }
        return packageTicketRoleLabelFromToken(role);
    }

    private String packageTicketRoleLabelFromToken(String roleToken) {
        String normalized = firstNonBlank(roleToken, "成人");
        if (normalized.toUpperCase(Locale.ROOT).contains("CHILD") || normalized.contains("儿童")) {
            return "儿童";
        }
        return "成人";
    }

    private boolean isPackageChildRole(String roleLabel) {
        return packageTicketRoleLabelFromToken(roleLabel).contains("儿童");
    }

    /**
     * 解析套餐门票 audienceText，例如 {@code 2大1小} → [成人, 成人, 儿童]。
     */
    private List<String> parsePackageAudienceRoles(String audienceText) {
        String raw = normalizeBlank(audienceText);
        if (raw == null) {
            return List.of();
        }
        String trimmed = raw.trim();
        java.util.regex.Matcher adultChildMatcher = java.util.regex.Pattern
                .compile("成人\\s*[×xX*]\\s*(\\d+).*?儿童\\s*[×xX*]\\s*(\\d+)", java.util.regex.Pattern.DOTALL)
                .matcher(trimmed);
        if (adultChildMatcher.find()) {
            return packageAudienceRoleList(
                    Integer.parseInt(adultChildMatcher.group(1)),
                    Integer.parseInt(adultChildMatcher.group(2))
            );
        }
        java.util.regex.Matcher childAdultMatcher = java.util.regex.Pattern
                .compile("儿童\\s*[×xX*]\\s*(\\d+).*?成人\\s*[×xX*]\\s*(\\d+)", java.util.regex.Pattern.DOTALL)
                .matcher(trimmed);
        if (childAdultMatcher.find()) {
            return packageAudienceRoleList(
                    Integer.parseInt(childAdultMatcher.group(2)),
                    Integer.parseInt(childAdultMatcher.group(1))
            );
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(\\d+)\\s*大.*?(\\d+)\\s*小")
                .matcher(trimmed);
        if (!matcher.find()) {
            return List.of();
        }
        return packageAudienceRoleList(
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2))
        );
    }

    private List<String> packageAudienceRoleList(int adults, int children) {
        int adultCount = Math.max(adults, 0);
        int childCount = Math.max(children, 0);
        List<String> roles = new ArrayList<>();
        for (int i = 0; i < adultCount; i++) {
            roles.add("成人");
        }
        for (int i = 0; i < childCount; i++) {
            roles.add("儿童");
        }
        return roles;
    }

    private void refundAfterPackageFulfillmentFailure(String orderNo, String issueError) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(orderNo);
        if (row == null || isRefundingOrRefunded(row)) {
            return;
        }
        notifyTicketIssueFailedQuietly(row);
        refundAfterTicketIssueFailure(row, firstNonBlank(issueError, "套餐履约失败"));
    }

    private String zhiyoubaoSubOrderCode(String orderNo, String lineNo) {
        return required(orderNo, "orderNo") + "-" + required(lineNo, "lineNo");
    }

    private String zhiyoubaoLocalTicketCode(String subOrderCode, int quantity, int sequence) {
        return quantity <= 1 ? subOrderCode : subOrderCode + "-" + sequence;
    }

    private record ZhiyoubaoTicketIssueUnit(
            String fulfillmentNo,
            OrderLifecycleMapper.OrderItemRow item,
            int itemSequence,
            String subOrderCode,
            String localTicketCode,
            int aggregateQuantity,
            BigDecimal price,
            BigDecimal lineTotalPrice,
            LocalDate visitDate,
            String goodsCode
    ) {
    }

    private void fulfillLocalFastPassTicket(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        int issuedCount = 0;
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            Map<String, String> attributes = attributesOf(item.attributes());
            LocalDate visitDate = localDate(
                    firstNonBlank(attributes.get("visitDate"), valueFromContext(row, "visitDate", null)),
                    "快速通票务履约缺少 visitDate"
            );
            int totalUseTimes = positiveQuantity(item.quantity());
            String ticketNo = nextBusinessNo("TK");
            String qrCodePayload = ticketNo;
            String codeImage = generateLocalTicketQrCodeImage(qrCodePayload);
            String fulfillmentNo = nextBusinessNo("FF");
            lifecycleMapper.insertFulfillment(
                    fulfillmentNo,
                    row.orderNo(),
                    item.lineNo(),
                    "TICKET",
                    "TICKET_CODE",
                    "WAIT_USE",
                    "LOCAL",
                    ticketNo,
                    ticketNo,
                    toJson(localTicketVoucherPayload(row, item, ticketNo, qrCodePayload, codeImage, visitDate, totalUseTimes)),
                    null
            );
            lifecycleMapper.insertTicketInstance(
                    ticketNo,
                    row.orderNo(),
                    item.lineNo(),
                    firstNonBlank(attributes.get("productId"), attributes.get("productCode"), item.itemId()),
                    firstNonBlank(attributes.get("productCode"), item.itemId()),
                    item.itemName(),
                    firstNonBlank(attributes.get("skuId"), ""),
                    firstNonBlank(attributes.get("skuName"), attributes.get("skuText"), ""),
                    valueFromContext(row, "memberNo", ""),
                    maskedName(firstNonBlank(valueFromContext(row, "memberName", ""), row.contactName())),
                    maskedName(firstNonBlank(row.contactName(), valueFromContext(row, "contactName", ""))),
                    maskedMobile(firstNonBlank(row.contactPhone(), valueFromContext(row, "contactPhone", ""))),
                    maskedCertificateNo(firstNonBlank(
                            valueFromContext(row, "certificateNo", ""),
                            valueFromContext(row, "idCard", ""),
                            valueFromContext(row, "idNo", ""),
                            valueFromContext(row, "cardNo", ""),
                            firstNonBlank(attributes.get("certificateNo"), attributes.get("idCard"), attributes.get("idNo"),
                                    attributes.get("cardNo"))
                    )),
                    toJson(localTicketTravelerSnapshot(row, attributes)),
                    visitDate,
                    visitDate.atTime(LocalTime.MIN).atOffset(DEFAULT_ZONE_OFFSET),
                    visitDate.atTime(LocalTime.MAX).withNano(0).atOffset(DEFAULT_ZONE_OFFSET),
                    "unused",
                    qrCodePayload,
                    totalUseTimes,
                    totalUseTimes,
                    0,
                    "none",
                    "miniProgram",
                    "",
                    now,
                    toJson(jsonPayload(
                            "source", "LOCAL_FAST_PASS",
                            "fulfillmentNo", fulfillmentNo,
                            "lineNo", item.lineNo()
                    )),
                    "order-service"
            );
            lifecycleMapper.insertTicketInstanceOperationLog(
                    nextBusinessNo("TL"),
                    ticketNo,
                    row.orderNo(),
                    "issue",
                    "success",
                    "system",
                    "order-service",
                    "",
                    null,
                    "unused",
                    "LOCAL_FAST_PASS_ISSUE",
                    "快速通自产码出票",
                    toJson(jsonPayload("ticketNo", ticketNo, "orderNo", row.orderNo(), "lineNo", item.lineNo())),
                    toJson(jsonPayload("status", "unused", "totalUseTimes", totalUseTimes)),
                    now
            );
            issuedCount++;
        }
        lifecycleMapper.updateStatus(
                row.orderNo(),
                List.of("PAID", "FULFILLING"),
                "WAIT_USE",
                "WAIT_USE",
                null,
                null
        );
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "FULFILLMENT",
                "PAID",
                "WAIT_USE",
                "SYSTEM",
                "order-service",
                toJson(Map.of("vendor", "LOCAL", "success", true, "issuedCount", issuedCount))
        );
    }

    private void fulfillAnnualCardTicket(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        int issuedCount = 0;
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            Map<String, Object> rawAttributes = payloadMapOf(item.attributes());
            Map<String, String> attributes = attributesOf(item.attributes());
            int quantity = positiveQuantity(item.quantity());
            for (int index = 1; index <= quantity; index++) {
                String sequenceLineNo = quantity <= 1 ? item.lineNo() : item.lineNo() + "-" + index;
                String cardId = nextBusinessNo("AC");
                String cardNo = nextBusinessNo("HKPYP");
                Map<String, Object> cardRule = objectMapValue(rawAttributes.get("cardRule"));
                List<String> entryMethods = stringListValue(rawAttributes.get("entryMethods"), List.of("ID_CARD", "PHYSICAL_CARD"));
                String holderName = firstNonBlank(
                        attributes.get("holderName"),
                        attributes.get("travelerName"),
                        valueFromContext(row, "holderName", null),
                        row.contactName()
                );
                String holderMobile = firstNonBlank(
                        attributes.get("holderMobile"),
                        attributes.get("holderPhone"),
                        attributes.get("travelerPhone"),
                        valueFromContext(row, "holderMobile", null),
                        valueFromContext(row, "holderPhone", null),
                        row.contactPhone()
                );
                String holderIdCard = firstNonBlank(
                        attributes.get("holderIdCard"),
                        attributes.get("holderIdNo"),
                        attributes.get("travelerIdCard"),
                        attributes.get("certificateNo"),
                        valueFromContext(row, "holderIdCard", null),
                        valueFromContext(row, "certificateNo", null)
                );
                String memberNo = firstNonBlank(
                        valueFromContext(row, "memberNo", null),
                        lifecycleMapper.findMemberNo(row.externalUserId(), firstNonBlank(holderMobile, row.contactPhone()))
                );
                lifecycleMapper.upsertAnnualCardAsset(
                        cardId,
                        cardNo,
                        memberNo,
                        row.userId(),
                        row.externalUserId(),
                        firstNonBlank(attributes.get("productCode"), item.itemId()),
                        item.itemName(),
                        firstNonBlank(attributes.get("skuId"), ""),
                        firstNonBlank(attributes.get("skuName"), attributes.get("skuText"), ""),
                        holderName,
                        holderMobile,
                        holderIdCard,
                        maskedCertificateNo(holderIdCard),
                        row.orderNo(),
                        sequenceLineNo,
                        toJson(entryMethods),
                        firstNonBlank(attributes.get("usageInstructionHtml"), attributes.get("notice"), ""),
                        toJson(cardRule),
                        toJson(jsonPayload(
                                "orderNo", row.orderNo(),
                                "lineNo", item.lineNo(),
                                "orderItemNo", sequenceLineNo,
                                "payNo", row.payNo(),
                                "paidAt", row.paidAt() == null ? null : row.paidAt().toString(),
                                "quantity", item.quantity(),
                                "unitPriceCent", item.unitPriceCent()
                        )),
                        toJson(jsonPayload(
                                "memberNo", memberNo,
                                "userId", row.userId(),
                                "externalUserId", row.externalUserId(),
                                "contactName", row.contactName(),
                                "contactPhone", row.contactPhone()
                        )),
                        "order-service",
                        now
                );
                String fulfillmentNo = nextBusinessNo("FF");
                lifecycleMapper.insertFulfillment(
                        fulfillmentNo,
                        row.orderNo(),
                        sequenceLineNo,
                        "TICKET",
                        "ANNUAL_CARD_ASSET",
                        "WAIT_USE",
                        "MEMBER",
                        cardNo,
                        cardNo,
                        toJson(jsonPayload(
                                "cardId", cardId,
                                "cardNo", cardNo,
                                "status", "PENDING_ACTIVATION",
                                "productCode", firstNonBlank(attributes.get("productCode"), item.itemId()),
                                "skuId", firstNonBlank(attributes.get("skuId"), ""),
                                "entryMethods", entryMethods
                        )),
                        null
                );
                issuedCount++;
            }
        }
        lifecycleMapper.updateStatus(
                row.orderNo(),
                List.of("PAID", "FULFILLING"),
                "WAIT_USE",
                "WAIT_USE",
                null,
                null
        );
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "FULFILLMENT",
                "PAID",
                "WAIT_USE",
                "SYSTEM",
                "order-service",
                toJson(Map.of("fulfillmentType", "ANNUAL_CARD_ASSET", "success", true, "issuedCount", issuedCount))
        );
    }

    private void fulfillHotel(String orderNo) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(orderNo);
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(orderNo);
        try {
            createHotelPackageTicketOrderIfNeeded(row, items);
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "酒店套票门票履约失败");
            refundAfterHotelPackageTicketIssueFailure(row, errorMessage);
            throw new BizException("ORDER_HOTEL_PACKAGE_TICKET_ISSUE_FAILED", errorMessage);
        }
        String fulfillmentNo = nextBusinessNo("FF");
        lifecycleMapper.insertFulfillment(
                fulfillmentNo,
                orderNo,
                null,
                "HOTEL",
                "HOTEL_BOOKING",
                "SUCCESS",
                "INTERNAL",
                orderNo,
                orderNo,
                toJson(Map.of("bookingNo", orderNo)),
                null
        );
        lifecycleMapper.updateStatus(orderNo, List.of("PAID"), "WAIT_USE", "WAIT_USE", null, null);
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "FULFILLMENT",
                "PAID",
                "WAIT_USE",
                "SYSTEM",
                "order-service",
                toJson(Map.of("fulfillmentType", "HOTEL_BOOKING"))
        );
    }

    private void createHotelPackageTicketOrderIfNeeded(
            OrderLifecycleMapper.OrderRow hotelOrder,
            List<OrderLifecycleMapper.OrderItemRow> hotelItems
    ) {
        if (!hotelPackageTicketOrderEnabled) {
            return;
        }
        List<OrderSubmitItem> ticketItems = hotelPackageTicketItems(hotelOrder, hotelItems);
        if (ticketItems.isEmpty()) {
            return;
        }
        OrderLifecycleMapper.OrderRow existingChild = lifecycleMapper.findLinkedChildOrderForUpdate(hotelOrder.orderNo(), "TICKET");
        if (existingChild != null) {
            if (List.of("WAIT_USE", "PART_USED", "USED", "FULFILLED", "COMPLETED").contains(existingChild.orderStatus())) {
                return;
            }
            if (List.of("PAID", "FULFILLING").contains(existingChild.orderStatus())) {
                fulfillTicket(existingChild.orderNo());
                return;
            }
            if (List.of("REFUNDED", "CLOSED", "CANCELED").contains(existingChild.orderStatus())) {
                throw new BizException("ORDER_HOTEL_PACKAGE_TICKET_CHILD_TERMINAL", "酒店套票门票子单已关闭，无法继续履约");
            }
        }
        PreparedOrder childOrder = prepareHotelPackageTicketOrder(hotelOrder, hotelItems, ticketItems);
        String childOrderNo = nextOrderNo("TICKET");
        String bypassPayNo = nextBusinessNo(BYPASS_PAYMENT_PAY_NO_PREFIX + "HOTELPKG");
        insertOrder(
                childOrderNo,
                hotelOrder.userId(),
                hotelOrder.platform(),
                hotelOrder.appId(),
                hotelOrder.externalUserId(),
                childOrder,
                null
        );
        lifecycleMapper.insertStatusEvent(
                childOrderNo,
                "CREATE",
                null,
                "PENDING_PAYMENT",
                "SYSTEM",
                "order-service",
                toJson(jsonPayload(
                        "sceneType", "TICKET",
                        "sourceOrderNo", hotelOrder.orderNo(),
                        "sourceSceneType", "HOTEL",
                        "autoCreated", true
                ))
        );
        lifecycleMapper.updatePaymentStarted(
                childOrderNo,
                hotelOrder.userId(),
                bypassPayNo,
                normalizeDefault(hotelOrder.paymentChannel(), "WECHAT"),
                childOrder.confirmation().payableAmountCent()
        );
        lifecycleMapper.insertStatusEvent(
                childOrderNo,
                "PAYMENT_STARTED",
                "PENDING_PAYMENT",
                "PAYING",
                "SYSTEM",
                "order-service",
                toJson(jsonPayload(
                        "payNo", bypassPayNo,
                        "amountCent", childOrder.confirmation().payableAmountCent(),
                        "bypassed", true
                ))
        );
        lifecycleMapper.updatePaid(
                childOrderNo,
                bypassPayNo,
                normalizeDefault(hotelOrder.paymentChannel(), "WECHAT"),
                hotelOrder.paidAt() == null ? OffsetDateTime.now() : hotelOrder.paidAt()
        );
        lifecycleMapper.updateInventoryLocks(childOrderNo, List.of("LOCKED"), "CONFIRMED", "HOTEL_PACKAGE_CHILD_PAYMENT_BYPASSED");
        lifecycleMapper.insertStatusEvent(
                childOrderNo,
                "PAYMENT_PAID",
                "PAYING",
                "PAID",
                "SYSTEM",
                "order-service",
                toJson(jsonPayload(
                        "payNo", bypassPayNo,
                        "amountCent", childOrder.confirmation().payableAmountCent(),
                        "bypassed", true,
                        "sourceOrderNo", hotelOrder.orderNo()
                ))
        );
        fulfillTicket(childOrderNo);
    }

    private PreparedOrder prepareHotelPackageTicketOrder(
            OrderLifecycleMapper.OrderRow hotelOrder,
            List<OrderLifecycleMapper.OrderItemRow> hotelItems,
            List<OrderSubmitItem> ticketItems
    ) {
        OrderLifecycleMapper.OrderItemRow hotelItem = primaryHotelOrderItem(hotelItems);
        Map<String, String> hotelAttributes = attributesOf(hotelItem.attributes());
        LocalDate visitDate = localDate(
                firstNonBlank(hotelAttributes.get("checkInDate"), valueFromContext(hotelOrder, "checkInDate", "")),
                "酒店套票门票缺少入住日期"
        );
        long originalAmountCent = ticketItems.stream().mapToLong(OrderSubmitItem::amountCent).sum();
        Map<String, String> context = new LinkedHashMap<>(attributesOf(hotelOrder.contextPayload()));
        context.put("sourceOrderNo", hotelOrder.orderNo());
        context.put("sourceSceneType", "HOTEL");
        context.put("visitDate", visitDate.toString());
        context.put("hotelId", firstNonBlank(hotelAttributes.get("hotelId"), hotelItem.itemId()));
        context.put("roomTypeId", firstNonBlank(hotelAttributes.get("roomTypeId")));
        context.put("ratePlanId", firstNonBlank(hotelAttributes.get("ratePlanId"), hotelItem.categoryId()));
        context.put("autoCreated", "true");
        OrderUnifiedRequest request = new OrderUnifiedRequest(
                OrderSceneType.TICKET,
                hotelOrder.memberLevel(),
                hotelOrder.channel(),
                hotelOrder.paymentChannel(),
                ticketItems.stream()
                        .map(item -> new OrderSelectionItem(
                                item.lineNo(),
                                item.itemId(),
                                item.attributes() == null ? null : item.attributes().get("skuId"),
                                item.itemType(),
                                item.quantity(),
                                item.attributes()
                        ))
                        .toList(),
                0L,
                List.of(),
                context,
                hotelOrder.contactName(),
                hotelOrder.contactPhone(),
                "HOTEL_PACKAGE_CHILD_ORDER"
        );
        OrderConfirmResponse confirmation = new OrderConfirmResponse(
                "TICKET",
                firstNonBlank(hotelOrder.channel(), "MINI_PROGRAM"),
                normalizeDefault(hotelOrder.paymentChannel(), "WECHAT"),
                ticketItems,
                originalAmountCent,
                0L,
                originalAmountCent,
                0L,
                0L,
                null,
                jsonPayload(
                        "autoCreated", true,
                        "sourceOrderNo", hotelOrder.orderNo(),
                        "sourceSceneType", "HOTEL",
                        "originalAmountCent", originalAmountCent,
                        "discountAmountCent", originalAmountCent,
                        "payableAmountCent", 0L
                ),
                context,
                List.of("HOTEL_PACKAGE_INCLUDED_TICKETS"),
                OffsetDateTime.now()
        );
        return new PreparedOrder(
                "TICKET",
                firstNonBlank(hotelOrder.channel(), "MINI_PROGRAM"),
                normalizeDefault(hotelOrder.paymentChannel(), "WECHAT"),
                request,
                confirmation,
                ticketItems.stream()
                        .map(item -> new PreparedInventoryLock(
                                item.lineNo(),
                                item.itemId(),
                                item.attributes() == null ? null : item.attributes().get("skuId"),
                                required(item.attributes().get("inventoryNo"), "inventoryNo"),
                                localDate(item.attributes().get("visitDate"), "酒店套票门票缺少 visitDate"),
                                item.quantity()
                        ))
                        .toList()
        );
    }

    private List<OrderSubmitItem> hotelPackageTicketItems(
            OrderLifecycleMapper.OrderRow hotelOrder,
            List<OrderLifecycleMapper.OrderItemRow> hotelItems
    ) {
        OrderLifecycleMapper.OrderItemRow hotelItem = primaryHotelOrderItem(hotelItems);
        Map<String, String> hotelAttributes = attributesOf(hotelItem.attributes());
        String ticketBenefitsJson = firstNonBlank(hotelAttributes.get("ticketBenefitsJson"));
        if (!StringUtils.hasText(ticketBenefitsJson)) {
            return List.of();
        }
        LocalDate visitDate = localDate(
                firstNonBlank(hotelAttributes.get("checkInDate"), valueFromContext(hotelOrder, "checkInDate", "")),
                "酒店套票门票缺少入住日期"
        );
        ensureVisitDateNotBeforeToday(visitDate);
        int rooms = positiveQuantity(hotelItem.quantity());
        List<Map<String, Object>> benefits = objectListOf(ticketBenefitsJson);
        List<OrderSubmitItem> ticketItems = new ArrayList<>();
        int index = 1;
        for (Map<String, Object> benefit : benefits) {
            Map<String, String> benefitFields = toTextMap(benefit);
            if (!"ticket".equalsIgnoreCase(benefitFields.get("benefitType"))) {
                continue;
            }
            int bundledQuantity = positiveQuantity(parseNonNegativeInt(benefitFields.get("quantity"), 0));
            int quantity = bundledQuantity * rooms;
            String linkedObjectId = firstNonBlank(benefitFields.get("linkedObjectId"));
            String productCode = firstNonBlank(
                    benefitFields.get("productCode"),
                    fallbackTicketProductCode(linkedObjectId)
            );
            String skuId = firstNonBlank(
                    benefitFields.get("skuId"),
                    fallbackTicketSkuId(linkedObjectId)
            );
            OrderCatalogMapper.CatalogItemRow ticketRow = catalogMapper.findTicketItem(productCode, skuId, visitDate);
            if (ticketRow == null) {
                throw new BizException("ORDER_HOTEL_PACKAGE_TICKET_NOT_AVAILABLE", "酒店套票门票不可售或库存不存在：" + firstNonBlank(benefitFields.get("title"), linkedObjectId));
            }
            ensureTicketDailySaleWindow(ticketRow, visitDate);
            ensureStock(ticketRow, quantity);
            Map<String, String> itemAttributes = attributesOf(ticketRow.attributes());
            itemAttributes.put("visitDate", visitDate.toString());
            itemAttributes.put("sourceOrderNo", hotelOrder.orderNo());
            itemAttributes.put("sourceSceneType", "HOTEL");
            itemAttributes.put("sourceHotelId", firstNonBlank(hotelAttributes.get("hotelId"), hotelItem.itemId()));
            itemAttributes.put("sourceRoomTypeId", firstNonBlank(hotelAttributes.get("roomTypeId")));
            itemAttributes.put("sourceRatePlanId", firstNonBlank(hotelAttributes.get("ratePlanId"), hotelItem.categoryId()));
            itemAttributes.put("benefitId", firstNonBlank(benefitFields.get("benefitId"), "ticket_" + index));
            itemAttributes.put("benefitTitle", firstNonBlank(benefitFields.get("title"), ticketRow.itemName()));
            itemAttributes.put("benefitType", "ticket");
            itemAttributes.put("linkedObjectId", linkedObjectId);
            itemAttributes.put("bundleQuantityPerRoom", String.valueOf(bundledQuantity));
            itemAttributes.put("bundleRooms", String.valueOf(rooms));
            itemAttributes.put("hotelPackageIncluded", "true");
            ticketItems.add(new OrderSubmitItem(
                    "PKG-" + index,
                    ticketRow.itemId(),
                    "TICKET",
                    firstNonBlank(benefitFields.get("title"), ticketRow.itemName()),
                    ticketRow.categoryId(),
                    ticketRow.brandId(),
                    ticketRow.unitPriceCent(),
                    quantity,
                    itemAttributes
            ));
            index++;
        }
        return ticketItems;
    }

    private OrderLifecycleMapper.OrderItemRow primaryHotelOrderItem(List<OrderLifecycleMapper.OrderItemRow> hotelItems) {
        return hotelItems.stream()
                .filter(item -> "HOTEL_ROOM".equalsIgnoreCase(item.itemType()))
                .findFirst()
                .orElseThrow(() -> new BizException("ORDER_HOTEL_ITEM_MISSING", "酒店订单缺少房型明细"));
    }

    private String fallbackTicketProductCode(String linkedObjectId) {
        return switch (firstNonBlank(linkedObjectId)) {
            case "TICKET-HKP-DAY-ADULT" -> "10033";
            case "TICKET-HKP-DAY-CHILD" -> "10035";
            default -> "";
        };
    }

    private String fallbackTicketSkuId(String linkedObjectId) {
        return switch (firstNonBlank(linkedObjectId)) {
            case "TICKET-HKP-DAY-ADULT" -> "10033_standard";
            case "TICKET-HKP-DAY-CHILD" -> "10035_standard";
            default -> "";
        };
    }

    private void ensureHotelPackageChildRefundable(OrderLifecycleMapper.OrderRow childOrder) {
        if (childOrder == null) {
            return;
        }
        if (List.of("PART_USED", "USED", "COMPLETED").contains(childOrder.orderStatus())) {
            throw new BizException("ORDER_REFUND_NOT_ALLOWED", "套票门票已使用，酒店订单不支持整单退款");
        }
        for (OrderLifecycleMapper.TicketInstanceRow ticket : lifecycleMapper.findTicketInstancesByOrderNo(childOrder.orderNo())) {
            if (ticket.usedTimes() > 0 || List.of("used", "partUsed", "checked").contains(firstNonBlank(ticket.status()).toLowerCase(Locale.ROOT))) {
                throw new BizException("ORDER_REFUND_NOT_ALLOWED", "套票门票已使用，酒店订单不支持整单退款");
            }
        }
    }

    private Map<String, Object> refundHotelPackageChildOrder(
            OrderLifecycleMapper.OrderRow childOrder,
            String reason
    ) {
        if (childOrder == null) {
            return jsonPayload("status", "SKIPPED", "reason", "CHILD_ORDER_NOT_FOUND");
        }
        if (List.of("REFUNDED", "CLOSED", "CANCELED").contains(childOrder.orderStatus())) {
            return jsonPayload(
                    "status", "SKIPPED",
                    "reason", "CHILD_ORDER_TERMINAL",
                    "orderNo", childOrder.orderNo(),
                    "orderStatus", childOrder.orderStatus()
            );
        }
        List<OrderLifecycleMapper.OrderItemRow> childItems = lifecycleMapper.findOrderItems(childOrder.orderNo());
        String refundNo = nextBusinessNo("RF");
        Map<String, Object> thirdpartyPayload = refundZhiyoubaoBeforePay(childOrder, childItems, refundNo);
        lifecycleMapper.insertRefund(
                refundNo,
                childOrder.orderNo(),
                childOrder.payNo(),
                childOrder.sceneType(),
                0L,
                "PROCESSING",
                reason,
                toJson(List.of()),
                toJson(thirdpartyPayload)
        );
        Map<String, Object> payRefund = refundPayment(
                childOrder,
                refundNo,
                required(childOrder.payNo(), "payNo"),
                0L,
                reason
        );
        Map<String, Object> refundPayload = Map.of("thirdparty", thirdpartyPayload, "pay", payRefund);
        String payRefundStatus = payRefundStatus(payRefund);
        if (!payRefundSucceeded(payRefundStatus)) {
            lifecycleMapper.updateRefund(
                    refundNo,
                    payRefundFailed(payRefundStatus) ? "FAILED" : "PROCESSING",
                    textOptional(payRefund, "payRefundNo").orElse(refundNo),
                    toJson(refundPayload),
                    payRefundFailed(payRefundStatus) ? "支付退款失败" : null
            );
            lifecycleMapper.updateStatus(
                    childOrder.orderNo(),
                    List.of(childOrder.orderStatus()),
                    "REFUNDING",
                    null,
                    "PROCESSING",
                    null
            );
            lifecycleMapper.insertStatusEvent(
                    childOrder.orderNo(),
                    payRefundFailed(payRefundStatus) ? "PAY_REFUND_COMPENSATION_REQUIRED" : "REFUND_PROCESSING",
                    childOrder.orderStatus(),
                    "REFUNDING",
                    "SYSTEM",
                    "order-service",
                    toJson(jsonPayload(
                            "refundNo", refundNo,
                            "reason", reason,
                            "payRefundStatus", payRefundStatus,
                            "sourceOrderNo", valueFromContext(childOrder, "sourceOrderNo", "")
                    ))
            );
            return jsonPayload(
                    "status", payRefundFailed(payRefundStatus) ? "FAILED" : "PROCESSING",
                    "orderNo", childOrder.orderNo(),
                    "refundNo", refundNo,
                    "thirdparty", thirdpartyPayload,
                    "pay", payRefund
            );
        }
        lifecycleMapper.updateRefund(
                refundNo,
                "SUCCESS",
                textOptional(payRefund, "payRefundNo").orElse(refundNo),
                toJson(refundPayload),
                null
        );
        lifecycleMapper.updateInventoryLocks(childOrder.orderNo(), List.of("CONFIRMED"), "REFUNDED", reason);
        updateTicketFulfillmentsAfterRefund(childOrder, thirdpartyPayload, true);
        lifecycleMapper.updateStatus(
                childOrder.orderNo(),
                List.of(childOrder.orderStatus()),
                "REFUNDED",
                "REFUNDED",
                "REFUNDED",
                null
        );
        lifecycleMapper.insertStatusEvent(
                childOrder.orderNo(),
                "REFUND",
                childOrder.orderStatus(),
                "REFUNDED",
                "SYSTEM",
                "order-service",
                toJson(jsonPayload(
                        "refundNo", refundNo,
                        "reason", reason,
                            "sourceOrderNo", valueFromContext(childOrder, "sourceOrderNo", "")
                ))
        );
        publishRefundSucceededAfterCommit(childOrder, refundNo, 0L, "REFUNDED", refundPayload);
        return jsonPayload(
                "status", "SUCCESS",
                "orderNo", childOrder.orderNo(),
                "refundNo", refundNo,
                "thirdparty", thirdpartyPayload,
                "pay", payRefund
        );
    }

    private void refundAfterHotelPackageTicketIssueFailure(OrderLifecycleMapper.OrderRow row, String issueError) {
        String refundNo = nextBusinessNo("RF");
        Map<String, Object> thirdpartyPayload = jsonPayload(
                "vendor", "HOTEL_PACKAGE",
                "status", "TICKET_CHILD_ISSUE_FAILED",
                "error", firstNonBlank(issueError, "酒店套票门票履约失败")
        );
        lifecycleMapper.insertRefund(
                refundNo,
                row.orderNo(),
                row.payNo(),
                row.sceneType(),
                row.payableAmountCent(),
                "PROCESSING",
                "HOTEL_PACKAGE_TICKET_ISSUE_FAILED",
                toJson(List.of()),
                toJson(thirdpartyPayload)
        );
        try {
            Map<String, Object> payRefund = refundPayment(
                    row,
                    refundNo,
                    required(row.payNo(), "payNo"),
                    row.payableAmountCent(),
                    "HOTEL_PACKAGE_TICKET_ISSUE_FAILED"
            );
            Map<String, Object> refundPayload = Map.of("thirdparty", thirdpartyPayload, "pay", payRefund);
            String payRefundStatus = payRefundStatus(payRefund);
            if (!payRefundSucceeded(payRefundStatus)) {
                lifecycleMapper.updateRefund(
                        refundNo,
                        payRefundFailed(payRefundStatus) ? "FAILED" : "PROCESSING",
                        textOptional(payRefund, "payRefundNo").orElse(refundNo),
                        toJson(refundPayload),
                        payRefundFailed(payRefundStatus) ? "支付退款失败" : null
                );
                if (!payRefundFailed(payRefundStatus)) {
                    lifecycleMapper.updateStatus(
                            row.orderNo(),
                            List.of("PAID", "FULFILLING"),
                            "REFUNDING",
                            "FAILED",
                            "PROCESSING",
                            null
                    );
                }
                lifecycleMapper.insertStatusEvent(
                        row.orderNo(),
                        payRefundFailed(payRefundStatus)
                                ? "PAY_REFUND_COMPENSATION_REQUIRED"
                                : "AUTO_REFUND_AFTER_HOTEL_PACKAGE_TICKET_ISSUE_PROCESSING",
                        "FULFILLING",
                        payRefundFailed(payRefundStatus) ? "FULFILLING" : "REFUNDING",
                        "SYSTEM",
                        "order-service",
                        toJson(jsonPayload(
                                "refundNo", refundNo,
                                "issueError", firstNonBlank(issueError, ""),
                                "payRefundStatus", payRefundStatus
                        ))
                );
                if (payRefundFailed(payRefundStatus)) {
                    log.error("order.hotel.package.ticket.issue.failed.refund.compensation.required orderNo={} refundNo={} payRefundStatus={}",
                            row.orderNo(), refundNo, payRefundStatus);
                }
                return;
            }
            lifecycleMapper.updateRefund(
                    refundNo,
                    "SUCCESS",
                    textOptional(payRefund, "payRefundNo").orElse(refundNo),
                    toJson(refundPayload),
                    null
            );
            lifecycleMapper.updateInventoryLocks(
                    row.orderNo(),
                    List.of("LOCKED", "CONFIRMED"),
                    "REFUNDED",
                    "HOTEL_PACKAGE_TICKET_ISSUE_FAILED"
            );
            lifecycleMapper.updateStatus(
                    row.orderNo(),
                    List.of("PAID", "FULFILLING"),
                    "REFUNDED",
                    "FAILED",
                    "REFUNDED",
                    null
            );
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "AUTO_REFUND_AFTER_HOTEL_PACKAGE_TICKET_ISSUE_FAILED",
                    "FULFILLING",
                    "REFUNDED",
                    "SYSTEM",
                    "order-service",
                    toJson(jsonPayload(
                            "refundNo", refundNo,
                            "issueError", firstNonBlank(issueError, "")
                    ))
            );
            publishRefundSucceededAfterCommit(row, refundNo, row.payableAmountCent(), "REFUNDED", refundPayload);
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "支付退款失败");
            lifecycleMapper.updateRefund(refundNo, "FAILED", null, toJson(thirdpartyPayload), errorMessage);
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "PAY_REFUND_COMPENSATION_REQUIRED",
                    "FULFILLING",
                    "FULFILLING",
                    "SYSTEM",
                    "order-service",
                    toJson(Map.of("refundNo", refundNo, "error", errorMessage))
            );
            log.error("order.hotel.package.ticket.issue.failed.refund.compensation.required orderNo={} refundNo={} error={}",
                    row.orderNo(), refundNo, errorMessage, exception);
        }
    }

    private void fulfillMall(String orderNo) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(orderNo);
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(orderNo);
        String fulfillmentNo = nextBusinessNo("FF");
        lifecycleMapper.insertFulfillment(
                fulfillmentNo,
                orderNo,
                null,
                "MALL",
                "MALL_DELIVERY",
                "PENDING",
                "INTERNAL",
                null,
                null,
                toJson(Map.of("orderNo", orderNo)),
                null
        );
        lifecycleMapper.updateStatus(orderNo, List.of("PAID"), "FULFILLING", "PROCESSING", null, null);
        lifecycleMapper.insertStatusEvent(
                orderNo,
                "FULFILLMENT",
                "PAID",
                "FULFILLING",
                "SYSTEM",
                "order-service",
                toJson(Map.of("fulfillmentType", "MALL_DELIVERY"))
        );
        try {
            uploadShendaBillOrFail(row, items, "shenda.uploadBill", row.orderNo(), row.payableAmountCent(), false);
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "深大单据上报失败");
            markMallShendaUploadFailed(row, fulfillmentNo, errorMessage);
            refundAfterMallShendaUploadFailure(row, items, errorMessage);
            throw new BizException("ORDER_SHENDA_BILL_REJECTED", errorMessage);
        }
    }

    private ZhiyoubaoSendCodeRequest ticketSendCodeRequest(
            OrderLifecycleMapper.OrderRow row,
            List<ZhiyoubaoTicketIssueUnit> issueUnits
    ) {
        Map<String, List<ZhiyoubaoTicketIssueUnit>> groupedUnits = issueUnits.stream()
                .collect(Collectors.groupingBy(
                        ZhiyoubaoTicketIssueUnit::subOrderCode,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        List<ZhiyoubaoTicketOrder> ticketOrders = groupedUnits.values().stream()
                .map(units -> {
                    ZhiyoubaoTicketIssueUnit unit = units.get(0);
                    int quantity = units.size();
                    BigDecimal totalPrice = unit.lineTotalPrice() == null
                            ? unit.price().multiply(BigDecimal.valueOf(quantity))
                            : unit.lineTotalPrice();
                    BigDecimal price = quantity <= 0
                            ? unit.price()
                            : totalPrice.divide(BigDecimal.valueOf(quantity), 2, RoundingMode.HALF_UP);
                    return new ZhiyoubaoTicketOrder(
                            unit.subOrderCode(),
                            price,
                            quantity,
                            totalPrice,
                            unit.visitDate(),
                            unit.goodsCode(),
                            unit.item().itemName(),
                            row.remark(),
                            zhiyoubaoCredentials(row, unit.item(), quantity)
                    );
                })
                .toList();
        return new ZhiyoubaoSendCodeRequest(
                zhiyoubaoCertificateNo(row, issueUnits.stream().map(ZhiyoubaoTicketIssueUnit::item).toList()),
                firstNonBlank(row.contactName(), valueFromContext(row, "contactName", "游客")),
                firstNonBlank(row.contactPhone(), valueFromContext(row, "contactPhone", "")),
                row.orderNo(),
                yuan(row.payableAmountCent()),
                valueFromContext(row, "groupNo", null),
                normalizeDefault(row.paymentChannel(), "WECHAT"),
                normalizeBlank(zhiyoubaoOrderStatusCallbackUrl),
                ticketOrders
        );
    }

    /**
     * 套票（productType=combo）和跨业态套餐（productType=package）向智游宝传 credentials；
     * 年卡/单日票/双日票/快速通等其它票型一律不传，避免非实名票被拒。
     */
    private List<ZhiyoubaoCredential> zhiyoubaoCredentials(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.OrderItemRow item,
            int quantity
    ) {
        Map<String, String> attributes = attributesOf(item.attributes());
        boolean comboPackage = "combo".equalsIgnoreCase(firstNonBlank(
                attributes.get("productType"),
                item.categoryId(),
                ""
        )) || "package".equalsIgnoreCase(firstNonBlank(
                attributes.get("productType"),
                item.categoryId(),
                ""
        ));
        if (!comboPackage) {
            return List.of();
        }
        List<ZhiyoubaoCredential> credentials =
                new ArrayList<>(zhiyoubaoCredentialsFromTravelers(attributes.get("travelers")));
        if (credentials.isEmpty()) {
            String certificateNo = zhiyoubaoCertificateNo(row, List.of(item));
            String name = firstNonBlank(
                    row.contactName(),
                    valueFromContext(row, "contactName", null),
                    "游客"
            );
            if (StringUtils.hasText(certificateNo)) {
                credentials.add(new ZhiyoubaoCredential(name, "id", certificateNo));
            }
        }
        if (credentials.isEmpty()) {
            throw new BizException("ORDER_TICKET_CERTIFICATE_NO_MISSING", "实名票务履约缺少游玩人证件信息");
        }
        // 实名制按出票数量补齐证件条数；当前小程序套餐常只采一张证件，复用已有证件。
        if (quantity > credentials.size()) {
            ZhiyoubaoCredential seed = credentials.get(credentials.size() - 1);
            while (credentials.size() < quantity) {
                credentials.add(seed);
            }
        }
        return List.copyOf(credentials);
    }

    private List<ZhiyoubaoCredential> zhiyoubaoCredentialsFromTravelers(String travelersJson) {
        if (!StringUtils.hasText(travelersJson)) {
            return List.of();
        }
        try {
            List<Map<String, Object>> travelers = objectMapper.readValue(travelersJson, OBJECT_MAP_LIST_TYPE);
            List<ZhiyoubaoCredential> credentials = new ArrayList<>();
            for (Map<String, Object> traveler : travelers) {
                Map<String, String> fields = toTextMap(traveler);
                String certificateNo = firstNonBlank(
                        fields.get("certificateNo"),
                        fields.get("idCard"),
                        fields.get("idNo"),
                        fields.get("cardNo")
                );
                if (!StringUtils.hasText(certificateNo)) {
                    continue;
                }
                String name = firstNonBlank(fields.get("name"), fields.get("travelerName"), "游客");
                String idType = firstNonBlank(fields.get("idType"), fields.get("certificateType"), "id");
                credentials.add(new ZhiyoubaoCredential(name, idType, certificateNo));
            }
            return credentials;
        } catch (JacksonException exception) {
            // travelers 可能因历史脏数据不可解析；回退到订单级证件，避免阻断出票。
            return List.of();
        }
    }

    private String zhiyoubaoCertificateNo(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        Map<String, String> context = attributesOf(row.contextPayload());
        String certificateNo = firstNonBlank(
                context.get("certificateNo"),
                context.get("idCard"),
                context.get("idNo"),
                context.get("cardNo"),
                ticketCertificateNo(items),
                certificateNoFromTravelerSummary(context.get("travelerSummary")),
                lifecycleMapper.findMemberCertificateNo(
                        firstNonBlank(row.externalUserId(), row.userId()),
                        firstNonBlank(row.contactPhone(), valueFromContext(row, "contactPhone", ""))
                )
        );
        if (!StringUtils.hasText(certificateNo)) {
            throw new BizException("ORDER_TICKET_CERTIFICATE_NO_MISSING", "票务履约缺少身份证号");
        }
        return certificateNo;
    }

    private String ticketCertificateNo(List<OrderLifecycleMapper.OrderItemRow> items) {
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            Map<String, String> attributes = attributesOf(item.attributes());
            String direct = firstNonBlank(
                    attributes.get("certificateNo"),
                    attributes.get("idCard"),
                    attributes.get("idNo"),
                    attributes.get("cardNo"),
                    firstToken(attributes.get("travelerIds"))
            );
            if (StringUtils.hasText(direct)) {
                return direct;
            }
            String travelerCertificateNo = firstTravelerCertificateNo(attributes.get("travelers"));
            if (StringUtils.hasText(travelerCertificateNo)) {
                return travelerCertificateNo;
            }
        }
        return "";
    }

    private String firstTravelerCertificateNo(String travelersJson) {
        if (!StringUtils.hasText(travelersJson)) {
            return "";
        }
        try {
            List<Map<String, Object>> travelers = objectMapper.readValue(travelersJson, OBJECT_MAP_LIST_TYPE);
            for (Map<String, Object> traveler : travelers) {
                Map<String, String> fields = toTextMap(traveler);
                String certificateNo = firstNonBlank(
                        fields.get("certificateNo"),
                        fields.get("idCard"),
                        fields.get("idNo"),
                        fields.get("cardNo")
                );
                if (StringUtils.hasText(certificateNo)) {
                    return certificateNo;
                }
            }
            return "";
        } catch (JacksonException exception) {
            throw new BizException("ORDER_JSON_INVALID", "票务旅客信息 JSON 解析失败");
        }
    }

    private String certificateNoFromTravelerSummary(String travelerSummary) {
        if (!StringUtils.hasText(travelerSummary)) {
            return "";
        }
        String[] parts = travelerSummary.split("[/,，;；|\\s]+");
        for (String part : parts) {
            String text = normalizeBlank(part);
            if (text != null && text.matches("(?i)^[0-9]{17}[0-9X]$")) {
                return text;
            }
        }
        return "";
    }

    private String firstToken(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String[] parts = value.split("[,，;；|\\s]+");
        for (String part : parts) {
            if (StringUtils.hasText(part)) {
                return part.trim();
            }
        }
        return "";
    }

    private Map<String, Object> refundZhiyoubaoBeforePay(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String refundNo
    ) {
        return refundZhiyoubaoBeforePay(row, items, refundNo, Map.of());
    }

    private Map<String, Object> refundZhiyoubaoBeforePay(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String refundNo,
            Map<String, Integer> refundLineQty
    ) {
        if (!"TICKET".equals(row.sceneType())) {
            return Map.of("vendor", "ZHIYOUBAO", "status", "SKIPPED");
        }
        // 年卡已推送智游宝出票，退款时与普通门票一样需要先退智游宝票；仅快速通无智游宝票可退。
        List<OrderLifecycleMapper.OrderItemRow> zhiyoubaoItems = items.stream()
                .filter(item -> !isLocalFastPassItem(item))
                .filter(item -> refundLineQty == null
                        || refundLineQty.isEmpty()
                        || refundLineQty.getOrDefault(item.lineNo(), 0) > 0)
                .toList();
        if (zhiyoubaoItems.isEmpty()) {
            return jsonPayload(
                    "vendor", "LOCAL",
                    "status", "SKIPPED",
                    "reason", "NO_ZHIYOUBAO_TICKET"
            );
        }
        int totalQuantity = zhiyoubaoItems.stream().mapToInt(item -> {
            if (refundLineQty == null || refundLineQty.isEmpty()) {
                return item.quantity();
            }
            return Math.min(item.quantity(), Math.max(refundLineQty.getOrDefault(item.lineNo(), 0), 0));
        }).sum();
        if (zhiyoubaoLinesAlreadyReturned(row.orderNo(), refundLineQty)) {
            // 申请退款时已把智游宝票退掉。审核通过只补退资金，不再按整单数量重发退票。
            return jsonPayload(
                    "vendor", "ZHIYOUBAO",
                    "success", true,
                    "returnTickets", List.of(),
                    "code", "0",
                    "description", "供应商已退票",
                    "fields", Map.of("status", "ALREADY_RETURNED")
            );
        }
        List<ZhiyoubaoReturnTicketItem> returnItems = zhiyoubaoReturnTicketItems(row, totalQuantity, refundLineQty);
        int expectedReturnNum = returnItems.stream().mapToInt(ZhiyoubaoReturnTicketItem::returnNum).sum();
        ZhiyoubaoGatewayResponse orderDetail = queryZhiyoubaoOrderForRefund(row.orderNo());
        int alreadyCheckNum = zhiyoubaoAlreadyCheckNum(orderDetail);
        if (alreadyCheckNum > 0) {
            throw new BizException(
                    "ORDER_ZHIYOUBAO_ALREADY_VERIFIED",
                    "智游宝门票已核销，不允许退款"
            );
        }
        if (zhiyoubaoReturnedEnough(orderDetail, expectedReturnNum)) {
            return jsonPayload(
                    "vendor", "ZHIYOUBAO",
                    "success", true,
                    "returnTickets", returnItems.stream()
                            .map(item -> jsonPayload("orderCode", item.orderCode(), "returnNum", item.returnNum()))
                            .toList(),
                    "code", "0",
                    "description", "供应商已退票",
                    "fields", Map.of("status", "ALREADY_RETURNED")
            );
        }
        ZhiyoubaoGatewayResponse response = returnZhiyoubaoTickets(returnItems, refundNo);
        if (!response.success()) {
            if (zhiyoubaoReturnedEnough(row.orderNo(), expectedReturnNum)) {
                response = new ZhiyoubaoGatewayResponse(
                        response.transactionName(),
                        "0",
                        "供应商已退票",
                        response.rawXml(),
                        Map.of("status", "ALREADY_RETURNED", "originalCode", response.code())
                );
            }
        }
        if (!response.success()) {
            throw new BizException("ORDER_ZHIYOUBAO_RETURN_REJECTED",
                    firstNonBlank(response.description(), "智游宝退票失败"));
        }
        return jsonPayload(
                "vendor", "ZHIYOUBAO",
                "success", response.success(),
                "returnTickets", returnItems.stream()
                        .map(item -> jsonPayload("orderCode", item.orderCode(), "returnNum", item.returnNum()))
                        .toList(),
                "code", response.code(),
                "description", response.description(),
                "fields", response.fields() == null ? Map.of() : response.fields()
        );
    }

    private Map<String, Object> refundZhiyoubaoIgnoringFailure(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String refundNo,
            OrderRefundSource refundSource
    ) {
        return refundZhiyoubaoIgnoringFailure(row, items, refundNo, refundSource, Map.of());
    }

    private Map<String, Object> refundZhiyoubaoIgnoringFailure(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String refundNo,
            OrderRefundSource refundSource,
            Map<String, Integer> refundLineQty
    ) {
        try {
            Map<String, Object> result = new LinkedHashMap<>(
                    refundZhiyoubaoBeforePay(row, items, refundNo, refundLineQty)
            );
            result.putIfAbsent("status", Boolean.TRUE.equals(result.get("success")) ? "SUCCESS" : "SKIPPED");
            result.put("refundSource", refundSource.code());
            result.put("refundSourceDisplay", refundSource.displayName());
            return result;
        } catch (RuntimeException exception) {
            if (refundSource != OrderRefundSource.ADMIN && refundSource != OrderRefundSource.MINI_PROGRAM) {
                throw exception;
            }
            String errorMessage = firstNonBlank(exception.getMessage(), "智游宝退票失败");
            String errorCode = exception instanceof BizException bizException
                    ? bizException.code()
                    : exception.getClass().getSimpleName();
            log.warn("order.zhiyoubao.refund.ignored orderNo={} refundNo={} refundSource={} errorCode={} error={}",
                    row.orderNo(), refundNo, refundSource.code(), errorCode, errorMessage);
            return jsonPayload(
                    "vendor", "ZHIYOUBAO",
                    "status", "IGNORED",
                    "success", false,
                    "ignored", true,
                    "refundNo", refundNo,
                    "refundSource", refundSource.code(),
                    "refundSourceDisplay", refundSource.displayName(),
                    "errorCode", errorCode,
                    "error", errorMessage
            );
        }
    }

    private void returnZhiyoubaoAfterRefundApplicationCommit(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String applicationNo,
            OrderRefundSource refundSource,
            Map<String, Integer> refundLineQty
    ) {
        Runnable returnTicket = () -> {
            Map<String, Object> result = refundZhiyoubaoIgnoringFailure(
                    row,
                    items,
                    applicationNo,
                    refundSource,
                    refundLineQty
            );
            log.info("order.zhiyoubao.refund-application.return orderNo={} applicationNo={} status={} success={}",
                    row.orderNo(), applicationNo, result.get("status"), result.get("success"));
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    returnTicket.run();
                }
            });
            return;
        }
        returnTicket.run();
    }

    private ZhiyoubaoGatewayResponse returnZhiyoubaoTickets(
            List<ZhiyoubaoReturnTicketItem> returnItems,
            String refundNo
    ) {
        if (returnItems.size() == 1) {
            return returnSingleZhiyoubaoTicket(returnItems.get(0), refundNo);
        }
        ZhiyoubaoGatewayResponse batchResponse = thirdPartyService.batchReturnZhiyoubaoTickets(returnItems);
        if (batchResponse.success() || !shouldFallbackSingleZhiyoubaoReturn(batchResponse)) {
            return batchResponse;
        }
        log.warn("order.zhiyoubao.batch-return.fallback refundNo={} code={} description={}",
                refundNo, batchResponse.code(), batchResponse.description());
        ZhiyoubaoGatewayResponse lastResponse = batchResponse;
        for (ZhiyoubaoReturnTicketItem item : returnItems) {
            lastResponse = returnSingleZhiyoubaoTicket(item, refundNo);
            if (!lastResponse.success()) {
                return lastResponse;
            }
        }
        return lastResponse;
    }

    private boolean shouldFallbackSingleZhiyoubaoReturn(ZhiyoubaoGatewayResponse response) {
        if (response == null) {
            return false;
        }
        return "1015".equals(response.code()) || "其他错误".equals(response.description());
    }

    private ZhiyoubaoGatewayResponse returnSingleZhiyoubaoTicket(
            ZhiyoubaoReturnTicketItem item,
            String refundNo
    ) {
        return thirdPartyService.returnZhiyoubaoTicket(new ZhiyoubaoReturnTicketRequest(
                item.orderCode(),
                item.returnNum(),
                refundNo
        ));
    }

    private List<ZhiyoubaoReturnTicketItem> zhiyoubaoReturnTicketItems(
            OrderLifecycleMapper.OrderRow row,
            int totalQuantity
    ) {
        return zhiyoubaoReturnTicketItems(row, totalQuantity, Map.of());
    }

    private List<ZhiyoubaoReturnTicketItem> zhiyoubaoReturnTicketItems(
            OrderLifecycleMapper.OrderRow row,
            int totalQuantity,
            Map<String, Integer> refundLineQty
    ) {
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                row.orderNo(),
                "TICKET",
                "ZHIYOUBAO"
        );
        Map<String, Integer> remainingByLine = new LinkedHashMap<>(
                refundLineQty == null ? Map.of() : refundLineQty
        );
        boolean selective = remainingByLine.values().stream().anyMatch(qty -> qty != null && qty > 0);
        Map<String, Integer> returnItemMap = new LinkedHashMap<>();
        Map<String, Integer> aggregateQuantityMap = new LinkedHashMap<>();
        Map<String, Integer> aggregateUsedNumMap = new LinkedHashMap<>();
        List<OrderLifecycleMapper.FulfillmentRow> candidates = fulfillments.stream()
                .filter(fulfillment -> fulfillment != null
                        && !isFailedTicketFulfillment(fulfillment)
                        && !"REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus())))
                .toList();
        int defaultReturnNum = candidates.size() == 1 && !selective ? Math.max(totalQuantity, 1) : 1;
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : candidates) {
            String lineNo = firstNonBlank(fulfillment.lineNo());
            int returnNum = zhiyoubaoReturnNum(fulfillment, defaultReturnNum);
            if (selective) {
                int remaining = remainingByLine.getOrDefault(lineNo, 0);
                if (remaining <= 0) {
                    continue;
                }
                // 聚合履约 payload 常带 totalNum=整行张数；部分退必须按所选数量封顶。
                returnNum = Math.min(returnNum, remaining);
                if (returnNum <= 0) {
                    continue;
                }
                remainingByLine.put(lineNo, remaining - returnNum);
            }
            if (returnNum <= 0) {
                continue;
            }
            Map<String, String> fields = voucherFields(payloadMapOf(fulfillment.voucherPayload()));
            // 优先子单号/履约 vendorOrderNo；智游宝内部纯数字凭证号不能作为退票 orderCode。
            String orderCode = zhiyoubaoReturnOrderCode(fulfillment, fields);
            if (StringUtils.hasText(orderCode)) {
                returnItemMap.merge(orderCode, returnNum, Integer::sum);
                int aggregateQuantity = parseNonNegativeInt(firstField(fields, "aggregateQuantity"), 0);
                if (aggregateQuantity > 1) {
                    aggregateQuantityMap.merge(orderCode, aggregateQuantity, Math::max);
                    int aggregateUsedNum = parseNonNegativeInt(
                            firstField(fields, "groupUsedNum", "usedNum", "useNum", "alreadyCheckNum", "checkedNum"),
                            0
                    );
                    aggregateUsedNumMap.merge(orderCode, aggregateUsedNum, Math::max);
                }
            }
        }
        if (!returnItemMap.isEmpty()) {
            return returnItemMap.entrySet().stream()
                    .map(entry -> {
                        int aggregateQuantity = aggregateQuantityMap.getOrDefault(entry.getKey(), 0);
                        int returnNum = entry.getValue();
                        if (aggregateQuantity > 1) {
                            int aggregateUsedNum = aggregateUsedNumMap.getOrDefault(entry.getKey(), 0);
                            returnNum = Math.min(returnNum, Math.max(aggregateQuantity - aggregateUsedNum, 0));
                        }
                        return new ZhiyoubaoReturnTicketItem(entry.getKey(), returnNum);
                    })
                    .filter(item -> item.returnNum() > 0)
                    .toList();
        }
        if (selective && totalQuantity <= 0) {
            return List.of();
        }
        return List.of(new ZhiyoubaoReturnTicketItem(row.orderNo(), Math.max(totalQuantity, 1)));
    }

    /**
     * 智游宝退票 orderCode：优先业务子单号，避免把纯数字凭证号（voucherCode）误当成订单号。
     */
    private String zhiyoubaoReturnOrderCode(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, String> fields
    ) {
        String scenicOrSub = firstNonBlank(
                firstField(fields, "scenicThirdCode", "subOrderCode", "subOrderNo", "familyThirdCode")
        );
        if (StringUtils.hasText(scenicOrSub) && !isLikelyZhiyoubaoInternalVoucherCode(scenicOrSub)) {
            return scenicOrSub;
        }
        String vendorOrderNo = firstNonBlank(fulfillment.vendorOrderNo());
        if (StringUtils.hasText(vendorOrderNo) && !isLikelyZhiyoubaoInternalVoucherCode(vendorOrderNo)) {
            return vendorOrderNo;
        }
        String ticketOrVoucher = firstNonBlank(
                firstField(fields, "ticketCode", "voucherCode", "couponCode"),
                fulfillment.voucherCode()
        );
        if (StringUtils.hasText(ticketOrVoucher) && !isLikelyZhiyoubaoInternalVoucherCode(ticketOrVoucher)) {
            return ticketOrVoucher;
        }
        return firstNonBlank(
                scenicOrSub,
                vendorOrderNo,
                ticketOrVoucher,
                fulfillment.lineNo(),
                firstField(fields, "orderCode", "orderNo")
        );
    }

    private boolean isLikelyZhiyoubaoInternalVoucherCode(String orderCode) {
        String text = firstNonBlank(orderCode).trim();
        return text.matches("\\d{12,}");
    }

    private boolean zhiyoubaoLinesAlreadyReturned(String orderNo, Map<String, Integer> refundLineQty) {
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                "ZHIYOUBAO"
        );
        if (fulfillments == null || fulfillments.isEmpty()) {
            return false;
        }
        boolean selective = refundLineQty != null
                && refundLineQty.values().stream().anyMatch(qty -> qty != null && qty > 0);
        boolean sawLine = false;
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            if (fulfillment == null || isFailedTicketFulfillment(fulfillment)) {
                continue;
            }
            String lineNo = firstNonBlank(fulfillment.lineNo());
            if (selective && refundLineQty.getOrDefault(lineNo, 0) <= 0) {
                continue;
            }
            sawLine = true;
            if (!"REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus()))) {
                return false;
            }
        }
        return sawLine;
    }

    private boolean zhiyoubaoReturnedEnough(String orderNo, int expectedReturnNum) {
        if (expectedReturnNum <= 0) {
            return false;
        }
        try {
            ZhiyoubaoGatewayResponse response = thirdPartyService.queryZhiyoubaoOrder(orderNo);
            if (response == null || !response.success()) {
                return false;
            }
            int returnedNum = sumXmlIntValues(response.rawXml(), "returnNum");
            boolean enough = returnedNum >= expectedReturnNum;
            if (enough) {
                log.info("order.zhiyoubao.return.already-completed orderNo={} expectedReturnNum={} returnedNum={}",
                        orderNo, expectedReturnNum, returnedNum);
            }
            return enough;
        } catch (RuntimeException exception) {
            log.warn("order.zhiyoubao.query-returned-num.failed orderNo={} error={}",
                    orderNo, exception.getMessage());
            return false;
        }
    }

    private ZhiyoubaoGatewayResponse queryZhiyoubaoOrderForRefund(String orderNo) {
        ZhiyoubaoGatewayResponse response;
        try {
            response = thirdPartyService.queryZhiyoubaoOrder(orderNo);
        } catch (RuntimeException exception) {
            throw new BizException(
                    "ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED",
                    "智游宝门票状态查询失败，请稍后重试"
            );
        }
        if (response == null || !response.success()) {
            throw new BizException(
                    "ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED",
                    firstNonBlank(response == null ? null : response.description(), "智游宝门票状态查询失败，请稍后重试")
            );
        }
        return response;
    }

    private int zhiyoubaoAlreadyCheckNum(ZhiyoubaoGatewayResponse response) {
        Map<String, String> fields = response.fields() == null ? Map.of() : response.fields();
        int fieldValue = parseNonNegativeInt(
                firstField(fields, "alreadyCheckNum", "usedNum", "useNum", "checkedNum", "checkNum"),
                0
        );
        return Math.max(fieldValue, sumXmlIntValues(response.rawXml(), "alreadyCheckNum"));
    }

    private boolean zhiyoubaoReturnedEnough(ZhiyoubaoGatewayResponse response, int expectedReturnNum) {
        if (response == null || expectedReturnNum <= 0) {
            return false;
        }
        Map<String, String> fields = response.fields() == null ? Map.of() : response.fields();
        int fieldValue = parseNonNegativeInt(
                firstField(fields, "returnNum", "retreatNum", "refundNum"),
                0
        );
        return Math.max(fieldValue, sumXmlIntValues(response.rawXml(), "returnNum")) >= expectedReturnNum;
    }

    private int sumXmlIntValues(String xml, String tagName) {
        if (!StringUtils.hasText(xml) || !StringUtils.hasText(tagName)) {
            return 0;
        }
        Matcher matcher = Pattern.compile("<" + tagName + ">(\\d+)</" + tagName + ">").matcher(xml);
        int sum = 0;
        while (matcher.find()) {
            sum += parseNonNegativeInt(matcher.group(1), 0);
        }
        return sum;
    }

    private int zhiyoubaoReturnNum(OrderLifecycleMapper.FulfillmentRow fulfillment, int defaultTotalNum) {
        if (!"ZHIYOUBAO".equalsIgnoreCase(fulfillment.vendor())) {
            return 0;
        }
        String status = firstNonBlank(fulfillment.fulfillmentStatus()).toUpperCase(Locale.ROOT);
        if (List.of("REFUNDED", "CANCELED", "VOIDED", "EXPIRED", "FAILED").contains(status)) {
            return 0;
        }
        Map<String, String> fields = voucherFields(payloadMapOf(fulfillment.voucherPayload()));
        int totalNum = parseNonNegativeInt(
                firstField(fields, "totalNum", "quantity", "needCheckNum"),
                Math.max(defaultTotalNum, 1)
        );
        int usedNum = parseNonNegativeInt(firstField(fields, "usedNum", "useNum", "alreadyCheckNum", "checkedNum"), 0);
        return Math.max(totalNum - usedNum, 0);
    }

    private Map<String, Object> refundShendaAfterPay(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String refundNo,
            long refundAmountCent
    ) {
        return uploadShendaBillOrCompensate(row, items, "shenda.refundBill", refundNo, refundAmountCent, true);
    }

    private boolean requiresShendaBill(OrderLifecycleMapper.OrderRow row) {
        return row != null && "MALL".equalsIgnoreCase(row.sceneType());
    }

    private Map<String, Object> uploadShendaBillOrFail(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String operation,
            String billNo,
            long amountCent,
            boolean refund
    ) {
        return uploadShendaBill(row, items, operation, billNo, amountCent, refund, true);
    }

    private Map<String, Object> uploadShendaBillOrCompensate(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String operation,
            String billNo,
            long amountCent,
            boolean refund
    ) {
        return uploadShendaBill(row, items, operation, billNo, amountCent, refund, false);
    }

    private Map<String, Object> uploadShendaBill(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String operation,
            String billNo,
            long amountCent,
            boolean refund,
            boolean failAfterCompensation
    ) {
        ShendaBillUploadRequest request = shendaBillRequest(row, items, billNo, amountCent, refund);
        ShendaMobileApiResponse response = null;
        try {
            response = thirdPartyService.uploadShendaBill(request);
            if (!shendaAccepted(response)) {
                throw new BizException("ORDER_SHENDA_BILL_REJECTED",
                        shendaErrorMessage(response));
            }
            Map<String, Object> payload = shendaPayload(response);
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    refund ? "SHENDA_REFUND_UPLOADED" : "SHENDA_ORDER_UPLOADED",
                    row.orderStatus(),
                    row.orderStatus(),
                    "SYSTEM",
                    "thirdparty-service",
                    toJson(payload)
            );
            return payload;
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "深大单据上报失败");
            Map<String, Object> requestPayload = shendaRequestPayload(request);
            Map<String, Object> responsePayload = response == null
                    ? null
                    : jsonPayload("vendor", "SHENDA", "status", "REJECTED", "fields", response.fields());
            recordThirdPartyCompensation(row, "SHENDA", operation, billNo, requestPayload, responsePayload, errorMessage);
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    refund ? "SHENDA_REFUND_COMPENSATION_REQUIRED" : "SHENDA_ORDER_COMPENSATION_REQUIRED",
                    row.orderStatus(),
                    row.orderStatus(),
                    "SYSTEM",
                    "order-service",
                    toJson(jsonPayload(
                            "vendor", "SHENDA",
                            "operation", operation,
                            "billNo", billNo,
                            "error", errorMessage
                    ))
            );
            log.error("order.shenda.compensation.required orderNo={} operation={} billNo={} error={}",
                    row.orderNo(), operation, billNo, errorMessage, exception);
            if (failAfterCompensation) {
                throw exception;
            }
            return jsonPayload(
                    "vendor", "SHENDA",
                    "operation", operation,
                    "status", "PENDING_COMPENSATION",
                    "billNo", billNo,
                    "error", errorMessage
            );
        }
    }

    private void markMallShendaUploadFailed(
            OrderLifecycleMapper.OrderRow row,
            String fulfillmentNo,
            String errorMessage
    ) {
        String resolvedError = firstNonBlank(errorMessage, "深大单据上报失败");
        Map<String, Object> payload = jsonPayload(
                "vendor", "SHENDA",
                "operation", "shenda.uploadBill",
                "status", "FAILED",
                "error", resolvedError
        );
        lifecycleMapper.updateFulfillment(
                fulfillmentNo,
                "FAILED",
                row.orderNo(),
                null,
                toJson(payload),
                resolvedError
        );
        lifecycleMapper.updateStatus(
                row.orderNo(),
                MALL_SHENDA_FAILURE_ACTIVE_STATUSES,
                "FULFILLING",
                "FAILED",
                null,
                null
        );
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "SHENDA_ORDER_UPLOAD_FAILED",
                "FULFILLING",
                "FULFILLING",
                "SYSTEM",
                "order-service",
                toJson(payload)
        );
    }

    private void refundAfterMallShendaUploadFailure(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String shendaError
    ) {
        String resolvedError = firstNonBlank(shendaError, "深大单据上报失败");
        Map<String, Object> thirdpartyPayload = jsonPayload(
                "vendor", "SHENDA",
                "status", "ORDER_UPLOAD_FAILED",
                "error", resolvedError
        );
        if (isPaymentBypassed(row)) {
            lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("LOCKED", "CONFIRMED"), "RELEASED",
                    "SHENDA_ORDER_UPLOAD_FAILED_PAYMENT_BYPASSED");
            lifecycleMapper.updateStatus(
                    row.orderNo(),
                    MALL_SHENDA_FAILURE_ACTIVE_STATUSES,
                    "CLOSED",
                    "FAILED",
                    null,
                    null
            );
            refundReturnPromotionQuietly(
                    row.userId(),
                    row.orderNo(),
                    null,
                    row.payableAmountCent(),
                    "SHENDA_ORDER_UPLOAD_FAILED_PAYMENT_BYPASSED"
            );
            decreaseMallProductSalesIfNeeded(row, items);
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "SHENDA_ORDER_UPLOAD_FAILED_PAYMENT_BYPASSED",
                    "FULFILLING",
                    "CLOSED",
                    "SYSTEM",
                    "order-service",
                    toJson(thirdpartyPayload)
            );
            return;
        }
        String refundNo = nextBusinessNo("RF");
        lifecycleMapper.insertRefund(
                refundNo,
                row.orderNo(),
                row.payNo(),
                row.sceneType(),
                row.payableAmountCent(),
                "PROCESSING",
                "SHENDA_ORDER_UPLOAD_FAILED",
                toJson(List.of()),
                toJson(thirdpartyPayload)
        );
        try {
            Map<String, Object> payRefund = requireOk(payClient.refund(Map.of(
                    "refundNo", refundNo,
                    "orderNo", row.orderNo(),
                    "payNo", required(row.payNo(), "payNo"),
                    "amountCent", row.payableAmountCent(),
                    "reason", "SHENDA_ORDER_UPLOAD_FAILED"
            )), "PAY_REFUND_FAILED");
            payRefund = confirmPayRefundIfProcessing(refundNo, payRefund);
            Map<String, Object> refundPayload = new LinkedHashMap<>();
            refundPayload.put("thirdparty", thirdpartyPayload);
            refundPayload.put("pay", payRefund);
            refundPayload.put("shenda", refundShendaAfterPay(row, items, refundNo, row.payableAmountCent()));
            String payRefundStatus = payRefundStatus(payRefund);
            if (!payRefundSucceeded(payRefundStatus)) {
                lifecycleMapper.updateRefund(
                        refundNo,
                        payRefundFailed(payRefundStatus) ? "FAILED" : "PROCESSING",
                        textOptional(payRefund, "payRefundNo").orElse(refundNo),
                        toJson(refundPayload),
                        payRefundFailed(payRefundStatus) ? "支付退款失败" : null
                );
                if (!payRefundFailed(payRefundStatus)) {
                    lifecycleMapper.updateStatus(
                            row.orderNo(),
                            MALL_SHENDA_FAILURE_ACTIVE_STATUSES,
                            "REFUNDING",
                            "FAILED",
                            "PROCESSING",
                            null
                    );
                }
                lifecycleMapper.insertStatusEvent(
                        row.orderNo(),
                        payRefundFailed(payRefundStatus)
                                ? "PAY_REFUND_COMPENSATION_REQUIRED"
                                : "AUTO_REFUND_AFTER_SHENDA_UPLOAD_PROCESSING",
                        "FULFILLING",
                        payRefundFailed(payRefundStatus) ? "FULFILLING" : "REFUNDING",
                        "SYSTEM",
                        "order-service",
                        toJson(Map.of(
                                "refundNo", refundNo,
                                "shendaError", resolvedError,
                                "payRefundStatus", payRefundStatus
                        ))
                );
                if (payRefundFailed(payRefundStatus)) {
                    log.error("order.shenda.upload.failed.refund.compensation.required orderNo={} refundNo={} payRefundStatus={}",
                            row.orderNo(), refundNo, payRefundStatus);
                }
                return;
            }
            lifecycleMapper.updateRefund(
                    refundNo,
                    "SUCCESS",
                    textOptional(payRefund, "payRefundNo").orElse(refundNo),
                    toJson(refundPayload),
                    null
            );
            lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("LOCKED", "CONFIRMED"), "REFUNDED",
                    "SHENDA_ORDER_UPLOAD_FAILED");
            lifecycleMapper.updateStatus(
                    row.orderNo(),
                    MALL_SHENDA_FAILURE_ACTIVE_STATUSES,
                    "REFUNDED",
                    "FAILED",
                    "REFUNDED",
                    null
            );
            decreaseMallProductSalesIfNeeded(row, items);
            refundReturnPromotionQuietly(
                    row.userId(),
                    row.orderNo(),
                    refundNo,
                    row.payableAmountCent(),
                    "SHENDA_ORDER_UPLOAD_FAILED"
            );
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "AUTO_REFUND_AFTER_SHENDA_UPLOAD_FAILED",
                    "FULFILLING",
                    "REFUNDED",
                    "SYSTEM",
                    "order-service",
                    toJson(Map.of("refundNo", refundNo, "shendaError", resolvedError))
            );
            publishRefundSucceededAfterCommit(row, refundNo, row.payableAmountCent(), "REFUNDED", refundPayload);
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "支付退款失败");
            lifecycleMapper.updateRefund(refundNo, "FAILED", null, toJson(thirdpartyPayload), errorMessage);
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "PAY_REFUND_COMPENSATION_REQUIRED",
                    "FULFILLING",
                    "FULFILLING",
                    "SYSTEM",
                    "order-service",
                    toJson(Map.of("refundNo", refundNo, "shendaError", resolvedError, "error", errorMessage))
            );
            log.error("order.shenda.upload.failed.refund.compensation.required orderNo={} refundNo={} error={}",
                    row.orderNo(), refundNo, errorMessage, exception);
        }
    }

    private void markTicketIssueFailed(
            OrderLifecycleMapper.OrderRow row,
            String fulfillmentNo,
            ZhiyoubaoGatewayResponse response,
            String errorMessage
    ) {
        lifecycleMapper.updateFulfillment(
                fulfillmentNo,
                "FAILED",
                row.orderNo(),
                null,
                toJson(jsonPayload(
                        "code", response == null ? "" : response.code(),
                        "description", response == null ? errorMessage : response.description(),
                        "fields", response == null || response.fields() == null ? Map.of() : response.fields()
                )),
                firstNonBlank(errorMessage, "智游宝出票失败")
        );
        lifecycleMapper.updateStatus(
                row.orderNo(),
                TICKET_ISSUE_FAILURE_ACTIVE_STATUSES,
                "FULFILLING",
                "FAILED",
                null,
                null
        );
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "ZHIYOUBAO_TICKET_ISSUE_FAILED",
                "PAID",
                "FULFILLING",
                "SYSTEM",
                "thirdparty-service",
                toJson(jsonPayload(
                        "vendor", "ZHIYOUBAO",
                        "success", false,
                        "error", firstNonBlank(errorMessage, "智游宝出票失败")
                ))
        );
    }

    /**
     * 年卡订单推送智游宝失败触发整单退款时，同步关闭已生成的本地年卡资产，
     * 避免出现"订单已退款但年卡资产仍待激活"的悬挂数据。
     * 非年卡订单两个 UPDATE 都是 0 行，对普通门票/快速通无副作用。
     */
    private void refundAnnualCardAssetsAfterIssueFailure(String orderNo) {
        OffsetDateTime now = OffsetDateTime.now();
        int refundedAssets = lifecycleMapper.updateAnnualCardsRefunded(orderNo, "order-service", now);
        int failedFulfillments = lifecycleMapper.failAnnualCardAssetFulfillments(orderNo, "order-service", now);
        if (refundedAssets > 0 || failedFulfillments > 0) {
            log.info("order.ticket.issue.failed.annual-card.refunded orderNo={} refundedAssets={} failedFulfillments={}",
                    orderNo, refundedAssets, failedFulfillments);
        }
    }

    private void refundAfterTicketIssueFailure(OrderLifecycleMapper.OrderRow row, String issueError) {
        Map<String, Object> thirdpartyPayload = jsonPayload(
                "vendor", "ZHIYOUBAO",
                "status", "ISSUE_FAILED",
                "error", firstNonBlank(issueError, "智游宝出票失败")
        );
        refundAnnualCardAssetsAfterIssueFailure(row.orderNo());
        if (isPaymentBypassed(row)) {
            lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("LOCKED", "CONFIRMED"), "RELEASED",
                    "ZHIYOUBAO_ISSUE_FAILED_PAYMENT_BYPASSED");
            lifecycleMapper.updateStatus(
                    row.orderNo(),
                    TICKET_ISSUE_FAILURE_ACTIVE_STATUSES,
                    "CLOSED",
                    "FAILED",
                    null,
                    null
            );
            refundReturnPromotionQuietly(
                    row.userId(),
                    row.orderNo(),
                    null,
                    row.payableAmountCent(),
                    "ZHIYOUBAO_ISSUE_FAILED_PAYMENT_BYPASSED"
            );
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "TICKET_ISSUE_FAILED_PAYMENT_BYPASSED",
                    "FULFILLING",
                    "CLOSED",
                    "SYSTEM",
                    "order-service",
                    toJson(thirdpartyPayload)
            );
            return;
        }
        String refundNo = nextBusinessNo("RF");
        lifecycleMapper.insertRefund(
                refundNo,
                row.orderNo(),
                row.payNo(),
                row.sceneType(),
                row.payableAmountCent(),
                "PROCESSING",
                "ZHIYOUBAO_ISSUE_FAILED",
                toJson(List.of()),
                toJson(thirdpartyPayload)
        );
        try {
            Map<String, Object> payRefund = requireOk(payClient.refund(Map.of(
                    "refundNo", refundNo,
                    "orderNo", row.orderNo(),
                    "payNo", required(row.payNo(), "payNo"),
                    "amountCent", row.payableAmountCent(),
                    "reason", "ZHIYOUBAO_ISSUE_FAILED"
            )), "PAY_REFUND_FAILED");
            // 出票失败自动退款：同步多等一会；仍 PROCESSING 则提交后继续异步收尾，避免卡在退款中。
            payRefund = confirmPayRefundIfProcessing(refundNo, payRefund, 20, 1500L);
            Map<String, Object> refundPayload = Map.of("thirdparty", thirdpartyPayload, "pay", payRefund);
            String payRefundStatus = payRefundStatus(payRefund);
            if (!payRefundSucceeded(payRefundStatus)) {
                lifecycleMapper.updateRefund(
                        refundNo,
                        payRefundFailed(payRefundStatus) ? "FAILED" : "PROCESSING",
                        textOptional(payRefund, "payRefundNo").orElse(refundNo),
                        toJson(refundPayload),
                        payRefundFailed(payRefundStatus) ? "支付退款失败" : null
                );
                if (!payRefundFailed(payRefundStatus)) {
                    lifecycleMapper.updateStatus(
                            row.orderNo(),
                            TICKET_ISSUE_FAILURE_ACTIVE_STATUSES,
                            "REFUNDING",
                            "FAILED",
                            "PROCESSING",
                            null
                    );
                    scheduleTicketIssueFailureRefundFollowUp(row.orderNo(), refundNo, thirdpartyPayload);
                }
                lifecycleMapper.insertStatusEvent(
                        row.orderNo(),
                        payRefundFailed(payRefundStatus)
                                ? "PAY_REFUND_COMPENSATION_REQUIRED"
                                : "AUTO_REFUND_AFTER_TICKET_ISSUE_PROCESSING",
                        "FULFILLING",
                        payRefundFailed(payRefundStatus) ? "FULFILLING" : "REFUNDING",
                        "SYSTEM",
                        "order-service",
                        toJson(Map.of(
                                "refundNo", refundNo,
                                "issueError", firstNonBlank(issueError, ""),
                                "payRefundStatus", payRefundStatus
                        ))
                );
                if (payRefundFailed(payRefundStatus)) {
                    log.error("order.ticket.issue.failed.refund.compensation.required orderNo={} refundNo={} payRefundStatus={}",
                            row.orderNo(), refundNo, payRefundStatus);
                }
                return;
            }
            completeTicketIssueFailureRefund(row, refundNo, thirdpartyPayload, payRefund, issueError);
        } catch (RuntimeException exception) {
            String errorMessage = firstNonBlank(exception.getMessage(), "支付退款失败");
            lifecycleMapper.updateRefund(refundNo, "FAILED", null, toJson(thirdpartyPayload), errorMessage);
            lifecycleMapper.insertStatusEvent(
                    row.orderNo(),
                    "PAY_REFUND_COMPENSATION_REQUIRED",
                    "FULFILLING",
                    "FULFILLING",
                    "SYSTEM",
                    "order-service",
                    toJson(Map.of("refundNo", refundNo, "error", errorMessage))
            );
            log.error("order.ticket.issue.failed.refund.compensation.required orderNo={} refundNo={} error={}",
                    row.orderNo(), refundNo, errorMessage, exception);
        }
    }

    private void completeTicketIssueFailureRefund(
            OrderLifecycleMapper.OrderRow row,
            String refundNo,
            Map<String, Object> thirdpartyPayload,
            Map<String, Object> payRefund,
            String issueError
    ) {
        Map<String, Object> refundPayload = Map.of("thirdparty", thirdpartyPayload, "pay", payRefund);
        lifecycleMapper.updateRefund(
                refundNo,
                "SUCCESS",
                textOptional(payRefund, "payRefundNo").orElse(refundNo),
                toJson(refundPayload),
                null
        );
        lifecycleMapper.updateInventoryLocks(row.orderNo(), List.of("LOCKED", "CONFIRMED"), "REFUNDED",
                "ZHIYOUBAO_ISSUE_FAILED");
        lifecycleMapper.updateStatus(
                row.orderNo(),
                TICKET_ISSUE_FAILURE_ACTIVE_STATUSES,
                "REFUNDED",
                "FAILED",
                "REFUNDED",
                null
        );
        refundReturnPromotionQuietly(
                row.userId(),
                row.orderNo(),
                refundNo,
                row.payableAmountCent(),
                "ZHIYOUBAO_ISSUE_FAILED"
        );
        lifecycleMapper.insertStatusEvent(
                row.orderNo(),
                "AUTO_REFUND_AFTER_TICKET_ISSUE_FAILED",
                row.orderStatus(),
                "REFUNDED",
                "SYSTEM",
                "order-service",
                toJson(Map.of("refundNo", refundNo, "issueError", firstNonBlank(issueError, "")))
        );
        publishRefundSucceededAfterCommit(row, refundNo, row.payableAmountCent(), "REFUNDED", refundPayload);
    }

    private void scheduleTicketIssueFailureRefundFollowUp(
            String orderNo,
            String refundNo,
            Map<String, Object> thirdpartyPayload
    ) {
        Runnable followUp = () -> {
            try {
                Map<String, Object> seed = new LinkedHashMap<>();
                seed.put("refundNo", refundNo);
                seed.put("refundStatus", "PROCESSING");
                Map<String, Object> payRefund = confirmPayRefundIfProcessing(refundNo, seed, 60, 2000L);
                if (!payRefundSucceeded(payRefundStatus(payRefund))) {
                    log.error("order.ticket.issue.failed.refund.followup.timeout orderNo={} refundNo={} status={}",
                            orderNo, refundNo, payRefundStatus(payRefund));
                    return;
                }
                OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(orderNo);
                if (row == null) {
                    return;
                }
                if (isRefundingOrRefunded(row) && "REFUNDED".equalsIgnoreCase(row.orderStatus())) {
                    return;
                }
                completeTicketIssueFailureRefund(
                        row,
                        refundNo,
                        thirdpartyPayload == null ? Map.of() : thirdpartyPayload,
                        payRefund,
                        textValue(thirdpartyPayload == null ? null : thirdpartyPayload.get("error"))
                );
                log.info("order.ticket.issue.failed.refund.followup.completed orderNo={} refundNo={}",
                        orderNo, refundNo);
            } catch (RuntimeException exception) {
                log.error("order.ticket.issue.failed.refund.followup.failed orderNo={} refundNo={} error={}",
                        orderNo, refundNo, exception.getMessage(), exception);
            }
        };
        startDaemonAfterCommit(followUp, "ticket-issue-refund-" + refundNo);
    }

    private void scheduleProcessingRefundFollowUp(String orderNo, String refundNo) {
        Runnable followUp = () -> {
            try {
                Map<String, Object> seed = new LinkedHashMap<>();
                seed.put("refundNo", refundNo);
                seed.put("refundStatus", "PROCESSING");
                Map<String, Object> payRefund = confirmPayRefundIfProcessing(refundNo, seed, 60, 2000L);
                if (!payRefundSucceeded(payRefundStatus(payRefund))) {
                    log.warn("order.refund.followup.still-processing orderNo={} refundNo={} status={}",
                            orderNo, refundNo, payRefundStatus(payRefund));
                    return;
                }
                OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderForUpdate(orderNo);
                if (row == null || isOrderRefundMoneySettled(row)) {
                    return;
                }
                OrderLifecycleMapper.RefundRow refund = lifecycleMapper.findLatestRefund(orderNo);
                if (refund == null || !Objects.equals(refund.refundNo(), refundNo)) {
                    return;
                }
                if ("SUCCESS".equalsIgnoreCase(firstNonBlank(refund.refundStatus()))) {
                    completeProcessingRefund(row, refund, payRefund);
                    return;
                }
                if (!List.of("REQUESTED", "PROCESSING").contains(
                        firstNonBlank(refund.refundStatus()).toUpperCase(Locale.ROOT))) {
                    return;
                }
                completeProcessingRefund(row, refund, payRefund);
                log.info("order.refund.followup.completed orderNo={} refundNo={}", orderNo, refundNo);
            } catch (RuntimeException exception) {
                log.error("order.refund.followup.failed orderNo={} refundNo={} error={}",
                        orderNo, refundNo, exception.getMessage(), exception);
            }
        };
        startDaemonAfterCommit(followUp, "order-refund-followup-" + refundNo);
    }

    private void startDaemonAfterCommit(Runnable followUp, String threadName) {
        Runnable starter = () -> {
            Thread worker = new Thread(followUp, threadName);
            worker.setDaemon(true);
            worker.start();
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    starter.run();
                }
            });
            return;
        }
        starter.run();
    }

    private boolean isPaymentBypassed(OrderLifecycleMapper.OrderRow row) {
        return row != null
                && StringUtils.hasText(row.payNo())
                && row.payNo().startsWith(BYPASS_PAYMENT_PAY_NO_PREFIX);
    }

    private boolean isZeroPayBypassedOrder(OrderLifecycleMapper.OrderRow row) {
        return row != null
                && row.payableAmountCent() == 0
                && isPaymentBypassed(row);
    }

    private boolean isZeroPayBypassedRefund(OrderLifecycleMapper.OrderRow row, long refundAmount) {
        return refundAmount == 0
                && isZeroPayBypassedOrder(row);
    }

    private ShendaBillUploadRequest shendaBillRequest(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String billNo,
            long amountCent,
            boolean refund
    ) {
        String timestamp = SHENDA_TIME_FORMATTER.format(LocalDateTime.now());
        return new ShendaBillUploadRequest(
                timestamp,
                billNo,
                timestamp,
                shendaLocationCode(row),
                shendaStorageCode(row, items),
                shendaGoodsInfo(row, items, refund),
                shendaPayInfo(row, items, billNo, amountCent, refund)
        );
    }

    private List<Map<String, Object>> shendaGoodsInfo(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            boolean refund
    ) {
        long allocated = 0;
        List<Map<String, Object>> goods = new ArrayList<>();
        long totalAmount = Math.max(1, items.stream().mapToLong(OrderLifecycleMapper.OrderItemRow::amountCent).sum());
        long discountAmountCent = shendaGoodsDiscountAmountCent(row, items);
        for (int index = 0; index < items.size(); index++) {
            OrderLifecycleMapper.OrderItemRow item = items.get(index);
            Map<String, String> attributes = attributesOf(item.attributes());
            long lineDiscount = index == items.size() - 1
                    ? Math.max(0, discountAmountCent - allocated)
                    : Math.round((double) discountAmountCent * item.amountCent() / totalAmount);
            allocated += lineDiscount;
            long signedQuantity = refund ? -item.quantity() : item.quantity();
            long signedAmount = refund ? -item.amountCent() : item.amountCent();
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("goodscode", normalizeShendaGoodsCode(firstNonBlank(
                    attributes.get("shendaGoodsCode"),
                    attributes.get("productCode"),
                    attributes.get("skuId"),
                    item.itemId()
            )));
            line.put("goodsname", firstNonBlank(item.itemName(), attributes.get("productName")));
            line.put("GoodsCount", signedQuantity);
            line.put("sellprice", yuan(item.unitPriceCent()));
            line.put("rebate", yuan(refund ? -lineDiscount : lineDiscount));
            line.put("PaySum", yuan(signedAmount).toPlainString());
            goods.add(line);
        }
        appendShendaNetFreight(row, goods, refund);
        return goods;
    }

    private long shendaGoodsDiscountAmountCent(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        if (!isOfflinePosOrder(row)) {
            return row.discountAmountCent();
        }
        long grossAmountCent = items.stream()
                .mapToLong(item -> item.unitPriceCent() * item.quantity())
                .sum();
        long settlementBaseCent = items.stream()
                .mapToLong(OrderLifecycleMapper.OrderItemRow::amountCent)
                .sum();
        return Math.max(0L, grossAmountCent - settlementBaseCent);
    }

    /**
     * 运费是订单金额字段，不是深大商品编码。净运费加进最后一行商品实收，
     * 让收款和商品实收对齐，不再另造 HKP_MALL_FREIGHT 商品行。
     */
    private void appendShendaNetFreight(
            OrderLifecycleMapper.OrderRow row,
            List<Map<String, Object>> goods,
            boolean refund
    ) {
        if (row == null || goods == null || goods.isEmpty()) {
            return;
        }
        long netFreightCent = Math.max(0L, row.freightAmountCent() - row.freightDiscountCent());
        if (netFreightCent <= 0L) {
            return;
        }
        Map<String, Object> last = goods.get(goods.size() - 1);
        long signedFreightCent = refund ? -netFreightCent : netFreightCent;
        java.math.BigDecimal paySum = new java.math.BigDecimal(String.valueOf(last.get("PaySum")));
        last.put("PaySum", paySum.add(yuan(signedFreightCent)).toPlainString());
        last.put("freight", yuan(signedFreightCent).toPlainString());
    }

    private List<Map<String, Object>> shendaPayInfo(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String billNo,
            long amountCent,
            boolean refund
    ) {
        long signedAmountCent = refund ? -amountCent : amountCent;
        Map<String, Object> pay = new LinkedHashMap<>();
        pay.put("PayTypeCode", ShendaPaymentType.codeOf(row.paymentChannel()));
        pay.put("PaySum", yuan(signedAmountCent).toPlainString());
        List<Map<String, Object>> payments = new ArrayList<>();
        payments.add(pay);
        long couponAmountCent = offlinePosCouponPaymentAmountCent(row, items, amountCent);
        if (couponAmountCent > 0L) {
            Map<String, Object> couponPay = new LinkedHashMap<>();
            couponPay.put("PayTypeCode", "25");
            couponPay.put("PaySum", yuan(refund ? -couponAmountCent : couponAmountCent).toPlainString());
            payments.add(couponPay);
        }
        return payments;
    }

    private long offlinePosCouponPaymentAmountCent(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            long amountCent
    ) {
        if (!isOfflinePosOrder(row) || amountCent < row.payableAmountCent()) {
            return 0L;
        }
        long settlementBaseCent = items.stream()
                .mapToLong(OrderLifecycleMapper.OrderItemRow::amountCent)
                .sum();
        long netFreightCent = Math.max(0L, row.freightAmountCent() - row.freightDiscountCent());
        return Math.max(0L, settlementBaseCent + netFreightCent - amountCent);
    }

    private boolean isOfflinePosOrder(OrderLifecycleMapper.OrderRow row) {
        if (row == null || !"OFFLINE".equalsIgnoreCase(row.channel())) {
            return false;
        }
        Map<String, String> context = attributesOf(row.contextPayload());
        return "POS_LEGACY_MOBILEAPI".equalsIgnoreCase(context.get("source"));
    }

    private String shendaLocationCode(OrderLifecycleMapper.OrderRow row) {
        Map<String, String> context = attributesOf(row.contextPayload());
        return firstNonBlank(
                context.get("shendaLocationCode"),
                context.get("locationCode"),
                context.get("storeCode"),
                context.get("merchantId"),
                context.get("storeId"),
                shendaDefaultLocationCode
        );
    }

    private String shendaStorageCode(OrderLifecycleMapper.OrderRow row, List<OrderLifecycleMapper.OrderItemRow> items) {
        Map<String, String> context = attributesOf(row.contextPayload());
        String itemStorage = items.stream()
                .map(item -> attributesOf(item.attributes()))
                .map(attributes -> firstNonBlank(
                        attributes.get("shendaStorageCode"),
                        attributes.get("storageCode"),
                        attributes.get("warehouseId"),
                        ""
                ))
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse("");
        return firstNonBlank(
                context.get("shendaStorageCode"),
                context.get("storageCode"),
                context.get("warehouseId"),
                itemStorage,
                context.get("storeId"),
                shendaDefaultStorageCode
        );
    }

    private List<String> processingRefundCompletionFromStatuses(String currentStatus) {
        LinkedHashSet<String> statuses = new LinkedHashSet<>();
        if (StringUtils.hasText(currentStatus)) {
            statuses.add(currentStatus);
        }
        statuses.add("REFUND_REQUESTED");
        statuses.add("REFUNDING");
        statuses.add("FULFILLING");
        statuses.add("PAID");
        return List.copyOf(statuses);
    }

    private void increaseMallProductSalesIfNeeded(String orderNo, String sceneType) {
        if (!"MALL".equalsIgnoreCase(sceneType)) {
            return;
        }
        adjustMallProductSales(orderNo, sceneType, lifecycleMapper.findOrderItems(orderNo), true);
    }

    private void decreaseMallProductSalesIfNeeded(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        if (row == null) {
            return;
        }
        adjustMallProductSales(row.orderNo(), row.sceneType(), items, false);
    }

    private void adjustMallProductSales(
            String orderNo,
            String sceneType,
            List<OrderLifecycleMapper.OrderItemRow> items,
            boolean increase
    ) {
        if (!"MALL".equalsIgnoreCase(sceneType) || items == null || items.isEmpty()) {
            return;
        }
        Map<String, Integer> quantityByProductCode = new LinkedHashMap<>();
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            if (item == null || item.quantity() <= 0) {
                continue;
            }
            String productCode = mallSalesProductCode(item);
            if (!StringUtils.hasText(productCode)) {
                continue;
            }
            quantityByProductCode.merge(productCode, item.quantity(), Integer::sum);
        }
        for (Map.Entry<String, Integer> entry : quantityByProductCode.entrySet()) {
            int updated = increase
                    ? catalogMapper.increaseMallProductSales(entry.getKey(), entry.getValue())
                    : catalogMapper.decreaseMallProductSales(entry.getKey(), entry.getValue());
            if (updated <= 0) {
                log.warn(
                        "order.mall.sales.adjust.unmatched orderNo={} productCode={} quantity={} operation={}",
                        orderNo,
                        entry.getKey(),
                        entry.getValue(),
                        increase ? "increase" : "decrease"
                );
            }
        }
    }

    private String mallSalesProductCode(OrderLifecycleMapper.OrderItemRow item) {
        Map<String, Object> attributes = payloadMapOf(item.attributes());
        return normalizeShendaGoodsCode(firstNonBlank(
                textOptional(attributes, "productCode").orElse(""),
                textOptional(attributes, "spuId").orElse(""),
                item.itemId()
        ));
    }

    private String normalizeShendaGoodsCode(String goodsCode) {
        if (!StringUtils.hasText(goodsCode)) {
            return goodsCode;
        }
        String normalized = goodsCode.trim();
        if (normalized.startsWith("H5MALL_CODE_")) {
            return normalized.substring("H5MALL_CODE_".length());
        }
        if (normalized.startsWith("H5MALL_PRODUCT_")) {
            return normalized.substring("H5MALL_PRODUCT_".length());
        }
        return normalized;
    }

    private Map<String, Object> shendaRequestPayload(ShendaBillUploadRequest request) {
        return jsonPayload(
                "timeStamp", request.timeStamp(),
                "billNo", request.billNo(),
                "tradeDate", request.tradeDate(),
                "locationCode", request.locationCode(),
                "storageCode", request.storageCode(),
                "goodsInfo", request.goodsInfo(),
                "payInfo", request.payInfo()
        );
    }

    private Map<String, Object> shendaPayload(ShendaMobileApiResponse response) {
        return jsonPayload(
                "vendor", "SHENDA",
                "status", "SUCCESS",
                "fields", response == null || response.fields() == null ? Map.of() : response.fields()
        );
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

    private void recordThirdPartyCompensation(
            OrderLifecycleMapper.OrderRow row,
            String vendor,
            String operation,
            String businessNo,
            Map<String, Object> requestPayload,
            Map<String, Object> responsePayload,
            String errorMessage
    ) {
        lifecycleMapper.insertThirdPartyCompensation(
                nextBusinessNo("CP"),
                row.orderNo(),
                row.sceneType(),
                vendor,
                operation,
                businessNo,
                toJson(requestPayload == null ? Map.of() : requestPayload),
                toJson(responsePayload == null ? Map.of() : responsePayload),
                limited(firstNonBlank(errorMessage, "三方调用失败"), 512),
                OffsetDateTime.now().plusMinutes(5)
        );
    }

    private List<Map<String, Object>> ticketVouchers(
            OrderLifecycleMapper.OrderRow row,
            boolean requireTicketVoucherImage,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        if (!"TICKET".equals(row.sceneType())) {
            return List.of();
        }
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                row.orderNo(),
                "TICKET",
                null
        );
        if (fulfillments.isEmpty()) {
            if (legacyImportedOrder(row)) {
                return List.of();
            }
            if (requireTicketVoucherImage
                    && ticketVoucherShouldBeAvailable(row.orderStatus())
                    && requiresAnyTicketVoucherFulfillment(items)) {
                throw new BizException("ORDER_TICKET_VOUCHER_NOT_FOUND", "门票凭证不存在");
            }
            return List.of();
        }
        if (requireTicketVoucherImage
                && ticketVoucherShouldBeAvailable(row.orderStatus())
                && missingRequiredTicketVoucherFulfillment(items, fulfillments)) {
            throw new BizException("ORDER_TICKET_VOUCHER_NOT_FOUND", "门票凭证不存在");
        }
        List<Map<String, Object>> vouchers = new ArrayList<>();
        Map<String, ZhiyoubaoCodeImagesResponse> shortLinkResponseByOrderNo = new LinkedHashMap<>();
        Map<String, List<OrderLifecycleMapper.FulfillmentRow>> zhiyoubaoSiblingsByLine =
                groupZhiyoubaoTicketFulfillmentsByLine(fulfillments);
        Set<String> emittedAssistCheckNos = new LinkedHashSet<>();
        OrderLifecycleMapper.AftersaleApplicationRow activeRefundApplication =
                lifecycleMapper.findLatestRefundApplication(row.orderNo());
        Map<String, Integer> pendingRefundLines = isActiveRefundApplication(activeRefundApplication)
                ? refundLineQuantities(null, payloadMapOf(activeRefundApplication.payload()))
                : Map.of();
        Map<String, Integer> pendingRefundConsumed = new LinkedHashMap<>();
        boolean selectivePendingRefund = pendingRefundLines.values().stream()
                .anyMatch(qty -> qty != null && qty > 0);
        boolean wholeOrderRefundRelated = isWholeOrderRefundRelated(row, activeRefundApplication, pendingRefundLines);
        boolean mixedFastPassCompanion = hasFastPassCompanionMix(items, fulfillments);
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            // 仅跳过本地年卡资产履约与失败履约；智游宝票码（含年卡/双日/套票）统一返回二维码。
            if (isAnnualCardFulfillment(fulfillment) || isFailedTicketFulfillment(fulfillment)) {
                continue;
            }
            boolean fulfillmentRefunded = "REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus()));
            boolean fulfillmentPending = selectivePendingRefund
                    && isFulfillmentCoveredByRefundSelection(fulfillment, pendingRefundLines, pendingRefundConsumed);
            boolean disableTicketCodeScan = wholeOrderRefundRelated || fulfillmentRefunded || fulfillmentPending;
            // 整单退且无快速通伴行时藏码；部分退只灰显已退/申请中行，保留码图兼容小程序左右滑。
            boolean hideTicketCodeImage = wholeOrderRefundRelated && !mixedFastPassCompanion;
            String voucherRefundStatus = fulfillmentRefunded
                    ? "REFUNDED"
                    : (fulfillmentPending || (wholeOrderRefundRelated && !isTerminalFullyRefunded(row))
                    ? "退款中"
                    : (wholeOrderRefundRelated ? "REFUNDED" : null));
            boolean shouldRequireImage = requireTicketVoucherImage
                    && !hideTicketCodeImage
                    && !fulfillmentRefunded
                    && ticketVoucherShouldBeAvailable(row.orderStatus())
                    && requiresTicketVoucherImage(fulfillment);
            // 门票智游宝履约：库中无 shortLinkCodes 时补拉落库；终态已退款不补拉也不回图。
            boolean shouldBackfillShortLink = requireTicketVoucherImage
                    && !hideTicketCodeImage
                    && !fulfillmentRefunded
                    && requiresTicketVoucherImage(fulfillment);
            Map<String, Object> payload = payloadMapOf(fulfillment.voucherPayload());
            Map<String, String> fields = voucherFields(payload);
            if ("ZHIYOUBAO".equalsIgnoreCase(fulfillment.vendor())) {
                List<OrderLifecycleMapper.FulfillmentRow> lineSiblings = zhiyoubaoSiblingsByLine.getOrDefault(
                        firstNonBlank(fulfillment.lineNo(), "_"),
                        List.of(fulfillment)
                );
                int siblingIndex = Math.max(0, lineSiblings.indexOf(fulfillment));
                int siblingCount = Math.max(1, lineSiblings.size());
                List<Map<String, Object>> shortLinkItems = shortLinkCodeImageItems(payload);
                boolean shouldRefreshShortLink = (shouldRequireImage || shouldBackfillShortLink)
                        && (shortLinkItems.isEmpty()
                        || (siblingCount > 1 && shortLinkItems.size() < siblingCount));
                if (shouldRefreshShortLink) {
                    ZhiyoubaoCodeImagesResponse response = shortLinkResponseByOrderNo.computeIfAbsent(
                            fulfillment.orderNo(),
                            this::loadZhiyoubaoCodeImages
                    );
                    shortLinkItems = persistShortLinkCodeImages(fulfillment, payload, fields, response);
                }
                if (!shortLinkItems.isEmpty()) {
                    OrderLifecycleMapper.OrderItemRow linkedItem = findOrderItemByLineNo(items, fulfillment.lineNo());
                    String baseLineNo = firstNonBlank(fulfillment.lineNo(), "1");
                    // 同行多张各自对应一张短链。没有二维码的儿童票也要留在列表里，不能挤到最后一张成人票上。
                    List<Map<String, Object>> assignedItems = siblingCount > 1
                            ? assignedShortLinkItems(fulfillment, fields, shortLinkItems, siblingIndex)
                            : shortLinkItems;
                    int added = 0;
                    for (int index = 0; index < assignedItems.size(); index++) {
                        Map<String, Object> shortLinkItem = assignedItems.get(index);
                        String assistCheckNo = firstNonBlank(stringValue(shortLinkItem.get("assistCheckNo")));
                        if (StringUtils.hasText(assistCheckNo) && !emittedAssistCheckNos.add(assistCheckNo)) {
                            continue;
                        }
                        int displayIndex = siblingCount > 1 ? siblingIndex : index;
                        String roleTitle = comboRoleDisplayTitle(
                                linkedItem,
                                displayIndex,
                                stringValue(shortLinkItem.get("title"))
                        );
                        Map<String, Object> voucher = ticketVoucherFromShortLinkItem(
                                fulfillment,
                                fields,
                                shortLinkItem,
                                roleTitle,
                                baseLineNo + "#" + (displayIndex + 1)
                        );
                        vouchers.add(applyOrderStatusToTicketVoucher(
                                voucher,
                                row,
                                hideTicketCodeImage,
                                disableTicketCodeScan,
                                voucherRefundStatus
                        ));
                        added++;
                    }
                    // 短链码已被其他行消费完时，回退字段图/补拉图，避免标准票行丢凭证。
                    if (added > 0) {
                        continue;
                    }
                }
                if (shouldRequireImage && !StringUtils.hasText(ticketVoucherImage(fulfillment, fields))) {
                    fields = ensureTicketVoucherImage(fulfillment, payload, fields);
                }
            }
            if (shouldRequireImage && !StringUtils.hasText(ticketVoucherImage(fulfillment, fields))) {
                throw new BizException("ORDER_TICKET_CODE_IMAGE_UNAVAILABLE", "门票二维码暂不可用");
            }
            vouchers.add(applyOrderStatusToTicketVoucher(
                    ticketVoucher(fulfillment, fields),
                    row,
                    hideTicketCodeImage,
                    disableTicketCodeScan,
                    voucherRefundStatus
            ));
        }
        compactDuplicateVoucherImages(vouchers);
        return vouchers;
    }

    private void compactDuplicateVoucherImages(List<Map<String, Object>> vouchers) {
        if (vouchers == null || vouchers.isEmpty()) {
            return;
        }
        for (Map<String, Object> voucher : vouchers) {
            if (voucher == null) {
                continue;
            }
            String codeImage = stringValue(voucher.get("codeImage"));
            String qrImage = stringValue(voucher.get("qrImage"));
            if (StringUtils.hasText(codeImage) && codeImage.equals(qrImage)) {
                voucher.remove("qrImage");
            }
        }
    }

    private Map<String, List<OrderLifecycleMapper.FulfillmentRow>> groupZhiyoubaoTicketFulfillmentsByLine(
            List<OrderLifecycleMapper.FulfillmentRow> fulfillments
    ) {
        Map<String, List<OrderLifecycleMapper.FulfillmentRow>> grouped = new LinkedHashMap<>();
        if (fulfillments == null || fulfillments.isEmpty()) {
            return grouped;
        }
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            if (fulfillment == null
                    || !"ZHIYOUBAO".equalsIgnoreCase(fulfillment.vendor())
                    || isAnnualCardFulfillment(fulfillment)
                    || isFailedTicketFulfillment(fulfillment)) {
                continue;
            }
            String lineNo = firstNonBlank(fulfillment.lineNo(), "_");
            grouped.computeIfAbsent(lineNo, ignored -> new ArrayList<>()).add(fulfillment);
        }
        return grouped;
    }

    private boolean legacyImportedOrder(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return false;
        }
        Map<String, String> context = attributesOf(row.contextPayload());
        return "LEGACY_IMPORT".equalsIgnoreCase(row.appId())
                || "true".equalsIgnoreCase(context.get("legacyImported"));
    }

    private boolean requiresAnyTicketVoucherFulfillment(List<OrderLifecycleMapper.OrderItemRow> items) {
        if (items == null || items.isEmpty()) {
            return true;
        }
        return items.stream().anyMatch(item -> !isAnnualCardItem(item));
    }

    private boolean missingRequiredTicketVoucherFulfillment(
            List<OrderLifecycleMapper.OrderItemRow> items,
            List<OrderLifecycleMapper.FulfillmentRow> fulfillments
    ) {
        if (items == null || items.isEmpty()) {
            return false;
        }
        return items.stream()
                .filter(item -> !isAnnualCardItem(item))
                .map(OrderLifecycleMapper.OrderItemRow::lineNo)
                .filter(StringUtils::hasText)
                .anyMatch(lineNo -> fulfillments.stream()
                        .noneMatch(fulfillment -> lineNo.equals(fulfillment.lineNo())
                                && !isAnnualCardFulfillment(fulfillment)));
    }

    private boolean requiresTicketVoucherImage(OrderLifecycleMapper.FulfillmentRow fulfillment) {
        if (isAnnualCardFulfillment(fulfillment) || isLocalFastPassFulfillment(fulfillment)) {
            return false;
        }
        return true;
    }

    private boolean isAnnualCardFulfillment(OrderLifecycleMapper.FulfillmentRow fulfillment) {
        return fulfillment != null && "ANNUAL_CARD_ASSET".equals(fulfillment.fulfillmentType());
    }

    private boolean isLocalFastPassFulfillment(OrderLifecycleMapper.FulfillmentRow fulfillment) {
        if (fulfillment == null) {
            return false;
        }
        if ("LOCAL_FAST_PASS_VOUCHER".equals(fulfillment.fulfillmentType())) {
            return true;
        }
        // 生产混合单快速通履约常为 TICKET_CODE + vendor=LOCAL + source=LOCAL_FAST_PASS。
        if (!"LOCAL".equalsIgnoreCase(firstNonBlank(fulfillment.vendor()))) {
            return false;
        }
        Map<String, Object> payload = payloadMapOf(fulfillment.voucherPayload());
        String source = textValue(payload.get("source"));
        if ("LOCAL_FAST_PASS".equalsIgnoreCase(source) || "LOCAL_FAST_PASS_VOUCHER".equalsIgnoreCase(source)) {
            return true;
        }
        Map<String, String> fields = voucherFields(payload);
        return isFastPassCategory(firstNonBlank(
                textValue(payload.get("productType")),
                textValue(payload.get("categorySection")),
                fields.get("productType"),
                fields.get("categorySection")
        ));
    }

    private boolean isFailedTicketFulfillment(OrderLifecycleMapper.FulfillmentRow fulfillment) {
        if (fulfillment == null) {
            return false;
        }
        return List.of("FAILED", "FAIL").contains(firstNonBlank(fulfillment.fulfillmentStatus()).toUpperCase(Locale.ROOT));
    }

    /**
     * 套餐组成人数，仅用于展示拆条等；智游宝出票不再按该值放大 quantity。
     */
    private int comboPackagePersonCount(Map<String, String> attributes) {
        if (attributes == null || !"combo".equalsIgnoreCase(attributes.get("productType"))) {
            return 1;
        }
        String raw = firstNonBlank(attributes.get("packagePersonCount"));
        if (!StringUtils.hasText(raw)) {
            return 1;
        }
        try {
            int personCount = Integer.parseInt(raw.trim());
            return personCount >= 1 ? personCount : 1;
        } catch (NumberFormatException exception) {
            return 1;
        }
    }

    private List<Map<String, Object>> annualCards(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.AnnualCardAssetRow> cards,
            String viewerRole
    ) {
        if (!"TICKET".equals(row.sceneType()) || cards.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> views = new ArrayList<>();
        String viewerRoleLabel = annualCardRoleLabel(viewerRole);
        for (OrderLifecycleMapper.AnnualCardAssetRow card : cards) {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("cardId", card.cardId());
            view.put("cardNo", card.cardNo());
            view.put("orderNo", card.orderNo());
            view.put("orderItemNo", card.orderItemNo());
            view.put("productCode", card.productCode());
            view.put("productName", card.productName());
            view.put("skuId", card.skuId());
            view.put("skuName", card.skuName());
            view.put("status", card.status());
            view.put("statusText", annualCardStatusText(card.status()));
            view.put("holderName", card.holderName());
            view.put("holderMobileMasked", maskedMobile(card.holderMobile()));
            view.put("holderIdCardMasked", firstNonBlank(card.holderIdCardMasked()));
            if (viewerRole != null) {
                view.put("viewerRole", viewerRole);
                view.put("viewerRoleText", viewerRoleLabel);
            }
            view.put("validFrom", card.validFrom());
            view.put("validTo", card.validTo());
            view.put("activatedAt", card.activatedAt());
            view.put("entryMethods", stringListValue(card.entryMethods(), List.of()));
            view.put("usageInstructionHtml", firstNonBlank(card.usageInstructionHtml()));
            views.add(view);
        }
        return views;
    }

    private String annualCardStatusText(String status) {
        return switch (firstNonBlank(status).toUpperCase(Locale.ROOT)) {
            case "PENDING_ACTIVATION" -> "待激活";
            case "ACTIVE" -> "已激活";
            case "EXPIRED" -> "已过期";
            case "REFUNDED" -> "已退款";
            case "VOIDED" -> "已作废";
            default -> firstNonBlank(status);
        };
    }

    private boolean ticketVoucherShouldBeAvailable(String orderStatus) {
        return List.of("WAIT_USE", "PART_USED", "USED", "FULFILLED").contains(orderStatus);
    }

    private boolean isRefundedOrder(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return false;
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        return List.of(
                        "REFUNDED",
                        "REFUNDING",
                        "REFUND_PENDING",
                        "REFUND_PROCESSING",
                        "REFUND_REQUESTED",
                        "AFTER_SALE",
                        "PART_REFUNDED"
                ).contains(orderStatus)
                || List.of("REFUNDED", "REQUESTED", "PROCESSING", "PART_REFUNDED").contains(refundStatus);
    }

    /**
     * 整单退款相关态（不含 PART_REFUNDED 按行分流）。
     */
    private boolean isRefundRelatedTicketVoucher(OrderLifecycleMapper.OrderRow row) {
        OrderLifecycleMapper.AftersaleApplicationRow application = row == null
                ? null
                : lifecycleMapper.findLatestRefundApplication(row.orderNo());
        Map<String, Integer> pendingLines = isActiveRefundApplication(application)
                ? refundLineQuantities(null, payloadMapOf(application.payload()))
                : Map.of();
        return isWholeOrderRefundRelated(row, application, pendingLines);
    }

    private boolean isTerminalFullyRefunded(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return false;
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        return "REFUNDED".equals(orderStatus)
                || ("REFUNDED".equals(refundStatus) && !"PART_REFUNDED".equals(orderStatus));
    }

    private boolean isWholeOrderRefundRelated(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.AftersaleApplicationRow application,
            Map<String, Integer> pendingRefundLines
    ) {
        if (row == null) {
            return false;
        }
        if (isTerminalFullyRefunded(row)) {
            return true;
        }
        boolean selectivePending = pendingRefundLines != null
                && pendingRefundLines.values().stream().anyMatch(qty -> qty != null && qty > 0);
        if (isActiveRefundApplication(application)) {
            return !selectivePending;
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        return List.of("REFUNDING", "REFUND_REQUESTED", "AFTER_SALE", "REFUND_PENDING", "REFUND_PROCESSING")
                .contains(orderStatus)
                || List.of("REQUESTED", "PROCESSING").contains(refundStatus);
    }

    /**
     * 是否同时包含快速通与「伴行凭证」（门票或年卡）。
     * 混合单退款中/成功保留码图，供小程序按 statusText「退款」灰显并左右滑。
     */
    private boolean hasFastPassCompanionMix(
            List<OrderLifecycleMapper.OrderItemRow> items,
            List<OrderLifecycleMapper.FulfillmentRow> fulfillments
    ) {
        boolean hasFastPass = false;
        boolean hasCompanion = false;
        if (items != null) {
            for (OrderLifecycleMapper.OrderItemRow item : items) {
                if (item == null) {
                    continue;
                }
                if (isLocalFastPassItem(item)) {
                    hasFastPass = true;
                } else {
                    // 门票类或年卡都算伴行侧，避免年卡+快速通被当成「仅快速通」藏码。
                    hasCompanion = true;
                }
            }
        }
        if (fulfillments != null) {
            for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
                if (fulfillment == null || isFailedTicketFulfillment(fulfillment)) {
                    continue;
                }
                if (isLocalFastPassFulfillment(fulfillment)) {
                    hasFastPass = true;
                } else {
                    // 含 ANNUAL_CARD_ASSET、年卡智游宝 TICKET_CODE、普通门票履约。
                    hasCompanion = true;
                }
            }
        }
        return hasFastPass && hasCompanion;
    }

    /**
     * 小程序 isDisabledTicket：statusText 含「退款」才灰显。
     * 终态用 REFUNDED→已退款；申请中/处理中用中文「退款中」。
     */
    private String refundDisplayTicketStatus(OrderLifecycleMapper.OrderRow row) {
        if (isTerminalFullyRefunded(row)) {
            return "REFUNDED";
        }
        return "退款中";
    }

    private Map<String, Object> applyOrderStatusToTicketVoucher(
            Map<String, Object> voucher,
            OrderLifecycleMapper.OrderRow row
    ) {
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(row.orderNo());
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                row.orderNo(),
                "TICKET",
                null
        );
        boolean refundRelated = isRefundRelatedTicketVoucher(row);
        return applyOrderStatusToTicketVoucher(
                voucher,
                row,
                refundRelated && !hasFastPassCompanionMix(items, fulfillments),
                refundRelated,
                null
        );
    }

    private Map<String, Object> applyOrderStatusToTicketVoucher(
            Map<String, Object> voucher,
            OrderLifecycleMapper.OrderRow row,
            boolean hideCodeImage
    ) {
        return applyOrderStatusToTicketVoucher(
                voucher,
                row,
                hideCodeImage,
                hideCodeImage || isRefundRelatedTicketVoucher(row),
                null
        );
    }

    private Map<String, Object> applyOrderStatusToTicketVoucher(
            Map<String, Object> voucher,
            OrderLifecycleMapper.OrderRow row,
            boolean hideCodeImage,
            boolean disableCodeScan
    ) {
        return applyOrderStatusToTicketVoucher(voucher, row, hideCodeImage, disableCodeScan, null);
    }

    private Map<String, Object> applyOrderStatusToTicketVoucher(
            Map<String, Object> voucher,
            OrderLifecycleMapper.OrderRow row,
            boolean hideCodeImage,
            boolean disableCodeScan,
            String ticketStatusOverride
    ) {
        if (voucher == null || voucher.isEmpty()) {
            return voucher;
        }
        if (disableCodeScan) {
            // 中文「退款中」或 REFUNDED，兼容小程序 statusText.includes('退款') 灰显。
            String displayStatus = StringUtils.hasText(ticketStatusOverride)
                    ? ticketStatusOverride
                    : refundDisplayTicketStatus(row);
            voucher.put("ticketStatus", displayStatus);
            voucher.put("codeScanEnabled", false);
            voucher.put("codeImageDisabled", true);
            if (voucher.get("rawFields") instanceof Map<?, ?> rawFields) {
                Map<String, Object> marked = new LinkedHashMap<>();
                rawFields.forEach((key, value) -> marked.put(String.valueOf(key), value));
                marked.put("codeScanEnabled", false);
                marked.put("codeImageDisabled", true);
                marked.put("ticketStatus", displayStatus);
                voucher.put("rawFields", marked);
            }
        }
        if (!hideCodeImage) {
            return voucher;
        }
        String displayStatus = StringUtils.hasText(ticketStatusOverride)
                ? ticketStatusOverride
                : refundDisplayTicketStatus(row);
        voucher.put("ticketStatus", displayStatus);
        voucher.put("codeScanEnabled", false);
        voucher.put("codeImageDisabled", true);
        voucher.put("codeImage", "");
        voucher.put("qrImage", "");
        voucher.put("qrCodeUrl", "");
        // 纯门票智游宝无文本票码：清空 payload，避免小程序本地再造码；快速通保留 ticketCode。
        if (!StringUtils.hasText(firstNonBlank(stringValue(voucher.get("ticketCode"))))) {
            voucher.put("qrCodePayload", "");
            voucher.put("voucherCode", "");
        }
        if (voucher.get("rawFields") instanceof Map<?, ?> rawFields) {
            Map<String, Object> cleaned = new LinkedHashMap<>();
            rawFields.forEach((key, value) -> cleaned.put(String.valueOf(key), value));
            cleaned.put("codeImage", "");
            cleaned.put("qrImage", "");
            cleaned.put("qrCodeUrl", "");
            cleaned.put("img", "");
            cleaned.put("codeScanEnabled", false);
            cleaned.put("codeImageDisabled", true);
            cleaned.put("ticketStatus", displayStatus);
            voucher.put("rawFields", cleaned);
        }
        return voucher;
    }

    private Map<String, Object> ticketVoucher(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, String> fields
    ) {
        Map<String, Object> voucher = new LinkedHashMap<>();
        boolean zhiyoubao = "ZHIYOUBAO".equalsIgnoreCase(fulfillment.vendor());
        String ticketCode = zhiyoubao
                ? ""
                : firstNonBlank(
                        fulfillment.voucherCode(),
                        firstField(fields, "ticketCode", "voucherCode", "couponCode", "code")
                );
        String codeImage = normalizeTicketVoucherImage(ticketVoucherImage(fulfillment, fields));
        voucher.put("source", firstNonBlank(fulfillment.vendor(), "INTERNAL"));
        voucher.put("orderCode", firstNonBlank(firstField(fields, "orderCode", "orderNo"), fulfillment.vendorOrderNo(),
                fulfillment.orderNo()));
        voucher.put("subOrderCode", firstNonBlank(firstField(fields, "subOrderCode", "subOrderNo"), fulfillment.lineNo()));
        voucher.put("qrCodePayload", zhiyoubao
                ? ""
                : firstNonBlank(firstField(fields, "qrCodePayload", "payload", "voucherCode", "ticketCode"), ticketCode));
        voucher.put("ticketCode", ticketCode);
        voucher.put("voucherCode", zhiyoubao
                ? ""
                : firstNonBlank(firstField(fields, "voucherCode", "couponCode"), ticketCode));
        voucher.put("codeImage", codeImage);
        voucher.put("qrImage", zhiyoubao
                ? codeImage
                : normalizeTicketVoucherImage(firstField(fields, "qrImage", "img")));
        voucher.put("qrCodeUrl", zhiyoubao ? "" : firstField(fields, "qrCodeUrl", "qrCode", "qrcode"));
        voucher.put("ticketStatus", fulfillment.fulfillmentStatus());
        voucher.put("usedNum", parseNonNegativeInt(firstField(fields, "usedNum", "useNum", "alreadyCheckNum", "checkedNum"), 0));
        voucher.put("totalNum", parseNonNegativeInt(firstField(fields, "totalNum", "quantity", "needCheckNum"), 0));
        voucher.put("rawFields", zhiyoubao ? zhiyoubaoDisplayFields(fields) : fields);
        return voucher;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> shortLinkCodeImageItems(Map<String, Object> payload) {
        if (payload == null || payload.isEmpty()) {
            return List.of();
        }
        Object shortLinkCodes = payload.get("shortLinkCodes");
        if (!(shortLinkCodes instanceof Map<?, ?> shortLinkMap)) {
            return List.of();
        }
        Object items = shortLinkMap.get("items");
        if (!(items instanceof List<?> itemList) || itemList.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : itemList) {
            if (!(item instanceof Map<?, ?> rawItem)) {
                continue;
            }
            Map<String, Object> mapped = new LinkedHashMap<>();
            rawItem.forEach((key, value) -> mapped.put(String.valueOf(key), value));
            result.add(mapped);
        }
        return result;
    }

    private List<Map<String, Object>> ensureShortLinkCodeImages(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, Object> payload,
            Map<String, String> fields
    ) {
        return persistShortLinkCodeImages(
                fulfillment,
                payload,
                fields,
                loadZhiyoubaoCodeImages(fulfillment.orderNo())
        );
    }

    private ZhiyoubaoCodeImagesResponse loadZhiyoubaoCodeImages(String orderNo) {
        try {
            ZhiyoubaoCodeImagesResponse response = thirdPartyService.queryZhiyoubaoCodeImages(orderNo);
            if (response == null || response.items() == null || response.items().isEmpty()) {
                return new ZhiyoubaoCodeImagesResponse(orderNo, "", "", List.of());
            }
            return response;
        } catch (RuntimeException exception) {
            log.warn("order.ticket.shortlink.codes.failed orderNo={} error={}", orderNo, exception.getMessage());
            return new ZhiyoubaoCodeImagesResponse(orderNo, "", "", List.of());
        }
    }

    private List<Map<String, Object>> persistShortLinkCodeImages(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, Object> payload,
            Map<String, String> fields,
            ZhiyoubaoCodeImagesResponse response
    ) {
        if (response == null || response.items() == null || response.items().isEmpty()) {
            return List.of();
        }
        Set<String> locallyChecked = existingCheckedShortLinkAssistNos(payload);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ZhiyoubaoCodeImageItem item : response.items()) {
            if (item == null) {
                continue;
            }
            String assistCheckNo = firstNonBlank(item.assistCheckNo());
            boolean keepChecked = isShortLinkChecked(item.checkStatus()) || locallyChecked.contains(assistCheckNo);
            Map<String, Object> mapped = new LinkedHashMap<>();
            mapped.put("title", firstNonBlank(item.title()));
            mapped.put("orderDetailId", firstNonBlank(item.orderDetailId()));
            mapped.put("orderAuthId", firstNonBlank(item.orderAuthId()));
            mapped.put("assistCheckNo", assistCheckNo);
            mapped.put("checkStatus", keepChecked ? "checked" : firstNonBlank(item.checkStatus()));
            mapped.put("checkStatusStr", keepChecked ? "已核销" : firstNonBlank(item.checkStatusStr()));
            mapped.put("codeImage", firstNonBlank(item.codeImage()));
            items.add(mapped);
        }
        if (items.isEmpty()) {
            return List.of();
        }
        Map<String, Object> shortLinkCodes = new LinkedHashMap<>();
        shortLinkCodes.put("fetchedAt", OffsetDateTime.now(clock).toString());
        shortLinkCodes.put("orderCode", firstNonBlank(response.orderCode(), fulfillment.orderNo()));
        shortLinkCodes.put("shortUrl", firstNonBlank(response.shortUrl()));
        shortLinkCodes.put("pageUrl", firstNonBlank(response.pageUrl()));
        shortLinkCodes.put("items", items);
        Map<String, Object> updatedPayload = new LinkedHashMap<>(payload == null ? Map.of() : payload);
        updatedPayload.put("shortLinkCodes", shortLinkCodes);
        if (fields != null && !fields.isEmpty()) {
            updatedPayload.put("fields", fields);
        }
        lifecycleMapper.updateFulfillmentFromCallback(
                fulfillment.fulfillmentNo(),
                fulfillment.fulfillmentStatus(),
                normalizeBlank(firstNonBlank(fulfillment.voucherCode(),
                        firstField(fields, "ticketCode", "voucherCode", "couponCode"))),
                toJson(updatedPayload),
                null
        );
        return items;
    }

    private List<Map<String, Object>> assignedShortLinkItems(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, String> fields,
            List<Map<String, Object>> shortLinkItems,
            int siblingIndex
    ) {
        if (shortLinkItems == null || shortLinkItems.isEmpty()) {
            return List.of();
        }
        Set<String> needles = new LinkedHashSet<>();
        addIfText(needles, fulfillment.vendorOrderNo());
        addIfText(needles, fulfillment.voucherCode());
        addIfText(needles, firstField(fields, "subOrderCode", "scenicThirdCode", "voucherCode", "ticketCode", "localTicketCode"));
        for (Map<String, Object> item : shortLinkItems) {
            if (shortLinkItemMatches(item, needles, 0, -1)) {
                return List.of(item);
            }
        }
        String goodsName = firstField(fields, "goodsName");
        if (StringUtils.hasText(goodsName)) {
            List<Map<String, Object>> titled = shortLinkItems.stream()
                    .filter(item -> goodsName.equals(firstNonBlank(stringValue(item.get("title")))))
                    .toList();
            if (titled.size() == 1) {
                return List.of(titled.get(0));
            }
        }
        if (siblingIndex >= 0 && siblingIndex < shortLinkItems.size()) {
            return List.of(shortLinkItems.get(siblingIndex));
        }
        return List.of();
    }

    private Map<String, Object> ticketVoucherFromShortLinkItem(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, String> fields,
            Map<String, Object> shortLinkItem
    ) {
        return ticketVoucherFromShortLinkItem(fulfillment, fields, shortLinkItem, "", "");
    }

    private Map<String, Object> ticketVoucherFromShortLinkItem(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, String> fields,
            Map<String, Object> shortLinkItem,
            String comboRoleTitle
    ) {
        return ticketVoucherFromShortLinkItem(fulfillment, fields, shortLinkItem, comboRoleTitle, "");
    }

    private Map<String, Object> ticketVoucherFromShortLinkItem(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, String> fields,
            Map<String, Object> shortLinkItem,
            String comboRoleTitle,
            String displayLineNo
    ) {
        Map<String, Object> voucher = ticketVoucher(fulfillment, fields);
        String codeImage = normalizeTicketVoucherImage(stringValue(shortLinkItem.get("codeImage")));
        String assistCheckNo = firstNonBlank(stringValue(shortLinkItem.get("assistCheckNo")));
        String orderDetailId = firstNonBlank(stringValue(shortLinkItem.get("orderDetailId")));
        String shortLinkTitle = firstNonBlank(stringValue(shortLinkItem.get("title")));
        // 套餐优先用「商品名-成人/儿童」展示名；否则回退智游宝短链页标题。
        String title = firstNonBlank(comboRoleTitle, shortLinkTitle);
        String checkStatus = firstNonBlank(stringValue(shortLinkItem.get("checkStatus")));
        String checkStatusStr = firstNonBlank(stringValue(shortLinkItem.get("checkStatusStr")));
        voucher.put("codeImage", codeImage);
        voucher.put("qrImage", codeImage);
        voucher.put("subOrderCode", firstNonBlank(assistCheckNo, orderDetailId,
                stringValue(voucher.get("subOrderCode"))));
        String ticketStatus = shortLinkTicketStatus(checkStatus, fulfillment.fulfillmentStatus());
        voucher.put("ticketStatus", ticketStatus);
        voucher.put("usedNum", isUsedTicketStatus(ticketStatus) ? 1 : 0);
        voucher.put("totalNum", 1);
        if (StringUtils.hasText(displayLineNo)) {
            voucher.put("lineNo", displayLineNo);
        }
        if (StringUtils.hasText(title)) {
            voucher.put("productName", title);
            voucher.put("ticketName", title);
            voucher.put("itemName", title);
        }
        Map<String, String> rawFields = new LinkedHashMap<>();
        Object existingRaw = voucher.get("rawFields");
        if (existingRaw instanceof Map<?, ?> existingMap) {
            existingMap.forEach((key, value) -> rawFields.put(String.valueOf(key), value == null ? "" : String.valueOf(value)));
        }
        // 去掉与套餐拆行 items 易误匹配的商品编码，保证前端按 lineNo 一对一挂码。
        rawFields.remove("goodsCode");
        rawFields.remove("zhiyoubaoGoodsCode");
        rawFields.remove("skuId");
        rawFields.remove("skuCode");
        rawFields.remove("productCode");
        rawFields.remove("itemId");
        if (StringUtils.hasText(displayLineNo)) {
            rawFields.put("lineNo", displayLineNo);
        }
        if (StringUtils.hasText(title)) {
            rawFields.put("title", title);
            rawFields.put("productName", title);
            rawFields.put("ticketName", title);
            rawFields.put("itemName", title);
        }
        if (StringUtils.hasText(shortLinkTitle) && !shortLinkTitle.equals(title)) {
            rawFields.put("shortLinkTitle", shortLinkTitle);
        }
        if (StringUtils.hasText(assistCheckNo)) {
            rawFields.put("assistCheckNo", assistCheckNo);
        }
        if (StringUtils.hasText(orderDetailId)) {
            rawFields.put("orderDetailId", orderDetailId);
        }
        if (StringUtils.hasText(checkStatus)) {
            rawFields.put("checkStatus", checkStatus);
        }
        if (StringUtils.hasText(checkStatusStr)) {
            rawFields.put("checkStatusStr", checkStatusStr);
        }
        voucher.put("rawFields", rawFields);
        return voucher;
    }

    private OrderLifecycleMapper.OrderItemRow findOrderItemByLineNo(
            List<OrderLifecycleMapper.OrderItemRow> items,
            String lineNo
    ) {
        if (items == null || items.isEmpty() || !StringUtils.hasText(lineNo)) {
            return null;
        }
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            if (item != null && lineNo.equals(item.lineNo())) {
                return item;
            }
        }
        return null;
    }

    /**
     * 套餐入园码展示名：优先按短链页标题识别成人/儿童，再回退 packageComposition 下标。
     * 例：当日暑期家庭票(1日升级2日)-成人
     */
    private String comboRoleDisplayTitle(
            OrderLifecycleMapper.OrderItemRow item,
            int index,
            String shortLinkTitle
    ) {
        if (item == null) {
            return "";
        }
        Map<String, String> attributes = attributesOf(item.attributes());
        if (!"combo".equalsIgnoreCase(attributes.get("productType"))) {
            return "";
        }
        String baseName = firstNonBlank(item.itemName());
        if (!StringUtils.hasText(baseName)) {
            return "";
        }
        String inferredRole = inferComboRoleFromTitle(shortLinkTitle);
        if (StringUtils.hasText(inferredRole)) {
            return baseName + "-" + inferredRole;
        }
        List<String> roles = expandPackageCompositionRoles(attributes.get("packageComposition"));
        if (index >= 0 && index < roles.size()) {
            return baseName + "-" + roles.get(index);
        }
        return "";
    }

    private String inferComboRoleFromTitle(String title) {
        String text = firstNonBlank(title);
        if (!StringUtils.hasText(text)) {
            return "";
        }
        if (text.contains("儿童") || text.contains("小孩") || text.toLowerCase(Locale.ROOT).contains("child")) {
            return "儿童";
        }
        if (text.contains("老人") || text.contains("老年")) {
            return "老人";
        }
        if (text.contains("成人") || text.toLowerCase(Locale.ROOT).contains("adult")) {
            return "成人";
        }
        return "";
    }

    /**
     * 闸机核销后 shortLinkCodes.items[].checkStatus 常仍是出票时的 un_check。
     * 履约已 FULFILLED 时按已核销展示，避免小程序入园凭证一直未核销。
     */
    private String shortLinkTicketStatus(String checkStatus, String fulfillmentStatus) {
        if (isUsedTicketStatus(fulfillmentStatus)) {
            return "USED";
        }
        // 同一份短链挂在每张子票上。某一张被标成 checked 时，不能把尚未核销的子票收掉。
        if (isShortLinkChecked(checkStatus) || isShortLinkUnchecked(checkStatus)) {
            return "WAIT_USE";
        }
        return fulfillmentStatus;
    }

    private boolean isShortLinkChecked(String checkStatus) {
        String normalized = firstNonBlank(checkStatus, "").trim().toLowerCase(Locale.ROOT).replace("-", "_");
        return "checked".equals(normalized) || "check".equals(normalized) || "used".equals(normalized);
    }

    private boolean isShortLinkUnchecked(String checkStatus) {
        String normalized = firstNonBlank(checkStatus, "").trim().toLowerCase(Locale.ROOT).replace("-", "_");
        return "un_check".equals(normalized) || "uncheck".equals(normalized) || "unchecked".equals(normalized);
    }

    private boolean isUsedTicketStatus(String status) {
        String normalized = firstNonBlank(status, "").trim().toUpperCase(Locale.ROOT).replace("-", "_");
        return "USED".equals(normalized) || "FULFILLED".equals(normalized);
    }

    /**
     * 智游宝核销回调把命中的短链码标成 checked，小程序左右滑读的是这组 checkStatus。
     */
    private boolean markShortLinkItemVerified(
            Map<String, Object> voucherPayload,
            Map<String, String> callbackFields,
            String voucherCode
    ) {
        if (voucherPayload == null || voucherPayload.isEmpty()) {
            return false;
        }
        Object raw = voucherPayload.get("shortLinkCodes");
        if (!(raw instanceof Map<?, ?> shortLinkRaw)) {
            return false;
        }
        Object itemsObj = shortLinkRaw.get("items");
        if (!(itemsObj instanceof List<?> itemList) || itemList.isEmpty()) {
            return false;
        }
        Set<String> needles = new LinkedHashSet<>();
        addIfText(needles, firstField(callbackFields, "oAssistCheckNo", "assistCheckNo", "checkNo"));
        addIfText(needles, firstField(callbackFields, "ticketCode", "voucherCode", "localTicketCode", "scenicThirdCode"));
        addIfText(needles, voucherCode);
        String goodsName = firstField(callbackFields, "goodsName");
        int ticketIndex = parseNonNegativeInt(firstField(callbackFields, "ticketIndex"), 0);
        List<Map<String, Object>> updated = new ArrayList<>();
        List<Integer> sameTitle = new ArrayList<>();
        int matchedIndex = -1;
        for (int i = 0; i < itemList.size(); i++) {
            Object item = itemList.get(i);
            Map<String, Object> mapped = copyObjectMap(item);
            updated.add(mapped);
            String title = firstNonBlank(stringValue(mapped.get("title")));
            if (StringUtils.hasText(goodsName) && goodsName.equals(title)) {
                sameTitle.add(i);
            }
        }
        if (sameTitle.size() == 1) {
            matchedIndex = sameTitle.get(0);
        } else {
            List<Integer> candidates = sameTitle.isEmpty() ? null : sameTitle;
            for (int i = 0; i < updated.size(); i++) {
                if (candidates != null && !candidates.contains(i)) {
                    continue;
                }
                if (matchedIndex < 0 && shortLinkItemMatches(updated.get(i), needles, ticketIndex, i)) {
                    matchedIndex = i;
                }
            }
        }
        if (matchedIndex < 0 && updated.size() == 1 && !needles.isEmpty()) {
            matchedIndex = 0;
        }
        if (matchedIndex < 0) {
            return false;
        }
        Map<String, Object> matched = updated.get(matchedIndex);
        if (isShortLinkChecked(stringValue(matched.get("checkStatus")))) {
            return false;
        }
        matched.put("checkStatus", "checked");
        matched.put("checkStatusStr", "已核销");
        Map<String, Object> shortLinkCodes = new LinkedHashMap<>();
        shortLinkRaw.forEach((key, value) -> shortLinkCodes.put(String.valueOf(key), value));
        shortLinkCodes.put("items", updated);
        voucherPayload.put("shortLinkCodes", shortLinkCodes);
        return true;
    }

    private boolean shortLinkItemMatches(
            Map<String, Object> item,
            Set<String> needles,
            int ticketIndex,
            int index
    ) {
        if (item == null || item.isEmpty()) {
            return false;
        }
        if (!needles.isEmpty()) {
            for (String key : List.of("assistCheckNo", "orderDetailId", "orderAuthId", "subOrderCode", "ticketCode")) {
                if (needles.contains(firstNonBlank(stringValue(item.get(key))))) {
                    return true;
                }
            }
        }
        return ticketIndex > 0 && ticketIndex - 1 == index;
    }

    private Set<String> existingCheckedShortLinkAssistNos(Map<String, Object> payload) {
        Set<String> checked = new LinkedHashSet<>();
        if (payload == null) {
            return checked;
        }
        Object raw = payload.get("shortLinkCodes");
        if (!(raw instanceof Map<?, ?> shortLinkRaw)) {
            return checked;
        }
        Object itemsObj = shortLinkRaw.get("items");
        if (!(itemsObj instanceof List<?> itemList)) {
            return checked;
        }
        for (Object item : itemList) {
            Map<String, Object> mapped = copyObjectMap(item);
            if (isShortLinkChecked(stringValue(mapped.get("checkStatus")))) {
                addIfText(checked, stringValue(mapped.get("assistCheckNo")));
            }
        }
        return checked;
    }

    private void addIfText(Set<String> values, String value) {
        if (values != null && StringUtils.hasText(value)) {
            values.add(value.trim());
        }
    }

    private Map<String, Object> copyObjectMap(Object raw) {
        Map<String, Object> mapped = new LinkedHashMap<>();
        if (raw instanceof Map<?, ?> rawMap) {
            rawMap.forEach((key, value) -> mapped.put(String.valueOf(key), value));
        }
        return mapped;
    }

    private Map<String, String> ensureTicketVoucherImage(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, Object> payload,
            Map<String, String> fields
    ) {
        List<String> queryCodes = new ArrayList<>();
        addIfAbsent(queryCodes, fulfillment.orderNo());
        addIfAbsent(queryCodes, firstField(fields, "orderCode", "orderNo", "parentOrderCode", "masterOrderCode"));
        RuntimeException lastException = null;
        for (String queryCode : queryCodes) {
            try {
                ZhiyoubaoGatewayResponse response = thirdPartyService.queryZhiyoubaoCodeImage(queryCode);
                Map<String, String> responseFields = response == null || response.fields() == null
                        ? Map.of()
                        : response.fields();
                if (response != null && response.success()
                        && StringUtils.hasText(ticketVoucherImage(fulfillment, responseFields))) {
                    Map<String, String> mergedFields = new LinkedHashMap<>(fields);
                    mergedFields.putAll(responseFields);
                    Map<String, Object> updatedPayload = new LinkedHashMap<>(payload);
                    updatedPayload.put("fields", mergedFields);
                    updatedPayload.put("codeImageQuery", jsonPayload(
                            "orderCode", queryCode,
                            "code", response.code(),
                            "description", response.description(),
                            "fields", responseFields
                    ));
                    lifecycleMapper.updateFulfillmentFromCallback(
                            fulfillment.fulfillmentNo(),
                            fulfillment.fulfillmentStatus(),
                            normalizeBlank(firstNonBlank(fulfillment.voucherCode(),
                                    firstField(mergedFields, "ticketCode", "voucherCode", "couponCode"))),
                            toJson(updatedPayload),
                            null
                    );
                    return mergedFields;
                }
            } catch (RuntimeException exception) {
                lastException = exception;
            }
        }
        if (lastException != null) {
            throw new BizException("ORDER_ZHIYOUBAO_CODE_IMAGE_UNAVAILABLE",
                    firstNonBlank(lastException.getMessage(), "智游宝未返回可用门票二维码"));
        }
        throw new BizException("ORDER_ZHIYOUBAO_CODE_IMAGE_UNAVAILABLE", "智游宝未返回可用门票二维码");
    }

    private String ticketVoucherImage(Map<String, String> fields) {
        return firstField(fields, "codeImage", "qrImage", "qrCodeUrl", "qrCode", "qrcode", "codeImg", "imageUrl", "img");
    }

    private String ticketVoucherImage(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, String> fields
    ) {
        if (fulfillment != null && "ZHIYOUBAO".equalsIgnoreCase(fulfillment.vendor())) {
            return firstField(fields, "img");
        }
        return ticketVoucherImage(fields);
    }

    private Map<String, String> zhiyoubaoDisplayFields(Map<String, String> fields) {
        Map<String, String> displayFields = new LinkedHashMap<>(fields == null ? Map.of() : fields);
        List.of(
                "qrCodePayload",
                "payload",
                "ticketCode",
                "voucherCode",
                "couponCode",
                "qrCodeUrl",
                "qrCode",
                "qrcode",
                "codeImage",
                "qrImage",
                "codeImg",
                "imageUrl",
                "src",
                "assistCheckNo",
                "checkCode",
                "scenicThirdCode"
        ).forEach(displayFields::remove);
        return displayFields;
    }

    private String normalizeTicketVoucherImage(String value) {
        String text = normalizeBlank(value);
        if (text == null) {
            return "";
        }
        String lowerText = text.toLowerCase(Locale.ROOT);
        if (lowerText.startsWith("http://")
                || lowerText.startsWith("https://")
                || lowerText.startsWith("data:")
                || lowerText.startsWith("wxfile://")
                || lowerText.startsWith("cloud://")
                || lowerText.startsWith("file://")) {
            return text;
        }

        String compactText = text.replaceAll("\\s+", "");
        if (!StringUtils.hasText(compactText)) {
            return "";
        }
        if (compactText.startsWith("/9j/")) {
            return "data:image/jpeg;base64," + compactText;
        }
        if (compactText.startsWith("iVBORw0KGgo")) {
            return "data:image/png;base64," + compactText;
        }
        if (compactText.startsWith("R0lGOD")) {
            return "data:image/gif;base64," + compactText;
        }
        if (compactText.startsWith("UklGR")) {
            return "data:image/webp;base64," + compactText;
        }
        if (compactText.length() > 100 && compactText.matches("[A-Za-z0-9+/=]+")) {
            return "data:image/jpeg;base64," + compactText;
        }
        return text;
    }

    private boolean hasDisplayableTicketVoucherImage(Map<String, Object> voucher) {
        if (voucher == null || voucher.isEmpty()) {
            return false;
        }
        return StringUtils.hasText(normalizeTicketVoucherImage(stringValue(voucher.get("codeImage"))))
                || StringUtils.hasText(normalizeTicketVoucherImage(stringValue(voucher.get("qrImage"))));
    }

    private Map<String, Object> localTicketVoucherPayload(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.OrderItemRow item,
            String ticketNo,
            String qrCodePayload,
            String codeImage,
            LocalDate visitDate,
            int totalUseTimes
    ) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("ticketCode", ticketNo);
        fields.put("voucherCode", ticketNo);
        fields.put("qrCodePayload", qrCodePayload);
        fields.put("codeImage", codeImage);
        fields.put("ticketStatus", "WAIT_USE");
        fields.put("usedNum", "0");
        fields.put("totalNum", String.valueOf(totalUseTimes));
        fields.put("orderCode", row.orderNo());
        fields.put("subOrderCode", item.lineNo());
        fields.put("visitDate", visitDate.toString());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("source", "LOCAL_FAST_PASS");
        payload.put("ticketCode", ticketNo);
        payload.put("voucherCode", ticketNo);
        payload.put("qrCodePayload", qrCodePayload);
        payload.put("fields", fields);
        return payload;
    }

    private Map<String, Object> zhiyoubaoTicketVoucherPayload(
            OrderLifecycleMapper.OrderRow row,
            ZhiyoubaoTicketIssueUnit unit,
            ZhiyoubaoGatewayResponse response,
            String voucherCode,
            int usedNum,
            int totalNum
    ) {
        Map<String, String> fields = zhiyoubaoTicketIssueFields(row, unit, response, voucherCode, usedNum, totalNum);
        return jsonPayload(
                "source", "ZHIYOUBAO",
                "fulfillmentNo", unit.fulfillmentNo(),
                "orderCode", row.orderNo(),
                "subOrderCode", unit.subOrderCode(),
                "localTicketCode", unit.localTicketCode(),
                "aggregateQuantity", unit.aggregateQuantity(),
                "lineNo", unit.item().lineNo(),
                "ticketIndex", unit.itemSequence(),
                "code", response == null ? "" : response.code(),
                "description", response == null ? "" : response.description(),
                "ticketCode", voucherCode,
                "voucherCode", voucherCode,
                "fields", fields
        );
    }

    private Map<String, String> zhiyoubaoTicketIssueFields(
            OrderLifecycleMapper.OrderRow row,
            ZhiyoubaoTicketIssueUnit unit,
            ZhiyoubaoGatewayResponse response,
            String voucherCode,
            int usedNum,
            int totalNum
    ) {
        Map<String, String> fields = response == null || response.fields() == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(response.fields());
        fields.put("orderCode", row.orderNo());
        fields.put("subOrderCode", unit.subOrderCode());
        fields.put("ticketCode", voucherCode);
        fields.put("voucherCode", voucherCode);
        fields.put("localTicketCode", unit.localTicketCode());
        fields.put("aggregateQuantity", String.valueOf(unit.aggregateQuantity()));
        fields.put("lineNo", unit.item().lineNo());
        fields.put("ticketIndex", String.valueOf(unit.itemSequence()));
        fields.put("usedNum", String.valueOf(Math.max(usedNum, 0)));
        fields.put("totalNum", String.valueOf(Math.max(totalNum, 0)));
        fields.put("ticketStatus", usedNum >= totalNum && totalNum > 0 ? "FULFILLED" : "WAIT_USE");
        return fields;
    }

    private void syncZhiyoubaoTicketInstance(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String fulfillmentNo,
            String voucherCode,
            String orderStatus,
            int usedNum,
            int totalNum,
            Map<String, String> fields,
            String source
    ) {
        String ticketNo = firstNonBlank(voucherCode);
        if (!StringUtils.hasText(ticketNo)) {
            return;
        }
        int resolvedTotalUseTimes = totalNum > 0
                ? totalNum
                : Math.max(items.stream().mapToInt(OrderLifecycleMapper.OrderItemRow::quantity).sum(), 1);
        int resolvedUsedTimes = Math.min(Math.max(usedNum, 0), resolvedTotalUseTimes);
        int remainingUseTimes = Math.max(resolvedTotalUseTimes - resolvedUsedTimes, 0);
        String ticketStatus = zhiyoubaoTicketInstanceStatus(orderStatus, resolvedUsedTimes, resolvedTotalUseTimes);
        String refundStatus = "REFUNDED".equalsIgnoreCase(orderStatus) ? "succeeded" : "none";
        boolean ticketReturn = "REFUNDED".equalsIgnoreCase(orderStatus);
        String operationType = ticketReturn ? "refund" : (resolvedUsedTimes > 0 ? "verify" : "issue");
        String operationSource = ticketReturn
                ? "ZHIYOUBAO_TICKET_RETURN"
                : "ZHIYOUBAO_" + normalizeDefault(source, "SYNC");
        String operationDescription = ticketReturn
                ? OrderRefundSource.ZHIYOUBAO.displayName()
                : (resolvedUsedTimes > 0 ? "智游宝票码核销同步补实例" : "智游宝票码出票同步补实例");
        OffsetDateTime now = OffsetDateTime.now();
        OrderLifecycleMapper.TicketInstanceRow existing = lifecycleMapper.findTicketInstanceByTicketNo(ticketNo);
        if (existing == null) {
            insertZhiyoubaoTicketInstance(
                    row,
                    items,
                    fulfillmentNo,
                    ticketNo,
                    ticketStatus,
                    resolvedTotalUseTimes,
                    remainingUseTimes,
                    resolvedUsedTimes,
                    refundStatus,
                    fields,
                    now
            );
            lifecycleMapper.insertTicketInstanceOperationLog(
                    nextBusinessNo("TL"),
                    ticketNo,
                    row.orderNo(),
                    operationType,
                    "success",
                    "thirdparty",
                    "zhiyoubao",
                    "",
                    null,
                    ticketStatus,
                    operationSource,
                    operationDescription,
                    toJson(jsonPayload(
                            "ticketNo", ticketNo,
                            "orderNo", row.orderNo(),
                            "fulfillmentNo", fulfillmentNo,
                            "source", source
                    )),
                    toJson(jsonPayload(
                            "status", ticketStatus,
                            "usedTimes", resolvedUsedTimes,
                            "totalUseTimes", resolvedTotalUseTimes
                    )),
                    now
            );
            return;
        }
        boolean statusChanged = !Objects.equals(existing.status(), ticketStatus)
                || existing.usedTimes() != resolvedUsedTimes
                || existing.remainingUseTimes() != remainingUseTimes
                || !Objects.equals(existing.refundStatus(), refundStatus);
        if (!statusChanged) {
            return;
        }
        lifecycleMapper.updateTicketInstanceState(
                ticketNo,
                ticketStatus,
                remainingUseTimes,
                resolvedUsedTimes,
                refundStatus,
                resolvedUsedTimes > 0 ? "zhiyoubao" : "",
                resolvedUsedTimes > 0 ? now : null,
                toJson(zhiyoubaoTicketInstanceExtraPayload(row, items, fulfillmentNo, ticketNo, fields, source)),
                "order-service",
                now
        );
        lifecycleMapper.insertTicketInstanceOperationLog(
                nextBusinessNo("TL"),
                ticketNo,
                row.orderNo(),
                ticketReturn ? "refund" : (resolvedUsedTimes > existing.usedTimes() ? "verify" : "sync"),
                "success",
                "thirdparty",
                "zhiyoubao",
                resolvedUsedTimes > 0 ? "zhiyoubao" : "",
                existing.status(),
                ticketStatus,
                operationSource,
                ticketReturn ? OrderRefundSource.ZHIYOUBAO.displayName() : "智游宝票码状态同步",
                toJson(jsonPayload(
                        "ticketNo", ticketNo,
                        "orderNo", row.orderNo(),
                        "fulfillmentNo", fulfillmentNo,
                        "usedTimes", resolvedUsedTimes,
                        "totalUseTimes", resolvedTotalUseTimes,
                        "source", source
                )),
                toJson(jsonPayload(
                        "status", ticketStatus,
                        "usedTimes", resolvedUsedTimes,
                        "remainingUseTimes", remainingUseTimes,
                        "refundStatus", refundStatus
                )),
                now
        );
    }

    /**
     * 智游宝核销只回写 park_order_fulfillment / admin_ticket_instance。
     * 套餐门票子项在 park_package_fulfillment，不补写控制台和小程序会一直待入园。
     * 智游宝票码 order_item_id 是套餐父行，不能复用本地快速通的 PKG-{itemNo}-{seq} 回写。
     */
    private void syncPackageTicketFulfillmentAfterZhiyoubao(String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            return;
        }
        List<OrderLifecycleMapper.PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<OrderLifecycleMapper.PackageFulfillmentRow> ticketItems = rows.stream()
                .filter(this::isZhiyoubaoPackageTicketItem)
                .toList();
        if (ticketItems.isEmpty()) {
            return;
        }
        List<OrderLifecycleMapper.TicketInstanceRow> tickets = lifecycleMapper.findTicketInstancesByOrderNo(orderNo);
        if (tickets == null || tickets.isEmpty()) {
            return;
        }
        List<OrderLifecycleMapper.TicketInstanceRow> activeTickets = tickets.stream()
                .filter(ticket -> ticket != null && !"succeeded".equalsIgnoreCase(firstNonBlank(ticket.refundStatus(), "")))
                .toList();
        if (activeTickets.isEmpty()) {
            return;
        }
        for (OrderLifecycleMapper.PackageFulfillmentRow item : ticketItems) {
            if (item == null || !StringUtils.hasText(item.itemNo())) {
                continue;
            }
            if ("REFUNDED".equalsIgnoreCase(item.status()) || "REFUNDING".equalsIgnoreCase(item.status())) {
                continue;
            }
            List<OrderLifecycleMapper.TicketInstanceRow> matched = ticketItems.size() == 1
                    ? activeTickets
                    : activeTickets.stream()
                    .filter(ticket -> packageTicketMatchesItem(item, ticket))
                    .toList();
            if (matched.isEmpty()) {
                continue;
            }
            int used = 0;
            for (OrderLifecycleMapper.TicketInstanceRow ticket : matched) {
                if (zhiyoubaoTicketInstanceUsed(ticket)) {
                    used++;
                }
            }
            String status = used >= matched.size() ? "USED" : (used > 0 ? "PARTIAL" : "UNUSED");
            int usedQuantity = "USED".equals(status) ? Math.max(item.quantity(), 1) : 0;
            if (usedQuantity == item.usedQuantity()
                    && status.equalsIgnoreCase(firstNonBlank(item.status(), ""))) {
                continue;
            }
            lifecycleMapper.markPackageFulfillmentUsed(orderNo, item.itemNo(), usedQuantity, status);
        }
    }

    private boolean isZhiyoubaoPackageTicketItem(OrderLifecycleMapper.PackageFulfillmentRow row) {
        return row != null && "ZHIYOUBAO".equalsIgnoreCase(row.fulfillmentType());
    }

    private boolean packageTicketMatchesItem(
            OrderLifecycleMapper.PackageFulfillmentRow item,
            OrderLifecycleMapper.TicketInstanceRow ticket
    ) {
        if (item == null || ticket == null) {
            return false;
        }
        String itemName = firstNonBlank(item.itemName(), "");
        String productName = firstNonBlank(ticket.productName(), "");
        return StringUtils.hasText(itemName)
                && StringUtils.hasText(productName)
                && (productName.contains(itemName) || itemName.contains(productName));
    }

    private boolean zhiyoubaoTicketInstanceUsed(OrderLifecycleMapper.TicketInstanceRow ticket) {
        if (ticket == null) {
            return false;
        }
        if (ticket.usedTimes() > 0 || ticket.remainingUseTimes() <= 0) {
            return true;
        }
        String status = firstNonBlank(ticket.status(), "").toLowerCase(Locale.ROOT).replace("-", "_");
        return "used".equals(status) || "partiallyused".equals(status) || "partially_used".equals(status);
    }

    private void insertZhiyoubaoTicketInstance(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String fulfillmentNo,
            String ticketNo,
            String status,
            int totalUseTimes,
            int remainingUseTimes,
            int usedTimes,
            String refundStatus,
            Map<String, String> fields,
            OffsetDateTime now
    ) {
        OrderLifecycleMapper.OrderItemRow primaryItem = items.isEmpty() ? null : items.get(0);
        Map<String, String> attributes = primaryItem == null ? Map.of() : attributesOf(primaryItem.attributes());
        LocalDate visitDate = resolveZhiyoubaoVisitDate(row, items, fields);
        String productName = resolveZhiyoubaoProductName(items);
        LocalDate validEndDate = visitDate == null ? null : twoDayTicketEndDate(productName, visitDate);
        lifecycleMapper.insertTicketInstance(
                ticketNo,
                row.orderNo(),
                primaryItem == null ? "" : primaryItem.lineNo(),
                firstNonBlank(primaryItem == null ? "" : primaryItem.itemId(), attributes.get("productId"), attributes.get("productCode")),
                firstNonBlank(attributes.get("productCode"), primaryItem == null ? "" : primaryItem.itemId()),
                productName,
                firstNonBlank(attributes.get("skuId"), ""),
                firstNonBlank(attributes.get("skuName"), attributes.get("skuText"), ""),
                valueFromContext(row, "memberNo", ""),
                maskedName(firstNonBlank(valueFromContext(row, "memberName", ""), row.contactName())),
                maskedName(firstNonBlank(row.contactName(), valueFromContext(row, "contactName", ""))),
                maskedMobile(firstNonBlank(row.contactPhone(), valueFromContext(row, "contactPhone", ""))),
                maskedCertificateNo(firstNonBlank(
                        valueFromContext(row, "certificateNo", ""),
                        valueFromContext(row, "idCard", ""),
                        valueFromContext(row, "idNo", ""),
                        valueFromContext(row, "cardNo", ""),
                        firstNonBlank(attributes.get("certificateNo"), attributes.get("idCard"), attributes.get("idNo"),
                                attributes.get("cardNo"))
                )),
                toJson(localTicketTravelerSnapshot(row, attributes)),
                visitDate,
                visitDate == null ? null : visitDate.atTime(LocalTime.MIN).atOffset(DEFAULT_ZONE_OFFSET),
                validEndDate == null ? null : validEndDate.atTime(LocalTime.MAX).withNano(0).atOffset(DEFAULT_ZONE_OFFSET),
                status,
                ticketNo,
                totalUseTimes,
                remainingUseTimes,
                usedTimes,
                refundStatus,
                resolveTicketInstanceChannel(row.channel()),
                "",
                now,
                toJson(zhiyoubaoTicketInstanceExtraPayload(row, items, fulfillmentNo, ticketNo, fields, "ISSUE")),
                "order-service"
        );
    }

    private Map<String, Object> zhiyoubaoTicketInstanceExtraPayload(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            String fulfillmentNo,
            String ticketNo,
            Map<String, String> fields,
            String source
    ) {
        return jsonPayload(
                "source", "ZHIYOUBAO",
                "syncSource", normalizeDefault(source, "SYNC"),
                "fulfillmentNo", fulfillmentNo,
                "orderNo", row.orderNo(),
                "ticketNo", ticketNo,
                "lineNos", items.stream().map(OrderLifecycleMapper.OrderItemRow::lineNo).toList(),
                "itemNames", items.stream().map(OrderLifecycleMapper.OrderItemRow::itemName).toList(),
                "fields", fields == null ? Map.of() : fields
        );
    }

    private LocalDate resolveZhiyoubaoVisitDate(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            Map<String, String> fields
    ) {
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            String visitDate = attributesOf(item.attributes()).get("visitDate");
            if (StringUtils.hasText(visitDate)) {
                return LocalDate.parse(visitDate.trim());
            }
        }
        String contextVisitDate = firstNonBlank(
                valueFromContext(row, "visitDate", null),
                valueFromContext(row, "useDate", null),
                firstField(fields, "visitDate", "useDate")
        );
        return StringUtils.hasText(contextVisitDate) ? LocalDate.parse(contextVisitDate.trim()) : null;
    }

    private String resolveZhiyoubaoProductName(List<OrderLifecycleMapper.OrderItemRow> items) {
        if (items.isEmpty()) {
            return "智游宝门票";
        }
        if (items.size() == 1) {
            return items.get(0).itemName();
        }
        return items.get(0).itemName() + "等";
    }

    /** 二日票本地有效期覆盖游玩日和次日，与套餐券、快速通一致。 */
    private LocalDate twoDayTicketEndDate(String productName, LocalDate visitDate) {
        if (productName != null && (productName.contains("2日票") || productName.contains("会员1088套餐"))) {
            return visitDate.plusDays(1);
        }
        return visitDate;
    }

    private String resolveTicketInstanceChannel(String orderChannel) {
        String normalized = firstNonBlank(orderChannel).toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ADMIN" -> "admin";
            case "WECHAT", "WECHAT_OFFICIAL_ACCOUNT" -> "wechat";
            case "OTA" -> "ota";
            case "OFFLINE", "POS" -> "offline";
            default -> "miniProgram";
        };
    }

    private String zhiyoubaoTicketInstanceStatus(String orderStatus, int usedTimes, int totalUseTimes) {
        String normalizedStatus = firstNonBlank(orderStatus).toUpperCase(Locale.ROOT);
        if ("REFUNDED".equals(normalizedStatus)) {
            return "refunded";
        }
        if ("CANCELED".equals(normalizedStatus) || "CLOSED".equals(normalizedStatus)) {
            return "voided";
        }
        if (totalUseTimes > 0 && usedTimes >= totalUseTimes) {
            return "used";
        }
        if (usedTimes > 0) {
            return "partiallyUsed";
        }
        return "unused";
    }

    private Map<String, Object> localTicketTravelerSnapshot(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> attributes
    ) {
        return jsonPayload(
                "holderNameMasked", maskedName(firstNonBlank(row.contactName(), valueFromContext(row, "contactName", ""))),
                "holderMobileMasked", maskedMobile(firstNonBlank(row.contactPhone(), valueFromContext(row, "contactPhone", ""))),
                "holderIdCardMasked", maskedCertificateNo(firstNonBlank(
                        valueFromContext(row, "certificateNo", ""),
                        valueFromContext(row, "idCard", ""),
                        valueFromContext(row, "idNo", ""),
                        valueFromContext(row, "cardNo", ""),
                        firstNonBlank(attributes.get("certificateNo"), attributes.get("idCard"), attributes.get("idNo"),
                                attributes.get("cardNo"))
                ))
        );
    }

    private String generateLocalTicketQrCodeImage(String payload) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 320, 320, hints);
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < matrix.getWidth(); x++) {
                for (int y = 0; y < matrix.getHeight(); y++) {
                    image.setRGB(x, y, matrix.get(x, y) ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
                }
            }
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            ImageIO.write(image, "png", outputStream);
            return Base64.getEncoder().encodeToString(outputStream.toByteArray());
        } catch (WriterException | java.io.IOException exception) {
            throw new BizException("ORDER_TICKET_QR_CODE_GENERATE_FAILED", "快速通二维码生成失败");
        }
    }

    private String maskedName(String value) {
        String text = normalizeBlank(value);
        if (text == null) {
            return "";
        }
        if (text.length() <= 1) {
            return "*";
        }
        if (text.length() == 2) {
            return text.charAt(0) + "*";
        }
        return text.charAt(0) + "*" + text.charAt(text.length() - 1);
    }

    private String maskedMobile(String value) {
        String text = normalizeBlank(value);
        if (text == null || text.length() < 7) {
            return "";
        }
        return text.substring(0, 3) + "****" + text.substring(text.length() - 4);
    }

    private String maskedCertificateNo(String value) {
        String text = normalizeBlank(value);
        if (text == null || text.length() < 8) {
            return "";
        }
        return text.substring(0, 4) + "********" + text.substring(text.length() - 4);
    }

    private Map<String, String> voucherFields(Map<String, Object> payload) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.putAll(toTextMap(payload.get("fields")));
        fields.putAll(toTextMap(payload.get("callback")));
        payload.forEach((key, value) -> {
            if (!(value instanceof Map<?, ?>) && value != null) {
                fields.putIfAbsent(key, String.valueOf(value));
            }
        });
        return fields;
    }

    private Map<String, String> callbackFields(ZhiyoubaoOrderStatusCallbackRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (request.fields() != null) {
            fields.putAll(request.fields());
        }
        putIfText(fields, "orderCode", request.orderCode());
        putIfText(fields, "subOrderCode", request.subOrderCode());
        putIfText(fields, "ticketCode", request.ticketCode());
        putIfText(fields, "voucherCode", request.voucherCode());
        putIfText(fields, "orderStatus", request.orderStatus());
        putIfText(fields, "ticketStatus", request.ticketStatus());
        putIfText(fields, "status", request.status());
        if (request.usedNum() != null) {
            fields.put("usedNum", String.valueOf(request.usedNum()));
        }
        if (request.totalNum() != null) {
            fields.put("totalNum", String.valueOf(request.totalNum()));
        }
        if (request.returnNum() != null) {
            fields.put("returnNum", String.valueOf(request.returnNum()));
        }
        if (request.callbackType() != null) {
            fields.put("callbackType", request.callbackType().code());
            fields.put("callbackTypeDisplay", request.callbackType().displayName());
        }
        return fields;
    }

    private int callbackUsedNum(ZhiyoubaoOrderStatusCallbackRequest request, Map<String, String> fields) {
        if (request.usedNum() != null) {
            return Math.max(request.usedNum(), 0);
        }
        return parseNonNegativeInt(firstField(fields, "usedNum", "useNum", "alreadyCheckNum", "checkedNum", "checkNum"), 0);
    }

    private int callbackReturnNum(ZhiyoubaoOrderStatusCallbackRequest request, Map<String, String> fields) {
        if (request.returnNum() != null) {
            return Math.max(request.returnNum(), 0);
        }
        return parseNonNegativeInt(firstField(fields, "returnNum", "retreatNum", "refundNum"), 0);
    }

    private int callbackTotalNum(
            ZhiyoubaoOrderStatusCallbackRequest request,
            Map<String, String> fields,
            OrderLifecycleMapper.OrderRow row
    ) {
        if (request.totalNum() != null && request.totalNum() > 0) {
            return request.totalNum();
        }
        int payloadTotal = parseNonNegativeInt(firstField(fields, "totalNum", "quantity", "needCheckNum", "totalQuantity"), 0);
        if (payloadTotal > 0) {
            return payloadTotal;
        }
        // 回退统计只计智游宝行，避免把本地快速通数量算进 totalNum 造成“部分退票”误判。
        return lifecycleMapper.findOrderItems(row.orderNo()).stream()
                .filter(item -> !isLocalFastPassItem(item))
                .mapToInt(OrderLifecycleMapper.OrderItemRow::quantity)
                .sum();
    }

    private StatusTransition zhiyoubaoStatusTransition(
            Map<String, String> fields,
            ZhiyoubaoCallbackBusinessType callbackType,
            int usedNum,
            int totalNum,
            int returnNum
    ) {
        String status = firstField(fields, "status", "ticketStatus", "orderStatus", "retreatStatus", "refundStatus",
                "cancelStatus");
        String normalized = status.toUpperCase(Locale.ROOT);
        if (callbackType == ZhiyoubaoCallbackBusinessType.TICKET_RETURN) {
            boolean fullReturn = returnNum <= 0 || totalNum <= 0 || returnNum >= totalNum;
            if (!fullReturn) {
                return new StatusTransition("PROCESSING", "PROCESSING", "PROCESSING", null, null);
            }
            return new StatusTransition("REFUNDED", "REFUNDED", "REFUNDED", "REFUNDED", null);
        }
        if (containsAny(normalized, "CANCEL", "CANCELED", "CANCELLED", "CLOSE", "取消")) {
            return new StatusTransition("CANCELED", "CANCELED", "CANCELED", null, OffsetDateTime.now());
        }
        if (totalNum > 0 && usedNum >= totalNum) {
            return new StatusTransition("USED", "FULFILLED", "FULFILLED", null, null);
        }
        if (usedNum > 0) {
            return new StatusTransition("PART_USED", "PART_USED", "PART_USED", null, null);
        }
        return new StatusTransition("WAIT_USE", "WAIT_USE", "WAIT_USE", null, null);
    }

    private boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (StringUtils.hasText(needle) && value.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private Map<String, Object> payloadMapOf(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }
        try {
            return new LinkedHashMap<>(objectMapper.readValue(json, OBJECT_MAP_TYPE));
        } catch (JacksonException exception) {
            throw new BizException("ORDER_JSON_INVALID", "订单 JSON 字段解析失败");
        }
    }

    private Map<String, Object> objectMapValue(Object value) {
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> converted = new LinkedHashMap<>();
            raw.forEach((key, entryValue) -> converted.put(String.valueOf(key), entryValue));
            return converted;
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return new LinkedHashMap<>(objectMapper.readValue(text, OBJECT_MAP_TYPE));
            } catch (JacksonException exception) {
                return looseObjectMapValue(text);
            }
        }
        return Map.of();
    }

    private Map<String, Object> looseObjectMapValue(String text) {
        String normalized = text == null ? "" : text.trim();
        if (!normalized.startsWith("{") || !normalized.endsWith("}")) {
            return Map.of("raw", normalized);
        }
        String body = normalized.substring(1, normalized.length() - 1).trim();
        if (!StringUtils.hasText(body)) {
            return Map.of();
        }
        Map<String, Object> converted = new LinkedHashMap<>();
        for (String entry : splitLooseEntries(body)) {
            int separator = looseKeyValueSeparator(entry);
            if (separator <= 0) {
                continue;
            }
            String key = entry.substring(0, separator).trim();
            String rawValue = entry.substring(separator + 1).trim();
            if (StringUtils.hasText(key)) {
                converted.put(key, looseObjectValue(rawValue));
            }
        }
        return converted.isEmpty() ? Map.of("raw", normalized) : converted;
    }

    private Object looseObjectValue(String value) {
        String normalized = value == null ? "" : value.trim();
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        if (normalized.startsWith("{") && normalized.endsWith("}")) {
            return looseObjectMapValue(normalized);
        }
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            String body = normalized.substring(1, normalized.length() - 1).trim();
            if (!StringUtils.hasText(body)) {
                return List.of();
            }
            return splitLooseEntries(body).stream()
                    .map(this::looseObjectValue)
                    .toList();
        }
        if ("true".equalsIgnoreCase(normalized) || "false".equalsIgnoreCase(normalized)) {
            return Boolean.parseBoolean(normalized);
        }
        try {
            return Long.parseLong(normalized);
        } catch (NumberFormatException ignored) {
            return normalized;
        }
    }

    private List<String> splitLooseEntries(String body) {
        List<String> entries = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int index = 0; index < body.length(); index++) {
            char value = body.charAt(index);
            if (value == '[' || value == '{') {
                depth++;
            } else if (value == ']' || value == '}') {
                depth = Math.max(0, depth - 1);
            } else if (value == ',' && depth == 0) {
                String entry = body.substring(start, index).trim();
                if (StringUtils.hasText(entry)) {
                    entries.add(entry);
                }
                start = index + 1;
            }
        }
        String entry = body.substring(start).trim();
        if (StringUtils.hasText(entry)) {
            entries.add(entry);
        }
        return entries;
    }

    private int looseKeyValueSeparator(String entry) {
        int equals = entry.indexOf('=');
        int colon = entry.indexOf(':');
        if (equals < 0) {
            return colon;
        }
        if (colon < 0) {
            return equals;
        }
        return Math.min(equals, colon);
    }

    private List<String> stringListValue(Object value, List<String> defaultValue) {
        if (value instanceof List<?> values) {
            List<String> converted = values.stream()
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .toList();
            return converted.isEmpty() ? defaultValue : converted;
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            String trimmed = text.trim();
            if (trimmed.startsWith("[")) {
                try {
                    List<String> parsed = objectMapper.readValue(trimmed, STRING_LIST_TYPE);
                    List<String> converted = parsed == null ? List.of() : parsed.stream()
                            .filter(StringUtils::hasText)
                            .map(String::trim)
                            .toList();
                    return converted.isEmpty() ? defaultValue : converted;
                } catch (JacksonException exception) {
                    throw new BizException("ORDER_JSON_INVALID", "订单 JSON 数组解析失败");
                }
            }
            List<String> split = List.of(trimmed.split("[,，;；|\\s]+")).stream()
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .toList();
            return split.isEmpty() ? defaultValue : split;
        }
        return defaultValue;
    }

    private List<Map<String, Object>> objectListOf(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<Map<String, Object>> values = objectMapper.readValue(json, OBJECT_MAP_LIST_TYPE);
            return values == null ? List.of() : values;
        } catch (JacksonException exception) {
            throw new BizException("ORDER_JSON_INVALID", "订单 JSON 数组解析失败");
        }
    }

    private long ticketOrderAmountCent(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        if (row.payableAmountCent() > 0) {
            return row.payableAmountCent();
        }
        long faceAmountCent = items.stream().mapToLong(OrderLifecycleMapper.OrderItemRow::amountCent).sum();
        return Math.max(faceAmountCent, 0L);
    }

    private boolean isHotelPackageChildTicketOrder(OrderLifecycleMapper.OrderRow row) {
        if (row == null || !"TICKET".equalsIgnoreCase(row.sceneType())) {
            return false;
        }
        return "HOTEL".equalsIgnoreCase(valueFromContext(row, "sourceSceneType", ""))
                && StringUtils.hasText(valueFromContext(row, "sourceOrderNo", ""));
    }

    private Map<String, String> toTextMap(Object value) {
        if (!(value instanceof Map<?, ?> raw)) {
            return new LinkedHashMap<>();
        }
        Map<String, String> converted = new LinkedHashMap<>();
        raw.forEach((key, fieldValue) -> {
            if (key != null && fieldValue != null) {
                converted.put(String.valueOf(key), String.valueOf(fieldValue));
            }
        });
        return converted;
    }

    private void putIfText(Map<String, String> target, String key, String value) {
        if (StringUtils.hasText(value)) {
            target.put(key, value.trim());
        }
    }

    private void addIfAbsent(List<String> target, String value) {
        String text = normalizeBlank(value);
        if (text != null && !target.contains(text)) {
            target.add(text);
        }
    }

    private String firstField(Map<String, String> fields, String... keys) {
        for (String key : keys) {
            String value = fields == null ? null : fields.get(key);
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private int parseNonNegativeInt(String value, int defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Math.max(Integer.parseInt(value.trim()), 0);
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private OrderView loadOrder(String userId, String orderNo, boolean requireTicketVoucherImage) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrder(required(userId, "userId"), required(orderNo, "orderNo"));
        if (row == null) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
        return loadOrder(row, requireTicketVoucherImage);
    }

    private OrderView loadOrderByOrderNo(String orderNo, boolean requireTicketVoucherImage) {
        return loadOrderByOrderNo(orderNo, requireTicketVoucherImage, null);
    }

    private OrderView loadOrderByOrderNo(String orderNo, boolean requireTicketVoucherImage, ViewerIdentity viewer) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrderByOrderNo(required(orderNo, "orderNo"));
        if (row == null) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
        return loadOrder(row, requireTicketVoucherImage, viewer);
    }

    private OrderView loadOrder(OrderLifecycleMapper.OrderRow row, boolean requireTicketVoucherImage) {
        return loadOrder(row, requireTicketVoucherImage, null);
    }

    private OrderView loadOrder(OrderLifecycleMapper.OrderRow row, boolean requireTicketVoucherImage, ViewerIdentity viewer) {
        boolean listView = !requireTicketVoucherImage;
        row = syncProcessingRefundStatus(row);
        OrderLifecycleMapper.OrderRow resolvedRow = row;
        List<OrderLifecycleMapper.OrderItemRow> itemRows = lifecycleMapper.findOrderItems(row.orderNo());
        // 列表不查年卡资产，避免额外 SQL；详情再按角色拼年卡视图。
        List<OrderLifecycleMapper.AnnualCardAssetRow> annualCardRows = listView ? List.of() : annualCardAssetRows(row);
        String annualCardRole = listView ? null : annualCardViewerRole(row, itemRows, annualCardRows, viewer);
        // 详情才组装票码（含 shortLink base64）；列表等轻量视图跳过，避免把入园码图打进分页响应。
        List<Map<String, Object>> vouchers = requireTicketVoucherImage
                ? ticketVouchers(row, true, itemRows)
                : List.of();
        List<OrderItemView> items = toDisplayOrderItems(
                resolvedRow.sceneType(),
                itemRows,
                annualCardRoleSuffix(annualCardRole),
                vouchers,
                listView
        );
        Map<String, String> context = new LinkedHashMap<>(attributesOf(row.contextPayload()));
        if (!listView) {
            // 失败原因解析会扫履约/事件/退款，列表不需要。
            context = enrichAftersaleFailureContext(row, context);
        }
        context = enrichAftersaleContext(row, context);
        context = enrichLogisticsContext(row, context, listView);
        Map<String, Object> packageDetail = packageOrderFulfillmentService == null
                ? null
                : packageOrderFulfillmentService.packageDetail(row, true);
        String orderType = packageOrderFulfillmentService == null ? row.orderType() : packageOrderFulfillmentService.orderType(row);
        return new OrderView(
                row.orderNo(),
                row.userId(),
                row.sceneType(),
                row.orderStatus(),
                row.paymentChannel(),
                row.channel(),
                row.originalAmountCent(),
                row.freightAmountCent(),
                row.discountAmountCent(),
                row.freightDiscountCent(),
                row.payableAmountCent(),
                row.quoteSnapshotNo(),
                row.promotionSnapshotNo(),
                row.payNo(),
                paymentStatus(row),
                stringListOf(row.selectedCouponNos()),
                row.contactName(),
                row.contactPhone(),
                row.remark(),
                context,
                items,
                vouchers,
                listView ? List.of() : annualCards(row, annualCardRows, annualCardRole),
                row.paidAt(),
                payExpireAt(row),
                row.createdAt(),
                row.updatedAt(),
                orderType,
                row.parentOrderNo(),
                packageOrderFulfillmentService == null ? null : packageOrderFulfillmentService.qrDisplayStatus(row),
                packageDetail,
                packageDetail == null ? null : (packageOrderFulfillmentService == null ? null : packageOrderFulfillmentService.packageItemCount(row)),
                packageDetail == null ? null : (packageOrderFulfillmentService == null ? null : packageOrderFulfillmentService.packageFulfilledCount(row))
        );
    }

    /**
     * 年卡赠送订单的查看者身份：scope 查询带入的会员手机号/身份证，
     * 用于可见性匹配后的商品名角色后缀与年卡视图角色标注。
     */
    private record ViewerIdentity(String userId, String memberNo, String phone, String idCard) {
    }

    private ViewerIdentity viewerIdentity(String userId, String memberNo, String phone, String idCard) {
        return new ViewerIdentity(normalizeText(userId), normalizeText(memberNo), normalizeText(phone), normalizeText(idCard));
    }

    private List<OrderLifecycleMapper.AnnualCardAssetRow> annualCardAssetRows(OrderLifecycleMapper.OrderRow row) {
        if (row == null || !"TICKET".equals(row.sceneType())) {
            return List.of();
        }
        List<OrderLifecycleMapper.AnnualCardAssetRow> cards = lifecycleMapper.findAnnualCardsByOrder(row.orderNo());
        return cards == null ? List.of() : cards;
    }

    /**
     * 年卡订单按查看者身份判定角色：下单手机号与持卡人一致为自用（SELF），
     * 仅购买侧匹配为购买人（BUYER），仅持卡人（手机号或身份证）匹配为赠送人（GIFTEE）。
     * 非年卡订单或无查看者身份返回 null，商品名与年卡视图保持原样。
     */
    private String annualCardViewerRole(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> itemRows,
            List<OrderLifecycleMapper.AnnualCardAssetRow> cards,
            ViewerIdentity viewer
    ) {
        if (viewer == null || cards.isEmpty() || itemRows.stream().noneMatch(this::isAnnualCardItem)) {
            return null;
        }
        Map<String, String> orderContext = attributesOf(row.contextPayload());
        // 购买人只按下单归属判定（账号/会员号/会员手机号）；联系人手机号在赠送场景填的是被赠送人，不能作为购买人依据。
        boolean buyer = StringUtils.hasText(viewer.userId()) && viewer.userId().equals(row.userId());
        if (!buyer && StringUtils.hasText(viewer.memberNo())) {
            buyer = viewer.memberNo().equals(orderContext.get("memberNo"));
        }
        if (!buyer && StringUtils.hasText(viewer.phone())) {
            buyer = viewer.phone().equals(orderContext.get("memberPhone"));
        }
        // 角色以手机号为准：自用=购买侧且持卡人手机号一致；身份证匹配只让被赠送人可见并显示赠送人，不升级为自用。
        boolean holderByPhone = cards.stream().anyMatch(card ->
                StringUtils.hasText(viewer.phone()) && viewer.phone().equals(card.holderMobile()));
        boolean holderByIdCard = cards.stream().anyMatch(card ->
                StringUtils.hasText(viewer.idCard()) && viewer.idCard().equals(card.holderIdCard()));
        if (buyer && holderByPhone) {
            return "SELF";
        }
        if (buyer) {
            return "BUYER";
        }
        if (holderByPhone || holderByIdCard) {
            return "GIFTEE";
        }
        return null;
    }

    private String annualCardRoleLabel(String role) {
        if (role == null) {
            return null;
        }
        return switch (role) {
            case "SELF" -> "自用";
            case "BUYER" -> "购买人";
            case "GIFTEE" -> "赠送人";
            default -> null;
        };
    }

    private String annualCardRoleSuffix(String role) {
        String label = annualCardRoleLabel(role);
        return label == null ? null : "（" + label + "）";
    }

    private Map<String, String> enrichAftersaleContext(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> context
    ) {
        Map<String, String> enriched = new LinkedHashMap<>(context == null ? Map.of() : context);
        if (row == null) {
            return enriched;
        }
        OrderLifecycleMapper.AftersaleApplicationRow application = lifecycleMapper.findLatestRefundApplication(row.orderNo());
        OrderLifecycleMapper.RefundRow latestRefund = lifecycleMapper.findLatestRefund(row.orderNo());
        if (application == null && latestRefund == null) {
            return enriched;
        }
        if (application != null) {
            Map<String, Object> payload = payloadMapOf(application.payload());
            String rawStatus = firstNonBlank(application.aftersaleStatus(), textValue(payload.get("aftersaleStatus")));
            String normalizedStatus = normalizeAuxiliaryStatus(rawStatus);
            // 优先 payload.aftersaleNo（历史 AFTERSALE_ 主键可回填 RF 展示号），再回退 recordId。
            putIfText(
                    enriched,
                    "aftersaleNo",
                    firstNonBlank(textValue(payload.get("aftersaleNo")), application.recordId())
            );
            putIfText(enriched, "aftersaleStatusRaw", rawStatus);
            putIfText(enriched, "aftersaleStatus", normalizedStatus);
            putIfText(enriched, "refundApplyStatus", normalizedStatus);
            putIfText(enriched, "refundApplyStatusRaw", rawStatus);
            putIfText(enriched, "aftersaleType", textValue(payload.get("aftersaleType")));
            putIfText(enriched, "aftersaleReason", textValue(payload.get("reason")));
            putIfText(enriched, "refundReason", textValue(payload.get("reason")));
            Long requestedAmount = longValue(payload.get("requestedAmount"));
            if (requestedAmount != null) {
                enriched.put("refundAmountCent", String.valueOf(requestedAmount));
                enriched.put("aftersaleAmountCent", String.valueOf(requestedAmount));
            }
            if (application.updatedAt() != null) {
                enriched.put("aftersaleUpdatedAt", application.updatedAt().toString());
            }
        }
        // 小程序售后单号优先展示 RF2026… 退款号，而不是 AFTERSALE_ 内部申请号。
        if (latestRefund != null) {
            putIfText(enriched, "refundNo", latestRefund.refundNo());
            if (!StringUtils.hasText(enriched.get("refundAmountCent")) && latestRefund.refundAmountCent() > 0) {
                enriched.put("refundAmountCent", String.valueOf(latestRefund.refundAmountCent()));
                enriched.put("aftersaleAmountCent", String.valueOf(latestRefund.refundAmountCent()));
            }
        }
        return enriched;
    }

    private Map<String, String> enrichLogisticsContext(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> context
    ) {
        return enrichLogisticsContext(row, context, false);
    }

    private Map<String, String> enrichLogisticsContext(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> context,
            boolean listView
    ) {
        Map<String, String> enriched = new LinkedHashMap<>(context == null ? Map.of() : context);
        if (row == null || !"MALL".equalsIgnoreCase(row.sceneType())) {
            return enriched;
        }

        OrderLifecycleMapper.LogisticsDetailRow logistics = lifecycleMapper.findLatestLogisticsDetail(row.orderNo());
        if (logistics == null) {
            return enriched;
        }

        Map<String, Object> payload = payloadMapOf(logistics.payload());
        String companyName = firstNonBlank(
                textValue(payload.get("companyName")),
                textValue(payload.get("deliveryCompany")),
                textValue(payload.get("logisticsCompany")),
                textValue(payload.get("expressCompany")),
                textValue(payload.get("courierCompany"))
        );
        String trackingNumber = firstNonBlank(
                logistics.trackingNumber(),
                textValue(payload.get("trackingNumber")),
                textValue(payload.get("waybillNo")),
                textValue(payload.get("logisticsNo")),
                textValue(payload.get("deliveryNo")),
                textValue(payload.get("expressNo"))
        );
        String statusText = firstNonBlank(
                logistics.statusText(),
                textValue(payload.get("statusText")),
                textValue(payload.get("logisticsStatusText")),
                textValue(payload.get("deliveryStatusText")),
                textValue(payload.get("shipmentStatusText")),
                textValue(payload.get("trackingStatusText"))
        );
        String status = firstNonBlank(
                logistics.status(),
                textValue(payload.get("logisticsStatus"))
        );

        putIfText(enriched, "deliveryCompany", companyName);
        putIfText(enriched, "logisticsCompany", companyName);
        putIfText(enriched, "expressCompany", companyName);
        putIfText(enriched, "courierCompany", companyName);
        putIfText(enriched, "trackingNumber", trackingNumber);
        putIfText(enriched, "waybillNo", trackingNumber);
        putIfText(enriched, "logisticsNo", trackingNumber);
        putIfText(enriched, "deliveryNo", trackingNumber);
        putIfText(enriched, "expressNo", trackingNumber);
        putIfText(enriched, "logisticsStatus", status);
        putIfText(enriched, "logisticsStatusText", statusText);
        putIfText(enriched, "deliveryStatusText", statusText);
        putIfText(enriched, "shipmentStatusText", statusText);
        putIfText(enriched, "trackingStatusText", statusText);
        if (logistics.updatedAt() != null) {
            enriched.put("logisticsUpdatedAt", logistics.updatedAt().toString());
        }
        // 物流轨迹只在详情需要；列表保留运单号即可判断「查看物流」。
        if (!listView && payload.get("traces") != null) {
            enriched.put("logisticsTraces", toJson(payload.get("traces")));
        }
        return enriched;
    }

    private Map<String, String> enrichAftersaleFailureContext(
            OrderLifecycleMapper.OrderRow row,
            Map<String, String> context
    ) {
        Map<String, String> enriched = new LinkedHashMap<>(context == null ? Map.of() : context);
        String failureReason = resolveLatestAftersaleFailureReason(row);
        putIfText(enriched, "aftersaleFailureReason", failureReason);
        putIfText(enriched, "orderFailureReason", failureReason);
        putIfText(enriched, "fulfillmentFailureReason", failureReason);
        return enriched;
    }

    private String resolveLatestAftersaleFailureReason(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return "";
        }
        return firstNonBlank(
                resolveFulfillmentFailureReason(row.orderNo()),
                resolveStatusEventFailureReason(row.orderNo()),
                resolveRefundFailureReason(row.orderNo())
        );
    }

    private String resolveFulfillmentFailureReason(String orderNo) {
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(orderNo, null, null);
        for (int index = fulfillments.size() - 1; index >= 0; index--) {
            OrderLifecycleMapper.FulfillmentRow fulfillment = fulfillments.get(index);
            Map<String, Object> payload = payloadMapOf(fulfillment.voucherPayload());
            Map<String, String> fields = voucherFields(payload);
            String failureReason = readableFailureText(
                    fulfillment.errorMessage(),
                    textValue(payload.get("description")),
                    textValue(payload.get("message")),
                    textValue(payload.get("error")),
                    textValue(payload.get("detail")),
                    firstField(fields, "description", "message", "error", "detail", "reason", "msg")
            );
            if (StringUtils.hasText(failureReason)) {
                return failureReason;
            }
        }
        return "";
    }

    private String resolveStatusEventFailureReason(String orderNo) {
        OrderLifecycleMapper.StatusEventRow event = lifecycleMapper.findLatestRelevantStatusEvent(orderNo);
        if (event == null) {
            return "";
        }
        Map<String, Object> payload = payloadMapOf(event.eventPayload());
        Map<String, String> fields = toTextMap(payload.get("fields"));
        Map<String, String> thirdparty = toTextMap(payload.get("thirdparty"));
        String eventType = firstNonBlank(event.eventType()).toUpperCase(Locale.ROOT);
        // 非失败事件（如运维补齐退款终态）常带 reason 成功说明，不能当失败原因展示。
        if (!(eventType.contains("FAIL") || eventType.contains("ERROR") || eventType.contains("COMPENSATION"))) {
            return readableFailureText(
                    textValue(payload.get("error")),
                    textValue(payload.get("issueError"))
            );
        }
        return readableFailureText(
                textValue(payload.get("error")),
                textValue(payload.get("issueError")),
                textValue(payload.get("detail")),
                textValue(payload.get("message")),
                textValue(payload.get("remark")),
                textValue(payload.get("description")),
                textValue(payload.get("reason")),
                firstField(fields, "description", "message", "error", "detail", "reason", "msg"),
                firstField(thirdparty, "error", "message", "detail", "reason")
        );
    }

    private String resolveRefundFailureReason(String orderNo) {
        OrderLifecycleMapper.RefundRow refund = lifecycleMapper.findLatestRefund(orderNo);
        if (refund == null) {
            return "";
        }
        Map<String, Object> payload = payloadMapOf(refund.thirdpartyPayload());
        Map<String, String> thirdparty = toTextMap(payload.get("thirdparty"));
        Map<String, String> fields = toTextMap(payload.get("fields"));
        Map<String, String> pay = toTextMap(payload.get("pay"));
        String refundStatus = firstNonBlank(refund.refundStatus()).toUpperCase(Locale.ROOT);
        // 成功退款的 reason 是申请原因/运维补偿备注，不能当失败原因展示。
        boolean refundSucceeded = Set.of("SUCCESS", "REFUNDED").contains(refundStatus);
        return readableFailureText(
                refund.errorMessage(),
                textValue(payload.get("error")),
                textValue(payload.get("message")),
                textValue(payload.get("detail")),
                firstField(thirdparty, "error", "message", "detail", "reason"),
                firstField(fields, "description", "message", "error", "detail", "reason", "msg"),
                firstField(pay, "errorMessage", "message", "detail"),
                refundSucceeded ? null : refund.reason()
        );
    }

    private String readableFailureText(String... candidates) {
        for (String candidate : candidates) {
            String normalized = normalizeFailureReason(candidate);
            if (isReadableFailureReason(normalized)) {
                return normalized;
            }
        }
        return "";
    }

    private boolean isReadableFailureReason(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim();
        // 智游宝成功回执常带 description=成功，不能当作售后失败原因回传给 BFF/小程序。
        if (isSuccessLikeFailureReason(normalized)) {
            return false;
        }
        return normalized.length() >= 2 && !normalized.matches("^[A-Z0-9_\\-]+$");
    }

    private boolean isSuccessLikeFailureReason(String value) {
        String normalized = value.trim();
        String key = normalized
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "")
                .toLowerCase(Locale.ROOT);
        if (Set.of(
                "成功",
                "success",
                "ok",
                "true",
                "0",
                "退款成功",
                "退票成功",
                "处理成功",
                "retreatsuccess",
                "refundsuccess"
        ).contains(key)) {
            return true;
        }
        // 运维补齐/漏退补偿/自动退款成功类备注，属于成功说明而不是失败原因。
        return normalized.contains("补齐订单退款终态")
                || normalized.contains("微信支付已成功")
                || normalized.contains("数据修复")
                || normalized.contains("漏退补偿")
                || normalized.contains("混合单智游宝已退票")
                || normalized.contains("微信退款已发起并关闭本地快速通")
                || normalized.contains("智游宝退票回调自动退款")
                || normalized.contains("智游宝退票回调已自动审核并退款")
                || (normalized.contains("已成功") && !normalized.contains("失败"));
    }

    private String normalizeFailureReason(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String normalized = value.trim();
        for (String prefix : Set.of("下单失败：", "退款失败：")) {
            String repeated = prefix + prefix;
            while (normalized.startsWith(repeated)) {
                normalized = normalized.substring(prefix.length());
            }
        }
        return normalized;
    }

    private String textValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String paymentStatus(OrderLifecycleMapper.OrderRow row) {
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        if (List.of("REFUND_REQUESTED", "REFUNDING", "PART_REFUNDED", "AFTER_SALE").contains(orderStatus)
                || List.of("REQUESTED", "PROCESSING", "PART_REFUNDED").contains(refundStatus)) {
            return "refunding";
        }
        if ("REFUNDED".equals(orderStatus) || "REFUNDED".equals(refundStatus)) {
            return "refunded";
        }
        if (List.of("PAID", "FULFILLING", "WAIT_USE", "FULFILLED", "PART_USED", "USED", "COMPLETED").contains(orderStatus)) {
            return "paid";
        }
        if ("CLOSED".equals(orderStatus) && row.paidAt() != null) {
            return "paid";
        }
        return "unpaid";
    }


    /**
     * 套餐订单详情展示项：
     * - 无入园码：按 packageComposition 拆成多条（成人/儿童标题）。
     * - 有入园码：按凭证张数拆行，标题用凭证 productName（含 -成人/-儿童），lineNo 与凭证一致，避免空页与错挂。
     */
    private List<OrderItemView> toDisplayOrderItems(
            String sceneType,
            List<OrderLifecycleMapper.OrderItemRow> itemRows,
            String annualCardSuffix,
            List<Map<String, Object>> vouchers
    ) {
        return toDisplayOrderItems(sceneType, itemRows, annualCardSuffix, vouchers, false);
    }

    private List<OrderItemView> toDisplayOrderItems(
            String sceneType,
            List<OrderLifecycleMapper.OrderItemRow> itemRows,
            String annualCardSuffix,
            List<Map<String, Object>> vouchers,
            boolean listView
    ) {
        List<OrderItemView> items = new ArrayList<>();
        for (OrderLifecycleMapper.OrderItemRow item : itemRows) {
            Map<String, String> attributes = attributesOf(item.attributes());
            if (!"combo".equalsIgnoreCase(attributes.get("productType"))) {
                // 年卡赠送订单按查看者角色给商品名拼后缀（自用/购买人/赠送人），其余商品名保持原样。
                String displayName = annualCardSuffix != null && isAnnualCardItem(item)
                        ? item.itemName() + annualCardSuffix
                        : PackageOrderFulfillmentService.displayPackageProductTitle(item.itemId(), item.itemName());
                Map<String, String> displayAttributes = enrichOrderItemImage(sceneType, item, attributes);
                if (listView) {
                    displayAttributes = slimListItemAttributes(displayAttributes);
                }
                items.add(new OrderItemView(
                        item.lineNo(),
                        item.itemId(),
                        item.itemType(),
                        displayName,
                        item.categoryId(),
                        item.brandId(),
                        item.unitPriceCent(),
                        item.quantity(),
                        item.amountCent(),
                        displayAttributes
                ));
                continue;
            }
            List<Map<String, Object>> lineVouchers = comboVouchersForItem(item, vouchers);
            if (!lineVouchers.isEmpty()) {
                for (int index = 0; index < lineVouchers.size(); index++) {
                    Map<String, Object> voucher = lineVouchers.get(index);
                    String title = firstNonBlank(
                            stringValue(voucher.get("productName")),
                            stringValue(voucher.get("ticketName")),
                            stringValue(voucher.get("itemName")),
                            item.itemName()
                    );
                    items.add(comboDisplayItem(sceneType, item, attributes, title, index, listView));
                }
                continue;
            }
            int purchaseQuantity = Math.max(item.quantity(), 1);
            List<String> roles = expandPackageCompositionRoles(attributes.get("packageComposition"));
            if (roles.isEmpty()) {
                int personCount = comboPackagePersonCount(attributes);
                for (int index = 0; index < purchaseQuantity * personCount; index++) {
                    items.add(comboDisplayItem(sceneType, item, attributes, item.itemName(), index, listView));
                }
                continue;
            }
            int index = 0;
            for (int copy = 0; copy < purchaseQuantity; copy++) {
                for (String role : roles) {
                    String title = firstNonBlank(item.itemName()) + "-" + role;
                    items.add(comboDisplayItem(sceneType, item, attributes, title, index, listView));
                    index++;
                }
            }
        }
        return items;
    }

    private List<Map<String, Object>> comboVouchersForItem(
            OrderLifecycleMapper.OrderItemRow item,
            List<Map<String, Object>> vouchers
    ) {
        if (item == null || vouchers == null || vouchers.isEmpty()) {
            return List.of();
        }
        String baseLineNo = firstNonBlank(item.lineNo());
        List<Map<String, Object>> matched = new ArrayList<>();
        for (Map<String, Object> voucher : vouchers) {
            if (!hasDisplayableTicketVoucherImage(voucher)) {
                continue;
            }
            String voucherLineNo = firstNonBlank(stringValue(voucher.get("lineNo")));
            if (!StringUtils.hasText(voucherLineNo) && voucher.get("rawFields") instanceof Map<?, ?> raw) {
                voucherLineNo = firstNonBlank(stringValue(raw.get("lineNo")));
            }
            if (!StringUtils.hasText(baseLineNo)
                    || voucherLineNo.equals(baseLineNo)
                    || voucherLineNo.startsWith(baseLineNo + "#")) {
                matched.add(voucher);
            }
        }
        return List.copyOf(matched);
    }

    private OrderItemView comboDisplayItem(
            String sceneType,
            OrderLifecycleMapper.OrderItemRow item,
            Map<String, String> attributes,
            String title,
            int index
    ) {
        return comboDisplayItem(sceneType, item, attributes, title, index, false);
    }

    private OrderItemView comboDisplayItem(
            String sceneType,
            OrderLifecycleMapper.OrderItemRow item,
            Map<String, String> attributes,
            String title,
            int index,
            boolean listView
    ) {
        Map<String, String> displayAttributes = new LinkedHashMap<>(attributes == null ? Map.of() : attributes);
        displayAttributes.put("comboDisplayIndex", String.valueOf(index));
        displayAttributes.put("comboDisplayRoleTitle", title);
        displayAttributes = enrichOrderItemImage(sceneType, item, displayAttributes);
        if (listView) {
            displayAttributes = slimListItemAttributes(displayAttributes);
        }
        return new OrderItemView(
                item.lineNo() + "#" + (index + 1),
                item.itemId(),
                item.itemType(),
                title,
                item.categoryId(),
                item.brandId(),
                item.unitPriceCent(),
                1,
                index == 0 ? item.amountCent() : 0L,
                displayAttributes
        );
    }

    /**
     * 列表只保留首页卡片需要的商品属性，去掉说明 HTML、出行人、规则等大字段。
     */
    private Map<String, String> slimListItemAttributes(Map<String, String> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return Map.of();
        }
        Map<String, String> slim = new LinkedHashMap<>();
        for (String key : LIST_ITEM_ATTRIBUTE_KEYS) {
            putIfText(slim, key, attributes.get(key));
        }
        return slim;
    }

    private static final Set<String> LIST_ITEM_ATTRIBUTE_KEYS = Set.of(
            "imageUrl",
            "imageSrc",
            "mainImageUrl",
            "visitDate",
            "skuId",
            "skuName",
            "specName",
            "merchantName",
            "shopName",
            "trackingNumber",
            "waybillNo",
            "expressNo",
            "roomTitle",
            "ratePlanTitle",
            "productType",
            "fulfillmentType",
            "categorySection",
            "itemType",
            "categoryId",
            "categoryCode",
            "checkInDate",
            "checkOutDate",
            "comboDisplayIndex",
            "comboDisplayRoleTitle",
            "packageComposition",
            "packagePersonCount"
    );

    /**
     * 解析套餐组成文案为角色序列，例如 {@code 成人×2,儿童×1} → [成人, 成人, 儿童]。
     */
    private List<String> expandPackageCompositionRoles(String packageComposition) {
        String raw = normalizeBlank(packageComposition);
        if (raw == null) {
            return List.of();
        }
        List<String> roles = new ArrayList<>();
        String normalized = raw.replace('×', 'x').replace('Ｘ', 'x').replace('＊', 'x').replace('*', 'x');
        for (String part : normalized.split("[,，、;；]+")) {
            String token = part == null ? "" : part.trim();
            if (!StringUtils.hasText(token)) {
                continue;
            }
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("^(.+?)\\s*[xX]\\s*(\\d+)$")
                    .matcher(token);
            if (matcher.matches()) {
                String role = matcher.group(1).trim();
                int count = Math.max(Integer.parseInt(matcher.group(2)), 0);
                for (int i = 0; i < count; i++) {
                    roles.add(role);
                }
                continue;
            }
            roles.add(token);
        }
        return roles;
    }

    private Map<String, String> enrichOrderItemImage(
            String sceneType,
            OrderLifecycleMapper.OrderItemRow item,
            Map<String, String> attributes
    ) {
        String existingImageUrl = firstOrderItemImage(attributes);
        if (StringUtils.hasText(existingImageUrl)) {
            return fillOrderItemImageAliases(attributes, existingImageUrl);
        }
        if (item == null) {
            return attributes;
        }
        String skuId = attributes == null ? "" : firstNonBlank(attributes.get("skuId"));
        String categoryId = firstNonBlank(item.categoryId());
        String imageUrl = catalogMapper.findOrderItemImage(
                firstNonBlank(sceneType).toUpperCase(Locale.ROOT),
                item.itemId(),
                skuId,
                categoryId
        );
        if (!StringUtils.hasText(imageUrl)) {
            return attributes;
        }
        return fillOrderItemImageAliases(attributes, imageUrl);
    }

    private Map<String, String> fillOrderItemImageAliases(Map<String, String> attributes, String imageUrl) {
        if (!StringUtils.hasText(imageUrl)) {
            return attributes;
        }
        Map<String, String> enriched = new LinkedHashMap<>(attributes == null ? Map.of() : attributes);
        putIfText(enriched, "imageUrl", imageUrl);
        putIfText(enriched, "imageSrc", imageUrl);
        putIfText(enriched, "mainImageUrl", imageUrl);
        return enriched;
    }

    private String firstOrderItemImage(Map<String, String> attributes) {
        if (attributes == null) {
            return "";
        }
        return firstNonBlank(
                attributes.get("imageUrl"),
                attributes.get("imageSrc"),
                attributes.get("mainImageUrl")
        );
    }

    private OffsetDateTime payExpireAt(OrderLifecycleMapper.OrderRow row) {
        return row.createdAt() == null ? null : row.createdAt().plusMinutes(30);
    }

    private String resolveFulfillmentStatus(OrderLifecycleMapper.OrderRow row) {
        String fulfillmentStatus = firstNonBlank(row.fulfillmentStatus()).toUpperCase(Locale.ROOT);
        if (StringUtils.hasText(fulfillmentStatus)) {
            return fulfillmentStatus;
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        return switch (orderStatus) {
            case "FULFILLING", "WAIT_USE", "PART_USED" -> "PROCESSING";
            case "FULFILLED", "USED", "COMPLETED" -> "FULFILLED";
            case "CANCELED", "CLOSED" -> "CANCELED";
            case "REFUNDED" -> "REFUNDED";
            default -> "NONE";
        };
    }

    private String resolveRefundStatus(OrderLifecycleMapper.OrderRow row) {
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        if (StringUtils.hasText(refundStatus)) {
            return refundStatus;
        }
        return "NONE";
    }

    private String resolveAftersaleStatus(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.AuxiliaryStatusRow aftersale
    ) {
        if (aftersale != null && StringUtils.hasText(aftersale.status())) {
            return normalizeAuxiliaryStatus(aftersale.status());
        }
        String refundStatus = resolveRefundStatus(row);
        return switch (refundStatus) {
            case "REQUESTED", "PROCESSING", "PART_REFUNDED" -> "PROCESSING";
            case "REFUNDED" -> "COMPLETED";
            default -> "NONE";
        };
    }

    private String resolveLogisticsStatus(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.AuxiliaryStatusRow logistics
    ) {
        if (!"MALL".equalsIgnoreCase(row.sceneType())) {
            return "NONE";
        }
        if (logistics != null && StringUtils.hasText(logistics.status())) {
            return normalizeAuxiliaryStatus(logistics.status());
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        return switch (orderStatus) {
            case "FULFILLING", "WAIT_USE", "PART_USED" -> "DELIVERING";
            case "FULFILLED", "USED", "COMPLETED" -> "SIGNED";
            default -> "NONE";
        };
    }

    private String resolveReviewStatus(
            OrderLifecycleMapper.OrderRow row,
            OrderLifecycleMapper.AuxiliaryStatusRow review
    ) {
        if (review != null && StringUtils.hasText(review.status())) {
            return normalizeAuxiliaryStatus(review.status());
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        if ("MALL".equalsIgnoreCase(row.sceneType())
                && List.of("FULFILLED", "USED", "COMPLETED").contains(orderStatus)) {
            return "PENDING_REVIEW";
        }
        return "NONE";
    }

    private String resolveCompletedMallReviewStatus(OrderLifecycleMapper.AuxiliaryStatusRow review) {
        if (review != null && StringUtils.hasText(review.status())) {
            return normalizeAuxiliaryStatus(review.status());
        }
        return "PENDING_REVIEW";
    }

    private String normalizeAuxiliaryStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return "NONE";
        }
        return switch (status.trim()) {
            case "pendingReview" -> "PENDING_REVIEW";
            case "pendingShipment" -> "PENDING_SHIPMENT";
            case "inTransit" -> "IN_TRANSIT";
            default -> status.trim().toUpperCase(Locale.ROOT);
        };
    }

    private OffsetDateTime latestUpdatedAt(
            OffsetDateTime base,
            OrderLifecycleMapper.AuxiliaryStatusRow aftersale,
            OrderLifecycleMapper.AuxiliaryStatusRow logistics,
            OrderLifecycleMapper.AuxiliaryStatusRow review
    ) {
        OffsetDateTime latest = base == null ? OffsetDateTime.now() : base;
        latest = later(latest, aftersale == null ? null : aftersale.updatedAt());
        latest = later(latest, logistics == null ? null : logistics.updatedAt());
        latest = later(latest, review == null ? null : review.updatedAt());
        return latest;
    }

    private OffsetDateTime later(OffsetDateTime current, OffsetDateTime candidate) {
        if (candidate == null) {
            return current;
        }
        if (current == null || candidate.isAfter(current)) {
            return candidate;
        }
        return current;
    }

    private long snapshotVersion(OffsetDateTime updatedAt) {
        return updatedAt == null ? 0L : Math.max(updatedAt.toInstant().toEpochMilli(), 1L);
    }

    private List<OrderStatusSnapshotView.TicketVoucherSummary> ticketVoucherSummaries(OrderLifecycleMapper.OrderRow row) {
        if (row == null || !"TICKET".equalsIgnoreCase(row.sceneType())) {
            return List.of();
        }
        return ticketVouchers(row, false, List.of()).stream()
                .map(voucher -> new OrderStatusSnapshotView.TicketVoucherSummary(
                        firstNonBlank(textOptional(voucher, "ticketCode").orElse("")),
                        firstNonBlank(textOptional(voucher, "voucherCode").orElse("")),
                        firstNonBlank(textOptional(voucher, "ticketStatus").orElse("NONE")).toUpperCase(Locale.ROOT),
                        intValue(voucher.get("usedNum")),
                        intValue(voucher.get("totalNum"))
                ))
                .toList();
    }

    private int intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private OrderView loadOrderForCreateResponse(String userId, String orderNo, boolean ticketPaymentBypassed) {
        if (!ticketPaymentBypassed) {
            return loadOrder(userId, orderNo, false);
        }
        try {
            return loadOrder(userId, orderNo, true);
        } catch (BizException exception) {
            if (!List.of("ORDER_ZHIYOUBAO_CODE_IMAGE_UNAVAILABLE", "ORDER_TICKET_VOUCHER_NOT_FOUND")
                    .contains(exception.code())) {
                throw exception;
            }
            log.warn("order.ticket.voucher.image.unavailable orderNo={} code={} message={}",
                    orderNo, exception.code(), exception.getMessage());
            return loadOrder(userId, orderNo, false);
        }
    }

    private Map<String, Object> promotionItem(OrderSubmitItem item) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("lineNo", item.lineNo());
        payload.put("itemId", item.itemId());
        payload.put("itemType", item.itemType());
        payload.put("itemName", item.itemName());
        payload.put("categoryId", item.categoryId());
        payload.put("brandId", item.brandId());
        payload.put("unitPriceCent", item.unitPriceCent());
        payload.put("quantity", item.quantity());
        payload.put("attributes", item.attributes() == null ? Map.of() : item.attributes());
        return payload;
    }

    private OrderConfirmResponse withPromotionSnapshot(OrderConfirmResponse confirmation, String promotionSnapshotNo) {
        Map<String, Object> lockAwareQuote = new LinkedHashMap<>(confirmation.promotionQuote());
        lockAwareQuote.put("promotionSnapshotNo", promotionSnapshotNo);
        return new OrderConfirmResponse(
                confirmation.sceneType(),
                confirmation.channel(),
                confirmation.paymentChannel(),
                confirmation.items(),
                confirmation.originalAmountCent(),
                confirmation.freightAmountCent(),
                confirmation.discountAmountCent(),
                confirmation.freightDiscountCent(),
                confirmation.payableAmountCent(),
                confirmation.quoteSnapshotNo(),
                lockAwareQuote,
                confirmation.context(),
                confirmation.warnings(),
                confirmation.confirmedAt()
        );
    }

    private void validateTicketZhiyoubaoGoodsCodes(PreparedOrder prepared) {
        validateTicketZhiyoubaoGoodsCodes(prepared.sceneType(), prepared.confirmation().items());
    }

    private void validateTicketZhiyoubaoGoodsCodes(String sceneType, List<OrderSubmitItem> items) {
        if (!"TICKET".equals(sceneType)) {
            return;
        }
        for (OrderSubmitItem item : items) {
            // 年卡也要推送智游宝出票，编码与普通门票一样必填；仅快速通走本地票码豁免。
            if (isLocalFastPassItem(item)) {
                continue;
            }
            Map<String, String> attributes = item.attributes() == null ? Map.of() : item.attributes();
            String goodsCode = firstNonBlank(
                    attributes.get("zhiyoubaoGoodsCode"),
                    attributes.get("goodsCode"),
                    attributes.get("externalGoodsCode")
            );
            if (!StringUtils.hasText(goodsCode)) {
                throw new BizException(
                        "ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING",
                        "票务商品未配置智游宝商品编码：" + item.itemName()
                );
            }
        }
    }

    private boolean useLocalFastPassFulfillmentRows(List<OrderLifecycleMapper.OrderItemRow> items) {
        return !items.isEmpty() && items.stream().allMatch(this::isLocalFastPassItem);
    }

    private boolean useLocalFastPassFulfillmentItems(List<OrderSubmitItem> items) {
        return !items.isEmpty() && items.stream().allMatch(this::isLocalFastPassItem);
    }

    private boolean isLocalFastPassItem(OrderLifecycleMapper.OrderItemRow item) {
        Map<String, String> attributes = attributesOf(item.attributes());
        return "LOCAL_FAST_PASS_VOUCHER".equals(attributes.get("fulfillmentType"))
                || isFastPassCategory(item.categoryId())
                || isFastPassCategory(attributes.get("productType"))
                || isFastPassCategory(attributes.get("categorySection"));
    }

    private boolean isLocalFastPassItem(OrderSubmitItem item) {
        Map<String, String> attributes = item.attributes() == null ? Map.of() : item.attributes();
        return "LOCAL_FAST_PASS_VOUCHER".equals(attributes.get("fulfillmentType"))
                || isFastPassCategory(item.categoryId())
                || isFastPassCategory(attributes.get("productType"))
                || isFastPassCategory(attributes.get("categorySection"));
    }

    private boolean containsAnnualCardRefundBlockedItem(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        if (row == null || !"TICKET".equalsIgnoreCase(row.sceneType())) {
            return false;
        }
        if (items != null && items.stream().anyMatch(this::isAnnualCardItem)) {
            return true;
        }
        List<OrderLifecycleMapper.AnnualCardAssetRow> cards = lifecycleMapper.findAnnualCardsByOrder(row.orderNo());
        return cards != null && !cards.isEmpty();
    }

    private boolean shouldBlockAnnualCardRefund(String operatorType) {
        return !"ADMIN".equalsIgnoreCase(firstNonBlank(operatorType, "USER"));
    }

    private boolean isRefundableOrderStatus(String orderStatus, String operatorType) {
        if (REFUNDABLE_ORDER_STATUSES.contains(orderStatus)) {
            return true;
        }
        String normalizedOperatorType = firstNonBlank(operatorType, "USER").toUpperCase(Locale.ROOT);
        return ADMIN_REFUNDABLE_ORDER_STATUSES.contains(orderStatus)
                && Set.of("ADMIN", "SYSTEM").contains(normalizedOperatorType);
    }

    private String refundOperatorType(String operatorType) {
        String normalized = firstNonBlank(operatorType, "USER").toUpperCase(Locale.ROOT);
        return Set.of("USER", "ADMIN", "SYSTEM").contains(normalized) ? normalized : "USER";
    }

    private boolean isAnnualCardItem(OrderLifecycleMapper.OrderItemRow item) {
        Map<String, String> attributes = attributesOf(item.attributes());
        return "ANNUAL_CARD_ASSET".equals(attributes.get("fulfillmentType"))
                || isAnnualPassCategory(attributes.get("productType"))
                || isAnnualPassCategory(item.categoryId())
                || isAnnualPassCategory(attributes.get("categorySection"));
    }

    private boolean isAnnualCardItem(OrderSubmitItem item) {
        Map<String, String> attributes = item.attributes() == null ? Map.of() : item.attributes();
        return "ANNUAL_CARD_ASSET".equals(attributes.get("fulfillmentType"))
                || isAnnualPassCategory(attributes.get("productType"))
                || isAnnualPassCategory(item.categoryId())
                || isAnnualPassCategory(attributes.get("categorySection"));
    }

    private boolean isFastPassCategory(String categoryId) {
        String normalized = normalizeBlank(categoryId);
        if (normalized == null) {
            return false;
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        return "fastpass".equals(lower) || "fast_pass".equals(lower) || "fast-pass".equals(lower);
    }

    private boolean isAnnualPassCategory(String categoryId) {
        String normalized = normalizeBlank(categoryId);
        if (normalized == null) {
            return false;
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        return "annualpass".equals(lower) || "annual_pass".equals(lower) || "annual-pass".equals(lower);
    }

    private boolean isRefundingOrRefunded(OrderLifecycleMapper.OrderRow row) {
        String orderStatus = normalizeBlank(row.orderStatus());
        String refundStatus = normalizeBlank(row.refundStatus());
        return (orderStatus != null
                && List.of("REFUND_REQUESTED", "REFUNDING", "PART_REFUNDED", "REFUNDED", "AFTER_SALE")
                .contains(orderStatus))
                || (refundStatus != null
                && List.of("REQUESTED", "PROCESSING", "PART_REFUNDED", "REFUNDED")
                .contains(refundStatus));
    }

    /**
     * 整单退款中/已退完不可再申请；PART_REFUNDED 仍可对剩余可退行继续申请。
     */

    private Set<String> successfulRefundLineNos(String orderNo) {
        List<String> raw = lifecycleMapper.findSuccessfulRefundLineNos(orderNo);
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        Set<String> lines = new LinkedHashSet<>();
        for (String json : raw) {
            lines.addAll(stringListOf(json));
        }
        return lines;
    }

    private long alreadyRefundedAmountCent(OrderLifecycleMapper.OrderRow row) {
        if (row == null || !StringUtils.hasText(row.orderNo())) {
            return 0L;
        }
        Long summed = lifecycleMapper.sumSuccessfulRefundAmountCent(row.orderNo());
        return summed == null ? 0L : Math.max(summed, 0L);
    }

    private boolean blocksNewRefundApplication(OrderLifecycleMapper.OrderRow row) {
        if (row == null) {
            return true;
        }
        String orderStatus = firstNonBlank(row.orderStatus()).toUpperCase(Locale.ROOT);
        String refundStatus = firstNonBlank(row.refundStatus()).toUpperCase(Locale.ROOT);
        if ("PART_REFUNDED".equals(orderStatus) || "PART_REFUNDED".equals(refundStatus)) {
            long remainingAmount = Math.max(row.payableAmountCent() - Math.max(alreadyRefundedAmountCent(row), 0L), 0L);
            return remainingAmount <= 0 && !hasRefundableUnusedPackageItems(row);
        }
        return isRefundingOrRefunded(row);
    }

    private boolean hasRefundableUnusedPackageItems(OrderLifecycleMapper.OrderRow row) {
        return packageOrderFulfillmentService != null
                && row != null
                && StringUtils.hasText(row.orderNo())
                && packageOrderFulfillmentService.hasRefundableUnusedItems(row.orderNo());
    }

    private boolean isPackageRemainingItemZeroRefund(Map<String, Integer> packageRefundItems, long refundableAmount) {
        return refundableAmount <= 0
                && packageRefundItems != null
                && !packageRefundItems.isEmpty();
    }

    private Map<String, Integer> packageRefundItemsOf(String orderNo, OrderRefundRequest request) {
        return packageRefundItemsOf(orderNo, request, false);
    }

    private Map<String, Integer> packageRefundItemsOf(
            String orderNo,
            OrderRefundRequest request,
            boolean allowPendingRefund
    ) {
        if (packageOrderFulfillmentService == null || !StringUtils.hasText(orderNo)) {
            return Map.of();
        }
        Set<String> packageItemNos = packageOrderFulfillmentService.packageItemNos(orderNo);
        if (packageItemNos.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> requested = refundLineQuantities(request, null);
        if (requested.isEmpty()) {
            return packageOrderFulfillmentService.allRefundablePackageItems(orderNo, allowPendingRefund);
        }
        Map<String, Integer> selected = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : requested.entrySet()) {
            if (packageItemNos.contains(entry.getKey())) {
                selected.put(entry.getKey(), entry.getValue());
            }
        }
        if (selected.isEmpty()) {
            // 套餐限购 1 份、整单退：智游宝退票回调只带订单门票行号，不带套餐子项号，
            // 此时仍按全部可退子项退款，否则 assertRefundable 会把 REFUNDING 中的套餐拒之门外。
            return packageOrderFulfillmentService.allRefundablePackageItems(orderNo, allowPendingRefund);
        }
        return packageOrderFulfillmentService.validatePackageRefundItems(orderNo, selected, allowPendingRefund);
    }

    private boolean isPackagePartialSelection(String orderNo, Map<String, Integer> packageRefundItems) {
        return packageOrderFulfillmentService != null
                && packageRefundItems != null
                && !packageRefundItems.isEmpty()
                && !packageOrderFulfillmentService.coversAllUnusedItems(orderNo, packageRefundItems.keySet());
    }

    private Map<String, Integer> ticketCloseQtyAfterPackageRefund(
            OrderLifecycleMapper.OrderRow row,
            Map<String, Integer> refundLineQty,
            Map<String, Integer> packageRefundItems
    ) {
        if (packageRefundItems == null || packageRefundItems.isEmpty() || packageOrderFulfillmentService == null) {
            return refundLineQty == null ? Map.of() : refundLineQty;
        }
        if (packageOrderFulfillmentService.includesZhiyoubaoTicketItem(row.orderNo(), packageRefundItems.keySet())) {
            if (refundLineQty != null && !refundLineQty.isEmpty()) {
                return refundLineQty;
            }
            return parentTicketRefundLineQty(row.orderNo());
        }
        return Map.of("__package_non_ticket__", 1);
    }

    private Map<String, Integer> parentTicketRefundLineQty(String orderNo) {
        Map<String, Integer> qty = new LinkedHashMap<>();
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                "ZHIYOUBAO"
        );
        if (fulfillments != null) {
            for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
                if (fulfillment == null
                        || isFailedTicketFulfillment(fulfillment)
                        || "REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus()))) {
                    continue;
                }
                String lineNo = firstNonBlank(fulfillment.lineNo());
                if (!StringUtils.hasText(lineNo)) {
                    continue;
                }
                // 套餐父行 quantity=1，但智游宝常有多张子票；按未退履约张数退，避免只退 1 张。
                qty.merge(lineNo, 1, Integer::sum);
            }
        }
        if (!qty.isEmpty()) {
            return qty;
        }
        List<OrderLifecycleMapper.OrderItemRow> items = lifecycleMapper.findOrderItems(orderNo);
        if (items == null) {
            return qty;
        }
        for (OrderLifecycleMapper.OrderItemRow item : items) {
            if (item == null || isLocalFastPassItem(item) || !StringUtils.hasText(item.lineNo())) {
                continue;
            }
            qty.put(item.lineNo(), Math.max(item.quantity(), 1));
        }
        return qty;
    }

    private Map<String, Integer> zhiyoubaoRefundQty(
            String orderNo,
            Map<String, Integer> refundLineQty,
            Map<String, Integer> packageRefundItems
    ) {
        if (packageRefundItems == null || packageRefundItems.isEmpty()) {
            if (packageOrderFulfillmentService != null
                    && !packageOrderFulfillmentService.packageItemNos(orderNo).isEmpty()) {
                return parentTicketRefundLineQty(orderNo);
            }
            return refundLineQty == null ? Map.of() : refundLineQty;
        }
        if (packageOrderFulfillmentService.includesZhiyoubaoTicketItem(orderNo, packageRefundItems.keySet())) {
            if (refundLineQty != null && !refundLineQty.isEmpty() && !refundLineQty.containsKey("__skip_zyb__")) {
                return refundLineQty;
            }
            return parentTicketRefundLineQty(orderNo);
        }
        return Map.of("__skip_zyb__", 1);
    }

    private void appendPackageRefundItems(Map<String, Object> payload, Map<String, Integer> packageRefundItems) {
        if (payload == null || packageRefundItems == null || packageRefundItems.isEmpty()) {
            return;
        }
        Map<String, String> itemNames = new LinkedHashMap<>();
        String orderNo = firstNonBlank(stringValue(payload.get("orderNo")));
        if (StringUtils.hasText(orderNo) && packageOrderFulfillmentService != null) {
            List<OrderLifecycleMapper.PackageFulfillmentRow> rows = lifecycleMapper.findPackageFulfillments(orderNo);
            if (rows != null) {
                for (OrderLifecycleMapper.PackageFulfillmentRow row : rows) {
                    if (row != null && StringUtils.hasText(row.itemNo())) {
                        itemNames.putIfAbsent(row.itemNo(), firstNonBlank(row.itemName(), row.itemNo()));
                    }
                }
            }
        }
        List<Map<String, Object>> items = packageRefundItems.entrySet().stream()
                .map(entry -> jsonPayload(
                        "lineNo", entry.getKey(),
                        "itemNo", entry.getKey(),
                        "quantity", entry.getValue(),
                        "itemName", firstNonBlank(itemNames.get(entry.getKey()), entry.getKey())
                ))
                .toList();
        payload.put("packageRefundItems", items);
        payload.put("itemTitle", items.stream()
                .map(item -> firstNonBlank(stringValue(item.get("itemName")), stringValue(item.get("itemNo")))
                        + " x" + item.get("quantity"))
                .reduce((left, right) -> left + " / " + right)
                .orElse(""));
        payload.put("requestedQuantity", packageRefundItems.values().stream().mapToInt(value -> value == null ? 0 : value).sum());
        Object existing = payload.get("refundItems");
        if (existing instanceof List<?> list && !list.isEmpty()) {
            List<Object> merged = new ArrayList<>(list);
            merged.addAll(items);
            payload.put("refundItems", merged);
            payload.put("requestedItems", merged);
        } else {
            payload.put("refundItems", items);
            payload.put("requestedItems", items);
        }
    }

    private void appendPackageRefundDisplay(
            Map<String, Object> payload,
            Map<String, Integer> packageRefundItems,
            String operator,
            OffsetDateTime now
    ) {
        if (payload == null) {
            return;
        }
        if (packageRefundItems != null && !packageRefundItems.isEmpty()) {
            payload.put("refundScope", "PARTIAL");
            ensureRefundApplyProgress(payload, operator, now);
            return;
        }
        String orderNo = firstNonBlank(stringValue(payload.get("orderNo")));
        List<OrderLifecycleMapper.PackageFulfillmentRow> rows = StringUtils.hasText(orderNo)
                ? lifecycleMapper.findPackageFulfillments(orderNo)
                : List.of();
        List<String> titles = new ArrayList<>();
        int requestedQuantity = 0;
        if (rows != null) {
            for (OrderLifecycleMapper.PackageFulfillmentRow row : rows) {
                if (row == null || !StringUtils.hasText(row.itemNo())) {
                    continue;
                }
                int quantity = Math.max(row.quantity(), 1);
                titles.add(firstNonBlank(row.itemName(), row.itemNo()) + " x" + quantity);
                requestedQuantity += quantity;
            }
        }
        if (!titles.isEmpty()) {
            payload.put("refundScope", "WHOLE");
            if (!StringUtils.hasText(stringValue(payload.get("itemTitle")))) {
                payload.put("itemTitle", "整单退：" + String.join(" / ", titles));
            }
            Object existingQuantity = payload.get("requestedQuantity");
            if (!(existingQuantity instanceof Number number) || number.intValue() <= 0) {
                payload.put("requestedQuantity", requestedQuantity);
            }
        }
        ensureRefundApplyProgress(payload, operator, now);
    }

    private void ensureRefundApplyProgress(Map<String, Object> payload, String operator, OffsetDateTime now) {
        Object existing = payload.get("progress");
        if (existing instanceof List<?> list && !list.isEmpty()) {
            return;
        }
        payload.put("progress", List.of(jsonPayload(
                "id", "progress_apply",
                "action", "提交退款申请",
                "operator", firstNonBlank(operator, "mini-program"),
                "operatedAt", now == null ? "" : now.toString(),
                "remark", firstNonBlank(stringValue(payload.get("reason")), "用户提交退款申请")
        )));
    }

    private void applyPackageItemRefundApplication(
            OrderLifecycleMapper.OrderRow row,
            Map<String, Integer> packageRefundItems,
            String recordId
    ) {
        if (packageOrderFulfillmentService == null || packageRefundItems == null || packageRefundItems.isEmpty()) {
            return;
        }
        Set<String> itemNos = new LinkedHashSet<>(packageRefundItems.keySet());
        // 付费项申请退款且覆盖剩余全部付费子项时，同步冻结赠品并作废赠品券。
        if (packageOrderFulfillmentService.coversRemainingPaidItems(row.orderNo(), itemNos)) {
            itemNos.addAll(packageOrderFulfillmentService.giftItemNos(row.orderNo()));
        }
        packageOrderFulfillmentService.markItemsStatus(row.orderNo(), itemNos, "REFUNDING");
        voidSelectedPackageCouponsQuietly(row.userId(), row.orderNo(), recordId, itemNos);
    }

    private void voidTicketsAfterRefundApplication(
            OrderLifecycleMapper.OrderRow row,
            Map<String, Integer> packageRefundItems,
            Map<String, Integer> refundLineQty,
            String recordId
    ) {
        if (row == null || !StringUtils.hasText(row.orderNo())) {
            return;
        }
        Set<String> ticketNos = ticketNosToFreezeOnRefundApply(row.orderNo(), packageRefundItems, refundLineQty);
        if (ticketNos.isEmpty()) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        for (String ticketNo : ticketNos) {
            int affected = lifecycleMapper.updateTicketInstanceVoided(ticketNo, "order-service", now);
            if (affected <= 0) {
                continue;
            }
            lifecycleMapper.insertTicketInstanceOperationLog(
                    nextBusinessNo("TL"),
                    ticketNo,
                    row.orderNo(),
                    "void",
                    "success",
                    "system",
                    "order-service",
                    "",
                    "unused",
                    "voided",
                    "REFUND_APPLY",
                    "小程序申请退款冻结票码",
                    toJson(jsonPayload("orderNo", row.orderNo(), "ticketNo", ticketNo, "recordId", recordId)),
                    toJson(jsonPayload("status", "voided", "refundStatus", "processing")),
                    now
            );
        }
    }

    private Set<String> ticketNosToFreezeOnRefundApply(
            String orderNo,
            Map<String, Integer> packageRefundItems,
            Map<String, Integer> refundLineQty
    ) {
        List<OrderLifecycleMapper.TicketInstanceRow> instances = lifecycleMapper.findTicketInstancesByOrderNo(orderNo);
        if (instances == null || instances.isEmpty()) {
            return Set.of();
        }
        Set<String> unusedNos = instances.stream()
                .filter(instance -> instance != null
                        && StringUtils.hasText(instance.ticketNo())
                        && instance.usedTimes() <= 0
                        && List.of("unused", "partiallyused")
                        .contains(firstNonBlank(instance.status()).replace("_", "").toLowerCase(Locale.ROOT)))
                .map(OrderLifecycleMapper.TicketInstanceRow::ticketNo)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        if (unusedNos.isEmpty()) {
            return Set.of();
        }
        if (packageRefundItems != null && !packageRefundItems.isEmpty() && packageOrderFulfillmentService != null) {
            Set<String> itemNos = new LinkedHashSet<>(packageRefundItems.keySet());
            if (packageOrderFulfillmentService.coversRemainingPaidItems(orderNo, itemNos)) {
                itemNos.addAll(packageOrderFulfillmentService.giftItemNos(orderNo));
            }
            boolean includeZhiyoubao = packageOrderFulfillmentService.includesZhiyoubaoTicketItem(orderNo, itemNos);
            Set<String> matched = matchTicketNosByFulfillment(orderNo, unusedNos, itemNos, includeZhiyoubao, Map.of());
            if (!matched.isEmpty()) {
                return matched;
            }
            return unusedNos;
        }
        if (refundLineQty == null || refundLineQty.isEmpty()) {
            return unusedNos;
        }
        Set<String> matched = matchTicketNosByFulfillment(orderNo, unusedNos, Set.of(), false, refundLineQty);
        return matched.isEmpty() ? unusedNos : matched;
    }

    private Set<String> matchTicketNosByFulfillment(
            String orderNo,
            Set<String> unusedNos,
            Set<String> packageItemNos,
            boolean includeZhiyoubao,
            Map<String, Integer> refundLineQty
    ) {
        Map<String, Integer> lines = refundLineQty == null ? Map.of() : refundLineQty;
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(orderNo, "TICKET", null);
        if (fulfillments == null || fulfillments.isEmpty()) {
            return Set.of();
        }
        Set<String> matched = new LinkedHashSet<>();
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            if (fulfillment == null) {
                continue;
            }
            String ticketNo = firstNonBlank(fulfillment.voucherCode(), fulfillment.vendorOrderNo());
            if (!unusedNos.contains(ticketNo)) {
                continue;
            }
            String lineNo = firstNonBlank(fulfillment.lineNo());
            if ("ZHIYOUBAO".equalsIgnoreCase(firstNonBlank(fulfillment.vendor()))) {
                if (includeZhiyoubao
                        || lines.getOrDefault(lineNo, 0) > 0
                        || (lines.isEmpty() && packageItemNos.isEmpty())) {
                    matched.add(ticketNo);
                }
                continue;
            }
            if (lines.getOrDefault(lineNo, 0) > 0) {
                matched.add(ticketNo);
                continue;
            }
            for (String itemNo : packageItemNos) {
                if (StringUtils.hasText(itemNo) && (lineNo.contains(itemNo) || ticketNo.contains(itemNo))) {
                    matched.add(ticketNo);
                    break;
                }
            }
        }
        return matched;
    }

    private void restoreLocalFastPassTicketsAfterRefundReject(String orderNo, String recordId) {
        if (!StringUtils.hasText(orderNo)) {
            return;
        }
        List<OrderLifecycleMapper.TicketInstanceRow> instances = lifecycleMapper.findTicketInstancesByOrderNo(orderNo);
        if (instances == null || instances.isEmpty()) {
            return;
        }
        Set<String> localTicketNos = new LinkedHashSet<>();
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(orderNo, "TICKET", null);
        if (fulfillments != null) {
            for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
                if (fulfillment == null || "ZHIYOUBAO".equalsIgnoreCase(firstNonBlank(fulfillment.vendor()))) {
                    continue;
                }
                String ticketNo = firstNonBlank(fulfillment.voucherCode(), fulfillment.vendorOrderNo());
                if (StringUtils.hasText(ticketNo)) {
                    localTicketNos.add(ticketNo);
                }
            }
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        for (OrderLifecycleMapper.TicketInstanceRow instance : instances) {
            if (instance == null || !StringUtils.hasText(instance.ticketNo())) {
                continue;
            }
            if (!localTicketNos.contains(instance.ticketNo())) {
                continue;
            }
            if (!"voided".equalsIgnoreCase(firstNonBlank(instance.status()))) {
                continue;
            }
            int affected = lifecycleMapper.restoreTicketInstanceAfterRefundReject(
                    instance.ticketNo(),
                    "order-service",
                    now
            );
            if (affected <= 0) {
                continue;
            }
            lifecycleMapper.insertTicketInstanceOperationLog(
                    nextBusinessNo("TL"),
                    instance.ticketNo(),
                    orderNo,
                    "restore",
                    "success",
                    "system",
                    "order-service",
                    "",
                    "voided",
                    "unused",
                    "REFUND_REJECT",
                    "驳回退款申请恢复快速通票码",
                    toJson(jsonPayload("orderNo", orderNo, "ticketNo", instance.ticketNo(), "recordId", recordId)),
                    toJson(jsonPayload("status", "unused", "refundStatus", "none")),
                    now
            );
        }
    }

    private void voidSelectedPackageCouponsQuietly(
            String userId,
            String orderNo,
            String refundNo,
            Collection<String> itemNos
    ) {
        if (packageOrderFulfillmentService == null || itemNos == null || itemNos.isEmpty()) {
            return;
        }
        List<String> couponNos = packageOrderFulfillmentService.selectedCouponNos(orderNo, itemNos);
        if (couponNos.isEmpty()) {
            return;
        }
        try {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("userId", userId);
            request.put("orderNo", orderNo);
            request.put("couponNos", couponNos);
            request.put("reason", firstNonBlank(refundNo, "PACKAGE_ITEM_REFUND"));
            ApiResponse<Map<String, Object>> response = promotionClient.voidPackageGrantCoupons(request);
            log.info("order.promotion.package-item.voided orderNo={} refundNo={} couponNos={} response={}",
                    orderNo, refundNo, couponNos, response == null ? null : response.data());
        } catch (RuntimeException exception) {
            log.error("order.promotion.package-item.void.failed orderNo={} refundNo={} error={}",
                    orderNo, refundNo, exception.getMessage(), exception);
        }
    }

    private void restoreSelectedPackageCouponsQuietly(
            String userId,
            String orderNo,
            String refundNo,
            Collection<String> itemNos
    ) {
        if (packageOrderFulfillmentService == null || itemNos == null || itemNos.isEmpty()) {
            return;
        }
        List<String> couponNos = packageOrderFulfillmentService.selectedCouponNos(orderNo, itemNos);
        if (couponNos.isEmpty()) {
            return;
        }
        try {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("userId", userId);
            request.put("orderNo", orderNo);
            request.put("couponNos", couponNos);
            request.put("reason", firstNonBlank(refundNo, "PACKAGE_ITEM_REFUND_REJECTED"));
            ApiResponse<Map<String, Object>> response = promotionClient.restorePackageGrantCoupons(request);
            log.info("order.promotion.package-item.restored orderNo={} refundNo={} couponNos={} response={}",
                    orderNo, refundNo, couponNos, response == null ? null : response.data());
        } catch (RuntimeException exception) {
            log.error("order.promotion.package-item.restore.failed orderNo={} refundNo={} error={}",
                    orderNo, refundNo, exception.getMessage(), exception);
        }
    }

    /**
     * 微信异步退款成功后：把申请中的套餐子项落到 REFUNDED，并确保券已作废（含赠品）。
     */
    private void finalizePackageItemsAfterRefundSuccess(
            OrderLifecycleMapper.OrderRow row,
            String refundNo,
            Map<String, Object> payload,
            boolean fullOrderRefunded
    ) {
        if (packageOrderFulfillmentService == null || row == null || !StringUtils.hasText(row.orderNo())) {
            return;
        }
        Set<String> itemNos = packageRefundItemNosFromPayload(payload);
        if (itemNos.isEmpty()) {
            itemNos = packageOrderFulfillmentService.refundingItemNos(row.orderNo());
        }
        if (fullOrderRefunded || packageOrderFulfillmentService.coversRemainingPaidItems(row.orderNo(), itemNos)) {
            itemNos = new LinkedHashSet<>(itemNos);
            itemNos.addAll(packageOrderFulfillmentService.giftItemNos(row.orderNo()));
        }
        if (itemNos.isEmpty()) {
            if (fullOrderRefunded) {
                voidPackageGrantCouponsQuietly(row.userId(), row.orderNo(), refundNo, "PACKAGE_FULL_REFUND");
            }
            return;
        }
        packageOrderFulfillmentService.markItemsStatus(row.orderNo(), itemNos, "REFUNDED");
        voidSelectedPackageCouponsQuietly(row.userId(), row.orderNo(), refundNo, itemNos);
    }

    private Map<String, Integer> packageRefundItemsFromPayload(Map<String, Object> payload) {
        Set<String> itemNos = packageRefundItemNosFromPayload(payload);
        if (itemNos.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> items = new LinkedHashMap<>();
        for (String itemNo : itemNos) {
            if (StringUtils.hasText(itemNo)) {
                items.put(itemNo, 1);
            }
        }
        return items;
    }

    private boolean isWholePackageRefundPayload(Map<String, Object> payload) {
        if (payload == null || payload.isEmpty()) {
            return false;
        }
        return "WHOLE".equalsIgnoreCase(firstNonBlank(stringValue(payload.get("refundScope"))));
    }

    private Set<String> packageRefundItemNosFromPayload(Map<String, Object> payload) {
        Set<String> itemNos = new LinkedHashSet<>();
        if (payload == null || payload.isEmpty()) {
            return itemNos;
        }
        Object rawNos = payload.get("packageRefundItemNos");
        if (rawNos instanceof Collection<?> collection) {
            for (Object item : collection) {
                String itemNo = firstNonBlank(stringValue(item));
                if (StringUtils.hasText(itemNo)) {
                    itemNos.add(itemNo);
                }
            }
        }
        Object rawItems = payload.get("packageRefundItems");
        if (rawItems instanceof Collection<?> collection) {
            for (Object entry : collection) {
                if (!(entry instanceof Map<?, ?> map)) {
                    continue;
                }
                String itemNo = firstNonBlank(stringValue(map.get("itemNo")), stringValue(map.get("lineNo")));
                if (StringUtils.hasText(itemNo)) {
                    itemNos.add(itemNo);
                }
            }
        }
        return itemNos;
    }

    private boolean isZhiyoubaoRefundIgnoredOrFailed(Map<String, Object> thirdpartyPayload) {
        if (thirdpartyPayload == null || thirdpartyPayload.isEmpty()) {
            return false;
        }
        if (Boolean.TRUE.equals(thirdpartyPayload.get("ignored"))) {
            return true;
        }
        String status = firstNonBlank(stringValue(thirdpartyPayload.get("status"))).toUpperCase(Locale.ROOT);
        if (List.of("IGNORED", "FAILED", "ERROR").contains(status)) {
            return true;
        }
        return Boolean.FALSE.equals(thirdpartyPayload.get("success"))
                && !"SKIPPED".equalsIgnoreCase(status);
    }

    /**
     * 驳回套餐退款申请：子项从 REFUNDING 回到 UNUSED，并恢复申请时作废的券。
     */
    public OrderOperationResponse rejectRefundApplication(
            String userId,
            String orderNo,
            String recordId,
            String remark
    ) {
        OrderLifecycleMapper.OrderRow row = lifecycleMapper.findOrder(required(userId, "userId"), required(orderNo, "orderNo"));
        ensureOwned(row, userId);
        OrderLifecycleMapper.AftersaleApplicationRow application = lifecycleMapper.findAftersaleApplication(recordId);
        if (application == null) {
            throw new BizException("ORDER_AFTERSALE_NOT_FOUND", "退款申请不存在");
        }
        Map<String, Object> payload = payloadMapOf(application.payload());
        String applicationOrderNo = firstNonBlank(stringValue(payload.get("orderNo")), stringValue(payload.get("orderId")));
        if (StringUtils.hasText(applicationOrderNo) && !orderNo.equals(applicationOrderNo)) {
            throw new BizException("ORDER_AFTERSALE_NOT_FOUND", "退款申请不存在");
        }
        String status = firstNonBlank(application.aftersaleStatus()).toLowerCase(Locale.ROOT);
        if (!List.of("pendingreview", "pending_review", "processing").contains(status.replace("-", ""))) {
            // 兼容 pendingReview / pending_review
            if (!"pendingreview".equals(status.replace("_", "").replace("-", ""))) {
                throw new BizException("ORDER_AFTERSALE_STATUS_INVALID", "当前退款申请不可驳回");
            }
        }
        Set<String> itemNos = packageRefundItemNosFromPayload(payload);
        if (itemNos.isEmpty() && packageOrderFulfillmentService != null) {
            itemNos = packageOrderFulfillmentService.refundingItemNos(orderNo);
        } else if (packageOrderFulfillmentService != null && !itemNos.isEmpty()) {
            // 申请时若覆盖剩余付费项会一并冻结赠品，驳回时需同步恢复仍处于 REFUNDING 的赠品
            Set<String> refunding = packageOrderFulfillmentService.refundingItemNos(orderNo);
            for (String giftItemNo : packageOrderFulfillmentService.giftItemNos(orderNo)) {
                if (refunding.contains(giftItemNo)) {
                    itemNos.add(giftItemNo);
                }
            }
        }
        if (packageOrderFulfillmentService != null && !itemNos.isEmpty()) {
            packageOrderFulfillmentService.markItemsStatus(orderNo, itemNos, "UNUSED");
            restoreSelectedPackageCouponsQuietly(row.userId(), orderNo, recordId, itemNos);
        }
        restoreLocalFastPassTicketsAfterRefundReject(row.orderNo(), recordId);
        payload.put("aftersaleStatus", "rejected");
        payload.put("rejectRemark", firstNonBlank(remark, "驳回退款申请"));
        payload.put("updatedAt", OffsetDateTime.now().toString());
        OffsetDateTime now = OffsetDateTime.now();
        lifecycleMapper.updateAftersaleApplication(recordId, "rejected", toJson(payload), "admin-reject", now);
        return new OrderOperationResponse(
                orderNo,
                "REFUND_REJECT",
                "REJECTED",
                "退款申请已驳回，券已恢复",
                jsonPayload("recordId", recordId, "itemNos", List.copyOf(itemNos)),
                now
        );
    }

    private Map<String, Integer> validateAndNormalizeRefundItems(
            OrderLifecycleMapper.OrderRow row,
            List<OrderLifecycleMapper.OrderItemRow> items,
            OrderRefundRequest request,
            String operatorType
    ) {
        Map<String, Integer> requested = refundLineQuantities(request, null);
        if (requested.isEmpty()
                && "TICKET".equals(row.sceneType())
                && "REFUNDED".equalsIgnoreCase(row.fulfillmentStatus())
                && !OrderRefundSource.ZHIYOUBAO.code().equalsIgnoreCase(operatorType)) {
            // 整单选择也按行检查，不能绕过已退票但尚未退资金的后台专用资格。
            for (OrderLifecycleMapper.OrderItemRow item : items) {
                requested.put(item.lineNo(), Integer.MAX_VALUE);
            }
        }
        if (requested.isEmpty()) {
            return Map.of();
        }
        Set<String> packageItemNos = packageOrderFulfillmentService == null
                ? Set.of()
                : packageOrderFulfillmentService.packageItemNos(row.orderNo());
        requested.entrySet().removeIf(entry -> packageItemNos.contains(entry.getKey()));
        if (requested.isEmpty()) {
            return Map.of();
        }
        boolean adminReturnedTicketRefund = "ADMIN".equalsIgnoreCase(operatorType)
                && "TICKET".equals(row.sceneType())
                && lifecycleMapper.isFullyReturnedZhiyoubaoOrderAwaitingMoney(row.orderNo());
        boolean allowAlreadyRefundedZhiyoubaoLines = adminReturnedTicketRefund
                || OrderRefundSource.ZHIYOUBAO.code().equalsIgnoreCase(operatorType);
        boolean adminCatchUp = Set.of("ADMIN", "SYSTEM").contains(firstNonBlank(operatorType, "USER").toUpperCase(Locale.ROOT));
        Set<String> moneyRefundedLines = adminCatchUp ? successfulRefundLineNos(row.orderNo()) : Set.of();
        Map<String, Integer> refundableByLine = refundableQuantityByLine(row.orderNo(), items);
        Map<String, Integer> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : requested.entrySet()) {
            String lineNo = firstNonBlank(entry.getKey());
            int quantity = entry.getValue() == null ? 0 : entry.getValue();
            if (!StringUtils.hasText(lineNo) || quantity <= 0) {
                throw new BizException("ORDER_REFUND_ITEM_INVALID", "退款商品行或数量不合法");
            }
            int refundable = refundableByLine.getOrDefault(lineNo, 0);
            OrderLifecycleMapper.OrderItemRow item = findOrderItemByLineNo(items, lineNo);
            if (refundable <= 0
                    && allowAlreadyRefundedZhiyoubaoLines
                    && item != null
                    && !isLocalFastPassItem(item)
                    && hasRefundedZhiyoubaoFulfillment(row.orderNo(), lineNo)) {
                // 主动查询已先把智游宝履约标退时，仍允许按门票行补退资金。
                boolean explicitRefundItemQuantity = request != null
                        && request.refundItems() != null
                        && request.refundItems().stream().anyMatch(refundItem -> refundItem != null
                            && lineNo.equals(firstNonBlank(refundItem.lineNo())));
                int catchUpQty = quantity == Integer.MAX_VALUE
                        && !(adminReturnedTicketRefund && explicitRefundItemQuantity)
                        ? Math.max(item.quantity(), 1) : quantity;
                if (adminReturnedTicketRefund && catchUpQty > item.quantity()) {
                    throw new BizException("ORDER_REFUND_ITEM_INVALID", "商品行 " + lineNo + " 退款数量超过可退数量");
                }
                normalized.put(lineNo, Math.min(catchUpQty, Math.max(item.quantity(), 1)));
                continue;
            }
            if (refundable <= 0 && adminCatchUp && moneyRefundedLines.contains(lineNo)) {
                continue;
            }
            if (refundable <= 0 && adminCatchUp && item != null && isLocalFastPassItem(item)) {
                int catchUpQty = quantity == Integer.MAX_VALUE ? Math.max(item.quantity(), 1) : quantity;
                if (catchUpQty > Math.max(item.quantity(), 1)) {
                    throw new BizException("ORDER_REFUND_ITEM_INVALID", "商品行 " + lineNo + " 退款数量超过可退数量");
                }
                normalized.put(lineNo, catchUpQty);
                continue;
            }
            if (refundable <= 0) {
                throw new BizException("ORDER_REFUND_ITEM_INVALID", "商品行 " + lineNo + " 无可退数量");
            }
            if (quantity == Integer.MAX_VALUE) {
                quantity = refundable;
            }
            if (quantity > refundable) {
                throw new BizException("ORDER_REFUND_ITEM_INVALID", "商品行 " + lineNo + " 退款数量超过可退数量");
            }
            normalized.put(lineNo, quantity);
        }
        return normalized;
    }

    private boolean hasRefundedZhiyoubaoFulfillment(String orderNo, String lineNo) {
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                "ZHIYOUBAO"
        );
        if (fulfillments == null || fulfillments.isEmpty()) {
            return false;
        }
        return fulfillments.stream().anyMatch(fulfillment ->
                lineNo.equals(fulfillment.lineNo())
                        && "REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus())));
    }

    private Map<String, Integer> refundLineQuantities(
            OrderRefundRequest request,
            Map<String, Object> payload
    ) {
        Map<String, Integer> result = new LinkedHashMap<>();
        List<?> rawItems = null;
        if (request != null && request.refundItems() != null && !request.refundItems().isEmpty()) {
            for (OrderRefundItemRequest item : request.refundItems()) {
                if (item == null || !StringUtils.hasText(item.lineNo())) {
                    continue;
                }
                int quantity = item.quantity() == null ? 0 : item.quantity();
                if (quantity > 0) {
                    result.merge(item.lineNo().trim(), quantity, Integer::sum);
                }
            }
            if (!result.isEmpty()) {
                return result;
            }
        }
        if (payload != null) {
            Object refundItems = payload.get("refundItems");
            if (!(refundItems instanceof List<?>)) {
                refundItems = payload.get("requestedItems");
            }
            if (refundItems instanceof List<?> list) {
                rawItems = list;
            }
        }
        if (rawItems != null) {
            for (Object raw : rawItems) {
                if (!(raw instanceof Map<?, ?> map)) {
                    continue;
                }
                String lineNo = firstNonBlank(stringValue(map.get("lineNo")));
                int quantity = parseNonNegativeInt(stringValue(map.get("quantity")), 0);
                if (StringUtils.hasText(lineNo) && quantity > 0) {
                    result.merge(lineNo, quantity, Integer::sum);
                }
            }
        }
        if (result.isEmpty() && request != null && request.lineNos() != null) {
            for (String lineNo : request.lineNos()) {
                if (StringUtils.hasText(lineNo)) {
                    result.putIfAbsent(lineNo.trim(), Integer.MAX_VALUE);
                }
            }
        }
        if (result.isEmpty() && payload != null && payload.get("lineNos") instanceof List<?> lineNos) {
            for (Object lineNo : lineNos) {
                String value = firstNonBlank(stringValue(lineNo));
                if (StringUtils.hasText(value)) {
                    result.putIfAbsent(value, Integer.MAX_VALUE);
                }
            }
        }
        return result;
    }

    private Map<String, Integer> refundableQuantityByLine(
            String orderNo,
            List<OrderLifecycleMapper.OrderItemRow> items
    ) {
        Map<String, Integer> refundable = new LinkedHashMap<>();
        if (items != null) {
            for (OrderLifecycleMapper.OrderItemRow item : items) {
                if (item == null || !StringUtils.hasText(item.lineNo())) {
                    continue;
                }
                refundable.put(item.lineNo(), Math.max(item.quantity(), 0));
            }
        }
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                null
        );
        if (fulfillments == null || fulfillments.isEmpty()) {
            return refundable;
        }
        Map<String, Integer> openByLine = new LinkedHashMap<>();
        Map<String, Integer> totalByLine = new LinkedHashMap<>();
        Map<String, Integer> annualOpenByLine = new LinkedHashMap<>();
        for (OrderLifecycleMapper.FulfillmentRow fulfillment : fulfillments) {
            if (fulfillment == null
                    || isFailedTicketFulfillment(fulfillment)
                    || !StringUtils.hasText(fulfillment.lineNo())) {
                continue;
            }
            if (isAnnualCardFulfillment(fulfillment)) {
                if (!"REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus()))) {
                    annualOpenByLine.merge(fulfillment.lineNo(), 1, Integer::sum);
                }
                continue;
            }
            totalByLine.merge(fulfillment.lineNo(), 1, Integer::sum);
            if (!"REFUNDED".equalsIgnoreCase(firstNonBlank(fulfillment.fulfillmentStatus()))) {
                openByLine.merge(fulfillment.lineNo(), 1, Integer::sum);
            }
        }
        for (Map.Entry<String, Integer> entry : totalByLine.entrySet()) {
            int ticketOpen = Math.max(openByLine.getOrDefault(entry.getKey(), 0), 0);
            int annualOpen = Math.max(annualOpenByLine.getOrDefault(entry.getKey(), 0), 0);
            if (ticketOpen <= 0 && annualOpen > 0) {
                // 年卡申请退款会先退智游宝票。票码已退时本地年卡资产仍待关闭，
                // 可退数量回到商品行数量，避免审核通过报「无可退数量」。
                int itemQuantity = Math.max(refundable.getOrDefault(entry.getKey(), 0), 0);
                refundable.put(entry.getKey(), itemQuantity > 0 ? itemQuantity : annualOpen);
                continue;
            }
            refundable.put(entry.getKey(), ticketOpen);
        }
        return refundable;
    }

    private long calculateRefundAmountByItems(
            List<OrderLifecycleMapper.OrderItemRow> items,
            Map<String, Integer> refundLineQty
    ) {
        if (items == null || refundLineQty == null || refundLineQty.isEmpty()) {
            return 0L;
        }
        long total = 0L;
        for (Map.Entry<String, Integer> entry : refundLineQty.entrySet()) {
            OrderLifecycleMapper.OrderItemRow item = findOrderItemByLineNo(items, entry.getKey());
            if (item == null) {
                continue;
            }
            total += calculateLineRefundAmount(item, entry.getValue());
        }
        return total;
    }

    private long calculateLineRefundAmount(OrderLifecycleMapper.OrderItemRow item, int quantity) {
        if (item == null || quantity <= 0) {
            return 0L;
        }
        int itemQty = Math.max(item.quantity(), 1);
        int capped = Math.min(quantity, itemQty);
        return BigDecimal.valueOf(item.amountCent())
                .multiply(BigDecimal.valueOf(capped))
                .divide(BigDecimal.valueOf(itemQty), 0, RoundingMode.DOWN)
                .longValue();
    }

    private boolean isFulfillmentCoveredByRefundSelection(
            OrderLifecycleMapper.FulfillmentRow fulfillment,
            Map<String, Integer> refundLineQty,
            Map<String, Integer> consumedByLine
    ) {
        if (fulfillment == null || refundLineQty == null || refundLineQty.isEmpty()) {
            return false;
        }
        String lineNo = firstNonBlank(fulfillment.lineNo());
        int limit = refundLineQty.getOrDefault(lineNo, 0);
        if (limit <= 0) {
            return false;
        }
        int consumed = consumedByLine.getOrDefault(lineNo, 0);
        if (consumed >= limit) {
            return false;
        }
        consumedByLine.put(lineNo, consumed + 1);
        return true;
    }

    private boolean isLatePaidBeforeClose(
            OrderLifecycleMapper.OrderRow row,
            OrderPaymentPaidMessage message
    ) {
        if (!List.of("CLOSED", "CANCELED").contains(row.orderStatus())) {
            return false;
        }
        if (message.paidAt() == null || row.updatedAt() == null) {
            return false;
        }
        return !message.paidAt().isAfter(row.updatedAt());
    }

    private void ensureOwned(OrderLifecycleMapper.OrderRow row, String userId) {
        if (row == null) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
        if (!Objects.equals(row.userId(), required(userId, "userId"))) {
            throw new BizException("ORDER_NOT_FOUND", "订单不存在");
        }
    }

    private void ensureStock(OrderCatalogMapper.CatalogItemRow row, int quantity) {
        if (row.availableStock() < quantity) {
            throw new BizException("ORDER_STOCK_NOT_ENOUGH", "库存不足：" + row.itemName());
        }
    }

    private void ensureVisitDateNotBeforeToday(LocalDate visitDate) {
        LocalDate today = LocalDate.now(clock);
        if (visitDate.isBefore(today)) {
            throw new BizException("ORDER_VISIT_DATE_PASSED", "游玩日期不能早于今天，请重新选择游玩日期");
        }
    }

    private void ensureTicketDailySaleWindow(OrderCatalogMapper.CatalogItemRow row, LocalDate visitDate) {
        if (!visitDate.isEqual(LocalDate.now(clock))) {
            return;
        }
        String startText = firstNonBlank(row.dailySaleStartTime(), DEFAULT_DAILY_SALE_START_TIME);
        String endText = firstNonBlank(row.dailySaleEndTime(), DEFAULT_DAILY_SALE_END_TIME);
        LocalTime startTime = parseDailySaleTime(startText, DEFAULT_DAILY_SALE_START_TIME);
        LocalTime endTime = parseDailySaleTime(endText, DEFAULT_DAILY_SALE_END_TIME);
        if (!startTime.isBefore(endTime)) {
            throw new BizException("ORDER_TICKET_DAILY_SALE_TIME_INVALID", "票务每日售卖时间配置无效");
        }
        LocalTime now = OffsetDateTime.now(clock).toLocalTime().truncatedTo(ChronoUnit.MINUTES);
        if (now.isBefore(startTime) || !now.isBefore(endTime)) {
            throw new BizException(
                    "ORDER_TICKET_DAILY_SALE_TIME_CLOSED",
                    "当前不在每日售卖时间段内：" + startText + "-" + endText
            );
        }
    }

    private LocalTime parseDailySaleTime(String value, String defaultValue) {
        try {
            return LocalTime.parse(firstNonBlank(value, defaultValue), DAILY_SALE_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            throw new BizException("ORDER_TICKET_DAILY_SALE_TIME_INVALID", "票务每日售卖时间配置无效");
        }
    }

    private int positiveQuantity(int quantity) {
        if (quantity <= 0) {
            throw new BizException("ORDER_QUANTITY_INVALID", "购买数量必须大于 0");
        }
        return quantity;
    }

    private LocalDate localDate(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ORDER_DATE_INVALID", message);
        }
        return LocalDate.parse(value.trim());
    }

    private String firstText(Map<String, String> first, Map<String, String> second, String... keys) {
        for (String key : keys) {
            String value = first == null ? null : first.get(key);
            if (StringUtils.hasText(value)) {
                return value;
            }
            value = second == null ? null : second.get(key);
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private Map<String, String> attributesOf(String json) {
        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> raw = objectMapper.readValue(json, OBJECT_MAP_TYPE);
            Map<String, String> converted = new LinkedHashMap<>();
            raw.forEach((key, value) -> converted.put(key, attributeText(value)));
            return converted;
        } catch (JacksonException exception) {
            throw new BizException("ORDER_JSON_INVALID", "订单 JSON 字段解析失败");
        }
    }

    private String attributeText(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String text) {
            return text;
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            return String.valueOf(value);
        }
    }

    private List<String> stringListOf(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<String> values = objectMapper.readValue(json, STRING_LIST_TYPE);
            if (values == null || values.isEmpty()) {
                return List.of();
            }
            return values.stream()
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .toList();
        } catch (JacksonException exception) {
            throw new BizException("ORDER_JSON_INVALID", "订单 JSON 数组解析失败");
        }
    }

    private String valueFromContext(OrderLifecycleMapper.OrderRow row, String key, String defaultValue) {
        return Optional.ofNullable(attributesOf(row.contextPayload()).get(key))
                .filter(StringUtils::hasText)
                .orElse(defaultValue);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String limited(String value, int maxLength) {
        String text = value == null ? "" : value;
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    private BigDecimal yuan(long amountCent) {
        return BigDecimal.valueOf(amountCent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private String normalizeSceneType(OrderSceneType sceneType) {
        if (sceneType == null) {
            throw new BizException("ORDER_FIELD_REQUIRED", "sceneType 不能为空");
        }
        return sceneType.name();
    }

    private String normalizeSceneType(String sceneType) {
        String normalized = required(sceneType, "sceneType").toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "TICKET", "MALL", "HOTEL", "DINING" -> normalized;
            default -> throw new BizException("ORDER_SCENE_NOT_SUPPORTED", "暂不支持的订单场景：" + normalized);
        };
    }

    private String normalizeListSceneType(String sceneType) {
        if (!StringUtils.hasText(sceneType)) {
            return "ALL";
        }
        String normalized = sceneType.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ALL", "TICKET", "MALL", "HOTEL", "DINING" -> normalized;
            default -> throw new BizException("ORDER_SCENE_NOT_SUPPORTED", "暂不支持的订单场景：" + normalized);
        };
    }

    private String normalizeOrderListStatus(String status) {
        if (!StringUtils.hasText(status) || "ALL".equalsIgnoreCase(status)) {
            return null;
        }
        String trimmed = status.trim();
        return switch (trimmed.toLowerCase(Locale.ROOT)) {
            case "pendingpay", "pending_pay" -> "pendingPay";
            case "pendingreceive", "pending_receive" -> "pendingReceive";
            case "pendingreview", "pending_review" -> "pendingReview";
            case "aftersale", "after_sale" -> "aftersale";
            default -> trimmed.toUpperCase(Locale.ROOT);
        };
    }

    private int resolvePage(int page) {
        return Math.max(1, page);
    }

    private int resolvePageSize(int pageSize) {
        return Math.max(1, Math.min(pageSize, 100));
    }

    private OrderListTimeWindow orderListTimeWindow(String startAt, String endAt) {
        OffsetDateTime start = parseOrderListTime(startAt, "ORDER_TIME_RANGE_INVALID", "开始时间格式不合法");
        OffsetDateTime end = parseOrderListTime(endAt, "ORDER_TIME_RANGE_INVALID", "结束时间格式不合法");
        OffsetDateTime endExclusive = end == null ? null : end.plusMinutes(1);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE).withSecond(0).withNano(0);

        if (start == null && endExclusive == null) {
            endExclusive = now.plusMinutes(1);
            start = now.minusYears(1);
        } else if (start == null) {
            start = end.minusYears(1);
        } else if (endExclusive == null) {
            endExclusive = start.plusYears(1).plusMinutes(1);
        }
        if (start == null || endExclusive == null || !start.isBefore(endExclusive)) {
            throw new BizException("ORDER_TIME_RANGE_INVALID", "开始时间不能晚于结束时间");
        }
        if (endExclusive.isAfter(start.plusYears(1).plusMinutes(1))) {
            throw new BizException("ORDER_TIME_RANGE_TOO_LARGE", "订单列表查询时间跨度不能超过 1 年");
        }
        return new OrderListTimeWindow(start, endExclusive);
    }

    private OffsetDateTime parseOrderListTime(String value, String code, String message) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        try {
            LocalDateTime localDateTime = LocalDateTime.parse(normalized, ORDER_LIST_TIME_FORMATTER);
            return localDateTime.atZone(DEFAULT_ZONE).toOffsetDateTime();
        } catch (DateTimeParseException exception) {
            try {
                return OffsetDateTime.parse(normalized);
            } catch (DateTimeParseException ignored) {
                throw new BizException(code, message);
            }
        }
    }

    private int toCount(long value) {
        return Math.toIntExact(Math.max(0L, value));
    }

    private String normalizeDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : defaultValue;
    }

    private String normalizeBlank(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String required(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ORDER_FIELD_REQUIRED", fieldName + " 不能为空");
        }
        return value.trim();
    }

    private String reason(String value) {
        return StringUtils.hasText(value) ? value.trim() : "USER_REQUEST";
    }

    private long number(Map<String, Object> data, String key) {
        Object value = data.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        throw new BizException("ORDER_PROMOTION_RESPONSE_INVALID", "促销响应缺少字段：" + key);
    }

    private long numberOrDefault(Map<String, Object> data, String key, long defaultValue) {
        Object value = data.get(key);
        return value instanceof Number number ? number.longValue() : defaultValue;
    }

    private String text(Map<String, Object> data, String key) {
        return textOptional(data, key)
                .orElseThrow(() -> new BizException("ORDER_PROMOTION_RESPONSE_INVALID", "响应缺少字段：" + key));
    }

    private Optional<String> textOptional(Map<?, ?> data, String key) {
        Object value = data == null ? null : data.get(key);
        String text = value == null ? null : String.valueOf(value).trim();
        return !StringUtils.hasText(text)
                ? Optional.empty()
                : Optional.of(text);
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "内部服务调用失败" : response.message());
        }
        return response.data();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("ORDER_JSON_WRITE_FAILED", "订单 JSON 字段序列化失败");
        }
    }

    private Map<String, Object> jsonPayload(Object... entries) {
        Map<String, Object> payload = new LinkedHashMap<>();
        for (int index = 0; index < entries.length; index += 2) {
            payload.put(String.valueOf(entries[index]), entries[index + 1]);
        }
        return payload;
    }

    private String nextOrderNo(String sceneType) {
        return BusinessNoGenerator.nextOrderNo(sceneType);
    }

    private String nextBusinessNo(String prefix) {
        return BusinessNoGenerator.nextOrderRelatedNo(prefix);
    }

    private record PreparedOrder(
            String sceneType,
            String channel,
            String paymentChannel,
            OrderUnifiedRequest request,
            OrderConfirmResponse confirmation,
            List<PreparedInventoryLock> locks
    ) {
    }

    private record PreparedInventoryLock(
            String lineNo,
            String itemId,
            String skuId,
            String inventoryKey,
            LocalDate inventoryDate,
            int quantity
    ) {
    }

    private record OrderListTimeWindow(OffsetDateTime startAt, OffsetDateTime endExclusive) {
    }

    private record AggregateCallbackUsage(
            int usedNum,
            String checkBatchNo,
            String processedCheckBatchNos,
            boolean incremental
    ) {
    }

    private record StatusTransition(
            String orderStatus,
            String fulfillmentStatus,
            String orderFulfillmentStatus,
            String refundStatus,
            OffsetDateTime canceledAt
    ) {
    }

    private record ZhiyoubaoAftersaleResult(
            String recordId,
            String aftersaleStatus
    ) {
    }
}
