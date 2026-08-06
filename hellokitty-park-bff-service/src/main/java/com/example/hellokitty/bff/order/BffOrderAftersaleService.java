package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleDraftData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleFieldData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleListData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleProgressData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleProgressStepData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleRecordData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleSubmitRequest;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleTypeData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.AftersaleTypeOptionData;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.FilterTab;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.ImageAsset;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.OrderProduct;
import com.example.hellokitty.bff.order.BffOrderAftersaleRecords.OrderSummary;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;
import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderView;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 小程序订单售后服务。
 */
@Service
public class BffOrderAftersaleService {

    private static final Logger log = LoggerFactory.getLogger(BffOrderAftersaleService.class);

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> AFTERSALE_PROCESSING_STATUSES = Set.of("PENDING_REVIEW", "REFUND_REQUESTED", "REFUNDING", "AFTER_SALE");

    private static final Set<String> AFTERSALE_FINISHED_STATUSES = Set.of("PART_REFUNDED", "REFUNDED", "CANCELED", "CANCELLED", "CLOSED");

    private static final Set<String> AFTERSALE_RECORD_STATUSES = Set.of(
            "REFUND_REQUESTED",
            "REFUNDING",
            "PART_REFUNDED",
            "REFUNDED",
            "AFTER_SALE",
            "PENDING_REVIEW",
            "CANCELED",
            "CANCELLED",
            "CLOSED"
    );

    private static final List<String> MALL_REFUNDABLE_STATUSES = List.of("PAID", "WAIT_USE", "FULFILLING");

    /**
     * 物流已进入发货中：小程序暂未隐藏售后入口，后端统一拦截并引导联系客服。
     */
    private static final Set<String> MALL_SHIPPING_IN_TRANSIT_STATUSES = Set.of(
            "INTRANSIT",
            "IN_TRANSIT",
            "SHIPPING",
            "SHIPPED"
    );

    private static final String MALL_SHIPPING_CONTACT_CS_MESSAGE = "请联系客服申请退款";

    private final OrderClient orderClient;
    private final MemberClient memberClient;
    private final MiniProgramAuthService miniProgramAuthService;
    private final ObjectMapper objectMapper;

    public BffOrderAftersaleService(
            OrderClient orderClient,
            MemberClient memberClient,
            MiniProgramAuthService miniProgramAuthService,
            ObjectMapper objectMapper
    ) {
        this.orderClient = orderClient;
        this.memberClient = memberClient;
        this.miniProgramAuthService = miniProgramAuthService;
        this.objectMapper = objectMapper;
    }

    /**
     * 读取售后类型页数据。
     */
    public AftersaleTypeData type(AuthenticatedUser user, String orderNo) {
        OrderView order = loadMallOrder(user, orderNo);
        boolean canRefund = canApplyMallRefund(order);
        return new AftersaleTypeData(
                toOrderSummary(order),
                resolveMallAftersaleTipText(order, canRefund),
                List.of(new AftersaleTypeOptionData(
                        "refund-request",
                        "FULFILLING".equalsIgnoreCase(firstText(order.orderStatus())) ? "申请退款" : "仅退款",
                        isMallShippingInTransit(order)
                                ? MALL_SHIPPING_CONTACT_CS_MESSAGE
                                : "当前仅开放退款申请入口，其他售后方式请联系商家客服。",
                        "预计退款 " + resolveMallAftersaleAmountText(order),
                        canRefund ? "当前支持" : "以审核结果为准"
                ))
        );
    }

    /**
     * 读取售后申请页草稿。
     */
    public AftersaleDraftData draft(AuthenticatedUser user, String orderNo, String typeText) {
        OrderView order = loadMallOrder(user, orderNo);
        String selectedTypeText = StringUtils.hasText(typeText) ? typeText.trim() : "申请退款";
        List<String> reasons = resolveAftersaleReasons(selectedTypeText);
        return new AftersaleDraftData(
                toOrderSummary(order),
                selectedTypeText,
                reasons,
                reasons.getFirst(),
                resolveMallAftersaleAmountText(order),
                firstText(order.contactName()),
                firstText(order.contactPhone()),
                "请补充退款说明，帮助平台和商家更快处理当前订单",
                "当前暂不支持上传图片凭证，如需补充凭证请联系商家客服",
                "当前仅支持申请退款，退货或换货请联系商家客服处理。",
                "提交退款申请"
        );
    }

    /**
     * 提交商城售后申请，统一登记后台待审核退款申请。
     */
    public OrderOperationResponse submit(AuthenticatedUser user, String orderNo, AftersaleSubmitRequest request) {
        OrderView order = loadMallOrder(user, orderNo);
        if (isMallShippingInTransit(order)) {
            throw new BizException("BFF_ORDER_AFTERSALE_SHIPPING_CONTACT_CS", MALL_SHIPPING_CONTACT_CS_MESSAGE);
        }
        if (!canApplyMallRefund(order)) {
            throw new BizException("BFF_ORDER_AFTERSALE_SUBMIT_NOT_ALLOWED", "当前订单暂不支持再次申请退款");
        }
        String resolvedTypeText = firstText(request == null ? null : request.typeText(), resolveMallAftersaleTypeText(order));
        String resolvedReasonText = firstText(request == null ? null : request.reasonText(), "其他原因");
        String resolvedRemarkText = firstText(request == null ? null : request.remarkText());
        List<String> imageUrls = stringList(request == null ? null : request.imageUrls());
        String reasonPayload = buildReasonPayload(resolvedTypeText, resolvedReasonText, resolvedRemarkText, imageUrls);
        try {
            return requireOk(
                    orderClient.createRefundApplication(
                            order.orderNo(),
                            user.externalUserId(),
                            "mini-program-aftersale",
                            new OrderRefundRequest(order.payableAmountCent(), null, reasonPayload)
                    ),
                    "订单售后提交失败",
                    "BFF_ORDER_AFTERSALE_SUBMIT_FAILED"
            );
        } catch (FeignException exception) {
            throw new BizException(
                    "BFF_ORDER_AFTERSALE_SUBMIT_FAILED",
                    firstText(extractUpstreamMessage(exception.contentUTF8()), "订单售后提交失败")
            );
        }
    }

    /**
     * 读取当前会员的售后记录列表，与订单中心“退款/售后” Tab 使用同一状态口径。
     */
    public AftersaleListData list(AuthenticatedUser user) {
        MemberOrderScope orderScope = currentMemberOrderScope(user);
        List<AftersaleRecordData> records = fetchAftersaleCandidateOrders(user.externalUserId(), orderScope).stream()
                .filter(this::isAftersaleRecord)
                .sorted((left, right) -> compareTime(right.updatedAt(), right.createdAt(), left.updatedAt(), left.createdAt()))
                .map(this::toAftersaleRecord)
                .toList();
        int processingCount = (int) records.stream().filter(record -> "processing".equals(record.tabKey())).count();
        int refundCount = (int) records.stream().filter(record -> "refund".equals(record.tabKey())).count();
        return new AftersaleListData(
                List.of(
                        new FilterTab("all", "全部", records.size()),
                        new FilterTab("processing", "处理中", processingCount),
                        new FilterTab("refund", "退款成功", refundCount)
                ),
                records,
                null
        );
    }

    private List<OrderView> fetchAftersaleCandidateOrders(String userId, MemberOrderScope orderScope) {
        List<OrderView> orders = new java.util.ArrayList<>();
        MemberOrderScope resolvedScope = orderScope == null ? MemberOrderScope.nonMember() : orderScope;
        int page = 1;
        boolean hasMore;
        do {
            OrderPageResult<OrderView> result = requireOk(
                    orderClient.listForScope(
                            userId,
                            resolvedScope.memberNo(),
                            resolvedScope.memberPhone(),
                            resolvedScope.idCardNo(),
                            resolvedScope.includeNonMemberOrders(),
                            "ALL",
                            "aftersale",
                            null,
                            null,
                            page,
                            100
                    ),
                    "订单服务暂不可用",
                    "BFF_ORDER_AFTERSALE_LIST_UNAVAILABLE"
            );
            if (result != null && result.list() != null) {
                orders.addAll(result.list());
            }
            hasMore = result != null && result.hasMore();
            page++;
        } while (hasMore);
        return List.copyOf(orders);
    }

    /**
     * 读取售后进度。
     */
    public AftersaleProgressData progress(AuthenticatedUser user, String orderNo, String typeText, String reasonText) {
        OrderView order = loadOrder(user, orderNo);
        String failureReasonText = resolveMallAftersaleFailureReason(order);
        String resolvedReasonText = firstText(failureReasonText, reasonText, resolveMallAftersaleReason(order), "用户在小程序提交退款申请");
        String trackingNumber = firstText(text(order.context() == null ? null : order.context().get("trackingNumber")),
                text(order.context() == null ? null : order.context().get("waybillNo")),
                text(order.context() == null ? null : order.context().get("logisticsNo")),
                text(order.context() == null ? null : order.context().get("deliveryNo")));
        String shippingAddress = firstText(text(order.context() == null ? null : order.context().get("addressText")),
                text(order.context() == null ? null : order.context().get("deliveryAddress")),
                text(order.context() == null ? null : order.context().get("shippingAddress")));
        return new AftersaleProgressData(
                toOrderSummary(order),
                resolveMallAftersaleServiceNo(order),
                firstText(typeText, resolveMallAftersaleTypeText(order)),
                resolveMallAftersaleStatusText(order),
                resolveMallAftersaleStatusDesc(order),
                resolveMallAftersaleAmountText(order),
                resolvedReasonText,
                List.of(
                                buildField("订单编号", order.orderNo()),
                                buildField("申请时间", resolveMallAftersaleDateText(order)),
                                buildField("物流单号", trackingNumber),
                                buildField("收货地址", shippingAddress)
                        ).stream()
                        .filter(field -> StringUtils.hasText(field.value()) && !"-".equals(field.value()))
                        .toList(),
                buildMallAftersaleProgress(order, resolvedReasonText, StringUtils.hasText(failureReasonText)),
                "查看售后列表",
                null
        );
    }

    private AftersaleRecordData toAftersaleRecord(OrderView order) {
        String statusText = resolveMallAftersaleStatusText(order);
        return new AftersaleRecordData(
                order.orderNo(),
                resolveAftersaleTabKey(order),
                resolveMallAftersaleServiceNo(order),
                resolveMallAftersaleTypeText(order),
                statusText,
                resolveMallAftersaleStatusDesc(order),
                resolveMallAftersaleAmountText(order),
                resolveMallAftersaleDateText(order),
                "查看进度",
                toOrderSummary(order)
        );
    }

    private AftersaleFieldData buildField(String label, String value) {
        return new AftersaleFieldData(label, firstText(value));
    }

    private List<AftersaleProgressStepData> buildMallAftersaleProgress(OrderView order, String reasonText, boolean failureReason) {
        String appliedAt = resolveMallAftersaleDateText(order);
        List<AftersaleProgressStepData> steps = new java.util.ArrayList<>(List.of(new AftersaleProgressStepData(
                "submit",
                "提交退款申请",
                appliedAt,
                StringUtils.hasText(reasonText)
                        ? (failureReason ? "失败原因：" : "申请原因：") + reasonText
                        : "小程序已发起退款申请，等待平台处理。"
        )));
        String status = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        if (AFTERSALE_FINISHED_STATUSES.contains(status)) {
            boolean terminated = "CANCELED".equals(status) || "CANCELLED".equals(status) || "CLOSED".equals(status);
            String title = terminated ? "订单已终止" : "退款处理完成";
            String detail = terminated
                    ? "订单已进入取消或关闭终态，售后列表按订单中心退款/售后口径展示。"
                    : "退款结果已回写订单状态，实际到账时间以后端支付通道为准。";
            steps.add(new AftersaleProgressStepData(
                    "done",
                    title,
                    appliedAt,
                    detail
            ));
        } else {
            steps.add(new AftersaleProgressStepData(
                    "reviewing",
                    "平台审核处理中",
                    appliedAt,
                    "当前商城售后仅接统一订单退款流程，退货/换货需联系商家客服协助。"
            ));
        }
        return List.copyOf(steps);
    }

    private OrderSummary toOrderSummary(OrderView order) {
        OrderItemView firstItem = firstItem(order);
        int totalQuantity = order == null || order.items() == null ? 0 : order.items().stream().filter(item -> item != null).mapToInt(OrderItemView::quantity).sum();
        int normalizedQuantity = firstItem != null && firstItem.quantity() > 0 ? firstItem.quantity() : 0;
        return new OrderSummary(
                order.orderNo(),
                resolveMallOrderStatusText(order),
                firstText(resolveMerchantName(order)),
                List.of(new OrderProduct(
                        firstItem == null ? order.orderNo() : firstText(firstItem.itemId(), order.orderNo()),
                        resolveOrderTitle(order),
                        firstItem == null || firstItem.attributes() == null ? "" : firstText(firstItem.attributes().get("subTitle")),
                        new ImageAsset(resolveOrderImage(order), ""),
                        resolveOrderSkuText(order),
                        normalizedQuantity > 0 ? order.payableAmountCent() / 100D / normalizedQuantity : 0,
                        normalizedQuantity
                )),
                order.payableAmountCent() / 100D,
                totalQuantity > 0 ? "共" + totalQuantity + "件" : "",
                canApplyMallRefund(order) ? "申请退款" : "查看详情",
                null
        );
    }

    private OrderView loadMallOrder(AuthenticatedUser user, String orderNo) {
        OrderView order = loadOrder(user, orderNo);
        if (isAnnualCardOrder(order)) {
            throw new BizException("ORDER_ANNUAL_CARD_REFUND_NOT_SUPPORTED", "年卡类订单暂不支持在线退款，请联系客服");
        }
        if (!"MALL".equalsIgnoreCase(firstText(order.sceneType()))) {
            throw new BizException("BFF_ORDER_AFTERSALE_SCENE_INVALID", "当前订单不是商城订单");
        }
        return order;
    }

    private OrderView loadOrder(AuthenticatedUser user, String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            throw new BizException("BFF_ORDER_AFTERSALE_ORDER_REQUIRED", "订单号不能为空");
        }
        MemberOrderScope orderScope = currentMemberOrderScope(user);
        ApiResponse<OrderView> response = orderScope.memberScoped()
                ? orderClient.detailForScope(
                        orderNo.trim(),
                        user.externalUserId(),
                        orderScope.memberNo(),
                        orderScope.memberPhone(),
                        orderScope.idCardNo(),
                        orderScope.includeNonMemberOrders()
                )
                : orderClient.detail(orderNo.trim(), user.externalUserId());
        OrderView order = MallRuntimeSanitizer.sanitizeMallOrder(
                requireOk(response, "订单服务暂不可用", "BFF_ORDER_AFTERSALE_ORDER_UNAVAILABLE")
        );
        return order;
    }

    private MemberOrderScope currentMemberOrderScope(AuthenticatedUser user) {
        if (user == null) {
            return MemberOrderScope.nonMember();
        }
        if (miniProgramAuthService.isMemberLoggedOut(user)) {
            return MemberOrderScope.nonMember();
        }
        try {
            ApiResponse<CrmMemberProfileView> response = memberClient.findProfile(identity(user));
            if (response == null || !response.success() || response.data() == null) {
                return MemberOrderScope.nonMember();
            }
            CrmMemberProfileView profile = response.data();
            if (!StringUtils.hasText(profile.memberNo()) || !StringUtils.hasText(profile.phone())) {
                return MemberOrderScope.nonMember();
            }
            return new MemberOrderScope(firstText(profile.memberNo()), firstText(profile.phone()), firstText(profile.idCardNo()), true, true);
        } catch (RuntimeException exception) {
            log.warn("bff.order.aftersale.member-scope.resolve-failed externalUserId={} message={}",
                    user.externalUserId(), exception.getMessage());
            return MemberOrderScope.nonMember();
        }
    }

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(user.platform().name(), user.appId(), user.externalUserId());
    }

    private boolean isAftersaleRecord(OrderView order) {
        if (order == null) {
            return false;
        }
        String status = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        return AFTERSALE_RECORD_STATUSES.contains(status) || hasActiveAftersale(order);
    }

    private boolean canApplyMallRefund(OrderView order) {
        if (order == null || !"MALL".equalsIgnoreCase(firstText(order.sceneType()))) {
            return false;
        }
        if (isMallShippingInTransit(order)) {
            return false;
        }
        if (hasActiveAftersale(order)) {
            return false;
        }
        return MALL_REFUNDABLE_STATUSES.contains(firstText(order.orderStatus()).toUpperCase(Locale.ROOT));
    }

    private String resolveMallAftersaleTipText(OrderView order, boolean canRefund) {
        if (isMallShippingInTransit(order)) {
            return MALL_SHIPPING_CONTACT_CS_MESSAGE;
        }
        return canRefund
                ? "当前仅支持申请退款，最终退款金额和处理结果以审核结果为准。"
                : "当前订单已进入退款处理流程或暂不支持再次申请，退货或换货请联系商家客服协助。";
    }

    /**
     * 判断商城订单是否已进入「发货中」物流态（含文案口径）。
     */
    private boolean isMallShippingInTransit(OrderView order) {
        if (order == null || !"MALL".equalsIgnoreCase(firstText(order.sceneType()))) {
            return false;
        }
        Map<String, String> context = order.context();
        String statusText = firstText(
                context == null ? null : context.get("logisticsStatusText"),
                context == null ? null : context.get("deliveryStatusText"),
                context == null ? null : context.get("shipmentStatusText"),
                context == null ? null : context.get("trackingStatusText")
        );
        if (statusText.contains("发货中")) {
            return true;
        }
        String logisticsStatus = firstText(
                context == null ? null : context.get("logisticsStatus"),
                context == null ? null : context.get("deliveryStatus"),
                context == null ? null : context.get("shipmentStatus")
        ).replace("-", "_").replace(" ", "").toUpperCase(Locale.ROOT);
        return MALL_SHIPPING_IN_TRANSIT_STATUSES.contains(logisticsStatus);
    }

    private boolean hasActiveAftersale(OrderView order) {
        if (order == null) {
            return false;
        }
        String orderStatus = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        if (AFTERSALE_FINISHED_STATUSES.contains(orderStatus)) {
            return false;
        }
        Map<String, String> context = order == null ? null : order.context();
        String status = firstText(
                context == null ? null : context.get("aftersaleStatus"),
                context == null ? null : context.get("refundApplyStatus"),
                context == null ? null : context.get("aftersaleStatusRaw"),
                context == null ? null : context.get("refundApplyStatusRaw")
        ).replace("-", "_").toUpperCase(Locale.ROOT);
        return "PENDING_REVIEW".equals(status)
                || "PENDINGREVIEW".equals(status)
                || "PROCESSING".equals(status)
                || "APPROVED".equals(status);
    }

    private boolean isAnnualCardOrder(OrderView order) {
        if (order == null || !"TICKET".equalsIgnoreCase(firstText(order.sceneType()))) {
            return false;
        }
        if (order.annualCards() != null && !order.annualCards().isEmpty()) {
            return true;
        }
        if (order.items() == null) {
            return false;
        }
        return order.items().stream().anyMatch(this::isAnnualCardItem);
    }

    private boolean isAnnualCardItem(OrderItemView item) {
        if (item == null) {
            return false;
        }
        Map<String, String> attributes = item.attributes() == null ? Map.of() : item.attributes();
        return "ANNUAL_CARD_ASSET".equals(attributes.get("fulfillmentType"))
                || isAnnualPassCategory(attributes.get("productType"))
                || isAnnualPassCategory(attributes.get("categorySection"))
                || isAnnualPassCategory(item.categoryId());
    }

    private boolean isAnnualPassCategory(String categoryId) {
        String normalized = firstText(categoryId);
        if (!StringUtils.hasText(normalized)) {
            return false;
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        return "annualpass".equals(lower) || "annual_pass".equals(lower) || "annual-pass".equals(lower);
    }

    private String resolveMallOrderStatusText(OrderView order) {
        String status = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        if ("REFUNDED".equals(status)) {
            return "已退款";
        }
        if ("PART_REFUNDED".equals(status)) {
            return "部分退款";
        }
        if ("CANCELED".equals(status) || "CANCELLED".equals(status)) {
            return "已取消";
        }
        if ("CLOSED".equals(status)) {
            return "已关闭";
        }
        String activeAftersaleText = activeAftersaleStatusText(order);
        if (StringUtils.hasText(activeAftersaleText)) {
            return activeAftersaleText;
        }
        if ("REFUND_REQUESTED".equals(status)) {
            return "退款申请中";
        }
        if ("REFUNDING".equals(status)) {
            return "退款处理中";
        }
        if ("AFTER_SALE".equals(status)) {
            return "售后处理中";
        }
        if (MALL_REFUNDABLE_STATUSES.contains(status)) {
            return "待平台处理";
        }
        if ("FULFILLED".equals(status)) {
            return "已完成";
        }
        return firstText(order.orderStatus(), "处理中");
    }

    private String resolveMallAftersaleStatusText(OrderView order) {
        return resolveMallOrderStatusText(order);
    }

    private String resolveMallAftersaleStatusDesc(OrderView order) {
        String status = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        if ("REFUNDED".equals(status) || "PART_REFUNDED".equals(status)) {
            return "退款结果已回写订单状态，到账时间以后端支付与退款处理结果为准。";
        }
        if ("CANCELED".equals(status) || "CANCELLED".equals(status)) {
            return "订单已取消，售后列表按订单中心退款/售后口径展示该终态记录。";
        }
        if ("CLOSED".equals(status)) {
            return "订单已关闭，售后列表按订单中心退款/售后口径展示该终态记录。";
        }
        if ("REFUNDING".equals(status) || "REFUND_REQUESTED".equals(status) || "AFTER_SALE".equals(status)) {
            return "退款申请已提交，平台会结合订单状态、支付状态和履约状态继续处理。";
        }
        if (hasActiveAftersale(order)) {
            return "退款申请已提交，平台会结合订单状态、支付状态和履约状态继续处理。";
        }
        if (MALL_REFUNDABLE_STATUSES.contains(status)) {
            return "当前小程序商城只支持发起退款申请，退货/换货需由商家或客服线下协助处理。";
        }
        return "当前订单暂无可展示的商城售后处理记录。";
    }

    private String activeAftersaleStatusText(OrderView order) {
        if (order == null || !hasActiveAftersale(order)) {
            return "";
        }
        Map<String, String> context = order.context();
        String status = firstText(
                context == null ? null : context.get("aftersaleStatus"),
                context == null ? null : context.get("refundApplyStatus"),
                context == null ? null : context.get("aftersaleStatusRaw"),
                context == null ? null : context.get("refundApplyStatusRaw")
        ).replace("-", "_").toUpperCase(Locale.ROOT);
        if ("PENDING_REVIEW".equals(status) || "PENDINGREVIEW".equals(status)) {
            return "退款申请中";
        }
        if ("PROCESSING".equals(status) || "APPROVED".equals(status)) {
            return "退款处理中";
        }
        return "";
    }

    private String resolveAftersaleTabKey(OrderView order) {
        if (hasActiveAftersale(order)) {
            return "processing";
        }
        String status = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        if (AFTERSALE_FINISHED_STATUSES.contains(status)) {
            return "refund";
        }
        if (AFTERSALE_PROCESSING_STATUSES.contains(status)) {
            return "processing";
        }
        return "processing";
    }

    private String resolveMallAftersaleTypeText(OrderView order) {
        Map<String, String> context = order == null ? null : order.context();
        return firstText(
                text(context == null ? null : context.get("aftersaleTypeText")),
                text(context == null ? null : context.get("afterSaleType")),
                text(context == null ? null : context.get("refundTypeText")),
                "退款"
        );
    }

    private String resolveMallAftersaleReason(OrderView order) {
        Map<String, String> context = order == null ? null : order.context();
        return firstText(
                text(context == null ? null : context.get("aftersaleReason")),
                text(context == null ? null : context.get("afterSaleReason")),
                text(context == null ? null : context.get("refundReason")),
                firstText(order == null ? null : order.remark())
        );
    }

    private String resolveMallAftersaleFailureReason(OrderView order) {
        Map<String, String> context = order == null ? null : order.context();
        // context / 票券两侧都走成功文案过滤，避免历史回执 description=成功 被当成失败原因。
        return firstText(
                normalizeFailureReasonText(text(context == null ? null : context.get("aftersaleFailureReason"))),
                normalizeFailureReasonText(text(context == null ? null : context.get("thirdPartyFailureReason"))),
                resolveTicketVoucherFailureReason(order)
        );
    }

    private String resolveTicketVoucherFailureReason(OrderView order) {
        if (order == null || order.ticketVouchers() == null || order.ticketVouchers().isEmpty()) {
            return "";
        }
        for (Map<String, Object> voucher : order.ticketVouchers()) {
            if (voucher == null || voucher.isEmpty() || !isTicketVoucherFailureCandidate(voucher)) {
                continue;
            }
            String failureReason = normalizeFailureReasonText(firstText(
                    text(voucher.get("description")),
                    text(voucher.get("message")),
                    text(voucher.get("error")),
                    text(voucher.get("detail")),
                    text(voucher.get("reason")),
                    resolveTicketVoucherRawFieldText(voucher, "description"),
                    resolveTicketVoucherRawFieldText(voucher, "message"),
                    resolveTicketVoucherRawFieldText(voucher, "error"),
                    resolveTicketVoucherRawFieldText(voucher, "detail"),
                    resolveTicketVoucherRawFieldText(voucher, "reason"),
                    resolveTicketVoucherRawFieldText(voucher, "msg")
            ));
            if (StringUtils.hasText(failureReason)) {
                return failureReason;
            }
        }
        return "";
    }

    /**
     * 仅在票券明确失败时抽取失败原因；智游宝成功回执常带 description=成功，不能当失败原因展示。
     */
    private boolean isTicketVoucherFailureCandidate(Map<String, Object> voucher) {
        String status = firstText(
                text(voucher.get("ticketStatus")),
                text(voucher.get("status")),
                resolveTicketVoucherRawFieldText(voucher, "ticketStatus"),
                resolveTicketVoucherRawFieldText(voucher, "status"),
                resolveTicketVoucherRawFieldText(voucher, "orderStatus")
        ).toUpperCase(Locale.ROOT);
        if (!StringUtils.hasText(status)) {
            return true;
        }
        if (status.contains("FAIL") || status.contains("ERROR") || status.contains("EXCEPTION")) {
            return true;
        }
        return false;
    }

    private String resolveTicketVoucherRawFieldText(Map<String, Object> voucher, String key) {
        Object rawFields = voucher == null ? null : voucher.get("rawFields");
        if (!(rawFields instanceof Map<?, ?> fields)) {
            return "";
        }
        Object value = fields.get(key);
        return text(value);
    }

    private String normalizeFailureReasonText(String value) {
        String normalized = firstText(value);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        String cleaned = normalized
                .replace("下单失败：下单失败：", "下单失败：")
                .replace("出票失败：出票失败：", "出票失败：")
                .trim();
        if (isSuccessLikeReasonText(cleaned)) {
            return "";
        }
        return cleaned;
    }

    private boolean isSuccessLikeReasonText(String value) {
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

    private String resolveMallAftersaleServiceNo(OrderView order) {
        Map<String, String> context = order == null ? null : order.context();
        String refundNo = firstText(text(context == null ? null : context.get("refundNo")));
        String aftersaleNo = firstText(
                text(context == null ? null : context.get("aftersaleNo")),
                text(context == null ? null : context.get("afterSaleNo"))
        );
        // 用户可见售后单号优先 RF2026…；AFTERSALE_ 仅为内部申请号。
        if (StringUtils.hasText(refundNo)) {
            return refundNo;
        }
        if (StringUtils.hasText(aftersaleNo) && !aftersaleNo.regionMatches(true, 0, "AFTERSALE_", 0, "AFTERSALE_".length())) {
            return aftersaleNo;
        }
        return firstText(order == null ? null : order.orderNo(), aftersaleNo);
    }

    private String resolveMallAftersaleAmountText(OrderView order) {
        Map<String, String> context = order == null ? null : order.context();
        Long refundAmountCent = parseCent(context, "refundAmountCent", "aftersaleAmountCent");
        return money(refundAmountCent == null ? order.payableAmountCent() : refundAmountCent);
    }

    private String resolveMallAftersaleDateText(OrderView order) {
        return formatTime(order == null ? null : firstTime(order.updatedAt(), order.createdAt()));
    }

    private String resolveOrderTitle(OrderView order) {
        OrderItemView item = firstItem(order);
        if (item == null) {
            return firstText(order == null ? null : order.orderNo());
        }
        Map<String, String> attributes = item.attributes();
        return firstText(
                item.itemName(),
                attributes == null ? null : attributes.get("roomTitle"),
                attributes == null ? null : attributes.get("ratePlanTitle"),
                order == null || order.context() == null ? null : order.context().get("roomTitle"),
                firstText(item.itemId(), item.lineNo(), order == null ? null : order.orderNo())
        );
    }

    private String resolveOrderImage(OrderView order) {
        OrderItemView item = firstItem(order);
        Map<String, String> attributes = item == null ? null : item.attributes();
        return firstText(
                attributes == null ? null : attributes.get("imageUrl"),
                attributes == null ? null : attributes.get("imageSrc"),
                attributes == null ? null : attributes.get("mainImageUrl")
        );
    }

    private String resolveOrderSkuText(OrderView order) {
        OrderItemView item = firstItem(order);
        Map<String, String> attributes = item == null ? null : item.attributes();
        return firstText(
                attributes == null ? null : attributes.get("specName"),
                attributes == null ? null : attributes.get("skuName"),
                item == null ? null : item.itemId()
        );
    }

    private String resolveMerchantName(OrderView order) {
        OrderItemView item = firstItem(order);
        Map<String, String> attributes = item == null ? null : item.attributes();
        Map<String, String> context = order == null ? null : order.context();
        return firstText(
                context == null ? null : context.get("merchantName"),
                attributes == null ? null : attributes.get("merchantName"),
                attributes == null ? null : attributes.get("shopName")
        );
    }

    private List<String> resolveAftersaleReasons(String typeText) {
        if ("仅退款".equals(typeText)) {
            return List.of("不想要了", "地址填写有误", "重复下单", "其他原因");
        }
        return List.of("商品破损", "商品与描述不符", "物流异常", "其他原因");
    }

    /**
     * 组装售后原因透传文案，避免前端和订单服务各自拼接不同口径。
     */
    private String buildReasonPayload(String typeText, String reasonText, String remarkText, List<String> imageUrls) {
        List<String> parts = new java.util.ArrayList<>();
        if (StringUtils.hasText(typeText)) {
            parts.add("售后类型：" + typeText.trim());
        }
        if (StringUtils.hasText(reasonText)) {
            parts.add("申请原因：" + reasonText.trim());
        }
        if (StringUtils.hasText(remarkText)) {
            parts.add("补充说明：" + remarkText.trim());
        }
        if (imageUrls != null && !imageUrls.isEmpty()) {
            parts.add("凭证数量：" + imageUrls.size() + "张");
        }
        return parts.isEmpty() ? "小程序提交售后申请" : String.join("；", parts);
    }

    /**
     * 过滤空图片列表，避免把占位值写进售后备注。
     */
    private List<String> stringList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .toList();
    }

    private Long parseCent(Map<String, String> context, String... keys) {
        if (context == null || context.isEmpty()) {
            return null;
        }
        for (String key : keys) {
            String value = firstText(context.get(key));
            if (!StringUtils.hasText(value)) {
                continue;
            }
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException ignore) {
                return null;
            }
        }
        return null;
    }

    private int compareTime(OffsetDateTime leftPrimary, OffsetDateTime leftFallback, OffsetDateTime rightPrimary, OffsetDateTime rightFallback) {
        OffsetDateTime left = firstTime(leftPrimary, leftFallback);
        OffsetDateTime right = firstTime(rightPrimary, rightFallback);
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return -1;
        }
        if (right == null) {
            return 1;
        }
        return left.compareTo(right);
    }

    private OffsetDateTime firstTime(OffsetDateTime... times) {
        if (times == null) {
            return null;
        }
        for (OffsetDateTime time : times) {
            if (time != null) {
                return time;
            }
        }
        return null;
    }

    private String formatTime(OffsetDateTime time) {
        return time == null ? "-" : DATE_TIME_FORMATTER.format(time);
    }

    private OrderItemView firstItem(OrderView order) {
        if (order == null || order.items() == null || order.items().isEmpty()) {
            return null;
        }
        return order.items().getFirst();
    }

    private String money(long valueCent) {
        return String.format(Locale.ROOT, "¥%.2f", valueCent / 100D);
    }

    private <T> T requireOk(ApiResponse<T> response, String fallbackMessage, String fallbackCode) {
        if (response == null || !response.success()) {
            throw new BizException(fallbackCode, response == null ? fallbackMessage : firstText(response.message(), fallbackMessage));
        }
        return response.data();
    }

    private String extractUpstreamMessage(String body) {
        if (!StringUtils.hasText(body)) {
            return "";
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            return text(response.get("message"));
        } catch (JacksonException exception) {
            return "";
        }
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String firstText(String... values) {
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

    private record MemberOrderScope(String memberNo, String memberPhone, String idCardNo, boolean includeNonMemberOrders, boolean memberScoped) {

        private static MemberOrderScope nonMember() {
            return new MemberOrderScope("", "", "", true, false);
        }
    }
}
