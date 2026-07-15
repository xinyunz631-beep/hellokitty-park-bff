package com.example.hellokitty.thirdparty.controller;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoCallbackBusinessType;
import com.example.hellokitty.common.order.ZhiyoubaoOrderStatusCallbackMessage;
import com.example.hellokitty.thirdparty.client.zhiyoubao.ZhiyoubaoGatewayClient;
import com.example.hellokitty.thirdparty.mq.ZhiyoubaoOrderStatusCallbackPublisher;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.StringReader;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 智游宝主动回调入口。
 */
@Tag(name = "Thirdparty 智游宝回调接口", description = "接收智游宝票务订单状态回调并转交订单服务")
@RestController
@RequestMapping("/api/thirdparty/zhiyoubao/callback")
public class ZhiyoubaoCallbackController {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoCallbackController.class);

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private static final String ORDER_STATUS_ENDPOINT = "/api/thirdparty/zhiyoubao/callback/order-status";

    private final ZhiyoubaoGatewayClient zhiyoubaoGatewayClient;

    private final ZhiyoubaoOrderStatusCallbackPublisher callbackPublisher;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final ObjectMapper objectMapper;

    public ZhiyoubaoCallbackController(ZhiyoubaoGatewayClient zhiyoubaoGatewayClient,
                                       ZhiyoubaoOrderStatusCallbackPublisher callbackPublisher,
                                       ThirdPartyApiCallLogRepository callLogRepository,
                                       ObjectMapper objectMapper) {
        this.zhiyoubaoGatewayClient = zhiyoubaoGatewayClient;
        this.callbackPublisher = callbackPublisher;
        this.callLogRepository = callLogRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 接收智游宝订单状态回调，验签后转交 order-service 记录票券使用状态。
     */
    @RequestMapping(value = "/order-status", method = {RequestMethod.GET, RequestMethod.POST})
    @Operation(summary = "智游宝订单状态回调", description = "接收智游宝票务订单状态回调，验签后转交订单服务记录票券是否使用。")
    public String orderStatus(HttpServletRequest request) {
        Instant start = Instant.now();
        Map<String, String> fields = requestFields(request);
        String orderCode = firstText(fields.get("orderCode"), fields.get("orderNo"), fields.get("order_no"));
        String subOrderCode = firstText(fields.get("subOrderCode"), fields.get("subOrderNo"),
                fields.get("sub_order_no"));
        String ticketCode = firstText(fields.get("ticketCode"), fields.get("voucherCode"), fields.get("couponCode"));
        String status = firstText(fields.get("status"), fields.get("ticketStatus"), fields.get("orderStatus"),
                retreatStatus(fields.get("auditStatus")));
        String businessOrderNo = firstText(orderCode, subOrderCode, ticketCode);
        Map<String, Object> requestPayload = sanitizedPayload(fields);

        try {
            String signParamName = signParamName(fields);
            String signedOrderValue = requireText(fields.get(signParamName), "智游宝订单状态回调缺少订单号");
            String sign = requireText(fields.get("sign"), "智游宝订单状态回调缺少签名");
            String requiredStatus = requireText(status, "智游宝订单状态回调缺少状态");
            Integer usedNum = parseOptionalInt(
                    firstText(fields.get("usedNum"), fields.get("checkNum"), fields.get("useNum"),
                            fields.get("alreadyCheckNum"), fields.get("checkedNum")),
                    "usedNum"
            );
            Integer totalNum = parseOptionalInt(
                    firstText(fields.get("totalNum"), fields.get("total"), fields.get("quantity"),
                            fields.get("needCheckNum"), fields.get("totalQuantity")),
                    "totalNum"
            );
            Integer returnNum = parseOptionalInt(
                    firstText(fields.get("returnNum"), fields.get("retreatNum"), fields.get("refundNum")),
                    "returnNum"
            );
            ZhiyoubaoCallbackBusinessType callbackType = ZhiyoubaoCallbackBusinessType.resolve(
                    returnNum,
                    usedNum,
                    requiredStatus,
                    fields.get("ticketStatus"),
                    fields.get("orderStatus"),
                    fields.get("auditStatus")
            );
            String rawPayload = trimToNull(fields.get("rawPayload"));
            String voucherCode = firstText(fields.get("voucherCode"), fields.get("couponCode"), ticketCode);
            String orderStatus = firstText(fields.get("orderStatus"), fields.get("order_status"),
                    retreatStatus(fields.get("auditStatus")), requiredStatus);
            String ticketStatus = firstText(
                    fields.get("ticketStatus"),
                    fields.get("ticket_status"),
                    fields.get("checkStatus"),
                    retreatStatus(fields.get("auditStatus")),
                    requiredStatus
            );
            Map<String, String> callbackFields = standardizedFields(
                    fields,
                    orderCode,
                    subOrderCode,
                    ticketCode,
                    voucherCode,
                    orderStatus,
                    ticketStatus,
                    requiredStatus,
                    usedNum,
                    totalNum,
                    returnNum,
                    callbackType,
                    rawPayload
            );
            log.info("thirdparty.zhiyoubao.callback.order-status.start orderCode={} subOrderCode={} ticketCode={} "
                            + "status={} callbackType={} usedNum={} totalNum={} returnNum={}",
                    orderCode, subOrderCode, mask(ticketCode), requiredStatus, callbackType.code(), usedNum, totalNum,
                    returnNum);
            boolean verified = zhiyoubaoGatewayClient.verifyCallbackOrderSign(signParamName, signedOrderValue, sign);
            if (!verified && retreatCallback(fields) && StringUtils.hasText(orderCode)) {
                verified = zhiyoubaoGatewayClient.verifyCallbackRetreatSign(orderCode, sign);
            }
            if (!verified) {
                throw new BizException("ZHIYOUBAO_CALLBACK_SIGN_INVALID", "智游宝订单状态回调验签失败");
            }
            callbackPublisher.publish(new ZhiyoubaoOrderStatusCallbackMessage(
                    orderCode,
                    subOrderCode,
                    ticketCode,
                    voucherCode,
                    orderStatus,
                    ticketStatus,
                    requiredStatus,
                    usedNum,
                    totalNum,
                    returnNum,
                    callbackType,
                    callbackFields
            ));
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            saveCallbackLogSafely(new ThirdPartyApiCallLogRecord(
                    "ZHIYOUBAO",
                    "callback.orderStatus",
                    ORDER_STATUS_ENDPOINT,
                    request.getMethod(),
                    businessOrderNo,
                    requestPayload,
                    Map.of(
                            "published", true,
                            "status", requiredStatus,
                            "callbackType", callbackType.code(),
                            "callbackTypeDisplay", callbackType.displayName()
                    ),
                    null,
                    "SUCCESS",
                    requiredStatus,
                    null,
                    null,
                    elapsedMs
            ));
            log.info("thirdparty.zhiyoubao.callback.order-status.success orderCode={} subOrderCode={} status={} elapsedMs={}",
                    orderCode, subOrderCode, requiredStatus, elapsedMs);
            return "success";
        } catch (BizException exception) {
            saveFailedCallbackLogSafely(request, businessOrderNo, requestPayload, status, exception, start);
            log.warn("thirdparty.zhiyoubao.callback.order-status.failed orderCode={} subOrderCode={} status={} error={}",
                    orderCode, subOrderCode, status, exception.getMessage());
            throw exception;
        } catch (RuntimeException exception) {
            saveFailedCallbackLogSafely(request, businessOrderNo, requestPayload, status, exception, start);
            log.error("thirdparty.zhiyoubao.callback.order-status.failed orderCode={} subOrderCode={} status={} error={}",
                    orderCode, subOrderCode, status, exception.getMessage(), exception);
            throw new BizException("ZHIYOUBAO_CALLBACK_FORWARD_FAILED", "智游宝订单状态回调转发订单服务失败");
        }
    }

    private void saveCallbackLogSafely(ThirdPartyApiCallLogRecord record) {
        try {
            callLogRepository.save(record);
        } catch (RuntimeException exception) {
            log.warn("thirdparty.zhiyoubao.callback.log.save.failed operation={} orderNo={} error={}",
                    record.operation(), record.businessOrderNo(), exception.getMessage(), exception);
        }
    }

    private void saveFailedCallbackLogSafely(HttpServletRequest request,
                                             String businessOrderNo,
                                             Map<String, Object> requestPayload,
                                             String status,
                                             RuntimeException exception,
                                             Instant start) {
        saveCallbackLogSafely(new ThirdPartyApiCallLogRecord(
                "ZHIYOUBAO",
                "callback.orderStatus",
                ORDER_STATUS_ENDPOINT,
                method(request),
                businessOrderNo,
                requestPayload,
                null,
                null,
                "FAILED",
                trimToNull(status),
                exception instanceof BizException bizException ? bizException.code() : exception.getClass().getSimpleName(),
                exception.getMessage(),
                Duration.between(start, Instant.now()).toMillis()
        ));
    }

    private Map<String, String> requestFields(HttpServletRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        request.getParameterMap().forEach((key, values) -> {
            if (StringUtils.hasText(key)) {
                fields.put(key, firstValue(values));
            }
        });
        String rawBody = rawBody(request);
        if (StringUtils.hasText(rawBody)) {
            fields.putIfAbsent("rawPayload", rawBody);
            parseRawBodyFields(rawBody, request.getContentType()).forEach(fields::putIfAbsent);
        }
        return fields;
    }

    private String rawBody(HttpServletRequest request) {
        if (!mayHaveRawBody(request)) {
            return null;
        }
        try {
            return request.getReader().lines().collect(Collectors.joining("\n"));
        } catch (IOException | IllegalStateException exception) {
            log.warn("thirdparty.zhiyoubao.callback.raw-body.read.failed method={} contentType={} error={}",
                    method(request), request.getContentType(), exception.getMessage());
            return null;
        }
    }

    private boolean mayHaveRawBody(HttpServletRequest request) {
        if (request == null || HttpMethod.GET.matches(request.getMethod())) {
            return false;
        }
        String contentType = request.getContentType();
        if (!StringUtils.hasText(contentType)) {
            return request.getContentLengthLong() != 0;
        }
        String normalized = contentType.toLowerCase();
        return !normalized.contains("application/x-www-form-urlencoded")
                && !normalized.contains("multipart/form-data");
    }

    private Map<String, String> parseRawBodyFields(String rawBody, String contentType) {
        String trimmed = rawBody == null ? "" : rawBody.trim();
        if (!StringUtils.hasText(trimmed)) {
            return Map.of();
        }
        if (jsonBody(trimmed, contentType)) {
            return parseJsonBodyFields(trimmed);
        }
        if (xmlBody(trimmed, contentType)) {
            return parseXmlBodyFields(trimmed);
        }
        return Map.of();
    }

    private boolean jsonBody(String body, String contentType) {
        return body.startsWith("{") || body.startsWith("[")
                || (contentType != null && contentType.toLowerCase().contains("json"));
    }

    private boolean xmlBody(String body, String contentType) {
        return body.startsWith("<") || (contentType != null && contentType.toLowerCase().contains("xml"));
    }

    private Map<String, String> parseJsonBodyFields(String rawBody) {
        try {
            return toTextMap(objectMapper.readValue(rawBody, JSON_MAP_TYPE));
        } catch (JacksonException exception) {
            log.warn("thirdparty.zhiyoubao.callback.json-body.parse.failed error={}", exception.getMessage());
            return Map.of();
        }
    }

    private Map<String, String> parseXmlBodyFields(String rawBody) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document document = factory.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(rawBody)));
            Map<String, String> fields = new LinkedHashMap<>();
            collectLeafFields(document.getDocumentElement(), fields);
            return fields;
        } catch (Exception exception) {
            log.warn("thirdparty.zhiyoubao.callback.xml-body.parse.failed error={}", exception.getMessage());
            return Map.of();
        }
    }

    private void collectLeafFields(Node node, Map<String, String> fields) {
        if (node == null) {
            return;
        }
        if (node.getNodeType() == Node.ELEMENT_NODE && leaf(node)) {
            fields.putIfAbsent(node.getNodeName(), node.getTextContent());
        }
        for (int index = 0; index < node.getChildNodes().getLength(); index++) {
            collectLeafFields(node.getChildNodes().item(index), fields);
        }
    }

    private boolean leaf(Node node) {
        for (int index = 0; index < node.getChildNodes().getLength(); index++) {
            if (node.getChildNodes().item(index).getNodeType() == Node.ELEMENT_NODE) {
                return false;
            }
        }
        return true;
    }

    private Map<String, String> toTextMap(Map<String, Object> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<String, String> fields = new LinkedHashMap<>();
        raw.forEach((key, value) -> {
            if (key != null && value != null && !(value instanceof Map<?, ?>)) {
                fields.put(String.valueOf(key), String.valueOf(value));
            }
        });
        return fields;
    }

    private String firstValue(String[] values) {
        if (values == null) {
            return null;
        }
        return Arrays.stream(values)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse("");
    }

    private String signParamName(Map<String, String> fields) {
        for (String candidate : new String[]{
                "order_no", "orderCode", "orderNo", "sub_order_no", "subOrderCode", "subOrderNo", "ticketCode"
        }) {
            if (StringUtils.hasText(fields.get(candidate))) {
                return candidate;
            }
        }
        throw new BizException("ZHIYOUBAO_CALLBACK_FIELD_MISSING", "智游宝订单状态回调缺少订单号");
    }

    private Integer parseOptionalInt(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < 0) {
                throw new NumberFormatException(fieldName + " must be non-negative");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new BizException("ZHIYOUBAO_CALLBACK_FIELD_INVALID", "智游宝订单状态回调字段格式不正确：" + fieldName);
        }
    }

    private Map<String, Object> sanitizedPayload(Map<String, String> fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        fields.forEach((key, value) -> {
            if ("sign".equalsIgnoreCase(key)) {
                payload.put(key, "***");
            } else if ("ticketCode".equalsIgnoreCase(key)) {
                payload.put(key, mask(value));
            } else if ("rawPayload".equalsIgnoreCase(key)) {
                payload.put(key, redactRawPayload(value));
            } else {
                payload.put(key, value);
            }
        });
        return payload;
    }

    private boolean retreatCallback(Map<String, String> fields) {
        return StringUtils.hasText(fields.get("retreatBatchNo"))
                || StringUtils.hasText(fields.get("auditStatus"))
                || positiveText(fields.get("returnNum"))
                || positiveText(fields.get("retreatNum"))
                || positiveText(fields.get("refundNum"));
    }

    private boolean positiveText(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        try {
            return Integer.parseInt(value.trim()) > 0;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private String retreatStatus(String auditStatus) {
        if (!StringUtils.hasText(auditStatus)) {
            return null;
        }
        String normalized = auditStatus.trim().toUpperCase();
        if ("SUCCESS".equals(normalized) || "成功".equals(auditStatus.trim())) {
            return "RETREAT_SUCCESS";
        }
        if ("FAILURE".equals(normalized) || "FAILED".equals(normalized) || "失败".equals(auditStatus.trim())) {
            return "AUDIT_FAILURE";
        }
        return "AUDIT_" + normalized;
    }

    private Map<String, String> standardizedFields(Map<String, String> fields,
                                                   String orderCode,
                                                   String subOrderCode,
                                                   String ticketCode,
                                                   String voucherCode,
                                                   String orderStatus,
                                                   String ticketStatus,
                                                   String status,
                                                   Integer usedNum,
                                                   Integer totalNum,
                                                   Integer returnNum,
                                                   ZhiyoubaoCallbackBusinessType callbackType,
                                                   String rawPayload) {
        Map<String, String> payload = new LinkedHashMap<>();
        fields.forEach((key, value) -> {
            if (!StringUtils.hasText(key) || !StringUtils.hasText(value)) {
                return;
            }
            if ("sign".equalsIgnoreCase(key)) {
                payload.put(key, "***");
            } else if ("rawPayload".equalsIgnoreCase(key)) {
                payload.put(key, redactRawPayload(value));
            } else {
                payload.put(key, value.trim());
            }
        });
        putIfText(payload, "orderCode", orderCode);
        putIfText(payload, "subOrderCode", subOrderCode);
        putIfText(payload, "ticketCode", ticketCode);
        putIfText(payload, "voucherCode", voucherCode);
        putIfText(payload, "orderStatus", orderStatus);
        putIfText(payload, "ticketStatus", ticketStatus);
        putIfText(payload, "status", status);
        if (usedNum != null) {
            payload.put("usedNum", String.valueOf(usedNum));
        }
        if (totalNum != null) {
            payload.put("totalNum", String.valueOf(totalNum));
        }
        if (returnNum != null) {
            payload.put("returnNum", String.valueOf(returnNum));
        }
        payload.put("callbackType", callbackType.code());
        payload.put("callbackTypeDisplay", callbackType.displayName());
        putIfText(payload, "rawPayload", redactRawPayload(rawPayload));
        return payload;
    }

    private void putIfText(Map<String, String> payload, String key, String value) {
        if (StringUtils.hasText(value)) {
            payload.put(key, value.trim());
        }
    }

    private String redactRawPayload(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        return value.replaceAll("(?i)(sign=)[^&\\s]+", "$1***")
                .replaceAll("(?i)(ticketCode=)[^&\\s]+", "$1***");
    }

    private String mask(String value) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= 6) {
            return "***";
        }
        return trimmed.substring(0, 3) + "***" + trimmed.substring(trimmed.length() - 3);
    }

    private String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ZHIYOUBAO_CALLBACK_FIELD_MISSING", message);
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String firstText(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String method(HttpServletRequest request) {
        return request == null || !StringUtils.hasText(request.getMethod())
                ? HttpMethod.POST.name()
                : request.getMethod();
    }
}
