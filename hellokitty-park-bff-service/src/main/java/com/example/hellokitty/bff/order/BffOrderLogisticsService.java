package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.order.BffOrderLogisticsRecords.LogisticsData;
import com.example.hellokitty.bff.order.BffOrderLogisticsRecords.LogisticsTraceItem;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderView;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 小程序订单物流服务。
 */
@Service
public class BffOrderLogisticsService {

    private static final TypeReference<List<Map<String, Object>>> TRACE_LIST_TYPE = new TypeReference<>() {
    };

    private static final List<String> LOGISTICS_COMPANY_KEYS = List.of("deliveryCompany", "logisticsCompany", "expressCompany", "courierCompany");

    private static final List<String> LOGISTICS_NUMBER_KEYS = List.of("trackingNumber", "waybillNo", "logisticsNo", "deliveryNo", "expressNo");

    private static final List<String> LOGISTICS_PHONE_KEYS = List.of("servicePhone", "hotline", "merchantPhone", "merchantServicePhone");

    private static final List<String> LOGISTICS_STATUS_KEYS = List.of("logisticsStatusText", "deliveryStatusText", "shipmentStatusText", "trackingStatusText");

    private static final List<String> LOGISTICS_TRACE_KEYS = List.of("logisticsTraces", "deliveryTraces", "shipmentTraces", "trackingTraces");

    private final OrderClient orderClient;

    private final ObjectMapper objectMapper;

    public BffOrderLogisticsService(OrderClient orderClient, ObjectMapper objectMapper) {
        this.orderClient = orderClient;
        this.objectMapper = objectMapper;
    }

    /**
     * 读取当前订单的结构化物流信息。
     */
    public LogisticsData logistics(AuthenticatedUser user, String orderNo) {
        OrderView order = requireMallOrder(loadOrder(user, orderNo));
        OrderItemView firstItem = firstItem(order);
        Map<String, String> itemAttributes = firstItem == null ? Map.of() : safeMap(firstItem.attributes());
        Map<String, String> context = safeMap(order.context());
        return new LogisticsData(
                firstText(itemAttributes.get("imageUrl"), itemAttributes.get("imageSrc"), itemAttributes.get("mainImageUrl")),
                resolveStatusText(order, context, itemAttributes),
                firstText(pickFirstText(context, LOGISTICS_COMPANY_KEYS), pickFirstText(itemAttributes, LOGISTICS_COMPANY_KEYS), "-"),
                firstText(pickFirstText(context, LOGISTICS_NUMBER_KEYS), pickFirstText(itemAttributes, LOGISTICS_NUMBER_KEYS), "-"),
                firstText(pickFirstText(context, LOGISTICS_PHONE_KEYS), pickFirstText(itemAttributes, LOGISTICS_PHONE_KEYS)),
                resolveQuantityText(order),
                money(order.payableAmountCent()),
                null,
                resolveTraces(context, itemAttributes)
        );
    }

    private OrderView loadOrder(AuthenticatedUser user, String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            throw new BizException("BFF_ORDER_LOGISTICS_ORDER_REQUIRED", "订单号不能为空");
        }
        return MallRuntimeSanitizer.sanitizeMallOrder(
                requireOk(orderClient.detail(orderNo.trim(), user.externalUserId()), "订单服务暂不可用", "BFF_ORDER_LOGISTICS_ORDER_UNAVAILABLE")
        );
    }

    private OrderView requireMallOrder(OrderView order) {
        if (order == null || !"MALL".equalsIgnoreCase(firstText(order.sceneType()))) {
            throw new BizException("BFF_ORDER_LOGISTICS_SCENE_INVALID", "当前订单不是商城订单");
        }
        return order;
    }

    private String resolveStatusText(OrderView order, Map<String, String> context, Map<String, String> itemAttributes) {
        String explicitStatus = firstText(pickFirstText(context, LOGISTICS_STATUS_KEYS), pickFirstText(itemAttributes, LOGISTICS_STATUS_KEYS));
        if (StringUtils.hasText(explicitStatus)) {
            return explicitStatus;
        }
        String status = firstText(order.orderStatus()).toUpperCase(Locale.ROOT);
        if (List.of("FULFILLED", "COMPLETED").contains(status)) {
            return "已签收";
        }
        if (List.of("CANCELED", "CANCELLED").contains(status)) {
            return "订单已取消";
        }
        if (List.of("REFUNDING", "REFUNDED").contains(status)) {
            return "退款处理中";
        }
        if (List.of("PAID", "WAIT_USE", "FULFILLING", "PART_USED", "PARTIALLY_USED", "PARTIALLYUSED").contains(status)) {
            return "运输中";
        }
        if (List.of("PENDING_PAYMENT", "PAYING").contains(status)) {
            return "待支付";
        }
        return "暂无物流信息";
    }

    private List<LogisticsTraceItem> resolveTraces(Map<String, String> context, Map<String, String> itemAttributes) {
        for (String key : LOGISTICS_TRACE_KEYS) {
            List<LogisticsTraceItem> traces = parseTraces(firstText(context.get(key), itemAttributes.get(key)));
            if (!traces.isEmpty()) {
                return traces;
            }
        }
        return List.of();
    }

    private List<LogisticsTraceItem> parseTraces(String rawValue) {
        if (!StringUtils.hasText(rawValue)) {
            return List.of();
        }
        try {
            List<Map<String, Object>> source = objectMapper.readValue(rawValue, TRACE_LIST_TYPE);
            return source.stream()
                    .map(this::toTraceItem)
                    .filter(item -> item != null)
                    .toList();
        } catch (JacksonException exception) {
            return List.of();
        }
    }

    private LogisticsTraceItem toTraceItem(Map<String, Object> trace) {
        if (trace == null || trace.isEmpty()) {
            return null;
        }
        String timeText = firstText(text(trace.get("timeText")), text(trace.get("time")), text(trace.get("occurredAt")), text(trace.get("createdAt")));
        String detailText = firstText(text(trace.get("detailText")), text(trace.get("content")), text(trace.get("description")), text(trace.get("statusText")));
        if (!StringUtils.hasText(timeText) && !StringUtils.hasText(detailText)) {
            return null;
        }
        return new LogisticsTraceItem(
                firstText(text(trace.get("id")), "trace-" + Math.abs(trace.hashCode())),
                firstText(timeText, "-"),
                firstText(MallRuntimeSanitizer.sanitizeText(detailText), "物流状态已更新")
        );
    }

    private String resolveQuantityText(OrderView order) {
        int count = order == null || order.items() == null ? 0 : order.items().stream().filter(item -> item != null).mapToInt(OrderItemView::quantity).sum();
        return count > 0 ? "共" + count + "件" : "";
    }

    private OrderItemView firstItem(OrderView order) {
        if (order == null || order.items() == null || order.items().isEmpty()) {
            return null;
        }
        return order.items().getFirst();
    }

    private String pickFirstText(Map<String, String> source, List<String> keys) {
        if (source == null || source.isEmpty()) {
            return "";
        }
        for (String key : keys) {
            String value = firstText(source.get(key));
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private Map<String, String> safeMap(Map<String, String> source) {
        return source == null ? Map.of() : source;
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
}
