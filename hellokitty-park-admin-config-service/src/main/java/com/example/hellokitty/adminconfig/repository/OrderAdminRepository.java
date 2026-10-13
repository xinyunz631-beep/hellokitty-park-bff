package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.client.AdminOrderClient;
import com.example.hellokitty.adminconfig.dto.order.AdminOrderListSummary;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.dto.order.AdminOrderPageResult;
import com.example.hellokitty.adminconfig.dto.order.AdminReconciliationListSummary;
import com.example.hellokitty.adminconfig.dto.order.AdminReconciliationPageResult;
import com.example.hellokitty.adminconfig.dto.order.OrderSensitiveInfoRevealView;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.AftersaleRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.AnalyticsSummaryRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.DashboardDimensionRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.DashboardRankRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.DashboardSummaryRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.DashboardTrendRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.LogisticsRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderItemRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderListSummaryRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.PackageFulfillmentRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.TicketFulfillmentHint;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.TicketFulfillmentUsage;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.CouponSnapshotRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.HotelStayRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.PaymentEventRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.ReconciliationRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.OrderRiskRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.ReconciliationExportTaskRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.ReviewRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.TicketVerificationRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.TimelineEventRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.WorkbenchSummaryRow;
import com.example.hellokitty.adminconfig.mapper.OrderAdminMapper.WorkbenchTodoRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage.StoredExport;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.id.BusinessNoGenerator;
import com.example.hellokitty.common.order.OrderRefundItemRequest;
import com.example.hellokitty.common.order.OrderRefundRequest;
import feign.FeignException;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 管理后台订单中心仓库。
 */
@Repository
public class OrderAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(OrderAdminRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter API_MINUTE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final int ORDER_LIST_DEFAULT_DAYS = 7;

    private static final int MAX_EXPORT_ROWS = 50_000;

    private static final Set<String> BUSINESS_TYPES = Set.of("ticket", "mall", "hotel", "dining");

    private static final Set<String> ORDER_STATUSES = Set.of(
            "pendingPayment", "paid", "fulfilling", "fulfilled", "cancelled", "refunding", "partRefunded", "refunded", "closed"
    );

    private static final Map<String, String> AFTERSALE_SYSTEM_OPERATOR_DISPLAYS = Map.of(
            "zhiyoubao-callback", "智游宝回调",
            "order-service", "订单服务",
            "mini-program", "小程序",
            "system", "系统"
    );

    private static final Set<String> ORDER_PRODUCT_TYPES = Set.of(
            "singleDay", "sameDay", "doubleDay", "annualPass", "monthPass", "activityPass",
            "multiUseCard", "fastPass", "mascot", "theater", "combo", "night", "channel", "package"
    );

    private static final Set<String> CHANNELS = Set.of("miniProgram", "admin", "wechat", "ota", "offline");

    private static final Set<String> AFTERSALE_TYPES = Set.of("cancel", "refund", "return", "exchange", "complaint");

    private static final Set<String> AFTERSALE_STATUSES = Set.of("pendingReview", "processing", "approved", "rejected", "completed");

    private static final Set<String> LOGISTICS_STATUSES = Set.of(
            "pendingShipment", "collected", "inTransit", "delivering", "signed", "exception"
    );

    private static final Set<String> REVIEW_STATUSES = Set.of("pendingReview", "visible", "blocked");

    private static final Set<String> PAYMENT_STATUSES = Set.of("unpaid", "paid", "refunding", "refunded");

    private static final Set<String> REFUND_STATUSES = Set.of("none", "pending", "processing", "succeeded", "failed");

    private static final Set<String> RECONCILIATION_STATUSES = Set.of("pending", "matched", "refund", "exception");

    private static final Set<String> REMARK_VISIBILITIES = Set.of("internal", "customer_service");

    private static final Set<String> ORDER_RISK_LEVELS = Set.of("low", "medium", "high");

    private static final Set<String> ORDER_RISK_STATUSES = Set.of("pending", "processing", "resolved", "ignored");

    private static final Set<String> EXPORT_TASK_STATUSES = Set.of("queued", "processing", "finished", "failed");

    private static final Set<String> SENSITIVE_REVEAL_FIELDS = Set.of(
            "memberPhone", "contactPhone", "ticketIdCard"
    );

    private static final List<String> TICKET_CERTIFICATE_KEYS = List.of(
            "certificateNo", "idCard", "idNo", "cardNo"
    );

    private static final Set<String> PHONE_CONTEXT_KEYS = Set.of(
            "phone", "mobile", "telephone", "tel", "memberphone", "contactphone",
            "travelerphone", "travelermobile", "holderphone", "holdermobile"
    );

    private static final Set<String> ID_CARD_CONTEXT_KEYS = Set.of(
            "traveleridcard", "holderidcard", "holderidno", "certificateno",
            "certificatenumber", "idcard", "idcardno", "idno", "cardno",
            "travelerids", "travelersummary"
    );

    private static final Pattern MAINLAND_ID_CARD_PATTERN = Pattern.compile("(?i)^[0-9]{17}[0-9X]$");

    private static final Pattern LEGACY_MAINLAND_ID_CARD_PATTERN = Pattern.compile("^[0-9]{15}$");

    private static final Pattern EMBEDDED_MAINLAND_ID_CARD_PATTERN = Pattern.compile("(?i)(?<![0-9A-Z])[0-9]{17}[0-9X](?![0-9A-Z])");

    private static final Pattern EMBEDDED_LEGACY_MAINLAND_ID_CARD_PATTERN = Pattern.compile("(?<![0-9A-Z])[0-9]{15}(?![0-9A-Z])");

    private static final Pattern EMBEDDED_MAINLAND_PHONE_PATTERN = Pattern.compile("(?<![0-9])1[0-9]{10}(?![0-9])");

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final OrderAdminMapper orderAdminMapper;

    private final AdminOrderClient orderClient;

    private final AdminExportTaskDispatcher exportTaskDispatcher;

    private final AdminExportFileStorage exportFileStorage;

    private final TicketAdminRepository ticketAdminRepository;

    private final ObjectMapper objectMapper;

    public OrderAdminRepository(
            OrderAdminMapper orderAdminMapper,
            AdminOrderClient orderClient,
            AdminExportTaskDispatcher exportTaskDispatcher,
            AdminExportFileStorage exportFileStorage,
            TicketAdminRepository ticketAdminRepository,
            ObjectMapper objectMapper
    ) {
        this.orderAdminMapper = orderAdminMapper;
        this.orderClient = orderClient;
        this.exportTaskDispatcher = exportTaskDispatcher;
        this.exportFileStorage = exportFileStorage;
        this.ticketAdminRepository = ticketAdminRepository;
        this.objectMapper = objectMapper;
    }

    public AdminOrderPageResult<Map<String, Object>> orders(
            String keyword,
            String businessType,
            String productType,
            String orderStatus,
            String channel,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        return orders(keyword, businessType, productType, orderStatus, channel, startAt, endAt, page, size, null);
    }

    public AdminOrderPageResult<Map<String, Object>> orders(
            String keyword,
            String businessType,
            String productType,
            String orderStatus,
            String channel,
            String startAt,
            String endAt,
            int page,
            int size,
            List<String> businessTypes
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = orderListTimeWindow(startAt, endAt);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedProductType = normalizeProductType(productType);
        List<String> normalizedOrderStatuses = normalizeOrderStatuses(orderStatus);
        String normalizedChannel = normalizeOptional(channel, CHANNELS, "ADMIN_ORDER_CHANNEL_INVALID", "订单渠道不合法");
        List<String> normalizedBusinessTypes = normalizeBusinessTypes(businessTypes);
        long total = orderAdminMapper.countOrders(
                trimToNull(keyword),
                normalizedBusinessType,
                normalizedProductType,
                normalizedOrderStatuses,
                normalizedChannel,
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                normalizedBusinessTypes
        );
        List<OrderRow> orderRows = orderAdminMapper.findOrders(
                trimToNull(keyword),
                normalizedBusinessType,
                normalizedProductType,
                normalizedOrderStatuses,
                normalizedChannel,
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                window.limit(),
                window.offset(),
                normalizedBusinessTypes
        );
        Map<String, OrderRiskRow> activeRisks = activeRisksByOrderNo(orderRows);
        List<Map<String, Object>> list = orderRows.stream()
                .map(row -> toOrder(row, activeRisks.get(row.orderNo())))
                .toList();
        OrderListSummaryRow summaryRow = orderAdminMapper.orderListSummary(
                trimToNull(keyword),
                normalizedBusinessType,
                normalizedProductType,
                normalizedOrderStatuses,
                normalizedChannel,
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                normalizedBusinessTypes
        );
        return new AdminOrderPageResult<>(total, list, window.page(), window.page(), window.size(), toOrderListSummary(summaryRow, total));
    }

    public Map<String, Object> order(String identity) {
        return toOrder(resolveOrder(identity));
    }

    public Map<String, Object> order(String identity, List<String> businessTypes) {
        return toOrder(resolveOrder(identity, businessTypes));
    }

    public OrderSensitiveInfoRevealView revealSensitiveInfo(String identity, String field) {
        return revealSensitiveInfo(identity, field, null);
    }

    public OrderSensitiveInfoRevealView revealSensitiveInfo(
            String identity,
            String field,
            List<String> businessTypes
    ) {
        String normalizedField = field == null ? "" : field.trim();
        if (!SENSITIVE_REVEAL_FIELDS.contains(normalizedField)) {
            throw new BizException(
                    "ADMIN_ORDER_SENSITIVE_FIELD_INVALID",
                    "敏感字段仅支持 memberPhone、contactPhone、ticketIdCard"
            );
        }
        OrderRow order = resolveOrder(identity, businessTypes);
        String value = switch (normalizedField) {
            case "memberPhone" -> memberPhone(order);
            case "contactPhone" -> trimToNull(order.contactPhone());
            case "ticketIdCard" -> "ticket".equals(order.businessType())
                    ? ticketIdCard(order, orderAdminMapper.findOrderItems(order.orderNo()))
                    : null;
            default -> null;
        };
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_ORDER_SENSITIVE_INFO_NOT_FOUND", "该订单未记录对应敏感信息");
        }
        return new OrderSensitiveInfoRevealView(normalizedField, value);
    }

    public PageResult<Map<String, Object>> aftersales(
            String keyword,
            String businessType,
            String aftersaleType,
            String aftersaleStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedType = normalizeOptional(aftersaleType, AFTERSALE_TYPES, "ADMIN_ORDER_AFTERSALE_TYPE_INVALID", "售后类型不合法");
        String normalizedStatus = normalizeOptional(aftersaleStatus, AFTERSALE_STATUSES, "ADMIN_ORDER_AFTERSALE_STATUS_INVALID", "售后状态不合法");
        long total = orderAdminMapper.countAftersales(
                trimToNull(keyword),
                normalizedBusinessType,
                normalizedType,
                normalizedStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<Map<String, Object>> list = orderAdminMapper.findAftersales(
                        trimToNull(keyword),
                        normalizedBusinessType,
                        normalizedType,
                        normalizedStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toAftersale)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> auditAftersale(
            String identity,
            Map<String, Object> request,
            String authenticatedOperator
    ) {
        AftersaleRow row = resolveAftersale(identity);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        Map<String, Object> payload = payload(row.payload());
        Object persistedProgress = payload.get("progress");
        payload.putAll(mutable(request));
        if (persistedProgress == null) {
            payload.remove("progress");
        } else {
            payload.put("progress", persistedProgress);
        }
        String requestedStatus = normalizeRequired(text(payload.get("aftersaleStatus")), AFTERSALE_STATUSES,
                "ADMIN_ORDER_AFTERSALE_STATUS_INVALID", "售后状态不合法");
        // 后台同意即视为售后完结；退款仍按 completed 触发，避免停在 approved 导致订单列表长期显示「退款中」
        String status = "approved".equals(requestedStatus) ? "completed" : requestedStatus;
        String remark = requireText(payload.get("remark"), "ADMIN_ORDER_REMARK_REQUIRED", "处理备注不能为空");
        validateApprovedAmount(payload);
        validateApprovedQuantity(payload);
        String operator = requireText(
                authenticatedOperator,
                "ADMIN_AUTH_ACCESS_DENIED",
                "未获取到当前登录账号"
        );
        payload.putIfAbsent("id", row.recordId());
        payload.putIfAbsent("orderId", row.orderNo());
        payload.put("aftersaleNo", row.recordId());
        payload.put("orderNo", row.orderNo());
        payload.put("businessType", row.businessType());
        payload.put("aftersaleType", row.aftersaleType());
        payload.put("aftersaleStatus", status);
        payload.put("operator", operator);
        payload.put("processor", operator);
        payload.put("reviewedBy", operator);
        payload.put("updatedAt", formatTime(now));
        appendLog(payload, "progress", statusAction(requestedStatus), operator, remark, now);
        if ("rejected".equals(status)) {
            applyAftersaleReject(row, payload, remark);
        } else {
            applyAftersaleRefund(row, payload, status, remark);
        }
        int affected = orderAdminMapper.updateAftersale(row.recordId(), status, writeJson(payload), operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_AFTERSALE_NOT_FOUND", "售后记录不存在");
        }
        return toAftersale(resolveAftersale(row.recordId()));
    }

    private void applyAftersaleReject(
            AftersaleRow row,
            Map<String, Object> payload,
            String remark
    ) {
        if (!"refund".equals(row.aftersaleType())) {
            return;
        }
        OrderRow order = resolveOrder(row.orderNo());
        ApiResponse<Map<String, Object>> response;
        try {
            response = orderClient.rejectRefundApplication(
                    order.orderNo(),
                    row.recordId(),
                    order.userId(),
                    firstText(remark, text(payload.get("remark")), "ADMIN_AFTERSALE_REJECTED")
            );
        } catch (FeignException exception) {
            throw new BizException("ADMIN_ORDER_REFUND_REJECT_FAILED", orderRefundFailureMessage(exception));
        } catch (NoFallbackAvailableException exception) {
            throw new BizException(
                    "ADMIN_ORDER_REFUND_REJECT_FAILED",
                    orderRefundFailureMessage(unwrapFeign(exception))
            );
        }
        requireOk(response, "ADMIN_ORDER_REFUND_REJECT_FAILED");
        payload.put("orderRejectResult", response.data());
        payload.put("packageRestoreApplied", true);
    }

    private void applyAftersaleRefund(
            AftersaleRow row,
            Map<String, Object> payload,
            String aftersaleStatus,
            String remark
    ) {
        if (!"refund".equals(row.aftersaleType()) || !Set.of("approved", "completed").contains(aftersaleStatus)) {
            return;
        }
        OrderRow order = resolveOrder(row.orderNo());
        long refundableAmount = Math.max(order.payableAmountCent() - Math.max(order.refundAmountCent(), 0L), 0L);
        boolean priorRefund = payload.get("orderRefundResult") instanceof Map<?, ?>
                || StringUtils.hasText(text(payload.get("backendRefundNo")));
        // 智游宝先退了门票并写过退款单时，速享卡等剩余金额仍要继续退，不能直接收口。
        if (priorRefund && refundableAmount <= 0) {
            hydrateAftersaleRefundPayload(payload, order, null, null);
            return;
        }
        long amountCent = refundAmountCent(payload, refundableAmount);
        if (priorRefund) {
            amountCent = Math.min(amountCent, refundableAmount);
        }
        if (amountCent <= 0) {
            throw new BizException("ADMIN_ORDER_AMOUNT_INVALID", "退款金额必须大于 0");
        }
        if (amountCent > refundableAmount) {
            throw new BizException("ADMIN_ORDER_AMOUNT_INVALID", "退款金额不能大于可退金额");
        }
        payload.put("approvedAmount", amountCent);
        payload.put("amountCent", amountCent);
        List<OrderRefundItemRequest> refundItems = parseRefundItems(payload.get("refundItems"));
        if (refundItems.isEmpty()) {
            refundItems = parseRefundItems(payload.get("requestedItems"));
        }
        if (refundItems.isEmpty()) {
            refundItems = parseRefundItems(payload.get("packageRefundItems"));
        }
        List<String> lineNos = refundItems.isEmpty()
                ? List.of()
                : refundItems.stream().map(OrderRefundItemRequest::lineNo).filter(StringUtils::hasText).distinct().toList();

        ApiResponse<Map<String, Object>> response;
        try {
            response = orderClient.refund(
                    order.orderNo(),
                    order.userId(),
                    "ADMIN",
                    firstText(text(payload.get("processor")), "admin-config"),
                    new OrderRefundRequest(
                            amountCent,
                            lineNos.isEmpty() ? null : lineNos,
                            firstText(remark, text(payload.get("reason")), "ADMIN_AFTERSALE_APPROVED"),
                            refundItems.isEmpty() ? null : refundItems
                    )
            );
        } catch (FeignException exception) {
            throw new BizException("ADMIN_ORDER_REFUND_FAILED", orderRefundFailureMessage(exception));
        } catch (NoFallbackAvailableException exception) {
            throw new BizException("ADMIN_ORDER_REFUND_FAILED", orderRefundFailureMessage(unwrapFeign(exception)));
        }
        Map<String, Object> orderRefundResult = requireOk(response, "ADMIN_ORDER_REFUND_FAILED");
        OrderRow refreshed = resolveOrder(row.orderNo());
        hydrateAftersaleRefundPayload(payload, refreshed, orderRefundResult, amountCent);
    }

    private long refundAmountCent(Map<String, Object> payload, long refundableAmount) {
        Long approvedAmount = optionalNonNegativeLong(
                payload.get("approvedAmount"),
                "ADMIN_ORDER_AMOUNT_INVALID",
                "核准金额不合法"
        );
        if (approvedAmount != null && approvedAmount > 0) {
            return approvedAmount;
        }
        Long amountCent = optionalNonNegativeLong(
                payload.get("amountCent"),
                "ADMIN_ORDER_AMOUNT_INVALID",
                "退款金额不合法"
        );
        if (amountCent != null && amountCent > 0) {
            return amountCent;
        }
        Long requestedAmount = optionalNonNegativeLong(
                payload.get("requestedAmount"),
                "ADMIN_ORDER_AMOUNT_INVALID",
                "申请金额不合法"
        );
        return requestedAmount != null && requestedAmount > 0 ? requestedAmount : refundableAmount;
    }

    private void hydrateAftersaleRefundPayload(
            Map<String, Object> payload,
            OrderRow order,
            Map<String, Object> orderRefundResult,
            Long currentRefundAmountCent
    ) {
        if (currentRefundAmountCent != null) {
            payload.put("approvedAmount", currentRefundAmountCent);
            payload.put("amountCent", currentRefundAmountCent);
        }
        payload.put("orderRefundAmountCent", order.refundAmountCent());
        payload.put("refundStatus", refundStatus(order.refundStatus(), order.orderStatus(), order.refundAmountCent()));
        payload.put("orderRefundStatus", order.orderStatus());
        if (StringUtils.hasText(order.refundNo())) {
            payload.put("backendRefundNo", order.refundNo());
            payload.put("refundNo", order.refundNo());
        }
        if (StringUtils.hasText(order.payRefundNo())) {
            payload.put("payRefundNo", order.payRefundNo());
        }
        if (orderRefundResult != null) {
            payload.put("orderRefundResult", orderRefundResult);
            Object details = orderRefundResult.get("data");
            if (!(details instanceof Map<?, ?>)) {
                details = orderRefundResult.get("details");
            }
            if (details instanceof Map<?, ?> detailMap) {
                textOptional(detailMap, "refundNo").ifPresent(value -> {
                    payload.put("backendRefundNo", value);
                    payload.put("refundNo", value);
                });
                textOptional(detailMap, "payRefundNo").ifPresent(value -> payload.put("payRefundNo", value));
                Object payRefund = detailMap.get("payRefund");
                if (payRefund instanceof Map<?, ?> payRefundMap) {
                    textOptional(payRefundMap, "payRefundNo").ifPresent(value -> payload.put("payRefundNo", value));
                    textOptional(payRefundMap, "refundStatus").ifPresent(value -> payload.put("payRefundStatus", value));
                }
                String thirdpartyWarning = textOptional(detailMap, "thirdpartyRefundWarning").orElse(null);
                boolean compensationRequired = Boolean.TRUE.equals(detailMap.get("thirdpartyCompensationRequired"));
                if (compensationRequired || StringUtils.hasText(thirdpartyWarning)) {
                    String warning = firstText(
                            thirdpartyWarning,
                            "智游宝退票失败，支付退款已继续；请人工处理智游宝退票"
                    );
                    payload.put("thirdpartyRefundStatus", "pendingCompensation");
                    payload.put("thirdpartyCompensationRequired", true);
                    payload.put("thirdpartyRefundWarning", warning);
                    payload.put("warnings", List.of(warning));
                    appendLog(
                            payload,
                            "progress",
                            "智游宝退票待人工处理",
                            "order-service",
                            warning,
                            OffsetDateTime.now(DEFAULT_ZONE)
                    );
                }
            }
        }
    }

    public PageResult<Map<String, Object>> logistics(
            String keyword,
            String businessType,
            String statusText,
            String logisticsStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedLogisticsStatus = normalizeOptional(logisticsStatus, LOGISTICS_STATUSES,
                "ADMIN_ORDER_LOGISTICS_STATUS_INVALID", "物流状态不合法");
        long total = orderAdminMapper.countLogistics(
                trimToNull(keyword),
                normalizedBusinessType,
                trimToNull(statusText),
                normalizedLogisticsStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<Map<String, Object>> list = orderAdminMapper.findLogistics(
                        trimToNull(keyword),
                        normalizedBusinessType,
                        trimToNull(statusText),
                        normalizedLogisticsStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toLogistics)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> updateLogistics(String identity, Map<String, Object> request) {
        LogisticsRow row = resolveLogistics(identity);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        Map<String, Object> payload = payload(row.payload());
        payload.putAll(mutable(request));
        String status = normalizeRequired(text(payload.get("logisticsStatus")), LOGISTICS_STATUSES,
                "ADMIN_ORDER_LOGISTICS_STATUS_INVALID", "物流状态不合法");
        String companyName = requireText(payload.get("companyName"), "ADMIN_ORDER_LOGISTICS_COMPANY_REQUIRED", "物流公司不能为空");
        String trackingNumber = text(payload.get("trackingNumber"));
        if (trackingNumber == null) {
            trackingNumber = "";
        }
        String remark = requireText(payload.get("remark"), "ADMIN_ORDER_REMARK_REQUIRED", "处理备注不能为空");
        if ("exception".equals(status)) {
            requireText(payload.get("exceptionReason"), "ADMIN_ORDER_LOGISTICS_EXCEPTION_REASON_REQUIRED", "物流异常原因不能为空");
        }
        String statusText = logisticsStatusText(status);
        String operator = operator(payload);
        payload.put("logisticsId", row.logisticsId());
        payload.put("orderNo", row.orderNo());
        payload.put("businessType", row.businessType());
        payload.put("companyName", companyName);
        payload.put("trackingNumber", trackingNumber);
        payload.put("logisticsStatus", status);
        payload.put("statusText", statusText);
        payload.put("operator", operator);
        payload.put("updatedAt", formatTime(now));
        appendLog(payload, "traces", statusText, operator, remark, now);
        int affected = orderAdminMapper.updateLogistics(row.logisticsId(), status, statusText, trackingNumber, writeJson(payload), operator, now);
        if (affected <= 0) {
            orderAdminMapper.insertLogistics(
                    row.logisticsId(),
                    row.orderNo(),
                    row.businessType(),
                    trackingNumber,
                    status,
                    statusText,
                    writeJson(payload),
                    operator,
                    now
            );
            affected = orderAdminMapper.updateLogistics(row.logisticsId(), status, statusText, trackingNumber, writeJson(payload), operator, now);
        }
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_LOGISTICS_NOT_FOUND", "物流记录不存在");
        }
        return toLogistics(resolveLogistics(row.logisticsId()));
    }

    public PageResult<Map<String, Object>> reviews(
            String keyword,
            String businessType,
            String reviewStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedStatus = normalizeOptional(reviewStatus, REVIEW_STATUSES, "ADMIN_ORDER_REVIEW_STATUS_INVALID", "评价状态不合法");
        long total = orderAdminMapper.countReviews(
                trimToNull(keyword),
                normalizedBusinessType,
                normalizedStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<Map<String, Object>> list = orderAdminMapper.findReviews(
                        trimToNull(keyword),
                        normalizedBusinessType,
                        normalizedStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toReview)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> updateReview(String identity, Map<String, Object> request) {
        ReviewRow row = resolveReview(identity);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        Map<String, Object> payload = payload(row.payload());
        payload.putAll(mutable(request));
        String status = normalizeRequired(text(payload.get("reviewStatus")), REVIEW_STATUSES,
                "ADMIN_ORDER_REVIEW_STATUS_INVALID", "评价状态不合法");
        if ("blocked".equals(status)) {
            requireText(payload.get("blockedReason"), "ADMIN_ORDER_REVIEW_BLOCK_REASON_REQUIRED", "屏蔽评价原因不能为空");
        }
        if ("visible".equals(status)) {
            payload.remove("blockedReason");
        }
        String operator = operator(payload);
        payload.put("reviewId", row.reviewId());
        payload.put("orderNo", row.orderNo());
        payload.put("itemId", row.itemId());
        payload.put("businessType", row.businessType());
        payload.put("reviewStatus", status);
        payload.put("updatedAt", formatTime(now));
        payload.put("operator", operator);
        int affected = orderAdminMapper.updateReview(row.reviewId(), status, writeJson(payload), operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_REVIEW_NOT_FOUND", "评价记录不存在");
        }
        return toReview(resolveReview(row.reviewId()));
    }

    public PageResult<Map<String, Object>> miniProgramReviews(
            String memberNo,
            String orderNo,
            String itemId,
            String businessType,
            String reviewStatus,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedStatus = normalizeOptional(reviewStatus, REVIEW_STATUSES, "ADMIN_ORDER_REVIEW_STATUS_INVALID", "评价状态不合法");
        long total = orderAdminMapper.countMiniProgramReviews(
                trimToNull(memberNo),
                trimToNull(orderNo),
                trimToNull(itemId),
                normalizedBusinessType,
                normalizedStatus
        );
        List<Map<String, Object>> list = orderAdminMapper.findMiniProgramReviews(
                        trimToNull(memberNo),
                        trimToNull(orderNo),
                        trimToNull(itemId),
                        normalizedBusinessType,
                        normalizedStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toReview)
                .toList();
        return new PageResult<>(total, list, page, size);
    }

    public Map<String, Object> createMiniProgramReview(Map<String, Object> request) {
        Map<String, Object> payload = new LinkedHashMap<>(mutable(request));
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String orderNo = requireText(payload.get("orderNo"), "ADMIN_ORDER_REVIEW_ORDER_REQUIRED", "订单号不能为空");
        String itemId = requireText(payload.get("itemId"), "ADMIN_ORDER_REVIEW_ITEM_REQUIRED", "商品编号不能为空");
        String businessType = normalizeRequired(firstText(text(payload.get("businessType")), "mall"), BUSINESS_TYPES,
                "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String reviewStatus = normalizeRequired(firstText(text(payload.get("reviewStatus")), "pendingReview"), REVIEW_STATUSES,
                "ADMIN_ORDER_REVIEW_STATUS_INVALID", "评价状态不合法");
        String memberNo = requireText(payload.get("memberNo"), "ADMIN_ORDER_REVIEW_MEMBER_REQUIRED", "会员编号不能为空");
        String memberName = firstText(text(payload.get("memberName")), memberNo);
        String itemTitle = firstText(text(payload.get("itemTitle")), itemId);
        int rating = normalizeRating(payload.get("rating"));
        String content = requireText(payload.get("content"), "ADMIN_ORDER_REVIEW_CONTENT_REQUIRED", "评价内容不能为空");
        List<String> tags = stringList(payload.get("tags"));
        List<String> imageUrls = stringList(payload.get("imageUrls"));
        boolean anonymous = boolValue(payload.get("anonymous"));
        String operator = firstText(text(payload.get("operator")), memberName, memberNo, "小程序提交");
        ReviewRow existing = orderAdminMapper.findReviewByOrderAndItem(orderNo, itemId, memberNo);
        if (existing != null) {
            throw new BizException("ADMIN_ORDER_REVIEW_ALREADY_EXISTS", "该商品已提交评价，请勿重复提交");
        }

        String reviewId = "RV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        payload.put("reviewId", reviewId);
        payload.put("orderNo", orderNo);
        payload.put("itemId", itemId);
        payload.put("businessType", businessType);
        payload.put("reviewStatus", reviewStatus);
        payload.put("memberNo", memberNo);
        payload.put("memberName", memberName);
        payload.put("avatarUrl", firstText(text(payload.get("avatarUrl")), ""));
        payload.put("itemTitle", itemTitle);
        payload.put("rating", rating);
        payload.put("tags", tags);
        payload.put("content", content);
        payload.put("imageUrls", imageUrls);
        payload.put("anonymous", anonymous);
        payload.put("operator", operator);
        payload.put("createdAt", formatTime(now));
        payload.put("updatedAt", formatTime(now));

        int affected = orderAdminMapper.insertReview(
                reviewId,
                orderNo,
                itemId,
                businessType,
                reviewStatus,
                writeJson(payload),
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_REVIEW_CREATE_FAILED", "评价提交失败");
        }
        return toReview(resolveReview(reviewId));
    }

    public PageResult<Map<String, Object>> analyticsInsights(String keyword, String category, String status) {
        String normalizedCategory = normalizeOptional(category, Set.of("realtime", "funnel", "member"),
                "ADMIN_ANALYTICS_CATEGORY_INVALID", "分析分类不合法");
        String normalizedStatus = normalizeOptional(status, Set.of("stable", "watching", "risk"),
                "ADMIN_ANALYTICS_STATUS_INVALID", "分析状态不合法");
        AnalyticsSummaryRow summary = orderAdminMapper.analyticsSummary();
        List<Map<String, Object>> all = List.of(
                realtimeInsight(summary),
                funnelInsight(summary),
                memberInsight(summary)
        );
        String normalizedKeyword = trimToNull(keyword);
        List<Map<String, Object>> filtered = all.stream()
                .filter(item -> normalizedCategory == null || normalizedCategory.equals(item.get("category")))
                .filter(item -> normalizedStatus == null || normalizedStatus.equals(item.get("status")))
                .filter(item -> normalizedKeyword == null || contains(item.get("title"), normalizedKeyword) || contains(item.get("metricName"), normalizedKeyword))
                .toList();
        return new PageResult<>(filtered.size(), filtered);
    }

    public Map<String, Object> dashboardOverview() {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        OffsetDateTime startAt = now.toLocalDate().atStartOfDay(DEFAULT_ZONE).toOffsetDateTime();
        OffsetDateTime endExclusive = startAt.plusDays(1);
        DashboardSummaryRow summary = orderAdminMapper.dashboardSummary(startAt, endExclusive);
        LinkedHashMap<String, Object> overview = new LinkedHashMap<>();
        overview.put("updatedAt", formatTime(now));
        overview.put("metrics", dashboardMetrics(summary));
        overview.put("trafficTrend", dashboardTrafficTrend(
                now,
                orderAdminMapper.dashboardOrderTrend(startAt, endExclusive),
                orderAdminMapper.dashboardEntryTrend(startAt, endExclusive)
        ));
        overview.put("channelOrders", dashboardChannelOrders(startAt, endExclusive));
        overview.put("businessRevenue", dashboardBusinessRevenue(startAt, endExclusive));
        overview.put("attractionRanks", dashboardAttractionRanks(startAt, endExclusive));
        overview.put("moduleHealth", dashboardModuleHealth(summary));
        overview.put("todos", dashboardTodos(summary));
        return overview;
    }

    public Map<String, Object> workbench(String startAt, String endAt, String businessType, String channel) {
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedChannel = normalizeOptional(channel, CHANNELS, "ADMIN_ORDER_CHANNEL_INVALID", "订单渠道不合法");
        syncOrderRiskCandidates(normalizedBusinessType, timeWindow);
        WorkbenchSummaryRow summary = orderAdminMapper.workbenchSummary(
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                normalizedBusinessType,
                normalizedChannel
        );
        List<Map<String, Object>> todoItems = orderAdminMapper.findWorkbenchTodos(
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        normalizedBusinessType,
                        normalizedChannel,
                        50
                )
                .stream()
                .map(this::toWorkbenchTodo)
                .toList();
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("summary", toWorkbenchSummary(summary));
        view.put("todoItems", todoItems);
        view.put("timeRange", timeRangeView(timeWindow));
        return view;
    }

    public Map<String, Object> timeline(String identity) {
        OrderRow order = resolveOrder(identity);
        List<Map<String, Object>> events = new ArrayList<>();
        events.add(timelineEvent(
                "order_created_" + order.id(),
                "order",
                "订单创建",
                "success",
                order.createdAt(),
                "member",
                orderOperator(order.contactName(), order.userId()),
                order.orderNo(),
                order.payableAmountCent(),
                "订单提交"
        ));
        if (order.paidAt() != null) {
            events.add(timelineEvent(
                    "order_paid_" + order.id(),
                    "payment",
                    "支付成功",
                    "success",
                    order.paidAt(),
                    "system",
                    paymentChannelName(order.paymentChannel()),
                    order.payNo(),
                    order.payableAmountCent(),
                    "支付回调确认"
            ));
        }
        if (order.canceledAt() != null) {
            events.add(timelineEvent(
                    "order_cancelled_" + order.id(),
                    "order",
                    "订单取消",
                    "cancelled",
                    order.canceledAt(),
                    "system",
                    "订单系统",
                    order.orderNo(),
                    null,
                    firstText(order.remark(), "订单已取消或关闭")
            ));
        }
        orderAdminMapper.findOrderTimelineEvents(order.orderNo())
                .stream()
                .filter(this::includeTimelineStatusEvent)
                .map(this::toTimelineEvent)
                .forEach(events::add);
        appendPackageItemTimelineEvents(order, events);
        events.sort(Comparator.comparing(item -> String.valueOf(item.get("occurredAt")), Comparator.reverseOrder()));

        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("orderNo", order.orderNo());
        view.put("events", events);
        return view;
    }

    public Map<String, Object> addRemark(String identity, Map<String, Object> request) {
        OrderRow order = resolveOrder(identity);
        Map<String, Object> payload = new LinkedHashMap<>(mutable(request));
        String remark = requireText(payload.get("remark"), "ADMIN_ORDER_REMARK_REQUIRED", "订单备注不能为空");
        if (remark.length() > 512) {
            throw new BizException("ADMIN_ORDER_REMARK_TOO_LONG", "订单备注不能超过 512 个字符");
        }
        validateUnsupportedTags(payload.get("tags"));
        List<String> tags = stringList(payload.get("tags"));
        String visibility = firstText(normalizeOptional(text(payload.get("visibility")), REMARK_VISIBILITIES,
                "ADMIN_ORDER_REMARK_VISIBILITY_INVALID", "备注可见范围不合法"), "internal");
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = orderAdminMapper.updateOrderRemark(order.orderNo(), remark, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_NOT_FOUND", "订单不存在");
        }
        String remarkId = "ORDER_REMARK_" + now.toInstant().toEpochMilli() + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        String operator = operator(payload);
        orderAdminMapper.insertOrderRemark(remarkId, order.orderNo(), visibility, writeJson(tags), remark, operator, now);
        Map<String, Object> log = operationLog(remarkId, "添加订单备注", operator, now, remark);
        log.put("visibility", visibility);
        log.put("tags", tags);
        return log;
    }

    // 更新后台系统备注，独立写入 park_order.system_remark，避免覆盖订单原 remark。
    public Map<String, Object> updateSystemRemark(String identity, Map<String, Object> request, List<String> businessTypes) {
        OrderRow order = resolveOrder(identity, businessTypes);
        Map<String, Object> payload = new LinkedHashMap<>(mutable(request));
        String systemRemark = trimToNull(firstText(text(payload.get("systemRemark")), text(payload.get("remark"))));
        if (systemRemark != null && systemRemark.length() > 512) {
            throw new BizException("ADMIN_ORDER_SYSTEM_REMARK_TOO_LONG", "系统备注不能超过 512 个字符");
        }
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = orderAdminMapper.updateOrderSystemRemark(order.orderNo(), systemRemark, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_NOT_FOUND", "订单不存在");
        }
        String operator = operator(payload);
        String eventRemark = firstText(systemRemark, "清空系统备注");
        String remarkId = orderAuditRemarkId("ORDER_SYSTEM_REMARK", now);
        orderAdminMapper.insertOrderRemark(remarkId, order.orderNo(), "internal", writeJson(List.of()), eventRemark, operator, now);
        Map<String, Object> log = operationLog(remarkId, "更新系统备注", operator, now, eventRemark);
        log.put("systemRemark", firstText(systemRemark, ""));
        return log;
    }

    // 记录客房通知单下载或打印动作，只写时间线，不修改订单备注字段。
    public Map<String, Object> recordRoomNoticeAction(String identity, Map<String, Object> request, List<String> businessTypes) {
        OrderRow order = resolveOrder(identity, businessTypes);
        if (!"hotel".equals(order.businessType())) {
            throw new BizException("ADMIN_ORDER_ROOM_NOTICE_BUSINESS_TYPE_INVALID", "客房通知单仅支持酒店订单");
        }
        Map<String, Object> payload = new LinkedHashMap<>(mutable(request));
        String action = normalizeRoomNoticeAction(text(payload.get("action")));
        String actionName = "download".equals(action) ? "下载客房通知单" : "打印客房通知单";
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String operator = operator(payload);
        String remarkId = orderAuditRemarkId("download".equals(action) ? "ROOM_NOTICE_DOWNLOAD" : "ROOM_NOTICE_PRINT", now);
        String remark = firstText(text(payload.get("remark")), actionName + " PDF");
        orderAdminMapper.insertOrderRemark(remarkId, order.orderNo(), "internal", writeJson(List.of()), remark, operator, now);
        Map<String, Object> log = operationLog(remarkId, actionName, operator, now, remark);
        log.put("roomNoticeAction", action);
        return log;
    }

    public Map<String, Object> cancelOrder(String identity, Map<String, Object> request) {
        OrderRow order = resolveOrder(identity);
        if (!Set.of("pendingPayment", "closed", "cancelled").contains(order.frontendOrderStatus())) {
            throw new BizException("ADMIN_ORDER_CANCEL_STATUS_INVALID", "已支付或履约中的订单不能直接取消，请走售后退款流程");
        }
        if ("cancelled".equals(order.frontendOrderStatus())) {
            return toOrder(order);
        }
        Map<String, Object> payload = new LinkedHashMap<>(mutable(request));
        String reason = requireText(firstText(text(payload.get("reason")), text(payload.get("remark"))),
                "ADMIN_ORDER_CANCEL_REASON_REQUIRED", "取消原因不能为空");
        String operator = operator(payload);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        int affected = orderAdminMapper.updateOrderCancelled(
                order.orderNo(),
                List.of("PENDING_PAYMENT", "PAYING", "CLOSED", "CANCELED"),
                reason,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_CANCEL_STATUS_INVALID", "当前订单状态不允许取消");
        }
        payload.put("reason", reason);
        payload.put("releaseInventory", boolValue(payload.get("releaseInventory")));
        payload.put("remark", firstText(text(payload.get("remark")), reason));
        orderAdminMapper.insertOrderStatusEvent(
                order.orderNo(),
                "ADMIN_CANCEL",
                order.orderStatus(),
                "CANCELED",
                "operator",
                operator,
                writeJson(payload)
        );
        return order(order.orderNo());
    }

    public Map<String, Object> manualRefund(String identity, Map<String, Object> request) {
        OrderRow order = resolveOrder(identity);
        if (!"paid".equals(order.paymentStatus()) && !"refunding".equals(order.paymentStatus()) && !"refunded".equals(order.paymentStatus())) {
            throw new BizException("ADMIN_ORDER_MANUAL_REFUND_STATUS_INVALID", "未支付订单不能发起人工退款");
        }
        Map<String, Object> payload = new LinkedHashMap<>(mutable(request));
        Long requestedAmountCent = optionalNonNegativeLong(payload.get("amountCent"), "ADMIN_ORDER_AMOUNT_INVALID", "退款金额不合法");
        long amountCent = requestedAmountCent == null ? 0 : requestedAmountCent;
        if (amountCent <= 0) {
            throw new BizException("ADMIN_ORDER_AMOUNT_INVALID", "退款金额必须大于 0");
        }
        long refundableAmount = Math.max(order.payableAmountCent() - order.refundAmountCent(), 0);
        if (amountCent > refundableAmount) {
            throw new BizException("ADMIN_ORDER_AMOUNT_INVALID", "退款金额不能大于可退金额");
        }
        String reason = requireText(payload.get("reason"), "ADMIN_ORDER_REFUND_REASON_REQUIRED", "退款原因不能为空");
        String operator = operator(payload);
        List<OrderRefundItemRequest> refundItems = parseRefundItems(payload.get("refundItems"));
        List<String> lineNos = refundItems.isEmpty()
                ? List.of()
                : refundItems.stream().map(OrderRefundItemRequest::lineNo).filter(StringUtils::hasText).distinct().toList();
        // 门票退单申请走订单服务：登记售后并同步申请智游宝退票。
        if ("ticket".equalsIgnoreCase(order.businessType())) {
            ApiResponse<Map<String, Object>> response;
            try {
                response = orderClient.createRefundApplication(
                        order.orderNo(),
                        order.userId(),
                        "admin-manual-refund",
                        new OrderRefundRequest(amountCent, lineNos.isEmpty() ? null : lineNos, reason, refundItems.isEmpty() ? null : refundItems)
                );
            } catch (FeignException exception) {
                throw new BizException("ADMIN_ORDER_REFUND_APPLICATION_FAILED", orderRefundFailureMessage(exception));
            } catch (NoFallbackAvailableException exception) {
                throw new BizException(
                        "ADMIN_ORDER_REFUND_APPLICATION_FAILED",
                        orderRefundFailureMessage(unwrapFeign(exception))
                );
            }
            Map<String, Object> operation = requireOk(response, "ADMIN_ORDER_REFUND_APPLICATION_FAILED");
            String recordId = aftersaleRecordIdFromRefundApplication(operation);
            if (!StringUtils.hasText(recordId)) {
                throw new BizException("ADMIN_ORDER_REFUND_APPLICATION_FAILED", "门票退款申请未返回售后单号");
            }
            return toAftersale(resolveAftersale(recordId));
        }
        String recordId = BusinessNoGenerator.nextOrderRelatedNo("RF");
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        payload.put("recordId", recordId);
        payload.put("aftersaleNo", recordId);
        payload.put("orderNo", order.orderNo());
        payload.put("businessType", order.businessType());
        payload.put("aftersaleType", "refund");
        payload.put("aftersaleStatus", "pendingReview");
        payload.put("requestedAmount", amountCent);
        payload.put("approvedAmount", 0);
        payload.put("refundMethod", firstText(text(payload.get("refundMethod")), "manual"));
        payload.put("operator", operator);
        payload.put("createdAt", formatTime(now));
        payload.put("updatedAt", formatTime(now));
        if (!refundItems.isEmpty()) {
            payload.put("refundItems", refundItems.stream()
                    .map(item -> {
                        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
                        view.put("lineNo", item.lineNo());
                        view.put("quantity", item.quantity());
                        return view;
                    })
                    .toList());
            payload.put("requestedItems", payload.get("refundItems"));
            payload.put("lineNos", lineNos);
            payload.put("requestedQuantity", refundItems.stream()
                    .mapToInt(item -> item.quantity() == null ? 0 : item.quantity())
                    .sum());
        }
        orderAdminMapper.insertAftersale(recordId, order.orderNo(), order.businessType(), "refund", "pendingReview", writeJson(payload), operator, now);
        return toAftersale(resolveAftersale(recordId));
    }


    /** @return int[]{refundedQuantity, refundableQuantity} */
    private int[] refundQuantityCountsForLine(OrderRow order, String lineNo, int itemQuantity) {
        int safeQuantity = Math.max(itemQuantity, 0);
        String orderNo = order.orderNo();
        if (!StringUtils.hasText(orderNo) || !StringUtils.hasText(lineNo)) {
            return new int[]{0, safeQuantity};
        }
        int openCount = orderAdminMapper.countOpenFulfillmentsByLine(orderNo, lineNo);
        int refundedCount = orderAdminMapper.countRefundedFulfillmentsByLine(orderNo, lineNo);
        if (openCount + refundedCount <= 0) {
            return new int[]{0, safeQuantity};
        }
        // 票已全部退给智游宝、资金尚未退款时，人工退款仍需可选择原商品行。
        // 仅恢复资金补退数量，不改变真实退票履约；部分退票、套餐和本地快速通不适用。
        if (openCount == 0 && refundedCount > 0
                && "ticket".equalsIgnoreCase(order.businessType())
                && order.refundAmountCent() == 0
                && order.payableAmountCent() > 0
                && orderAdminMapper.isFullyReturnedZhiyoubaoOrderAwaitingMoney(orderNo)) {
            return new int[]{Math.min(safeQuantity, refundedCount), safeQuantity};
        }
        return new int[]{
                Math.min(safeQuantity, Math.max(refundedCount, 0)),
                Math.min(safeQuantity, Math.max(openCount, 0))
        };
    }

    private List<OrderRefundItemRequest> parseRefundItems(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return List.of();
        }
        List<OrderRefundItemRequest> items = new ArrayList<>();
        for (Object entry : list) {
            if (!(entry instanceof Map<?, ?> map)) {
                continue;
            }
            String lineNo = firstText(text(map.get("lineNo")), text(map.get("itemNo")));
            Long quantity = optionalNonNegativeLong(map.get("quantity"), "ADMIN_ORDER_AMOUNT_INVALID", "退款数量不合法");
            if (!StringUtils.hasText(lineNo) || quantity == null || quantity <= 0) {
                continue;
            }
            items.add(new OrderRefundItemRequest(lineNo, quantity.intValue()));
        }
        return items;
    }

    private String aftersaleRecordIdFromRefundApplication(Map<String, Object> operation) {
        if (operation == null || operation.isEmpty()) {
            return "";
        }
        Object data = operation.get("data");
        if (!(data instanceof Map<?, ?> dataMap)) {
            return firstText(text(operation.get("recordId")), text(operation.get("aftersaleNo")));
        }
        Object aftersale = dataMap.get("aftersale");
        if (aftersale instanceof Map<?, ?> aftersaleMap) {
            return firstText(
                    text(aftersaleMap.get("recordId")),
                    text(aftersaleMap.get("aftersaleNo")),
                    text(aftersaleMap.get("id"))
            );
        }
        return firstText(text(dataMap.get("recordId")), text(dataMap.get("aftersaleNo")));
    }

    public Map<String, Object> orderCoupons(String identity) {
        OrderRow order = resolveOrder(identity);
        List<Map<String, Object>> snapshots = orderAdminMapper.findOrderCouponSnapshots(order.orderNo())
                .stream()
                .map(row -> toCouponSnapshot(row, order.refundStatus()))
                .toList();
        if (snapshots.isEmpty()) {
            snapshots = selectedCouponNos(order).stream()
                    .<Map<String, Object>>map(couponNo -> {
                        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
                        view.put("couponNo", couponNo);
                        view.put("couponStatus", null);
                        view.put("couponName", couponNo);
                        return view;
                    })
                    .toList();
        }
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("orderNo", order.orderNo());
        view.put("couponSnapshots", snapshots);
        return view;
    }

    public Map<String, Object> paymentEvents(String identity) {
        OrderRow order = resolveOrder(identity);
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("orderNo", order.orderNo());
        view.put("paymentEvents", orderAdminMapper.findOrderPaymentEvents(order.orderNo()).stream().map(this::toPaymentEvent).toList());
        return view;
    }

    public Map<String, Object> updateRisk(String identity, Map<String, Object> request) {
        OrderRow order = resolveOrder(identity);
        Map<String, Object> payload = mutable(request);
        String riskLevel = normalizeOptional(text(payload.get("riskLevel")), ORDER_RISK_LEVELS,
                "ADMIN_ORDER_RISK_LEVEL_INVALID", "风险等级不合法");
        String riskStatus = normalizeOptional(text(payload.get("riskStatus")), ORDER_RISK_STATUSES,
                "ADMIN_ORDER_RISK_STATUS_INVALID", "风险状态不合法");
        List<String> riskFlags = stringList(payload.get("riskFlags"));
        String riskTitle = limitText(firstText(text(payload.get("riskTitle")), riskFlags.isEmpty() ? null : riskFlags.get(0), "人工风险关注"), 160);
        String riskReason = limitText(firstText(text(payload.get("reason")), text(payload.get("riskReason")), String.join("、", riskFlags), "人工标记风险"), 1024);
        String status = firstText(riskStatus, "pending");
        String level = firstText(riskLevel, "medium");
        String operator = operator(payload);
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String riskId = orderRiskId(order.orderNo());
        int affected = orderAdminMapper.upsertManualOrderRisk(
                riskId,
                order.orderNo(),
                order.businessType(),
                level,
                status,
                riskTitle,
                riskReason,
                memberText(order),
                riskAmountCent(order),
                order.createdAt(),
                operator,
                writeJson(manualRiskPayload(order, riskFlags, riskReason, operator)),
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_RISK_NOT_FOUND", "订单风险记录不存在");
        }
        OrderRiskRow updated = orderAdminMapper.findOrderRiskByIdentity(riskId);
        if (updated == null) {
            throw new BizException("ADMIN_ORDER_RISK_NOT_FOUND", "订单风险记录不存在");
        }
        return toOrderRisk(updated);
    }

    public Map<String, Object> updateRiskRecord(String riskId, Map<String, Object> request) {
        String identity = requireIdentity(riskId);
        Map<String, Object> payload = mutable(request);
        String status = normalizeRequired(text(payload.get("riskStatus")), ORDER_RISK_STATUSES,
                "ADMIN_ORDER_RISK_STATUS_INVALID", "风险状态不合法");
        String handleRemark = requireText(payload.get("handleRemark"),
                "ADMIN_ORDER_RISK_REMARK_REQUIRED", "风险处理说明不能为空");
        if (handleRemark.length() > 512) {
            throw new BizException("ADMIN_ORDER_RISK_REMARK_TOO_LONG", "风险处理说明不能超过 512 个字符");
        }
        OrderRiskRow row = orderAdminMapper.findOrderRiskByIdentity(identity);
        if (row == null) {
            throw new BizException("ADMIN_ORDER_RISK_NOT_FOUND", "订单风险记录不存在");
        }
        String processor = operator(payload);
        int affected = orderAdminMapper.updateOrderRisk(row.riskId(), status, processor, handleRemark, OffsetDateTime.now(DEFAULT_ZONE));
        if (affected <= 0) {
            throw new BizException("ADMIN_ORDER_RISK_NOT_FOUND", "订单风险记录不存在");
        }
        OrderRiskRow updated = orderAdminMapper.findOrderRiskByIdentity(row.riskId());
        return toOrderRisk(updated == null ? row : updated);
    }

    public PageResult<Map<String, Object>> risks(
            String keyword,
            String businessType,
            String riskLevel,
            String riskStatus,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedKeyword = trimToNull(keyword);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES,
                "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedRiskLevel = normalizeOptional(riskLevel, ORDER_RISK_LEVELS,
                "ADMIN_ORDER_RISK_LEVEL_INVALID", "风险等级不合法");
        String normalizedRiskStatus = normalizeOptional(riskStatus, ORDER_RISK_STATUSES,
                "ADMIN_ORDER_RISK_STATUS_INVALID", "风险状态不合法");
        syncOrderRiskCandidates(normalizedBusinessType, timeWindow);
        long total = orderAdminMapper.countOrderRisks(
                normalizedKeyword,
                normalizedBusinessType,
                normalizedRiskLevel,
                normalizedRiskStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<Map<String, Object>> list = orderAdminMapper.findOrderRisks(
                        normalizedKeyword,
                        normalizedBusinessType,
                        normalizedRiskLevel,
                        normalizedRiskStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toOrderRisk)
                .toList();
        return new PageResult<>(total, list);
    }

    private void syncOrderRiskCandidates(String businessType, TimeWindow timeWindow) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        // 整单已退款时，先关掉残留待审核售后，再自动完结对应风险待办
        orderAdminMapper.completeRefundedAftersaleCandidates(businessType, now);
        // 已退款/取消等闭环风险全局自动完结，避免历史“退款完成复核”继续污染异常风险统计
        orderAdminMapper.resolveCompletedOrderRiskCandidates(businessType, now);
        if (timeWindow.startAt() == null || timeWindow.endExclusive() == null) {
            return;
        }
        orderAdminMapper.upsertOrderRiskCandidates(
                businessType,
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                now
        );
    }

    public AdminReconciliationPageResult<Map<String, Object>> reconciliation(
            String keyword,
            String businessType,
            String channel,
            String paymentStatus,
            String refundStatus,
            String reconciliationStatus,
            String startAt,
            String endAt,
            String refundStartAt,
            String refundEndAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        TimeWindow refundTimeWindow = timeWindow(refundStartAt, refundEndAt);
        String normalizedBusinessType = normalizeOptional(businessType, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String normalizedChannel = normalizeOptional(channel, CHANNELS, "ADMIN_ORDER_CHANNEL_INVALID", "订单渠道不合法");
        String normalizedPaymentStatus = normalizeOptional(paymentStatus, PAYMENT_STATUSES,
                "ADMIN_ORDER_PAYMENT_STATUS_INVALID", "支付状态不合法");
        String normalizedRefundStatus = normalizeOptional(refundStatus, REFUND_STATUSES,
                "ADMIN_ORDER_REFUND_STATUS_INVALID", "退款状态不合法");
        String normalizedReconciliationStatus = normalizeOptional(reconciliationStatus, RECONCILIATION_STATUSES,
                "ADMIN_ORDER_RECONCILIATION_STATUS_INVALID", "对账状态不合法");
        String normalizedKeyword = trimToNull(keyword);
        List<OrderAdminMapper.ReconciliationRow> rows = orderAdminMapper.findReconciliationRows(
                normalizedKeyword,
                normalizedBusinessType,
                normalizedChannel,
                normalizedPaymentStatus,
                normalizedRefundStatus,
                normalizedReconciliationStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                refundTimeWindow.startAt(),
                refundTimeWindow.endExclusive(),
                window.limit(),
                window.offset()
        );
        long total;
        if (!rows.isEmpty() && rows.getFirst().totalCount() != null) {
            total = Math.max(0L, rows.getFirst().totalCount());
        } else if (window.offset() <= 0) {
            total = 0L;
        } else {
            // 翻页越界时窗口计数拿不到，回退一次 count
            total = orderAdminMapper.countReconciliationRows(
                    normalizedKeyword,
                    normalizedBusinessType,
                    normalizedChannel,
                    normalizedPaymentStatus,
                    normalizedRefundStatus,
                    normalizedReconciliationStatus,
                    timeWindow.startAt(),
                    timeWindow.endExclusive(),
                    refundTimeWindow.startAt(),
                    refundTimeWindow.endExclusive()
            );
        }
        OrderAdminMapper.ReconciliationSummaryRow summaryRow = orderAdminMapper.summarizeReconciliationRows(
                normalizedKeyword,
                normalizedBusinessType,
                normalizedChannel,
                normalizedPaymentStatus,
                normalizedRefundStatus,
                normalizedReconciliationStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive(),
                refundTimeWindow.startAt(),
                refundTimeWindow.endExclusive()
        );
        List<Map<String, Object>> list = rows.stream().map(this::toReconciliation).toList();
        return new AdminReconciliationPageResult<>(
                total,
                list,
                window.page(),
                window.page(),
                window.size(),
                toReconciliationSummary(summaryRow)
        );
    }

    private AdminReconciliationListSummary toReconciliationSummary(OrderAdminMapper.ReconciliationSummaryRow row) {
        if (row == null) {
            return new AdminReconciliationListSummary(0, 0, 0, 0, 0);
        }
        return new AdminReconciliationListSummary(
                row.paidAmountCent(),
                row.refundAmountCent(),
                row.netAmountCent(),
                row.paymentEntryCount(),
                row.refundEntryCount()
        );
    }

    public Map<String, Object> createReconciliationExport(Map<String, Object> request) {
        return createReconciliationExport(request, null);
    }

    public Map<String, Object> createReconciliationExport(Map<String, Object> request, List<String> businessTypes) {
        Map<String, Object> payload = mutable(request);
        String exportType = orderExportType(text(payload.get("exportType")));
        String exportFormat = normalizeOptional(text(payload.get("exportFormat")), Set.of("xlsx", "csv"),
                "ADMIN_ORDER_EXPORT_FORMAT_INVALID", "导出格式不合法");
        if (exportFormat == null) {
            throw new BizException("ADMIN_ORDER_EXPORT_FORMAT_REQUIRED", "导出格式不能为空");
        }
        Map<String, Object> filters = nestedMap(payload.get("filters"), "ADMIN_ORDER_EXPORT_FILTERS_REQUIRED", "导出筛选条件不能为空");
        TimeWindow timeWindow = timeWindow(
                text(filters.get("startAt")),
                text(filters.get("endAt"))
        );
        TimeWindow refundTimeWindow = timeWindow(
                text(filters.get("refundStartAt")),
                text(filters.get("refundEndAt"))
        );
        if (timeWindow.startAt() == null || timeWindow.endAt() == null) {
            throw new BizException("ADMIN_ORDER_EXPORT_TIME_RANGE_REQUIRED", "导出任务必须选择开始和结束时间");
        }
        if (!timeWindow.startAt().isBefore(timeWindow.endAt())) {
            throw new BizException("ADMIN_ORDER_EXPORT_TIME_RANGE_INVALID", "导出任务结束时间必须晚于开始时间");
        }
        if (refundTimeWindow.startAt() != null && refundTimeWindow.endAt() != null
                && !refundTimeWindow.startAt().isBefore(refundTimeWindow.endAt())) {
            throw new BizException("ADMIN_ORDER_EXPORT_REFUND_TIME_RANGE_INVALID", "导出任务退款结束时间必须晚于开始时间");
        }
        String businessType = normalizeOptional(text(filters.get("businessType")), BUSINESS_TYPES,
                "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法");
        String productType = normalizeProductType(text(filters.get("productType")));
        String channel = normalizeOptional(text(filters.get("channel")), CHANNELS,
                "ADMIN_ORDER_CHANNEL_INVALID", "订单渠道不合法");
        List<String> orderStatuses = normalizeOrderStatuses(text(filters.get("orderStatus")));
        String paymentStatus = normalizeOptional(text(filters.get("paymentStatus")), PAYMENT_STATUSES,
                "ADMIN_ORDER_PAYMENT_STATUS_INVALID", "支付状态不合法");
        String refundStatus = normalizeOptional(text(filters.get("refundStatus")), REFUND_STATUSES,
                "ADMIN_ORDER_REFUND_STATUS_INVALID", "退款状态不合法");
        String reconciliationStatus = normalizeOptional(text(filters.get("reconciliationStatus")), RECONCILIATION_STATUSES,
                "ADMIN_ORDER_RECONCILIATION_STATUS_INVALID", "对账状态不合法");
        List<String> normalizedBusinessTypes = normalizeBusinessTypes(businessTypes);
        Object columns = payload.get("columns") instanceof List<?> ? payload.get("columns") : List.of();
        String operator = operator(payload);
        long totalCount = "orders".equals(exportType)
                ? orderAdminMapper.countOrders(
                        trimToNull(text(filters.get("keyword"))),
                        businessType,
                        productType,
                        orderStatuses,
                        channel,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        normalizedBusinessTypes
                )
                : orderAdminMapper.countReconciliationRows(
                        trimToNull(text(filters.get("keyword"))),
                        businessType,
                        channel,
                        paymentStatus,
                        refundStatus,
                        reconciliationStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        refundTimeWindow.startAt(),
                        refundTimeWindow.endExclusive()
                );
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String taskId = "REC-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        String taskName = ("orders".equals(exportType) ? "订单明细导出-" : "订单对账导出-")
                + now.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        orderAdminMapper.insertReconciliationExportTask(
                taskId,
                taskName,
                exportType,
                exportFormat,
                "queued",
                totalCount,
                timeWindow.startAt(),
                timeWindow.endAt(),
                operator,
                null,
                null,
                writeJson(filters),
                writeJson(columns),
                now
        );
        exportTaskDispatcher.dispatchAfterCommit(taskId, () -> runReconciliationExportTask(
                taskId,
                taskName,
                exportType,
                exportFormat,
                filters,
                timeWindow,
                refundTimeWindow,
                businessType,
                productType,
                channel,
                orderStatuses,
                paymentStatus,
                refundStatus,
                reconciliationStatus,
                normalizedBusinessTypes,
                columns,
                operator,
                totalCount
        ));
        ReconciliationExportTaskRow row = orderAdminMapper.findReconciliationExportTaskByIdentity(taskId);
        Map<String, Object> view = toExportTask(row == null
                ? new ReconciliationExportTaskRow(taskId, taskName, exportType, exportFormat, "queued",
                totalCount, timeWindow.startAt(), timeWindow.endAt(), operator, null, null, null, null, now, null)
                : row);
        view.put("exportTaskNo", taskId);
        return view;
    }

    private void runReconciliationExportTask(
            String taskId,
            String taskName,
            String exportType,
            String exportFormat,
            Map<String, Object> filters,
            TimeWindow timeWindow,
            TimeWindow refundTimeWindow,
            String businessType,
            String productType,
            String channel,
            List<String> orderStatuses,
            String paymentStatus,
            String refundStatus,
            String reconciliationStatus,
            List<String> businessTypes,
            Object columns,
            String operator,
            long totalCount
    ) {
        try {
            orderAdminMapper.startReconciliationExportTask(taskId, operator, OffsetDateTime.now(DEFAULT_ZONE));
            List<Map<String, Object>> rows = "orders".equals(exportType)
                    ? orderAdminMapper.findOrders(
                            trimToNull(text(filters.get("keyword"))),
                            businessType,
                            productType,
                            orderStatuses,
                            channel,
                            timeWindow.startAt(),
                            timeWindow.endExclusive(),
                            MAX_EXPORT_ROWS,
                            0,
                            businessTypes
                    )
                    .stream()
                    .map(this::toOrderExport)
                    .toList()
                    : orderAdminMapper.findReconciliationRows(
                            trimToNull(text(filters.get("keyword"))),
                            businessType,
                            channel,
                            paymentStatus,
                            refundStatus,
                            reconciliationStatus,
                            timeWindow.startAt(),
                            timeWindow.endExclusive(),
                            refundTimeWindow == null ? null : refundTimeWindow.startAt(),
                            refundTimeWindow == null ? null : refundTimeWindow.endExclusive(),
                            MAX_EXPORT_ROWS,
                            0
                    )
                    .stream()
                    .map(this::toReconciliation)
                    .toList();
            StoredExport exportFile = writeExportFile(taskId, taskName, exportFormat, rows,
                    exportColumns(exportType, columns));
            OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
            orderAdminMapper.completeReconciliationExportTask(
                    taskId,
                    "finished",
                    totalCount,
                    exportFile.downloadUrl(),
                    exportFile.filePath(),
                    exportFile.fileSizeBytes(),
                    null,
                    operator,
                    now,
                    now.plusDays(7)
            );
        } catch (Throwable exception) {
            log.error("订单导出任务执行失败 taskId={} exportType={} exportFormat={}", taskId, exportType, exportFormat, exception);
            OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
            orderAdminMapper.completeReconciliationExportTask(
                    taskId,
                    "failed",
                    null,
                    null,
                    null,
                    null,
                    firstText(exception.getMessage(), exception.getClass().getSimpleName()),
                    operator,
                    now,
                    now.plusDays(1)
            );
        }
    }

    public PageResult<Map<String, Object>> reconciliationExportTasks(
            String keyword,
            String status,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedKeyword = trimToNull(keyword);
        String normalizedStatus = normalizeOptional(status, EXPORT_TASK_STATUSES,
                "ADMIN_ORDER_EXPORT_TASK_STATUS_INVALID", "导出任务状态不合法");
        long total = orderAdminMapper.countReconciliationExportTasks(
                normalizedKeyword,
                normalizedStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<Map<String, Object>> list = orderAdminMapper.findReconciliationExportTasks(
                        normalizedKeyword,
                        normalizedStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toExportTask)
                .toList();
        return new PageResult<>(total, list);
    }

    public Map<String, Object> downloadReconciliationExportTask(String taskId) {
        ReconciliationExportTaskRow row = orderAdminMapper.findReconciliationExportTaskByIdentity(requireIdentity(taskId));
        if (row == null) {
            throw new BizException("ADMIN_ORDER_EXPORT_TASK_NOT_FOUND", "导出任务不存在");
        }
        if (!StringUtils.hasText(row.downloadUrl())) {
            throw new BizException("ADMIN_ORDER_EXPORT_TASK_FILE_NOT_READY", "导出任务尚未生成下载文件，请稍后重试");
        }
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("downloadUrl", row.downloadUrl());
        view.put("fileSizeBytes", row.fileSizeBytes());
        view.put("fileSize", row.fileSizeBytes());
        return view;
    }

    public ExportFileDownload reconciliationExportTaskFile(String taskId) {
        ReconciliationExportTaskRow row = orderAdminMapper.findReconciliationExportTaskByIdentity(requireIdentity(taskId));
        if (row == null) {
            throw new BizException("ADMIN_ORDER_EXPORT_TASK_NOT_FOUND", "导出任务不存在");
        }
        if (!StringUtils.hasText(row.filePath())) {
            throw new BizException("ADMIN_ORDER_EXPORT_TASK_FILE_NOT_READY", "导出任务尚未生成下载文件，请稍后重试");
        }
        Path path = Path.of(row.filePath());
        if (!Files.isRegularFile(path)) {
            throw new BizException("ADMIN_ORDER_EXPORT_TASK_FILE_MISSING", "导出文件不存在，请重新导出");
        }
        try {
            String contentType = "xlsx".equalsIgnoreCase(row.exportFormat())
                    ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    : "text/csv;charset=UTF-8";
            return new ExportFileDownload(path.getFileName().toString(), contentType, Files.readAllBytes(path));
        } catch (IOException exception) {
            throw new BizException("ADMIN_ORDER_EXPORT_TASK_FILE_READ_FAILED", "读取导出文件失败");
        }
    }

    public PageResult<Map<String, Object>> ticketVerifications(String keyword, String status, String startAt, String endAt, int page, int size) {
        PageWindow window = pageWindow(page, size);
        TimeWindow timeWindow = timeWindow(startAt, endAt);
        String normalizedStatus = normalizeTicketVerificationStatus(status);
        long total = orderAdminMapper.countTicketVerifications(
                trimToNull(keyword),
                normalizedStatus,
                timeWindow.startAt(),
                timeWindow.endExclusive()
        );
        List<Map<String, Object>> list = orderAdminMapper.findTicketVerifications(
                        trimToNull(keyword),
                        normalizedStatus,
                        timeWindow.startAt(),
                        timeWindow.endExclusive(),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toTicketVerification)
                .toList();
        return new PageResult<>(total, list);
    }

    public PageResult<Map<String, Object>> hotelStays(
            String keyword,
            String stayStatus,
            String checkInDate,
            String checkOutDate,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedStayStatus = normalizeHotelStayStatus(stayStatus);
        String normalizedCheckInDate = normalizeDate(checkInDate, "ADMIN_ORDER_HOTEL_CHECK_IN_DATE_INVALID", "入住日期格式不合法");
        String normalizedCheckOutDate = normalizeDate(checkOutDate, "ADMIN_ORDER_HOTEL_CHECK_OUT_DATE_INVALID", "离店日期格式不合法");
        long total = orderAdminMapper.countHotelStays(
                trimToNull(keyword),
                normalizedStayStatus,
                normalizedCheckInDate,
                normalizedCheckOutDate
        );
        List<Map<String, Object>> list = orderAdminMapper.findHotelStays(
                        trimToNull(keyword),
                        normalizedStayStatus,
                        normalizedCheckInDate,
                        normalizedCheckOutDate,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toHotelStay)
                .toList();
        return new PageResult<>(total, list);
    }

    private Map<String, Object> toWorkbenchSummary(WorkbenchSummaryRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("pendingPaymentCount", row == null ? 0 : row.pendingPaymentCount());
        view.put("aftersalePendingReviewCount", row == null ? 0 : row.aftersalePendingReviewCount());
        view.put("fulfillmentPendingCount", row == null ? 0 : row.fulfillmentPendingCount());
        view.put("logisticsExceptionCount", row == null ? 0 : row.logisticsExceptionCount());
        view.put("reviewPendingCount", row == null ? 0 : row.reviewPendingCount());
        view.put("riskOrderCount", row == null ? 0 : row.riskOrderCount());
        view.put("paidAmountCent", row == null ? 0 : row.paidAmountCent());
        view.put("refundAmountCent", row == null ? 0 : row.refundAmountCent());
        return view;
    }

    private Map<String, Object> toWorkbenchTodo(WorkbenchTodoRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("todoType", row.todoType());
        view.put("priority", row.priority());
        view.put("orderNo", row.orderNo());
        view.put("bizNo", row.bizNo());
        view.put("businessType", row.businessType());
        view.put("title", normalizeWorkbenchTodoTitle(row.status(), row.title()));
        view.put("status", row.status());
        view.put("amountCent", row.amountCent());
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("routePath", row.routePath());
        view.put("statusCode", row.status());
        view.put("statusDisplay", workbenchStatusDisplay(row.todoType(), row.status()));
        AdminDisplayLabels.addDisplayFields(view, "todoType", "businessType");
        return view;
    }

    private String workbenchStatusDisplay(String todoType, String status) {
        return switch (todoType) {
            case "aftersale" -> AdminDisplayLabels.aftersaleStatus(status);
            case "fulfillment" -> AdminDisplayLabels.logisticsStatus(status);
            case "review" -> AdminDisplayLabels.reviewStatus(status);
            case "risk" -> switch (firstText(status, "")) {
                case "pendingReview" -> AdminDisplayLabels.aftersaleStatus("pendingReview");
                case "failed", "rejected" -> "退款异常";
                case "refunding", "processing" -> "退款中";
                default -> AdminDisplayLabels.riskStatus(status);
            };
            case "payment", "order" -> AdminDisplayLabels.orderStatus(status);
            default -> AdminDisplayLabels.displayForField("status", status);
        };
    }

    private String normalizeWorkbenchTodoTitle(String status, String title) {
        return title;
    }

    private Map<String, Object> toTimelineEvent(TimelineEventRow row) {
        String eventName = row.eventName();
        String eventType = firstText(row.eventType(), "");
        boolean statusEvent = StringUtils.hasText(row.eventId()) && row.eventId().startsWith("status_");
        // status 表的 FULFILLMENT 事件默认 eventName=订单状态变更，不能走履约类型翻译（会原样留下「订单状态变更」）。
        if (statusEvent || !StringUtils.hasText(eventName) || "订单状态变更".equals(eventName)) {
            eventName = AdminDisplayLabels.orderStatusEventName(eventType, eventName);
        } else if ("fulfillment".equalsIgnoreCase(eventType)) {
            eventName = AdminDisplayLabels.fulfillmentType(eventName);
        } else if ("ticketverify".equalsIgnoreCase(eventType.replace("_", ""))) {
            eventName = "票券核销";
        }
        return timelineEvent(
                row.eventId(),
                eventType,
                eventName,
                row.eventStatus(),
                row.occurredAt(),
                row.operatorType(),
                row.operatorName(),
                row.bizNo(),
                row.amountCent(),
                row.remark()
        );
    }

    /**
     * 订单主档已合成「订单创建 / 支付成功」；出票明细已由履约行展示，对应 status 事件不再重复。
     */
    private boolean includeTimelineStatusEvent(TimelineEventRow row) {
        if (row == null || !StringUtils.hasText(row.eventId()) || !row.eventId().startsWith("status_")) {
            return true;
        }
        String type = row.eventType() == null ? "" : row.eventType().trim().toLowerCase(Locale.ROOT).replace("_", "");
        return switch (type) {
            case "create", "paymentstarted", "paymentpaid", "payment", "pay", "fulfillment" -> false;
            default -> true;
        };
    }

    private Map<String, Object> timelineEvent(
            String eventId,
            String eventType,
            String eventName,
            String eventStatus,
            OffsetDateTime occurredAt,
            String operatorType,
            String operatorName,
            String bizNo,
            Long amountCent,
            String remark
    ) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("eventId", eventId);
        view.put("eventType", eventType);
        view.put("eventName", eventName);
        // 退款/售后/履约/评价分枚举；其余（含票券核销/状态事件）走操作态中文。
        String normalizedEventStatus = firstText(eventStatus, "");
        String normalizedEventType = firstText(eventType, "");
        boolean fulfillmentRow = StringUtils.hasText(eventId) && eventId.startsWith("fulfillment_");
        view.put("eventStatus", normalizedEventStatus);
        view.put("eventStatusCode", normalizedEventStatus);
        if ("refund".equalsIgnoreCase(normalizedEventType)) {
            view.put("eventStatusDisplay", AdminDisplayLabels.refundStatus(normalizedEventStatus));
        } else if ("aftersale".equalsIgnoreCase(normalizedEventType)) {
            view.put("eventStatusDisplay", AdminDisplayLabels.aftersaleStatus(normalizedEventStatus));
        } else if ("review".equalsIgnoreCase(normalizedEventType)) {
            view.put("eventStatusDisplay", AdminDisplayLabels.reviewStatus(normalizedEventStatus));
        } else if ("fulfillment".equalsIgnoreCase(normalizedEventType) && fulfillmentRow) {
            view.put("eventStatusDisplay", AdminDisplayLabels.fulfillmentStatus(normalizedEventStatus));
        } else if ("packageItem".equalsIgnoreCase(normalizedEventType)) {
            view.put("eventStatusDisplay", AdminDisplayLabels.packageItemStatus(normalizedEventStatus));
        } else {
            view.put("eventStatusDisplay", AdminDisplayLabels.operationStatus(normalizedEventStatus));
        }
        view.put("occurredAt", formatTime(occurredAt));
        view.put("operatorType", operatorType);
        view.put("operatorName", operatorName);
        view.put("bizNo", bizNo);
        view.put("amountCent", amountCent);
        String normalizedRemark = AdminDisplayLabels.operationRemark(firstText(remark, ""));
        view.put("remark", sanitizeSensitiveText(normalizedRemark));
        if ("refund".equalsIgnoreCase(firstText(eventType, ""))) {
            AdminDisplayLabels.addDisplayFields(view, "eventType", "operatorType");
        } else {
            AdminDisplayLabels.addDisplayFields(view, "eventType", "operatorType");
        }
        return view;
    }

    private Map<String, Object> toCouponSnapshot(CouponSnapshotRow row, String orderRefundStatus) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        String couponStatusCode = row.couponStatus();
        String couponStatusDisplay = AdminDisplayLabels.couponStatus(couponStatusCode);
        String refundReturnStatusCode = resolveCouponRefundReturnStatusCode(row, orderRefundStatus);
        String refundReturnStatusDisplay = AdminDisplayLabels.refundReturnStatus(refundReturnStatusCode);
        view.put("couponNo", row.couponNo());
        view.put("templateNo", row.templateNo());
        view.put("couponTemplateId", row.templateNo());
        view.put("couponName", row.couponName());
        view.put("couponStatusCode", couponStatusCode);
        view.put("couponStatus", couponStatusDisplay);
        view.put("couponStatusDisplay", couponStatusDisplay);
        view.put("sceneType", row.sceneType());
        view.put("thresholdAmountCent", row.thresholdAmountCent());
        view.put("discountAmountCent", row.discountAmountCent());
        view.put("source", row.source());
        view.put("sourceName", row.sourceName());
        view.put("refundReturnStatusCode", refundReturnStatusCode);
        view.put("refundReturnStatus", refundReturnStatusDisplay);
        view.put("refundReturnStatusDisplay", refundReturnStatusDisplay);
        view.put("issuedAt", formatTime(row.issuedAt()));
        view.put("lockedAt", formatTime(row.lockedAt()));
        view.put("usedAt", formatTime(row.usedAt()));
        view.put("expiredAt", formatTime(row.expiredAt()));
        AdminDisplayLabels.addDisplayFields(view, "sceneType", "source");
        if (StringUtils.hasText(row.sourceName())) {
            view.put("sourceDisplay", row.sourceName());
        }
        return view;
    }

    private String resolveCouponRefundReturnStatusCode(CouponSnapshotRow row, String orderRefundStatus) {
        String code = firstText(row.refundReturnStatus(), "none");
        if (isOrderRefundProcessing(orderRefundStatus)) {
            return code;
        }
        String couponStatus = firstText(row.couponStatus(), "").trim().toUpperCase(Locale.ROOT);
        if (("LOCKED".equals(couponStatus) || "USED".equals(couponStatus))
                && !"none".equalsIgnoreCase(code)) {
            return "none";
        }
        return code;
    }

    private boolean isOrderRefundProcessing(String orderRefundStatus) {
        String normalized = firstText(orderRefundStatus, "NONE").trim().toUpperCase(Locale.ROOT);
        return "REFUNDED".equals(normalized)
                || "REFUNDING".equals(normalized)
                || "PARTIAL_REFUNDED".equals(normalized)
                || "PARTIALREFUNDED".equals(normalized);
    }

    private Map<String, Object> toPaymentEvent(PaymentEventRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("eventId", row.eventId());
        view.put("eventType", row.eventType());
        view.put("eventStatus", row.eventStatus());
        view.put("bizNo", row.bizNo());
        view.put("amountCent", row.amountCent());
        view.put("channel", paymentChannelName(row.channel()));
        view.put("remark", sanitizeSensitiveText(firstText(row.remark(), "")));
        view.put("occurredAt", formatTime(row.occurredAt()));
        AdminDisplayLabels.addDisplayFields(view, "eventType", "eventStatus");
        return view;
    }

    private Map<String, Object> toOrderRisk(OrderRiskRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("riskId", row.riskId());
        view.put("orderNo", row.orderNo());
        view.put("businessType", row.businessType());
        view.put("riskLevel", row.riskLevel());
        view.put("riskStatus", row.riskStatus());
        view.put("riskTitle", row.riskTitle());
        view.put("riskReason", row.riskReason());
        view.put("memberText", row.memberText());
        view.put("amountCent", row.amountCent());
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        view.put("processor", row.processor());
        view.put("handleRemark", row.handleRemark());
        AdminDisplayLabels.addDisplayFields(view, "businessType", "riskStatus");
        return view;
    }

    private Map<String, Object> toExportTask(ReconciliationExportTaskRow row) {
        LinkedHashMap<String, Object> timeRange = new LinkedHashMap<>();
        timeRange.put("startAt", formatTime(row.timeRangeStartAt()));
        timeRange.put("endAt", formatTime(row.timeRangeEndAt()));

        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", row.taskId());
        view.put("exportTaskNo", row.taskId());
        view.put("taskName", row.taskName());
        view.put("exportType", row.exportType());
        view.put("exportFormat", row.exportFormat());
        view.put("status", row.status());
        view.put("totalCount", row.totalCount());
        int progress = exportProgress(row.status());
        view.put("progress", progress);
        view.put("progressPercent", progress);
        view.put("timeRange", timeRange);
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("finishedAt", formatTime(row.finishedAt()));
        view.put("operator", row.operator());
        view.put("downloadUrl", row.downloadUrl());
        view.put("fileSizeBytes", row.fileSizeBytes());
        view.put("fileSize", row.fileSizeBytes());
        view.put("failureReason", row.failureReason());
        view.put("statusCode", row.status());
        view.put("statusDisplay", AdminDisplayLabels.taskStatus(row.status()));
        return view;
    }

    private int exportProgress(String status) {
        return switch (firstText(status, "queued")) {
            case "finished" -> 100;
            case "processing" -> 50;
            case "failed" -> 0;
            default -> 0;
        };
    }

    private Map<String, Object> toReconciliation(ReconciliationRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("rowId", row.rowId());
        view.put("orderNo", row.orderNo());
        view.put("businessType", row.businessType());
        view.put("channel", row.channel());
        view.put("entryType", StringUtils.hasText(row.entryType()) ? row.entryType() : "payment");
        view.put("paymentTradeNo", row.paymentTradeNo());
        view.put("refundTradeNo", row.refundTradeNo());
        view.put("paidAmountCent", row.paidAmountCent());
        view.put("refundAmountCent", row.refundAmountCent());
        view.put("netAmountCent", row.netAmountCent());
        view.put("feeCent", row.feeCent());
        view.put("couponAmountCent", row.couponAmountCent());
        view.put("paymentStatus", row.paymentStatus());
        view.put("refundStatus", row.refundStatus());
        view.put("reconciliationStatus", row.reconciliationStatus());
        view.put("exceptionReason", row.exceptionReason());
        view.put("paidAt", formatTime(row.paidAt()));
        view.put("refundedAt", formatTime(row.refundedAt()));
        AdminDisplayLabels.addDisplayFields(view, "businessType", "channel", "paymentStatus", "refundStatus", "reconciliationStatus", "entryType");
        return view;
    }

    private Map<String, Object> toOrderExport(OrderRow row) {
        String productSummary = orderAdminMapper.findOrderItems(row.orderNo())
                .stream()
                .map(OrderItemRow::itemName)
                .filter(StringUtils::hasText)
                .distinct()
                .limit(5)
                .collect(java.util.stream.Collectors.joining("、"));
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("orderNo", row.orderNo());
        view.put("businessType", row.businessType());
        view.put("sceneType", row.sceneType());
        view.put("orderStatus", row.orderStatus());
        view.put("frontendOrderStatus", row.frontendOrderStatus());
        view.put("paymentStatus", row.paymentStatus());
        view.put("fulfillmentStatus", row.fulfillmentStatus());
        view.put("channel", row.frontendChannel());
        view.put("memberNo", memberDisplayNo(row));
        view.put("memberName", memberDisplayName(row));
        view.put("memberPhone", memberPhone(row));
        view.put("contactName", row.contactName());
        view.put("contactPhone", trimToNull(row.contactPhone()));
        view.put("productSummary", productSummary);
        view.put("payableAmountCent", yuanAmount(row.payableAmountCent()));
        view.put("paidAmountCent", yuanAmount(Set.of("paid", "refunding", "refunded").contains(row.paymentStatus())
                ? row.payableAmountCent()
                : 0));
        view.put("discountAmountCent", yuanAmount(row.discountAmountCent() + row.freightDiscountCent()));
        view.put("refundAmountCent", yuanAmount(row.refundAmountCent()));
        view.put("freightAmountCent", yuanAmount(row.freightAmountCent()));
        view.put("paymentTradeNo", row.payNo());
        view.put("refundTradeNo", firstText(row.payRefundNo(), row.refundNo()));
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("paidAt", formatTime(row.paidAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        view.put("remark", row.remark());
        AdminDisplayLabels.addDisplayFields(view, "businessType", "sceneType", "orderStatus", "frontendOrderStatus", "paymentStatus", "fulfillmentStatus", "channel");
        applyLegacyTicketFulfillmentDisplay(view, row);
        return view;
    }

    private Map<String, Object> toTicketVerification(TicketVerificationRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("verificationId", row.verificationId());
        view.put("orderNo", row.orderNo());
        view.put("ticketCode", row.ticketCode());
        view.put("itemName", row.itemName());
        view.put("holderNameMasked", maskName(row.holderName()));
        view.put("holderMobileMasked", maskPhone(row.holderMobile()));
        view.put("verificationStatus", row.verificationStatus());
        view.put("gateName", row.gateName());
        view.put("verifiedAt", formatTime(row.verifiedAt()));
        view.put("refundStatus", row.refundStatus());
        AdminDisplayLabels.addDisplayFields(view, "verificationStatus", "refundStatus");
        return view;
    }

    private Map<String, Object> toHotelStay(HotelStayRow row) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("stayRecordId", row.stayRecordId());
        view.put("orderNo", row.orderNo());
        view.put("hotelName", row.hotelName());
        view.put("roomName", row.roomName());
        view.put("guestNameMasked", maskName(row.guestName()));
        view.put("guestMobileMasked", maskPhone(row.guestMobile()));
        view.put("checkInDate", row.checkInDate());
        view.put("checkOutDate", row.checkOutDate());
        view.put("stayStatus", row.stayStatus());
        view.put("paidAmountCent", row.paidAmountCent());
        view.put("refundStatus", row.refundStatus());
        AdminDisplayLabels.addDisplayFields(view, "stayStatus", "refundStatus");
        return view;
    }

    private Map<String, Object> timeRangeView(TimeWindow timeWindow) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("startAt", formatTime(timeWindow.startAt()));
        view.put("endAt", timeWindow.endAt() == null ? null : formatTime(timeWindow.endAt()));
        return view;
    }

    private Map<String, Object> toOrder(OrderRow row) {
        return toOrder(row, orderAdminMapper.findActiveOrderRiskByOrderNo(row.orderNo()));
    }

    private Map<String, Object> toOrder(OrderRow row, OrderRiskRow activeRisk) {
        List<OrderItemRow> itemRows = orderAdminMapper.findOrderItems(row.orderNo());
        List<Map<String, Object>> items = itemRows
                .stream()
                .map(item -> toOrderItem(row, item))
                .toList();
        LinkedHashMap<String, Object> amount = new LinkedHashMap<>();
        amount.put("goodsAmount", row.originalAmountCent());
        amount.put("discountAmount", row.discountAmountCent() + row.freightDiscountCent());
        amount.put("couponAmount", row.discountAmountCent());
        amount.put("freightAmount", row.freightAmountCent());
        amount.put("payableAmount", row.payableAmountCent());
        amount.put("paidAmount", Set.of("paid", "refunding", "refunded").contains(row.paymentStatus()) ? row.payableAmountCent() : 0);
        amount.put("refundAmount", row.refundAmountCent());
        amount.put("pointsAmount", 0);
        amount.put("amountFields", amountFields(row));

        LinkedHashMap<String, Object> paymentSnapshot = new LinkedHashMap<>();
        paymentSnapshot.put("paymentNo", row.payNo());
        paymentSnapshot.put("transactionNo", firstText(row.channelTradeNo(), null));
        paymentSnapshot.put("paymentChannel", paymentChannelName(row.paymentChannel()));
        paymentSnapshot.put("refundNo", firstText(row.payRefundNo(), row.refundNo()));
        paymentSnapshot.put("refundChannel", row.refundAmountCent() > 0 ? paymentChannelName(row.paymentChannel()) : null);
        paymentSnapshot.put("refundStatus", refundStatus(row.refundStatus(), row.orderStatus(), row.refundAmountCent()));

        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("orderId", row.id());
        view.put("orderNo", row.orderNo());
        view.put("businessType", row.businessType());
        view.put("sceneType", row.sceneType());
        view.put("orderStatus", row.frontendOrderStatus());
        view.put("paymentStatus", row.paymentStatus());
        view.put("fulfillmentStatus", row.fulfillmentStatus());
        view.put("channel", row.frontendChannel());
        view.put("memberNo", memberDisplayNo(row));
        view.put("memberName", memberDisplayName(row));
        view.put("memberPhone", memberDisplayPhone(row));
        view.put("contactName", row.contactName());
        view.put("contactPhone", maskPhone(row.contactPhone()));
        view.put("systemRemark", firstText(row.systemRemark(), ""));
        view.put("ticketIdCardMasked", "ticket".equals(row.businessType())
                ? maskIdCard(ticketIdCard(row, itemRows))
                : "");
        view.put("amount", amount);
        view.put("paymentSnapshot", paymentSnapshot);
        view.put("items", items);
        List<PackageFulfillmentRow> packageRows = packageFulfillmentRows(row.orderNo());
        TicketFulfillmentHint ticketHint = packageRows.isEmpty()
                ? null
                : orderAdminMapper.findTicketFulfillmentHint(row.orderNo());
        TicketFulfillmentUsage ticketUsage = packageRows.isEmpty()
                ? null
                : orderAdminMapper.findTicketFulfillmentUsage(row.orderNo());
        Map<String, TicketProductView.PackageItem> catalogByItemNo = packageCatalogByItemNo(itemRows);
        List<Map<String, Object>> packageItems = packageRows.stream()
                .map(item -> toPackageItem(row, item, ticketHint, ticketUsage, catalogByItemNo.get(item.itemNo())))
                .toList();
        if (!packageItems.isEmpty()) {
            LinkedHashMap<String, Object> packageDetail = new LinkedHashMap<>();
            packageDetail.put("pseudoSubOrder", true);
            packageDetail.put("items", packageItems);
            packageDetail.put("productTitle", itemRows.isEmpty()
                    ? ""
                    : displayPackageItemName(itemRows.get(0).itemId(), itemRows.get(0).itemName()));
            view.put("packageItems", packageItems);
            view.put("packageDetail", packageDetail);
        }
        view.put("payExpireAt", row.createdAt() == null ? null : formatTime(row.createdAt().plusMinutes(30)));
        view.put("paidAt", formatTime(row.paidAt()));
        view.put("createdAt", formatTime(row.createdAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        view.put("operator", operatorByBusiness(row.businessType()));
        view.put("riskFlags", riskFlags(row, activeRisk));
        view.put("operationLogs", operationLogs(row, packageRows, ticketHint, ticketUsage));
        AdminDisplayLabels.addDisplayFields(view, "businessType", "sceneType", "orderStatus", "paymentStatus", "fulfillmentStatus", "channel");
        AdminDisplayLabels.addDisplayFields(paymentSnapshot, "refundStatus");
        applyLegacyTicketFulfillmentDisplay(view, row);
        if ("mall".equals(row.businessType())) {
            view.put("items", items.stream().map(MallRuntimeSanitizer::sanitizeObjectMap).toList());
        }
        return view;
    }

    private AdminOrderListSummary toOrderListSummary(OrderListSummaryRow row, long total) {
        if (row == null) {
            return new AdminOrderListSummary(total, 0, 0, 0, 0);
        }
        return new AdminOrderListSummary(
                row.orderCount(),
                row.paidAmountCent(),
                row.refundingCount(),
                row.riskCount(),
                row.fulfilledCount()
        );
    }

    private Map<String, Object> toOrderItem(OrderRow order, OrderItemRow row) {
        Map<String, Object> attributes = payload(row.attributes());
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("itemId", row.id());
        view.put("bizObjectId", row.itemId());
        view.put("lineNo", firstText(row.lineNo(), row.id()));
        view.put("title", sanitizeSensitiveText(displayPackageItemName(row.itemId(), row.itemName())));
        view.put("skuName", sanitizeSensitiveText(firstText(text(attributes.get("skuName")), text(attributes.get("specName")), row.itemType())));
        view.put("imageUrl", sanitizeSensitiveText(text(attributes.get("imageUrl"))));
        view.put("quantity", row.quantity());
        int[] refundCounts = refundQuantityCountsForLine(order, row.lineNo(), row.quantity());
        view.put("refundedQuantity", refundCounts[0]);
        view.put("refundableQuantity", refundCounts[1]);
        int refundableQuantity = refundCounts[1];
        view.put("unitPrice", row.unitPriceCent());
        view.put("totalAmount", row.amountCent());
        view.put("fulfillmentStatus", order.fulfillmentStatus());
        String normalizedOrderStatus = firstText(order.orderStatus(), "").replace("-", "_").toUpperCase(Locale.ROOT);
        view.put("canRefund", (Set.of("paid", "refunding").contains(firstText(order.paymentStatus(), "").toLowerCase(Locale.ROOT))
                || Set.of("PART_REFUNDED", "WAIT_USE", "PAID", "FULFILLING", "FULFILLED", "PART_USED", "USED")
                .contains(normalizedOrderStatus))
                && refundableQuantity > 0);
        view.put("canAfterSale", Boolean.TRUE.equals(view.get("canRefund")));
        view.put("giftText", sanitizeSensitiveText(text(attributes.get("giftText"))));
        view.put("couponSnapshots", List.of());
        view.put("contextFields", contextFields(row, attributes));
        AdminDisplayLabels.addDisplayFields(view, "fulfillmentStatus");
        applyLegacyTicketFulfillmentDisplay(view, order);
        return "mall".equals(order.businessType()) ? MallRuntimeSanitizer.sanitizeObjectMap(view) : view;
    }

    /**
     * 历史导入门票本地核销状态不可靠，管理端履约状态统一提示去智游宝查询。
     */
    private void applyLegacyTicketFulfillmentDisplay(Map<String, Object> view, OrderRow row) {
        if (view == null || row == null || !legacyImportedTicketOrder(row)) {
            return;
        }
        view.put("legacyImported", true);
        view.put("fulfillmentStatusDisplay", "请查询智游宝核销状态");
    }

    private boolean legacyImportedTicketOrder(OrderRow row) {
        if (row == null || !"ticket".equalsIgnoreCase(firstText(row.businessType(), ""))) {
            return false;
        }
        Map<String, Object> context = payload(row.contextPayload());
        return "true".equalsIgnoreCase(firstText(text(context.get("legacyImported")), ""));
    }

    private List<Map<String, Object>> amountFields(OrderRow row) {
        List<Map<String, Object>> fields = new ArrayList<>();
        fields.add(labelValue("商品金额", money(row.originalAmountCent())));
        if (row.discountAmountCent() > 0) {
            fields.add(labelValue("优惠金额", "-" + money(row.discountAmountCent())));
        }
        if (row.freightAmountCent() > 0) {
            fields.add(labelValue("运费", money(row.freightAmountCent())));
        }
        if (row.refundAmountCent() > 0) {
            fields.add(labelValue("退款金额", "-" + money(row.refundAmountCent())));
        }
        fields.add(labelValue("应付金额", money(row.payableAmountCent())));
        return fields;
    }

    private List<Map<String, Object>> contextFields(OrderItemRow row, Map<String, Object> attributes) {
        List<Map<String, Object>> fields = new ArrayList<>();
        fields.add(labelValue("明细类型", row.itemType()));
        if (StringUtils.hasText(row.categoryId())) {
            fields.add(labelValue("类目", row.categoryId()));
        }
        if (StringUtils.hasText(row.brandId())) {
            fields.add(labelValue("品牌", row.brandId()));
        }
        attributes.forEach((key, value) -> {
            if (value != null && !List.of("skuName", "specName", "imageUrl", "giftText").contains(key)) {
                Object sanitized = sanitizeContextValue(key, value, 0);
                String contextValue = sanitized instanceof Map<?, ?> || sanitized instanceof List<?>
                        ? writeJson(sanitized)
                        : String.valueOf(sanitized);
                String sanitizedValue = sanitizeSensitiveText(MallRuntimeSanitizer.sanitizeText(contextValue));
                if (StringUtils.hasText(sanitizedValue)) {
                    fields.add(labelValue(key, sanitizedValue));
                }
            }
        });
        return fields;
    }

    private Map<String, Object> toAftersale(AftersaleRow row) {
        Map<String, Object> view = payload(row.payload());
        view.putIfAbsent("id", row.recordId());
        view.putIfAbsent("orderId", row.orderNo());
        // 运营可见售后单号优先 RF202… 退款号；AFTERSALE_ / REFUND_ 仅作内部主键。
        String visibleAftersaleNo = resolveVisibleAftersaleNo(row, view);
        view.put("aftersaleNo", visibleAftersaleNo);
        if (StringUtils.hasText(visibleAftersaleNo) && !visibleAftersaleNo.equals(row.recordId())) {
            view.put("aftersaleRecordId", row.recordId());
        }
        if (StringUtils.hasText(row.latestRefundNo())) {
            view.putIfAbsent("refundNo", row.latestRefundNo());
        }
        view.put("orderNo", row.orderNo());
        view.put("businessType", row.businessType());
        view.put("aftersaleType", row.aftersaleType());
        view.put("aftersaleStatus", row.aftersaleStatus());
        // 小程序售后 payload 常缺会员字段，回退订单联系人，避免列表会员列空白。
        String memberName = firstText(text(view.get("memberName")), row.contactName());
        String memberPhone = firstText(text(view.get("memberPhone")), row.contactPhone());
        view.put("memberName", memberName == null ? "" : memberName);
        view.put("memberPhone", memberPhone == null ? "" : memberPhone);
        view.putIfAbsent("reason", "");
        view.putIfAbsent("requestedAmount", 0);
        view.putIfAbsent("approvedAmount", 0);
        view.putIfAbsent("evidenceCount", 0);
        view.putIfAbsent("processor", row.operator());
        String appliedAt = formatTime(row.createdAt() != null ? row.createdAt() : row.updatedAt());
        String updatedAt = formatTime(row.updatedAt());
        view.put("appliedAt", appliedAt);
        view.put("updatedAt", updatedAt);
        if (row.orderCreatedAt() != null) {
            view.put("orderCreatedAt", formatTime(row.orderCreatedAt()));
        } else {
            view.putIfAbsent("orderCreatedAt", "");
        }
        view.putIfAbsent("progress", List.of());
        enrichAftersalePackageRefundView(row, view);
        ensureAftersaleProgress(row, view);
        normalizeAftersaleOperatorDisplays(view);
        AdminDisplayLabels.addDisplayFields(view, "businessType", "aftersaleType", "aftersaleStatus");
        return "mall".equals(row.businessType()) ? MallRuntimeSanitizer.sanitizeObjectMap(view) : view;
    }

    private void enrichAftersalePackageRefundView(AftersaleRow row, Map<String, Object> view) {
        if (row == null || !StringUtils.hasText(row.orderNo())) {
            return;
        }
        List<PackageFulfillmentRow> packageRows = packageFulfillmentRows(row.orderNo());
        if (packageRows.isEmpty()) {
            return;
        }
        List<Map<String, Object>> selected = aftersaleRefundItemMaps(
                view.get("packageRefundItems"),
                view.get("refundItems"),
                view.get("requestedItems")
        );
        boolean wholeOrder = selected.isEmpty();
        Map<String, PackageFulfillmentRow> byItemNo = new LinkedHashMap<>();
        for (PackageFulfillmentRow packageRow : packageRows) {
            if (packageRow != null && StringUtils.hasText(packageRow.itemNo())) {
                byItemNo.putIfAbsent(packageRow.itemNo(), packageRow);
            }
        }
        List<Map<String, Object>> enriched = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        int requestedQuantity = 0;
        if (wholeOrder) {
            for (PackageFulfillmentRow packageRow : packageRows) {
                if (packageRow == null || !StringUtils.hasText(packageRow.itemNo())) {
                    continue;
                }
                Map<String, Object> viewItem = packageRefundViewItem(packageRow, packageRow.quantity());
                enriched.add(viewItem);
                titles.add(firstText(text(viewItem.get("itemName")), packageRow.itemNo()) + " x" + viewItem.get("quantity"));
                requestedQuantity += Math.max(packageRow.quantity(), 1);
            }
        } else {
            for (Map<String, Object> item : selected) {
                String itemNo = firstText(text(item.get("lineNo")), text(item.get("itemNo")));
                PackageFulfillmentRow packageRow = byItemNo.get(itemNo);
                if (!StringUtils.hasText(itemNo) || packageRow == null) {
                    continue;
                }
                int quantity = Math.max(packageRow.quantity(), 1);
                long requested = parseDisplayAmountCent(item.get("quantity"));
                if (requested > 0) {
                    quantity = (int) requested;
                }
                LinkedHashMap<String, Object> viewItem = new LinkedHashMap<>(item);
                viewItem.putAll(packageRefundViewItem(packageRow, quantity));
                enriched.add(viewItem);
                titles.add(firstText(text(viewItem.get("itemName")), itemNo) + " x" + quantity);
                requestedQuantity += quantity;
            }
        }
        if (enriched.isEmpty()) {
            return;
        }
        view.put("packageRefundItems", enriched);
        if (!wholeOrder && (!(view.get("refundItems") instanceof List<?> existing) || existing.isEmpty())) {
            view.put("refundItems", enriched);
        }
        view.put("refundScope", wholeOrder ? "WHOLE" : "PARTIAL");
        if (!StringUtils.hasText(text(view.get("itemTitle")))) {
            view.put("itemTitle", (wholeOrder ? "整单退：" : "") + String.join(" / ", titles));
        }
        if (parseDisplayAmountCent(view.get("requestedQuantity")) <= 0) {
            view.put("requestedQuantity", requestedQuantity);
        }
    }

    private Map<String, Object> packageRefundViewItem(PackageFulfillmentRow packageRow, int quantity) {
        LinkedHashMap<String, Object> viewItem = new LinkedHashMap<>();
        viewItem.put("lineNo", packageRow.itemNo());
        viewItem.put("itemNo", packageRow.itemNo());
        viewItem.put("quantity", Math.max(quantity, 1));
        viewItem.put("itemName", firstText(packageRow.itemName(), packageRow.itemNo()));
        viewItem.put("itemType", packageRow.itemType());
        viewItem.put("itemTypeText", packageItemTypeText(packageRow.itemType()));
        return viewItem;
    }

    private void ensureAftersaleProgress(AftersaleRow row, Map<String, Object> view) {
        Object progress = view.get("progress");
        if (progress instanceof List<?> list && !list.isEmpty()) {
            return;
        }
        LinkedHashMap<String, Object> first = new LinkedHashMap<>();
        first.put("id", "progress_apply");
        first.put("action", "提交退款申请");
        first.put("operator", firstText(text(view.get("operator")), row.operator(), "小程序"));
        first.put("operatedAt", firstText(text(view.get("appliedAt")), formatTime(row.createdAt())));
        first.put("remark", firstText(text(view.get("reason")), "用户提交退款申请"));
        view.put("progress", List.of(first));
    }

    private List<Map<String, Object>> aftersaleRefundItemMaps(Object... sources) {
        List<Map<String, Object>> items = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (sources == null) {
            return items;
        }
        for (Object source : sources) {
            if (!(source instanceof List<?> list)) {
                continue;
            }
            for (Object entry : list) {
                if (!(entry instanceof Map<?, ?> map)) {
                    continue;
                }
                String itemNo = firstText(text(map.get("lineNo")), text(map.get("itemNo")));
                if (!StringUtils.hasText(itemNo) || !seen.add(itemNo)) {
                    continue;
                }
                LinkedHashMap<String, Object> copy = new LinkedHashMap<>();
                map.forEach((key, value) -> copy.put(String.valueOf(key), value));
                items.add(copy);
            }
        }
        return items;
    }

    private String resolveVisibleAftersaleNo(AftersaleRow row, Map<String, Object> view) {
        // 待审核也可能只有 payload.aftersaleNo（历史 AFTERSALE_ 主键回填的 RF 展示号）。
        String preferred = firstPreferredVisibleRefundNo(
                row == null ? null : row.latestRefundNo(),
                text(view.get("refundNo")),
                text(view.get("aftersaleNo")),
                text(view.get("backendRefundNo"))
        );
        if (StringUtils.hasText(preferred)) {
            return preferred;
        }
        String recordId = row == null ? null : row.recordId();
        if (StringUtils.hasText(recordId) && recordId.regionMatches(true, 0, "REFUND_", 0, "REFUND_".length())) {
            String stripped = recordId.substring("REFUND_".length());
            if (isPreferredVisibleRefundNo(stripped)) {
                return stripped;
            }
        }
        if (StringUtils.hasText(recordId)
                && !recordId.regionMatches(true, 0, "AFTERSALE_", 0, "AFTERSALE_".length())) {
            return recordId;
        }
        return firstText(recordId);
    }

    private String firstPreferredVisibleRefundNo(String... candidates) {
        if (candidates == null) {
            return null;
        }
        for (String candidate : candidates) {
            if (isPreferredVisibleRefundNo(candidate)) {
                return candidate.trim();
            }
        }
        return null;
    }

    private boolean isPreferredVisibleRefundNo(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim();
        if (normalized.regionMatches(true, 0, "AFTERSALE_", 0, "AFTERSALE_".length())
                || normalized.regionMatches(true, 0, "REFUND_", 0, "REFUND_".length())) {
            return false;
        }
        // 优先业务退款号 RF202… / RFOPS…；长串 RFZ… 为智游宝内部号，不作为运营主展示。
        if (normalized.regionMatches(true, 0, "RF202", 0, 5)
                || normalized.regionMatches(true, 0, "RFOPS", 0, 5)) {
            return true;
        }
        if (normalized.regionMatches(true, 0, "RFZ", 0, 3) && normalized.length() > 20) {
            return false;
        }
        return normalized.regionMatches(true, 0, "RF", 0, 2);
    }

    private void normalizeAftersaleOperatorDisplays(Map<String, Object> view) {
        replaceAftersaleOperatorDisplay(view, "operator");
        replaceAftersaleOperatorDisplay(view, "processor");
        replaceAftersaleOperatorDisplay(view, "reviewedBy");
        Object progressValue = view.get("progress");
        if (!(progressValue instanceof List<?> progress)) {
            return;
        }
        List<Object> normalizedProgress = new ArrayList<>(progress.size());
        for (Object item : progress) {
            if (item instanceof Map<?, ?> itemMap) {
                Map<String, Object> normalizedItem = new LinkedHashMap<>();
                itemMap.forEach((key, value) -> normalizedItem.put(String.valueOf(key), value));
                replaceAftersaleOperatorDisplay(normalizedItem, "operator");
                normalizedProgress.add(normalizedItem);
            } else {
                normalizedProgress.add(item);
            }
        }
        view.put("progress", normalizedProgress);
    }

    private void replaceAftersaleOperatorDisplay(Map<String, Object> target, String field) {
        String rawOperator = text(target.get(field));
        if (!StringUtils.hasText(rawOperator)) {
            return;
        }
        String display = AFTERSALE_SYSTEM_OPERATOR_DISPLAYS.get(rawOperator.toLowerCase(Locale.ROOT));
        if (!StringUtils.hasText(display)) {
            return;
        }
        target.putIfAbsent(field + "Code", rawOperator);
        target.put(field, display);
    }

    private Map<String, Object> toLogistics(LogisticsRow row) {
        Map<String, Object> view = payload(row.payload());
        view.put("logisticsId", row.logisticsId());
        view.put("orderNo", row.orderNo());
        view.put("businessType", row.businessType());
        view.put("logisticsStatus", row.logisticsStatus());
        view.put("statusText", row.statusText());
        view.putIfAbsent("memberName", "");
        view.putIfAbsent("receiverName", "");
        view.putIfAbsent("receiverMobile", "");
        view.putIfAbsent("receiverAddress", "");
        view.putIfAbsent("companyName", "");
        view.putIfAbsent("trackingNumber", "");
        view.putIfAbsent("traces", List.of());
        view.putIfAbsent("operator", row.operator());
        view.put("updatedAt", formatTime(row.updatedAt()));
        AdminDisplayLabels.addDisplayFields(view, "businessType", "logisticsStatus");
        return "mall".equals(row.businessType()) ? MallRuntimeSanitizer.sanitizeObjectMap(view) : view;
    }

    private Map<String, Object> toReview(ReviewRow row) {
        Map<String, Object> view = payload(row.payload());
        view.put("reviewId", row.reviewId());
        view.put("orderNo", row.orderNo());
        view.put("itemId", row.itemId());
        view.put("businessType", row.businessType());
        view.put("reviewStatus", row.reviewStatus());
        view.putIfAbsent("memberName", "");
        view.putIfAbsent("tags", List.of());
        view.putIfAbsent("content", "");
        view.putIfAbsent("imageUrls", List.of());
        view.putIfAbsent("anonymous", false);
        view.putIfAbsent("createdAt", formatTime(row.updatedAt()));
        view.put("updatedAt", formatTime(row.updatedAt()));
        AdminDisplayLabels.addDisplayFields(view, "businessType", "reviewStatus");
        return "mall".equals(row.businessType()) ? MallRuntimeSanitizer.sanitizeObjectMap(view) : view;
    }

    private Map<String, Object> realtimeInsight(AnalyticsSummaryRow summary) {
        LinkedHashMap<String, Object> view = baseInsight(
                "analytics_realtime_order",
                "实时交易与履约",
                "realtime",
                "今日订单",
                summary.totalOrders(),
                summary.pendingAftersales() > 30 ? "risk" : "stable"
        );
        view.put("trend", "+" + summary.paidOrders());
        view.put("suffix", "单");
        view.put("dataSource", "park_order、admin_order_aftersale、admin_order_logistics、admin_order_review");
        view.put("metricDefinition", "统计当前订单表和管理侧订单扩展表的交易、履约、售后和评价状态。");
        view.put("metricItems", List.of(
                metric("订单总数", summary.totalOrders(), "单"),
                metric("已支付", summary.paidOrders(), "单"),
                metric("待支付", summary.pendingPaymentOrders(), "单"),
                metric("售后待审", summary.pendingAftersales(), "单"),
                metric("物流待处理", summary.pendingLogistics(), "单"),
                metric("评价待审", summary.pendingReviews(), "单")
        ));
        view.put("channelMetrics", List.of(
                channelMetric("小程序", summary.totalOrders(), summary.paidAmountCent(), payRate(summary))
        ));
        view.put("businessRevenue", List.of(
                revenue("票务", summary.ticketOrders(), summary.paidAmountCent(), summary.totalOrders()),
                revenue("商城", summary.mallOrders(), 0, summary.totalOrders()),
                revenue("餐饮", summary.diningOrders(), 0, summary.totalOrders())
        ));
        return view;
    }

    private Map<String, Object> funnelInsight(AnalyticsSummaryRow summary) {
        LinkedHashMap<String, Object> view = baseInsight(
                "analytics_order_funnel",
                "订单支付转化漏斗",
                "funnel",
                "支付转化率",
                payRate(summary),
                summary.pendingPaymentOrders() > summary.paidOrders() ? "watching" : "stable"
        );
        view.put("suffix", "%");
        view.put("funnelOrder", "ordered");
        view.put("conversionWindow", "当前订单数据全集");
        view.put("funnelSteps", List.of(
                funnelStep("创建订单", summary.totalOrders(), 100, 0),
                funnelStep("支付成功", summary.paidOrders(), payRate(summary), Math.max(0, 100 - payRate(summary))),
                funnelStep("进入履约", summary.paidOrders(), payRate(summary), 0)
        ));
        return view;
    }

    private Map<String, Object> memberInsight(AnalyticsSummaryRow summary) {
        LinkedHashMap<String, Object> view = baseInsight(
                "analytics_member_order",
                "会员订单洞察",
                "member",
                "交易会员订单",
                summary.totalOrders(),
                "stable"
        );
        view.put("suffix", "单");
        view.put("segmentName", "已下单会员");
        view.put("cohortRule", "按订单联系人和会员标识聚合，未接会员宽表前不暴露 openId");
        view.put("memberLevels", List.of(
                memberLevel("订单会员", summary.totalOrders(), 100, 0, 0)
        ));
        return view;
    }

    private List<Map<String, Object>> dashboardMetrics(DashboardSummaryRow summary) {
        return List.of(
                dashboardMetric("orders", "今日订单", summary.totalOrders(), "单", "当日创建订单"),
                dashboardMetric("tickets", "支付订单", summary.paidOrders(), "单", "当日支付订单"),
                dashboardMetric("revenue", "支付金额", summary.paidAmountCent() / 100.0, "元", "当日实收金额"),
                dashboardMetric("pendingEntry", "待入园", summary.pendingEntryCount(), "张", "今日未核销票码"),
                dashboardMetric("visitors", "今日入园", summary.enteredCount(), "人次", "今日票码核销"),
                dashboardMetric("refundPending", "售后待审", summary.pendingAftersales(), "单", "待审核售后"),
                dashboardMetric("pendingShip", "待发货", summary.pendingLogistics(), "单", "待处理物流"),
                dashboardMetric("reviews", "评价待审", summary.pendingReviews(), "条", "待审核评价"),
                dashboardMetric("members", "会员新增", summary.newMembers(), "人", "当日新增会员")
        );
    }

    private Map<String, Object> dashboardMetric(String key, String title, Number value, String suffix, String description) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("title", title);
        item.put("value", value);
        item.put("suffix", suffix);
        item.put("trend", "实时");
        item.put("trendDirection", "up");
        item.put("description", description);
        return item;
    }

    private List<Map<String, Object>> dashboardTrafficTrend(
            OffsetDateTime now,
            List<DashboardTrendRow> orderRows,
            List<DashboardTrendRow> entryRows
    ) {
        Map<Integer, Long> ordersByHour = trendByHour(orderRows);
        Map<Integer, Long> entriesByHour = trendByHour(entryRows);
        List<Map<String, Object>> points = new ArrayList<>();
        int currentHour = now.getHour();
        for (int hour = 0; hour < 24; hour++) {
            String time = String.format(Locale.ROOT, "%02d:00", hour);
            long orderValue = hour <= currentHour ? ordersByHour.getOrDefault(hour, 0L) : 0L;
            long entryValue = hour <= currentHour ? entriesByHour.getOrDefault(hour, 0L) : 0L;
            points.add(dashboardTrendPoint(time, "线上订单", orderValue));
            points.add(dashboardTrendPoint(time, "入园人次", entryValue));
        }
        return points;
    }

    private Map<Integer, Long> trendByHour(List<DashboardTrendRow> rows) {
        LinkedHashMap<Integer, Long> result = new LinkedHashMap<>();
        for (DashboardTrendRow row : rows) {
            result.put(row.hourValue(), row.value());
        }
        return result;
    }

    private Map<String, Object> dashboardTrendPoint(String time, String category, long value) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("time", time);
        item.put("category", category);
        item.put("value", value);
        return item;
    }

    private List<Map<String, Object>> dashboardChannelOrders(OffsetDateTime startAt, OffsetDateTime endExclusive) {
        Map<String, DashboardDimensionRow> rows = dimensionRows(orderAdminMapper.dashboardChannelOrders(startAt, endExclusive));
        List<Map<String, Object>> result = new ArrayList<>();
        for (String channel : List.of("ticket", "hotel", "mall", "dining", "posOffline", "adminManual")) {
            DashboardDimensionRow row = rows.get(channel);
            LinkedHashMap<String, Object> item = new LinkedHashMap<>();
            item.put("channel", channelLabel(channel));
            item.put("orders", row == null ? 0 : row.orders());
            item.put("amount", row == null ? 0 : row.amountCent());
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> dashboardBusinessRevenue(OffsetDateTime startAt, OffsetDateTime endExclusive) {
        Map<String, DashboardDimensionRow> rows = dimensionRows(orderAdminMapper.dashboardBusinessRevenue(startAt, endExclusive));
        List<Map<String, Object>> result = new ArrayList<>();
        for (String businessType : List.of("ticket", "hotel", "mall", "dining")) {
            DashboardDimensionRow row = rows.get(businessType);
            LinkedHashMap<String, Object> item = new LinkedHashMap<>();
            item.put("category", businessTypeLabel(businessType));
            item.put("value", row == null ? 0 : row.amountCent());
            result.add(item);
        }
        return result;
    }

    private Map<String, DashboardDimensionRow> dimensionRows(List<DashboardDimensionRow> rows) {
        LinkedHashMap<String, DashboardDimensionRow> result = new LinkedHashMap<>();
        for (DashboardDimensionRow row : rows) {
            result.put(row.dimension(), row);
        }
        return result;
    }

    private List<Map<String, Object>> dashboardAttractionRanks(OffsetDateTime startAt, OffsetDateTime endExclusive) {
        return orderAdminMapper.dashboardAttractionRanks(startAt, endExclusive).stream()
                .map(this::dashboardAttractionRank)
                .toList();
    }

    private Map<String, Object> dashboardAttractionRank(DashboardRankRow row) {
        long verificationCount = row.verificationCount();
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("id", row.itemId());
        item.put("name", row.itemName());
        item.put("area", "票务核销");
        item.put("verificationCount", verificationCount);
        item.put("verifiedTickets", row.verifiedTickets());
        item.put("lastVerifiedAt", formatTime(row.lastVerifiedAt()));
        item.put("accessCount", verificationCount);
        return item;
    }

    private List<Map<String, Object>> dashboardModuleHealth(DashboardSummaryRow summary) {
        return List.of(
                moduleHealth("票务中心", "票务运营", summary.pendingEntryCount()),
                moduleHealth("订单中心", "订单运营", summary.pendingPaymentOrders() + summary.riskOrders()),
                moduleHealth("在线商城", "商城运营", summary.pendingLogistics()),
                moduleHealth("售后服务", "客服运营", summary.pendingAftersales()),
                moduleHealth("会员中心", "会员运营", 0)
        );
    }

    private Map<String, Object> moduleHealth(String moduleName, String owner, long riskCount) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("moduleName", moduleName);
        item.put("percent", healthPercent(riskCount));
        item.put("owner", owner);
        item.put("riskCount", riskCount);
        return item;
    }

    private int healthPercent(long riskCount) {
        return (int) Math.max(60, Math.min(100, 100 - riskCount * 5));
    }

    private List<Map<String, Object>> dashboardTodos(DashboardSummaryRow summary) {
        List<Map<String, Object>> todos = new ArrayList<>();
        appendDashboardTodo(todos, summary.pendingPaymentOrders(), "待支付订单需要跟进", "订单中心", "中");
        appendDashboardTodo(todos, summary.pendingEntryCount(), "今日未核销票码待入园", "票务中心", "中");
        appendDashboardTodo(todos, summary.pendingAftersales(), "售后申请待审核", "售后服务", "高");
        appendDashboardTodo(todos, summary.pendingLogistics(), "商城物流待处理", "在线商城", "中");
        appendDashboardTodo(todos, summary.pendingReviews(), "用户评价待审核", "评价审核", "低");
        appendDashboardTodo(todos, summary.riskOrders(), "风险订单待处理", "财务风控", "高");
        return todos;
    }

    private void appendDashboardTodo(List<Map<String, Object>> todos, long count, String title, String moduleName, String priority) {
        if (count <= 0) {
            return;
        }
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("id", "dashboard_todo_" + todos.size());
        item.put("title", title + "：" + count);
        item.put("moduleName", moduleName);
        item.put("priority", priority);
        item.put("dueTime", "今日处理");
        todos.add(item);
    }

    private String channelLabel(String channel) {
        return switch (channel) {
            case "hotel" -> "酒店";
            case "mall" -> "商城";
            case "dining" -> "餐饮";
            case "posOffline" -> "POS线下";
            case "adminManual" -> "后台录入";
            default -> "门票";
        };
    }

    private String businessTypeLabel(String businessType) {
        return switch (businessType) {
            case "hotel" -> "酒店";
            case "mall" -> "商城";
            case "dining" -> "餐饮";
            default -> "票务";
        };
    }

    private LinkedHashMap<String, Object> baseInsight(String id, String title, String category, String metricName, Number value, String status) {
        LinkedHashMap<String, Object> view = new LinkedHashMap<>();
        view.put("id", id);
        view.put("title", title);
        view.put("category", category);
        view.put("metricName", metricName);
        view.put("currentValue", value);
        view.put("compareValue", null);
        view.put("trend", "0%");
        view.put("trendDirection", "up");
        view.put("owner", "数据运营");
        view.put("status", status);
        view.put("timeRange", "当前 UAT 数据");
        view.put("granularity", "realtime");
        view.put("refreshFrequency", "实时查询");
        view.put("alertLevel", "risk".equals(status) ? "warning" : "normal");
        view.put("exportStatus", "notRequested");
        view.put("updatedAt", formatTime(OffsetDateTime.now(DEFAULT_ZONE)));
        view.put("remark", "后台真实接口聚合返回，未写入 mock 样例数据。");
        return view;
    }

    private OrderRow resolveOrder(String identity) {
        String value = requireIdentity(identity);
        OrderRow row = orderAdminMapper.findOrderByIdentity(value);
        if (row == null) {
            throw new BizException("ADMIN_ORDER_NOT_FOUND", "订单不存在");
        }
        return row;
    }

    private OrderRow resolveOrder(String identity, List<String> businessTypes) {
        OrderRow order = resolveOrder(identity);
        List<String> normalizedBusinessTypes = normalizeBusinessTypes(businessTypes);
        if (normalizedBusinessTypes != null && !normalizedBusinessTypes.contains(order.businessType())) {
            throw new BizException("ADMIN_AUTH_ACCESS_DENIED", "当前账号无权查看该业态订单");
        }
        return order;
    }

    private AftersaleRow resolveAftersale(String identity) {
        String value = requireIdentity(identity);
        AftersaleRow row = orderAdminMapper.findAftersaleByIdentity(value);
        if (row == null) {
            throw new BizException("ADMIN_ORDER_AFTERSALE_NOT_FOUND", "售后记录不存在");
        }
        return row;
    }

    private LogisticsRow resolveLogistics(String identity) {
        String value = requireIdentity(identity);
        LogisticsRow row = orderAdminMapper.findLogisticsByIdentity(value);
        if (row == null) {
            throw new BizException("ADMIN_ORDER_LOGISTICS_NOT_FOUND", "物流记录不存在");
        }
        return row;
    }

    private ReviewRow resolveReview(String identity) {
        String value = requireIdentity(identity);
        ReviewRow row = orderAdminMapper.findReviewByIdentity(value);
        if (row == null) {
            throw new BizException("ADMIN_ORDER_REVIEW_NOT_FOUND", "评价记录不存在");
        }
        return row;
    }

    private void appendLog(Map<String, Object> payload, String key, String action, String operator, String remark, OffsetDateTime now) {
        List<Object> logs = new ArrayList<>();
        Object existing = payload.get(key);
        if (existing instanceof List<?> list) {
            logs.addAll(list);
        }
        LinkedHashMap<String, Object> logItem = new LinkedHashMap<>();
        logItem.put("id", key + "_" + now.toInstant().toEpochMilli());
        logItem.put("action", action);
        logItem.put("operator", operator);
        logItem.put("operatedAt", formatTime(now));
        logItem.put("remark", firstText(remark, action));
        logs.add(logItem);
        payload.put(key, logs);
    }

    private Map<String, Object> payload(String value) {
        if (!StringUtils.hasText(value)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(value, MAP_TYPE);
            return parsed == null ? new LinkedHashMap<>() : new LinkedHashMap<>(parsed);
        } catch (Exception exception) {
            log.warn("解析订单中心 JSON 失败 message={}", exception.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private List<String> selectedCouponNos(OrderRow order) {
        if (order == null || !StringUtils.hasText(order.selectedCouponNos())) {
            return List.of();
        }
        try {
            List<String> values = objectMapper.readValue(order.selectedCouponNos(), STRING_LIST_TYPE);
            return values == null ? List.of() : values.stream().filter(StringUtils::hasText).toList();
        } catch (Exception exception) {
            log.warn("解析订单优惠券编号失败 orderNo={} message={}", order.orderNo(), exception.getMessage());
            return List.of();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_ORDER_JSON_INVALID", "订单中心 JSON 字段不合法");
        }
    }

    private StoredExport writeExportFile(
            String taskId,
            String taskName,
            String exportFormat,
            List<Map<String, Object>> rows,
            List<ExportColumn> columns
    ) {
        try {
            byte[] content = "xlsx".equals(exportFormat) ? xlsxBytes(taskName, columns, rows) : csvBytes(columns, rows);
            return exportFileStorage.write("order-exports", exportFilePrefix(taskName, taskId), exportFormat, content);
        } catch (IOException exception) {
            throw new BizException("ADMIN_ORDER_EXPORT_TASK_FILE_WRITE_FAILED", "生成订单导出文件失败");
        }
    }

    private String exportFilePrefix(String taskName, String taskId) {
        return firstText(taskName, "订单导出") + "-" + taskId;
    }

    private byte[] csvBytes(List<ExportColumn> columns, List<Map<String, Object>> rows) {
        StringBuilder builder = new StringBuilder();
        builder.append('\uFEFF');
        builder.append(String.join(",", columns.stream().map(column -> escapeCsv(column.label())).toList())).append('\n');
        for (Map<String, Object> row : rows) {
            builder.append(String.join(",", columns.stream()
                    .map(column -> escapeCsv(exportValue(row, column)))
                    .toList())).append('\n');
        }
        return builder.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] xlsxBytes(String taskName, List<ExportColumn> columns, List<Map<String, Object>> rows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(safeSheetName(taskName));
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < columns.size(); i++) {
                headerRow.createCell(i).setCellValue(columns.get(i).label());
            }
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Row sheetRow = sheet.createRow(rowIndex + 1);
                Map<String, Object> row = rows.get(rowIndex);
                for (int columnIndex = 0; columnIndex < columns.size(); columnIndex++) {
                    var cell = sheetRow.createCell(columnIndex);
                    Object value = exportCellValue(row, columns.get(columnIndex));
                    if (value instanceof Number number) {
                        cell.setCellValue(number.doubleValue());
                    } else {
                        cell.setCellValue(exportValue(value));
                    }
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private List<ExportColumn> exportColumns(String exportType, Object columns) {
        List<String> selected = columnKeys(columns);
        if (!selected.isEmpty()) {
            return selected.stream().map(key -> exportColumn(exportType, key)).toList();
        }
        if ("orders".equals(exportType)) {
            return List.of(
                    "orderNo",
                    "businessType",
                    "sceneType",
                    "frontendOrderStatus",
                    "paymentStatus",
                    "fulfillmentStatus",
                    "channel",
                    "memberNo",
                    "memberName",
                    "memberPhone",
                    "contactName",
                    "contactPhone",
                    "productSummary",
                    "payableAmountCent",
                    "paidAmountCent",
                    "discountAmountCent",
                    "refundAmountCent",
                    "freightAmountCent",
                    "paymentTradeNo",
                    "refundTradeNo",
                    "createdAt",
                    "paidAt",
                    "updatedAt",
                    "remark"
            ).stream().map(key -> exportColumn(exportType, key)).toList();
        }
        return List.of(
                "orderNo",
                "entryType",
                "businessType",
                "channel",
                "paymentTradeNo",
                "refundTradeNo",
                "paidAmountCent",
                "refundAmountCent",
                "netAmountCent",
                "feeCent",
                "couponAmountCent",
                "paymentStatus",
                "refundStatus",
                "reconciliationStatus",
                "exceptionReason",
                "paidAt",
                "refundedAt"
        ).stream().map(key -> exportColumn(exportType, key)).toList();
    }

    private ExportColumn exportColumn(String exportType, String key) {
        return new ExportColumn(key, exportColumnLabel(exportType, key));
    }

    private String exportColumnLabel(String exportType, String key) {
        boolean orderAmountInYuan = "orders".equals(exportType);
        return switch (key) {
            case "orderNo" -> "订单号";
            case "entryType" -> "收支类型";
            case "businessType" -> "业态";
            case "sceneType" -> "场景类型";
            case "frontendOrderStatus" -> "订单状态";
            case "paymentStatus" -> "支付状态";
            case "fulfillmentStatus" -> "履约状态";
            case "channel" -> "下单渠道";
            case "memberNo" -> "会员编号";
            case "memberName" -> "会员姓名";
            case "memberPhone" -> "会员手机号";
            case "contactName" -> "联系人";
            case "contactPhone" -> "联系电话";
            case "productSummary" -> "商品明细";
            case "payableAmountCent" -> orderAmountInYuan ? "应付金额(元)" : "应付金额(分)";
            case "paidAmountCent" -> orderAmountInYuan ? "实付金额(元)" : "实收金额(分)";
            case "discountAmountCent" -> orderAmountInYuan ? "优惠金额(元)" : "优惠金额(分)";
            case "refundAmountCent" -> orderAmountInYuan ? "退款金额(元)" : "退款金额(分)";
            case "freightAmountCent" -> orderAmountInYuan ? "运费金额(元)" : "运费金额(分)";
            case "paymentTradeNo" -> "支付流水号";
            case "refundTradeNo" -> "退款流水号";
            case "createdAt" -> "创建时间";
            case "paidAt" -> "支付时间";
            case "updatedAt" -> "更新时间";
            case "remark" -> "备注";
            case "netAmountCent" -> "净收金额(分)";
            case "feeCent" -> "手续费(分)";
            case "couponAmountCent" -> "优惠券金额(分)";
            case "refundStatus" -> "退款状态";
            case "reconciliationStatus" -> "对账状态";
            case "exceptionReason" -> "异常原因";
            case "refundedAt" -> "退款时间";
            default -> key;
        };
    }

    private List<String> columnKeys(Object columns) {
        if (!(columns instanceof List<?> values)) {
            return List.of();
        }
        List<String> keys = new ArrayList<>();
        for (Object value : values) {
            if (value instanceof Map<?, ?> map) {
                String key = firstText(text(map.get("key")), text(map.get("dataIndex")), text(map.get("value")));
                if (StringUtils.hasText(key)) {
                    keys.add(key.trim());
                }
                continue;
            }
            if (value != null && StringUtils.hasText(String.valueOf(value))) {
                keys.add(String.valueOf(value).trim());
            }
        }
        return keys;
    }

    private String orderExportType(String value) {
        if (!StringUtils.hasText(value)) {
            return "reconciliation";
        }
        String normalized = value.trim();
        if ("orderDetail".equals(normalized)) {
            return "orders";
        }
        if ("orderFinance".equals(normalized)) {
            return "reconciliation";
        }
        return normalizeRequired(normalized, Set.of("orders", "reconciliation"),
                "ADMIN_ORDER_EXPORT_TYPE_INVALID", "导出类型不合法");
    }

    private String exportValue(Map<String, Object> row, ExportColumn column) {
        return exportValue(exportCellValue(row, column));
    }

    private Object exportCellValue(Map<String, Object> row, ExportColumn column) {
        Object displayValue = row.get(column.key() + "Display");
        return displayValue != null ? displayValue : row.get(column.key());
    }

    private String exportValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Boolean bool) {
            return bool ? "是" : "否";
        }
        if (value instanceof List<?> || value instanceof Map<?, ?>) {
            return writeJson(value);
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

    private String safeSheetName(String value) {
        String normalized = firstText(value, "order-export").replaceAll("[\\\\/?*\\[\\]:]", "-");
        if (normalized.length() > 31) {
            return normalized.substring(0, 31);
        }
        return normalized;
    }

    private Map<String, Object> mutable(Map<String, Object> request) {
        return request == null ? Map.of() : request;
    }

    private <T> T requireOk(ApiResponse<T> response, String code) {
        if (response == null || !response.success()) {
            throw new BizException(code, response == null ? "内部服务调用失败" : response.message());
        }
        return response.data();
    }

    private String orderRefundFailureMessage(FeignException exception) {
        if (exception == null) {
            return "订单服务退款失败";
        }
        String body = exception.contentUTF8();
        if (StringUtils.hasText(body)) {
            try {
                Map<String, Object> response = objectMapper.readValue(body, MAP_TYPE);
                String message = firstText(text(response.get("message")), text(response.get("code")));
                if (StringUtils.hasText(message)) {
                    return message;
                }
            } catch (Exception ignored) {
                // Fall back to Feign's message below when the downstream body is not an ApiResponse JSON.
            }
        }
        return firstText(exception.getMessage(), "订单服务退款失败");
    }

    private FeignException unwrapFeign(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof FeignException feign) {
                return feign;
            }
            current = current.getCause();
        }
        return null;
    }

    private Optional<String> textOptional(Map<?, ?> data, String key) {
        Object value = data == null ? null : data.get(key);
        String text = value == null ? null : String.valueOf(value).trim();
        return StringUtils.hasText(text) ? Optional.of(text) : Optional.empty();
    }

    private Map<String, Object> nestedMap(Object value, String code, String message) {
        if (!(value instanceof Map<?, ?> raw)) {
            throw new BizException(code, message);
        }
        LinkedHashMap<String, Object> normalized = new LinkedHashMap<>();
        raw.forEach((key, item) -> {
            if (key != null) {
                normalized.put(String.valueOf(key), item);
            }
        });
        return normalized;
    }

    private Map<String, Object> labelValue(String label, String value) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("value", value);
        return item;
    }

    private Map<String, Object> metric(String label, Number value, String suffix) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("value", value);
        item.put("suffix", suffix);
        item.put("trend", "0%");
        item.put("trendDirection", "up");
        return item;
    }

    private Map<String, Object> channelMetric(String channel, long orders, long amount, long payRate) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("channel", channel);
        item.put("orders", orders);
        item.put("amount", amount);
        item.put("payRate", payRate);
        return item;
    }

    private Map<String, Object> revenue(String businessType, long orderCount, long revenue, long totalOrders) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("businessType", businessType);
        item.put("revenue", revenue);
        item.put("orderCount", orderCount);
        item.put("percent", totalOrders <= 0 ? 0 : orderCount * 100 / totalOrders);
        return item;
    }

    private Map<String, Object> funnelStep(String stepName, long visitCount, long conversionRate, long dropOffRate) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("stepName", stepName);
        item.put("visitCount", visitCount);
        item.put("conversionRate", conversionRate);
        item.put("dropOffRate", dropOffRate);
        return item;
    }

    private Map<String, Object> memberLevel(String levelName, long memberCount, long proportion, long couponReceived, long couponUsed) {
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("levelName", levelName);
        item.put("memberCount", memberCount);
        item.put("proportion", proportion);
        item.put("couponReceived", couponReceived);
        item.put("couponUsed", couponUsed);
        return item;
    }

    private List<Map<String, Object>> operationLogs(
            OrderRow row,
            List<PackageFulfillmentRow> packageRows,
            TicketFulfillmentHint ticketHint,
            TicketFulfillmentUsage ticketUsage
    ) {
        List<Map<String, Object>> logs = new ArrayList<>();
        logs.add(operationLog("order_created_" + row.id(), "订单创建", orderOperator(row.contactName(), row.userId()), row.createdAt(), "小程序提交订单"));
        if (row.paidAt() != null) {
            logs.add(operationLog("order_paid_" + row.id(), "支付成功", "支付系统", row.paidAt(), paymentChannelName(row.paymentChannel()) + "回调确认"));
        }
        for (PackageFulfillmentRow packageRow : packageRows) {
            String status = resolvePackageItemStatus(row, packageRow, ticketHint, ticketUsage);
            logs.add(operationLog(
                    "package_item_" + firstText(packageRow.itemNo(), packageRow.childOrderNo()) + "_" + row.id(),
                    packageItemAction(status, packageRow.fulfillmentType()),
                    "订单系统",
                    firstNonNullTime(packageRow.updatedAt(), packageRow.createdAt(), row.paidAt(), row.updatedAt()),
                    packageItemRemark(packageRow, status, ticketHint)
            ));
        }
        if (row.canceledAt() != null) {
            logs.add(operationLog("order_cancel_" + row.id(), "订单取消", "系统", row.canceledAt(), "订单已取消或关闭"));
        }
        if (row.updatedAt() != null) {
            logs.add(operationLog("order_update_" + row.id(), "订单更新", operatorByBusiness(row.businessType()), row.updatedAt(), firstText(row.remark(), "订单状态同步")));
        }
        return logs;
    }

    private List<PackageFulfillmentRow> packageFulfillmentRows(String orderNo) {
        List<PackageFulfillmentRow> rows = orderAdminMapper.findPackageFulfillments(orderNo);
        return rows == null ? List.of() : rows;
    }

    private void appendPackageItemTimelineEvents(OrderRow order, List<Map<String, Object>> events) {
        List<PackageFulfillmentRow> packageRows = packageFulfillmentRows(order.orderNo());
        if (packageRows.isEmpty()) {
            return;
        }
        TicketFulfillmentHint ticketHint = orderAdminMapper.findTicketFulfillmentHint(order.orderNo());
        TicketFulfillmentUsage ticketUsage = orderAdminMapper.findTicketFulfillmentUsage(order.orderNo());
        for (PackageFulfillmentRow packageRow : packageRows) {
            String status = resolvePackageItemStatus(order, packageRow, ticketHint, ticketUsage);
            events.add(timelineEvent(
                    "package_item_" + firstText(packageRow.itemNo(), packageRow.childOrderNo()) + "_" + order.id(),
                    "packageItem",
                    packageItemAction(status, packageRow.fulfillmentType()),
                    status,
                    firstNonNullTime(packageRow.updatedAt(), packageRow.createdAt(), order.paidAt(), order.updatedAt()),
                    "system",
                    "订单系统",
                    firstText(packageRow.childOrderNo(), order.orderNo() + "#" + packageRow.itemNo()),
                    null,
                    packageItemRemark(packageRow, status, ticketHint)
            ));
        }
    }

    private Map<String, TicketProductView.PackageItem> packageCatalogByItemNo(List<OrderItemRow> itemRows) {
        if (itemRows == null || itemRows.isEmpty() || ticketAdminRepository == null) {
            return Map.of();
        }
        for (OrderItemRow itemRow : itemRows) {
            if (itemRow == null || !StringUtils.hasText(itemRow.itemId())) {
                continue;
            }
            List<TicketProductView.PackageItem> catalogItems = ticketAdminRepository.findPackageItems(itemRow.itemId());
            if (catalogItems == null || catalogItems.isEmpty()) {
                continue;
            }
            Map<String, TicketProductView.PackageItem> catalog = new LinkedHashMap<>();
            for (TicketProductView.PackageItem catalogItem : catalogItems) {
                if (catalogItem != null && StringUtils.hasText(catalogItem.itemNo())) {
                    catalog.put(catalogItem.itemNo(), catalogItem);
                }
            }
            if (!catalog.isEmpty()) {
                return catalog;
            }
        }
        return Map.of();
    }

    private Map<String, Object> toPackageItem(
            OrderRow order,
            PackageFulfillmentRow row,
            TicketFulfillmentHint ticketHint,
            TicketFulfillmentUsage ticketUsage,
            TicketProductView.PackageItem catalog
    ) {
        Map<String, Object> stored = payload(row.payload());
        String itemType = firstText(row.itemType(), "");
        String fulfillmentType = firstText(row.fulfillmentType(), "MEMBER_COUPON");
        String couponNo = firstText(row.couponNo(), text(stored.get("couponNo")));
        String status = resolvePackageItemStatus(order, row, ticketHint, ticketUsage);
        String subOrderNo = firstText(row.childOrderNo(), order.orderNo() + "#" + firstText(row.itemNo(), "ITEM"));
        LinkedHashMap<String, Object> item = new LinkedHashMap<>();
        item.put("subOrderNo", subOrderNo);
        item.put("pseudoSubOrder", true);
        item.put("itemNo", row.itemNo());
        item.put("itemType", itemType);
        item.put("itemTypeText", packageItemTypeText(itemType));
        item.put("itemName", catalog != null && StringUtils.hasText(catalog.itemName())
                ? catalog.itemName()
                : firstText(row.itemName(), row.itemNo()));
        item.put("quantity", row.quantity());
        item.put("usedQuantity", row.usedQuantity());
        long unitOriginalPriceCent = catalog != null && catalog.unitOriginalPriceCent() != null
                ? catalog.unitOriginalPriceCent()
                : parseDisplayAmountCent(stored.get("unitOriginalPriceCent"));
        boolean gift = (catalog != null && Boolean.TRUE.equals(catalog.gift())) || boolValue(stored.get("gift"));
        long unitSettlePriceCent = gift
                ? 0L
                : (catalog != null && catalog.unitSettlePriceCent() != null
                ? Math.max(catalog.unitSettlePriceCent(), 0L)
                : parseDisplayAmountCent(stored.get("unitSettlePriceCent")));
        long quantity = Math.max(row.quantity(), 0);
        long amountCent = unitSettlePriceCent * quantity;
        // 管理端商品表金额列：优先套餐目录结算价，旧履约单也能跟目录一起改价。
        item.put("unitOriginalPriceCent", unitOriginalPriceCent);
        item.put("unitSettlePriceCent", unitSettlePriceCent);
        item.put("unitPrice", unitSettlePriceCent);
        item.put("totalAmount", amountCent);
        item.put("amountCent", amountCent);
        item.put("gift", gift);
        item.put("includes", catalog != null && catalog.includes() != null && !catalog.includes().isEmpty()
                ? catalog.includes()
                : stored.get("includes"));
        item.put("itemDetails", catalog != null && catalog.itemDetails() != null && !catalog.itemDetails().isEmpty()
                ? catalog.itemDetails()
                : stored.get("itemDetails"));
        item.put("description", catalog != null && StringUtils.hasText(catalog.description())
                ? catalog.description()
                : stored.get("description"));
        item.put("fulfillmentType", fulfillmentType);
        item.put("fulfillmentTypeText", packageFulfillmentTypeText(fulfillmentType));
        item.put("verifySource", row.verifySource());
        item.put("status", status);
        item.put("statusText", packageItemStatusText(status, itemType, row.usedQuantity(), row.quantity(), ticketHint, ticketUsage));
        boolean canRefund = "UNUSED".equalsIgnoreCase(status)
                && !"REFUNDED".equalsIgnoreCase(firstText(order.orderStatus(), ""))
                && !gift;
        item.put("lineNo", row.itemNo());
        item.put("canRefund", canRefund);
        item.put("canAfterSale", canRefund);
        item.put("canRefundText", packageItemRefundText(status, canRefund, gift));
        item.put("canAfterSaleText", packageItemRefundText(status, canRefund, gift));
        item.put("refundableQuantity", canRefund ? 1 : 0);
        item.put("refundAmountCent", amountCent);
        item.put("couponNo", couponNo);
        item.put("productCode", firstText(text(stored.get("productCode")), text(stored.get("refProductCode"))));
        Map<String, Object> qr = packageItemQr(stored, couponNo, fulfillmentType, ticketHint);
        item.put("qr", qr);
        item.put("qrCodePayload", qr.get("qrCodePayload"));
        item.put("codeImage", qr.get("codeImage"));
        item.put("qrImage", qr.get("qrImage"));
        item.put("qrDisplayStatus", Set.of("USED", "FAILED", "REFUNDED", "REFUNDING").contains(firstText(status, "").toUpperCase(Locale.ROOT))
                ? "GRAY"
                : "ACTIVE");
        item.put("trackText", packageItemRemark(row, status, ticketHint));
        return item;
    }

    private Map<String, Object> packageItemQr(
            Map<String, Object> stored,
            String couponNo,
            String fulfillmentType,
            TicketFulfillmentHint ticketHint
    ) {
        LinkedHashMap<String, Object> qr = new LinkedHashMap<>();
        boolean usesParentTicket = "ZHIYOUBAO".equalsIgnoreCase(fulfillmentType);
        if (usesParentTicket && ticketHint != null) {
            Map<String, Object> fields = payload(ticketHint.voucherPayload());
            String codeImage = firstText(text(fields.get("codeImage")), text(fields.get("qrImage")), text(fields.get("img")));
            String payload = firstText(text(fields.get("qrCodePayload")), text(stored.get("qrCodePayload")));
            qr.put("source", "PARENT_TICKET");
            qr.put("qrCodePayload", payload);
            qr.put("codeImage", codeImage);
            qr.put("qrImage", firstText(text(fields.get("qrImage")), codeImage));
            qr.put("ticketStatus", ticketHint.fulfillmentStatus());
            return qr;
        }
        qr.put("source", firstText(text(stored.get("qrSource")), StringUtils.hasText(couponNo) ? "COUPON" : null));
        qr.put("qrCodePayload", firstText(text(stored.get("qrCodePayload")), couponNo));
        qr.put("codeImage", stored.get("codeImage"));
        qr.put("qrImage", stored.get("qrImage"));
        return qr;
    }

    private String resolvePackageItemStatus(PackageFulfillmentRow row, TicketFulfillmentHint ticketHint) {
        return resolvePackageItemStatus(null, row, ticketHint, null);
    }

    private String resolvePackageItemStatus(OrderRow order, PackageFulfillmentRow row, TicketFulfillmentHint ticketHint) {
        return resolvePackageItemStatus(order, row, ticketHint, null);
    }

    private String resolvePackageItemStatus(
            OrderRow order,
            PackageFulfillmentRow row,
            TicketFulfillmentHint ticketHint,
            TicketFulfillmentUsage ticketUsage
    ) {
        if (row.usedQuantity() >= row.quantity() && row.quantity() > 0) {
            return "USED";
        }
        if (row.usedQuantity() > 0) {
            return "PARTIAL";
        }
        String stored = firstText(row.status(), "UNUSED").toUpperCase(Locale.ROOT);
        if (usesParentTicket(row) && ticketFailed(ticketHint)) {
            return "FAILED";
        }
        if ("REFUNDED".equals(stored) || "REFUNDING".equals(stored)) {
            return stored;
        }
        if (order != null && "REFUNDED".equalsIgnoreCase(firstText(order.orderStatus(), ""))) {
            return "REFUNDED";
        }
        if (usesParentTicket(row) && ticketUsage != null && ticketUsage.totalCount() > 0) {
            if (ticketUsage.usedCount() >= ticketUsage.totalCount()) {
                return "USED";
            }
            if (ticketUsage.usedCount() > 0) {
                return "PARTIAL";
            }
        }
        return stored;
    }

    private boolean usesParentTicket(PackageFulfillmentRow row) {
        return "ZHIYOUBAO".equalsIgnoreCase(firstText(row.fulfillmentType(), ""))
                || "APK".equalsIgnoreCase(firstText(row.fulfillmentType(), ""))
                || "TICKET".equalsIgnoreCase(firstText(row.itemType(), ""));
    }

    private boolean ticketFailed(TicketFulfillmentHint ticketHint) {
        if (ticketHint == null || !StringUtils.hasText(ticketHint.fulfillmentStatus())) {
            return false;
        }
        String status = ticketHint.fulfillmentStatus().trim().toUpperCase(Locale.ROOT).replace("-", "_");
        return status.contains("FAIL") || "EXCEPTION".equals(status);
    }

    private String packageItemAction(String status, String fulfillmentType) {
        if ("FAILED".equalsIgnoreCase(status)) {
            return "套餐出票失败";
        }
        if ("USED".equalsIgnoreCase(status)) {
            return "套餐子项已核销";
        }
        if ("PARTIAL".equalsIgnoreCase(status)) {
            return "套餐子项部分核销";
        }
        if ("MEMBER_COUPON".equalsIgnoreCase(firstText(fulfillmentType, ""))) {
            return "套餐发券";
        }
        if ("ZHIYOUBAO".equalsIgnoreCase(firstText(fulfillmentType, ""))) {
            return "套餐出票";
        }
        return "套餐子项履约";
    }

    private String packageItemRemark(PackageFulfillmentRow row, String status, TicketFulfillmentHint ticketHint) {
        String name = firstText(row.itemName(), row.itemNo());
        String couponNo = firstText(row.couponNo(), text(payload(row.payload()).get("couponNo")));
        if ("FAILED".equalsIgnoreCase(status)) {
            return name + "：" + firstText(ticketHint == null ? null : ticketHint.errorMessage(), "出票失败");
        }
        if ("MEMBER_COUPON".equalsIgnoreCase(firstText(row.fulfillmentType(), ""))) {
            return StringUtils.hasText(couponNo) ? name + "，券号 " + couponNo : name + "，待发券";
        }
        if ("LOCAL_FAST_PASS".equalsIgnoreCase(firstText(row.fulfillmentType(), ""))
                || "LOCAL_FAST_PASS_VOUCHER".equalsIgnoreCase(firstText(row.fulfillmentType(), ""))) {
            String ticketNo = firstText(text(payload(row.payload()).get("ticketNo")), text(payload(row.payload()).get("qrCodePayload")));
            return StringUtils.hasText(ticketNo) ? name + "，快速通码 " + ticketNo : name + "，本地快速通出码";
        }
        if ("APK".equalsIgnoreCase(firstText(row.fulfillmentType(), ""))) {
            return name + "，扫主码核销";
        }
        if ("ZHIYOUBAO".equalsIgnoreCase(firstText(row.fulfillmentType(), ""))) {
            return name + "，智游宝出主码";
        }
        return name;
    }

    private String packageItemStatusText(
            String status,
            String itemType,
            int usedQuantity,
            int quantity,
            TicketFulfillmentHint ticketHint
    ) {
        return packageItemStatusText(status, itemType, usedQuantity, quantity, ticketHint, null);
    }

    private String packageItemStatusText(
            String status,
            String itemType,
            int usedQuantity,
            int quantity,
            TicketFulfillmentHint ticketHint,
            TicketFulfillmentUsage ticketUsage
    ) {
        return switch (firstText(status, "UNUSED").toUpperCase(Locale.ROOT)) {
            case "USED" -> "TICKET".equalsIgnoreCase(itemType) ? "已入园" : "已使用";
            case "PARTIAL" -> ticketPackagePartialStatusText(itemType, usedQuantity, quantity, ticketUsage);
            case "FAILED" -> firstText(ticketHint == null ? null : ticketHint.errorMessage(), "出票失败");
            case "REFUNDED" -> "已退款";
            case "REFUNDING" -> "退款中";
            default -> unusedPackageItemStatusText(itemType);
        };
    }

    private String ticketPackagePartialStatusText(
            String itemType,
            int usedQuantity,
            int quantity,
            TicketFulfillmentUsage ticketUsage
    ) {
        if ("TICKET".equalsIgnoreCase(itemType) && ticketUsage != null && ticketUsage.totalCount() > 0) {
            return "已入园 " + ticketUsage.usedCount() + "/" + ticketUsage.totalCount() + "张";
        }
        return "已用 " + usedQuantity + "/" + quantity;
    }

    private String unusedPackageItemStatusText(String itemType) {
        return "TICKET".equalsIgnoreCase(firstText(itemType)) ? "待入园" : "待使用";
    }

    private String packageItemRefundText(String status, boolean canRefund, boolean gift) {
        return switch (firstText(status, "UNUSED").toUpperCase(Locale.ROOT)) {
            case "REFUNDED" -> "已退款";
            case "REFUNDING" -> "退款中";
            case "USED", "PARTIAL" -> "已使用不可退";
            case "FAILED" -> "出票失败不可退";
            default -> gift ? "赠送项目不退款" : (canRefund ? "可退款" : "不可单独退款");
        };
    }

    private String displayPackageItemName(String itemId, String itemName) {
        if ("HKP-PKG-FAMILY-1088".equalsIgnoreCase(firstText(itemId, ""))) {
            return "家庭套餐";
        }
        String title = firstText(itemName, "");
        if (title.contains("家庭套餐") && title.contains("1088")) {
            return "家庭套餐";
        }
        return itemName;
    }

    private String packageItemTypeText(String itemType) {
        return switch (firstText(itemType, "").toUpperCase(Locale.ROOT)) {
            case "DINING" -> "餐饮";
            case "TICKET" -> "门票";
            case "PHOTO" -> "旅拍";
            case "FAST_PASS" -> "速享卡";
            case "MASCOT" -> "见面会";
            case "THEATER" -> "剧场";
            case "MALL_COUPON" -> "商品券";
            default -> itemType;
        };
    }

    private String packageFulfillmentTypeText(String fulfillmentType) {
        return switch (firstText(fulfillmentType, "").toUpperCase(Locale.ROOT)) {
            case "ZHIYOUBAO" -> "智游宝出票";
            case "LOCAL_FAST_PASS", "LOCAL_FAST_PASS_VOUCHER" -> "本地快速通出码";
            case "APK" -> "扫主码核销";
            default -> "会员券 POS 核销";
        };
    }

    private OffsetDateTime firstNonNullTime(OffsetDateTime... values) {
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

    private Map<String, Object> operationLog(String id, String action, String operator, OffsetDateTime at, String remark) {
        LinkedHashMap<String, Object> log = new LinkedHashMap<>();
        log.put("id", id);
        log.put("action", action);
        log.put("operator", operator);
        log.put("operatedAt", formatTime(at));
        log.put("remark", sanitizeSensitiveText(remark));
        return log;
    }

    private List<String> riskFlags(OrderRow row) {
        return riskFlags(row, null);
    }

    private List<String> riskFlags(OrderRow row, OrderRiskRow activeRisk) {
        List<String> flags = new ArrayList<>();
        if (activeRisk != null) {
            flags.add(switch (firstText(activeRisk.riskLevel(), "medium").toLowerCase(Locale.ROOT)) {
                case "high" -> "高风险";
                case "low" -> "低风险";
                default -> "中风险";
            });
            if (StringUtils.hasText(activeRisk.riskTitle()) && !flags.contains(activeRisk.riskTitle())) {
                flags.add(activeRisk.riskTitle());
            }
        }
        if ("pendingPayment".equals(row.frontendOrderStatus())) {
            flags.add("待支付");
        }
        if ("closed".equals(row.frontendOrderStatus()) || "cancelled".equals(row.frontendOrderStatus())) {
            flags.add("已关闭");
        }
        if ("refunding".equals(row.frontendOrderStatus())) {
            flags.add("退款中");
        }
        if ("refunded".equals(row.frontendOrderStatus())) {
            flags.add("已退款");
        }
        return flags;
    }

    private Map<String, OrderRiskRow> activeRisksByOrderNo(List<OrderRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        List<String> orderNos = rows.stream()
                .map(OrderRow::orderNo)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (orderNos.isEmpty()) {
            return Map.of();
        }
        return orderAdminMapper.findActiveOrderRisksByOrderNos(orderNos).stream()
                .collect(Collectors.toMap(
                        OrderRiskRow::orderNo,
                        row -> row,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
    }

    private String orderRiskId(String orderNo) {
        return "RISK-ORDER-" + requireIdentity(orderNo);
    }

    private long riskAmountCent(OrderRow order) {
        if (order.refundAmountCent() > 0) {
            return order.refundAmountCent();
        }
        return Math.max(order.payableAmountCent(), 0);
    }

    private String memberText(OrderRow order) {
        if (!memberCheckout(order)) {
            return "";
        }
        String name = maskName(firstText(order.memberName(), memberDisplayNo(order), "会员"));
        String phone = memberDisplayPhone(order);
        return limitText(StringUtils.hasText(phone) ? name + " / " + phone : name, 160);
    }

    private Map<String, Object> manualRiskPayload(OrderRow order, List<String> riskFlags, String riskReason, String operator) {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("source", "manual");
        payload.put("riskFlags", riskFlags);
        payload.put("reason", riskReason);
        payload.put("operator", operator);
        payload.put("orderStatus", order.orderStatus());
        payload.put("frontendOrderStatus", order.frontendOrderStatus());
        payload.put("paymentStatus", order.paymentStatus());
        payload.put("refundStatus", order.refundStatus());
        payload.put("refundAmountCent", order.refundAmountCent());
        return payload;
    }

    private String statusAction(String status) {
        return switch (status) {
            case "approved" -> "审核通过";
            case "rejected" -> "驳回申请";
            case "completed" -> "处理完成";
            default -> "更新进度";
        };
    }

    private String logisticsStatusText(String status) {
        return switch (status) {
            case "collected" -> "已揽收";
            case "inTransit" -> "运输中";
            case "delivering" -> "派送中";
            case "signed" -> "已签收";
            case "exception" -> "物流异常";
            default -> "待发货";
        };
    }

    private String refundStatus(String refundStatus, String orderStatus, long refundAmountCent) {
        String normalizedRefundStatus = StringUtils.hasText(refundStatus)
                ? refundStatus.trim().toUpperCase(Locale.ROOT)
                : "NONE";
        String normalizedOrderStatus = StringUtils.hasText(orderStatus)
                ? orderStatus.trim().toUpperCase(Locale.ROOT)
                : "";
        if ("REFUNDED".equals(normalizedOrderStatus) || "REFUNDED".equals(normalizedRefundStatus)) {
            return "succeeded";
        }
        if (Set.of("REFUNDING", "AFTER_SALE").contains(normalizedOrderStatus)
                || "PROCESSING".equals(normalizedRefundStatus)) {
            return "processing";
        }
        if ("PART_REFUNDED".equals(normalizedOrderStatus) || "PART_REFUNDED".equals(normalizedRefundStatus)) {
            return "partRefunded";
        }
        if ("REFUND_REQUESTED".equals(normalizedOrderStatus) || "REQUESTED".equals(normalizedRefundStatus)) {
            return "pending";
        }
        if ("REJECTED".equals(normalizedRefundStatus) || "FAILED".equals(normalizedRefundStatus)) {
            return "failed";
        }
        return refundAmountCent > 0 ? "processing" : "none";
    }

    private void validateApprovedAmount(Map<String, Object> payload) {
        Long approvedAmount = optionalNonNegativeLong(payload.get("approvedAmount"), "ADMIN_ORDER_AMOUNT_INVALID", "核准金额不合法");
        Long requestedAmount = optionalNonNegativeLong(payload.get("requestedAmount"), "ADMIN_ORDER_AMOUNT_INVALID", "申请金额不合法");
        if (approvedAmount != null && requestedAmount != null && approvedAmount > requestedAmount) {
            throw new BizException("ADMIN_ORDER_AMOUNT_INVALID", "核准金额不能大于申请金额");
        }
    }

    private void validateApprovedQuantity(Map<String, Object> payload) {
        Long approvedQuantity = optionalNonNegativeLong(payload.get("approvedQuantity"), "ADMIN_ORDER_AMOUNT_INVALID", "核准数量不合法");
        Long requestedQuantity = optionalNonNegativeLong(payload.get("requestedQuantity"), "ADMIN_ORDER_AMOUNT_INVALID", "申请数量不合法");
        if (approvedQuantity != null && requestedQuantity != null && approvedQuantity > requestedQuantity) {
            throw new BizException("ADMIN_ORDER_AMOUNT_INVALID", "核准数量不能大于申请数量");
        }
    }

    private Long optionalNonNegativeLong(Object value, String code, String message) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            return null;
        }
        long number;
        if (value instanceof Number numericValue) {
            number = numericValue.longValue();
        } else {
            try {
                number = Long.parseLong(String.valueOf(value).trim());
            } catch (NumberFormatException exception) {
                throw new BizException(code, message);
            }
        }
        if (number < 0) {
            throw new BizException(code, message);
        }
        return number;
    }

    private long parseDisplayAmountCent(Object value) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            return 0L;
        }
        try {
            if (value instanceof Number numericValue) {
                long number = numericValue.longValue();
                return number < 0 ? 0L : number;
            }
            long number = Long.parseLong(String.valueOf(value).trim());
            return number < 0 ? 0L : number;
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private String paymentChannelName(String value) {
        if (!StringUtils.hasText(value)) {
            return "微信支付";
        }
        return AdminDisplayLabels.paymentChannel(value);
    }

    private String operatorByBusiness(String businessType) {
        return switch (businessType) {
            case "mall" -> "商城履约";
            case "hotel" -> "酒店运营";
            case "dining" -> "餐饮履约";
            default -> "票务履约";
        };
    }

    private String orderOperator(String contactName, String userId) {
        return firstText(contactName, memberNo(userId), "小程序用户");
    }

    private String memberNo(String userId) {
        if (!StringUtils.hasText(userId)) {
            return "";
        }
        return userId.trim();
    }

    private String memberNo(OrderRow row) {
        if (!memberCheckout(row)) {
            return "";
        }
        return firstText(row.memberNo(), memberNo(row.userId()));
    }

    private String memberDisplayNo(OrderRow row) {
        return memberNo(row);
    }

    private String memberDisplayName(OrderRow row) {
        if (!memberCheckout(row)) {
            return "";
        }
        return firstText(row.memberName(), memberDisplayNo(row));
    }

    private String memberDisplayPhone(OrderRow row) {
        if (!memberCheckout(row)) {
            return "";
        }
        return maskPhone(firstText(row.memberPhone(), row.contactPhone()));
    }

    private String memberPhone(OrderRow row) {
        if (!memberCheckout(row)) {
            return null;
        }
        return trimToNull(firstText(row.memberPhone(), row.contactPhone()));
    }

    private boolean memberCheckout(OrderRow row) {
        String memberCheckout = text(payload(row.contextPayload()).get("memberCheckout"));
        if (!StringUtils.hasText(memberCheckout)) {
            return true;
        }
        return "true".equalsIgnoreCase(memberCheckout);
    }

    private String maskPhone(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String digits = value.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return "*".repeat(Math.max(1, value.trim().length()));
        }
        if (digits.length() <= 2) {
            return "*".repeat(digits.length());
        }
        if (digits.length() <= 7) {
            return digits.substring(0, 1)
                    + "*".repeat(digits.length() - 2)
                    + digits.substring(digits.length() - 1);
        }
        return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 4);
    }

    private String maskIdCard(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String normalized = value.trim();
        if (MAINLAND_ID_CARD_PATTERN.matcher(normalized).matches()) {
            normalized = normalized.substring(0, 17) + Character.toUpperCase(normalized.charAt(17));
            return normalized.substring(0, 3) + "*".repeat(11) + normalized.substring(14);
        }
        if (LEGACY_MAINLAND_ID_CARD_PATTERN.matcher(normalized).matches()) {
            return normalized.substring(0, 3) + "*".repeat(8) + normalized.substring(11);
        }
        if (normalized.length() <= 2) {
            return "*".repeat(normalized.length());
        }
        if (normalized.length() <= 7) {
            return normalized.substring(0, 1)
                    + "*".repeat(normalized.length() - 2)
                    + normalized.substring(normalized.length() - 1);
        }
        return normalized.substring(0, 2)
                + "*".repeat(normalized.length() - 4)
                + normalized.substring(normalized.length() - 2);
    }

    private String ticketIdCard(OrderRow order, List<OrderItemRow> itemRows) {
        if (order == null || !"ticket".equals(order.businessType())) {
            return null;
        }
        Map<String, Object> context = payload(order.contextPayload());
        String contextValue = directSensitiveValue(context, TICKET_CERTIFICATE_KEYS);
        if (StringUtils.hasText(contextValue)) {
            return contextValue;
        }
        for (OrderItemRow item : itemRows == null ? List.<OrderItemRow>of() : itemRows) {
            Map<String, Object> attributes = payload(item.attributes());
            String value = directSensitiveValue(attributes, TICKET_CERTIFICATE_KEYS);
            if (StringUtils.hasText(value)) {
                return value;
            }
            value = firstToken(text(contextValue(attributes, "travelerIds")));
            if (StringUtils.hasText(value)) {
                return value;
            }
            value = travelerCertificateNo(contextValue(attributes, "travelers"));
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        contextValue = certificateNoFromTravelerSummary(text(contextValue(context, "travelerSummary")));
        if (StringUtils.hasText(contextValue)) {
            return contextValue;
        }
        String annualCardIdCard = trimToNull(orderAdminMapper.findOrderAnnualCardIdCard(order.orderNo()));
        if (StringUtils.hasText(annualCardIdCard)) {
            return annualCardIdCard;
        }
        return trimToNull(orderAdminMapper.findOrderMemberIdCard(order.orderNo()));
    }

    private String directSensitiveValue(Map<String, Object> values, List<String> keys) {
        for (String key : keys) {
            String value = scalarText(contextValue(values, key));
            if (StringUtils.hasText(value)) {
                return firstToken(value);
            }
        }
        return null;
    }

    private String travelerCertificateNo(Object travelers) {
        Object value = travelers instanceof String text ? nestedJson(text) : travelers;
        if (value instanceof List<?> list) {
            for (Object traveler : list) {
                String certificateNo = travelerCertificateNo(traveler);
                if (StringUtils.hasText(certificateNo)) {
                    return certificateNo;
                }
            }
            return null;
        }
        if (value instanceof Map<?, ?> map) {
            LinkedHashMap<String, Object> traveler = new LinkedHashMap<>();
            map.forEach((key, fieldValue) -> traveler.put(String.valueOf(key), fieldValue));
            return directSensitiveValue(traveler, TICKET_CERTIFICATE_KEYS);
        }
        return null;
    }

    private Object contextValue(Map<String, Object> values, String key) {
        String normalizedKey = normalizeContextKey(key);
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            if (normalizedKey.equals(normalizeContextKey(entry.getKey()))) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String certificateNoFromTravelerSummary(String travelerSummary) {
        if (!StringUtils.hasText(travelerSummary)) {
            return null;
        }
        for (String part : travelerSummary.split("[/,，;；|\\s]+")) {
            String candidate = trimToNull(part);
            if (candidate != null && (MAINLAND_ID_CARD_PATTERN.matcher(candidate).matches()
                    || LEGACY_MAINLAND_ID_CARD_PATTERN.matcher(candidate).matches())) {
                return candidate;
            }
        }
        return null;
    }

    private String firstToken(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        for (String part : value.split("[,，;；|\\s]+")) {
            if (StringUtils.hasText(part)) {
                return part.trim();
            }
        }
        return null;
    }

    private Object sanitizeContextValue(String key, Object value, int depth) {
        return sanitizeContextValue(value, sensitiveKind(key), depth);
    }

    private Object sanitizeContextValue(Object value, SensitiveKind inheritedKind, int depth) {
        if (value == null || depth > 8) {
            return "";
        }
        if (value instanceof Map<?, ?> map) {
            LinkedHashMap<String, Object> sanitized = new LinkedHashMap<>();
            map.forEach((key, nestedValue) -> {
                String textKey = String.valueOf(key);
                SensitiveKind nestedKind = inheritedKind == SensitiveKind.NONE ? sensitiveKind(textKey) : inheritedKind;
                sanitized.put(textKey, sanitizeContextValue(nestedValue, nestedKind, depth + 1));
            });
            return sanitized;
        }
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(item -> sanitizeContextValue(item, inheritedKind, depth + 1))
                    .toList();
        }
        String text = String.valueOf(value);
        if (inheritedKind == SensitiveKind.PHONE) {
            return maskPhone(text);
        }
        if (inheritedKind == SensitiveKind.ID_CARD) {
            return maskIdCard(text);
        }
        Object nestedJson = nestedJson(text);
        if (nestedJson != null) {
            return sanitizeContextValue(nestedJson, SensitiveKind.NONE, depth + 1);
        }
        return sanitizeSensitiveText(text);
    }

    private SensitiveKind sensitiveKind(String key) {
        String normalized = normalizeContextKey(key);
        if (!normalized.contains("countrycode")
                && (PHONE_CONTEXT_KEYS.contains(normalized)
                || normalized.endsWith("phone")
                || normalized.endsWith("mobile")
                || normalized.endsWith("telephone"))) {
            return SensitiveKind.PHONE;
        }
        if (ID_CARD_CONTEXT_KEYS.contains(normalized)
                || normalized.endsWith("idcard")
                || normalized.endsWith("idcardno")
                || normalized.endsWith("idno")
                || normalized.endsWith("certificateno")
                || normalized.endsWith("certificatenumber")) {
            return SensitiveKind.ID_CARD;
        }
        return SensitiveKind.NONE;
    }

    private String normalizeContextKey(String key) {
        return key == null ? "" : key.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
    }

    private String scalarText(Object value) {
        if (value == null || value instanceof Map<?, ?> || value instanceof List<?>) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return StringUtils.hasText(text) ? text : null;
    }

    private Object nestedJson(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        if (!(normalized.startsWith("{") && normalized.endsWith("}"))
                && !(normalized.startsWith("[") && normalized.endsWith("]"))) {
            return null;
        }
        try {
            return objectMapper.readValue(normalized, Object.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String sanitizeSensitiveText(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        String idMasked = replaceSensitiveMatches(value, EMBEDDED_MAINLAND_ID_CARD_PATTERN, this::maskIdCard);
        String legacyIdMasked = replaceSensitiveMatches(idMasked, EMBEDDED_LEGACY_MAINLAND_ID_CARD_PATTERN, this::maskIdCard);
        return replaceSensitiveMatches(legacyIdMasked, EMBEDDED_MAINLAND_PHONE_PATTERN, this::maskPhone);
    }

    private String replaceSensitiveMatches(String value, Pattern pattern, java.util.function.Function<String, String> masker) {
        Matcher matcher = pattern.matcher(value);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(masker.apply(matcher.group())));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private enum SensitiveKind {
        NONE,
        PHONE,
        ID_CARD
    }

    private String limitText(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private String maskName(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String text = value.trim();
        if (text.length() <= 1) {
            return text;
        }
        return text.charAt(0) + "*";
    }

    private String money(long cent) {
        return String.format(Locale.ROOT, "¥%.2f", cent / 100.0);
    }

    private long payRate(AnalyticsSummaryRow summary) {
        return summary.totalOrders() <= 0 ? 0 : summary.paidOrders() * 100 / summary.totalOrders();
    }

    private boolean contains(Object value, String keyword) {
        return value != null && String.valueOf(value).toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT));
    }

    private String normalizeOptional(String value, Set<String> allowed, String code, String message) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeRequired(value, allowed, code, message);
    }

    private String normalizeProductType(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeRequired(value, ORDER_PRODUCT_TYPES,
                "ADMIN_ORDER_PRODUCT_TYPE_INVALID", "订单商品类型不合法");
    }

    private List<String> normalizeBusinessTypes(List<String> values) {
        if (values == null) {
            return null;
        }
        LinkedHashSet<String> normalizedValues = new LinkedHashSet<>();
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                normalizedValues.add(normalizeRequired(value, BUSINESS_TYPES, "ADMIN_ORDER_BUSINESS_TYPE_INVALID", "订单业态不合法"));
            }
        }
        return List.copyOf(normalizedValues);
    }

    private List<String> normalizeOrderStatuses(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        LinkedHashSet<String> normalizedValues = new LinkedHashSet<>();
        for (String part : value.split(",")) {
            String trimmed = part == null ? "" : part.trim();
            if (!StringUtils.hasText(trimmed) || "all".equalsIgnoreCase(trimmed)) {
                continue;
            }
            normalizedValues.add(normalizeRequired(
                    trimmed,
                    ORDER_STATUSES,
                    "ADMIN_ORDER_STATUS_INVALID",
                    "订单状态不合法"
            ));
        }
        return normalizedValues.isEmpty() ? null : List.copyOf(normalizedValues);
    }

    private String normalizeRequired(String value, Set<String> allowed, String code, String message) {
        String normalized = text(value);
        if (!allowed.contains(normalized)) {
            throw new BizException(code, message + "：" + value);
        }
        return normalized;
    }

    private int normalizeRating(Object value) {
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            throw new BizException("ADMIN_ORDER_REVIEW_RATING_INVALID", "请选择评价分数");
        }
        int rating;
        if (value instanceof Number number) {
            rating = number.intValue();
        } else {
            try {
                rating = Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException exception) {
                throw new BizException("ADMIN_ORDER_REVIEW_RATING_INVALID", "评价分数不合法");
            }
        }
        if (rating < 1 || rating > 5) {
            throw new BizException("ADMIN_ORDER_REVIEW_RATING_INVALID", "评价分数必须在 1 到 5 之间");
        }
        return rating;
    }

    private boolean boolValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value == null) {
            return false;
        }
        return "true".equalsIgnoreCase(String.valueOf(value).trim())
                || "1".equals(String.valueOf(value).trim())
                || "yes".equalsIgnoreCase(String.valueOf(value).trim());
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(this::text)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .toList();
    }

    private String operator(Map<String, Object> payload) {
        return firstText(text(payload.get("operator")), text(payload.get("processor")), "当前用户");
    }

    private String orderAuditRemarkId(String prefix, OffsetDateTime now) {
        return prefix + "_" + now.toInstant().toEpochMilli() + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
    }

    private String normalizeRoomNoticeAction(String action) {
        String normalized = trimToNull(action);
        normalized = normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
        if ("download".equals(normalized) || "print".equals(normalized)) {
            return normalized;
        }
        throw new BizException("ADMIN_ORDER_ROOM_NOTICE_ACTION_INVALID", "客房通知单操作仅支持 download 或 print");
    }

    private String requireIdentity(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_ORDER_ID_EMPTY", "订单中心记录 ID 不能为空");
        }
        return value.trim();
    }

    private String requireText(Object value, String code, String message) {
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            throw new BizException(code, message);
        }
        return text;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private TimeWindow timeWindow(String startAt, String endAt) {
        OffsetDateTime start = parseMinuteTime(startAt, "ADMIN_ORDER_TIME_RANGE_INVALID", "开始时间格式不合法");
        OffsetDateTime end = parseMinuteTime(endAt, "ADMIN_ORDER_TIME_RANGE_INVALID", "结束时间格式不合法");
        OffsetDateTime endExclusive = end == null ? null : end.plusMinutes(1);
        if (start != null && endExclusive != null && !start.isBefore(endExclusive)) {
            throw new BizException("ADMIN_ORDER_TIME_RANGE_INVALID", "开始时间不能晚于结束时间");
        }
        return new TimeWindow(start, end, endExclusive);
    }

    private TimeWindow orderListTimeWindow(String startAt, String endAt) {
        TimeWindow parsed = timeWindow(startAt, endAt);
        OffsetDateTime start = parsed.startAt();
        OffsetDateTime end = parsed.endAt();
        OffsetDateTime endExclusive = parsed.endExclusive();
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE).withSecond(0).withNano(0);

        if (start == null && endExclusive == null) {
            end = now;
            endExclusive = now.plusMinutes(1);
            start = now.minusDays(ORDER_LIST_DEFAULT_DAYS);
        } else if (start == null) {
            start = end.minusDays(ORDER_LIST_DEFAULT_DAYS);
        } else if (endExclusive == null) {
            end = start.plusDays(ORDER_LIST_DEFAULT_DAYS);
            endExclusive = end.plusMinutes(1);
        }

        OffsetDateTime maxEndExclusive = start.plusYears(1).plusMinutes(1);
        if (endExclusive.isAfter(maxEndExclusive)) {
            throw new BizException(
                    "ADMIN_ORDER_TIME_RANGE_TOO_LARGE",
                    "订单列表查询时间跨度不能超过 1 年；如需查询更早订单，请缩小时间范围或使用订单号详情查询"
            );
        }
        return new TimeWindow(start, end, endExclusive);
    }

    private BigDecimal yuanAmount(long amountCent) {
        return BigDecimal.valueOf(amountCent, 2);
    }

    private OffsetDateTime parseMinuteTime(String value, String code, String message) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        for (DateTimeFormatter formatter : List.of(API_TIME_FORMATTER, API_MINUTE_TIME_FORMATTER)) {
            try {
                LocalDateTime localDateTime = LocalDateTime.parse(normalized, formatter);
                return localDateTime.atZone(DEFAULT_ZONE).toOffsetDateTime();
            } catch (DateTimeParseException ignored) {
                // try next formatter
            }
        }
        try {
            return OffsetDateTime.parse(normalized);
        } catch (DateTimeParseException ignored) {
            throw new BizException(code, message + "，请使用 yyyy-MM-dd HH:mm 或 yyyy-MM-dd HH:mm:ss");
        }
    }

    private String normalizeTicketVerificationStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return switch (value.trim()) {
            case "pending", "unverified", "未核销" -> "pending";
            case "verified", "success", "已核销" -> "verified";
            case "refunded", "已退票" -> "refunded";
            case "exception", "failed", "异常" -> "exception";
            default -> throw new BizException("ADMIN_ORDER_TICKET_VERIFICATION_STATUS_INVALID", "票务核销状态不合法：" + value);
        };
    }

    private String normalizeHotelStayStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return switch (value.trim()) {
            case "pending", "待入住" -> "pending";
            case "inHouse", "staying", "入住中" -> "inHouse";
            case "checkedOut", "已离店" -> "checkedOut";
            case "cancelled", "canceled", "取消" -> "cancelled";
            case "exception", "异常" -> "exception";
            default -> throw new BizException("ADMIN_ORDER_HOTEL_STAY_STATUS_INVALID", "酒店入住状态不合法：" + value);
        };
    }

    private String normalizeDate(String value, String code, String message) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).toString();
        } catch (DateTimeParseException exception) {
            throw new BizException(code, message + "，请使用 yyyy-MM-dd");
        }
    }

    private void validateUnsupportedTags(Object value) {
        if (value instanceof List<?> tags && !tags.isEmpty()) {
            throw new BizException("ADMIN_ORDER_REMARK_TAGS_STORAGE_REQUIRED", "订单备注标签需要独立落库表支持，当前仅支持写入运营备注");
        }
    }

    private String formatTime(OffsetDateTime value) {
        return value == null ? null : value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(API_TIME_FORMATTER);
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedPage, normalizedSize, normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private record PageWindow(int page, int size, int limit, int offset) {
    }

    private record TimeWindow(OffsetDateTime startAt, OffsetDateTime endAt, OffsetDateTime endExclusive) {
    }

    public record ExportFileDownload(String fileName, String contentType, byte[] content) {
    }

    private record ExportColumn(String key, String label) {
    }
}
