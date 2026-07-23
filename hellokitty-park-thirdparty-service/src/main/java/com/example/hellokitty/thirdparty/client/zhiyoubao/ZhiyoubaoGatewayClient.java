package com.example.hellokitty.thirdparty.client.zhiyoubao;

import com.example.hellokitty.thirdparty.config.zhiyoubao.ZhiyoubaoApiProperties;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoCredential;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoReturnTicketItem;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoReturnTicketRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoSendCodeRequest;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoTicketOrder;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoVerifyCouponRequest;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;

import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 智游宝/票务宝 XML 网关客户端。
 */
@Service
public class ZhiyoubaoGatewayClient {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoGatewayClient.class);

    public static final String SEND_CODE_REQ = "SEND_CODE_REQ";

    public static final String CHECK_STATUS_QUERY_REQ = "CHECK_STATUS_QUERY_REQ";

    private static final String DEFAULT_VERIFY_PAYLOAD_TEMPLATE =
            "<orderRequest><order><orderCode>${couponCode}</orderCode></order></orderRequest>";

    public static final String SEND_CODE_CANCEL_NEW_REQ = "SEND_CODE_CANCEL_NEW_REQ";

    public static final String SEND_CODE_IMG_REQ = "SEND_CODE_IMG_REQ";

    public static final String QUERY_IMG_URL_REQ = "QUERY_IMG_URL_REQ";

    public static final String QUERY_SHORT_IMG_URL_REQ = "QUERY_SHORT_IMG_URL_REQ";

    public static final String SEND_SM_REQ = "SEND_SM_REQ";

    public static final String SEND_MMS_REQ = "SEND_MMS_REQ";

    public static final String RETURN_TICKET_NUM_NEW_REQ = "RETURN_TICKET_NUM_NEW_REQ";

    public static final String BATCH_RETURN_TICKET_NUM_NEW_REQ = "BATCH_RETURN_TICKET_NUM_NEW_REQ";

    public static final String QUERY_ORDER_REQ = "QUERY_ORDER_REQ";

    public static final String SM_REQ = "SM_REQ";

    public static final String QUERY_SUB_ORDER_CHECK_RECORD_REQ = "QUERY_SUB_ORDER_CHECK_RECORD_REQ";

    public static final String CANCEL_SPOT_ORDER_REQ = "CANCEL_SPOT_ORDER_REQ";

    public static final String QUERY_RETREAT_STATUS_REQ = "QUERY_RETREAT_STATUS_REQ";

    private static final DateTimeFormatter REQUEST_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Pattern BUSINESS_ORDER_PATTERN = Pattern.compile(
            "<(orderCode|retreatBatchNo)>([^<]*)</\\1>"
    );

    private final ZhiyoubaoApiProperties properties;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final RestClient restClient;

    public ZhiyoubaoGatewayClient(ZhiyoubaoApiProperties properties,
                                  ThirdPartyApiCallLogRepository callLogRepository) {
        this.properties = properties;
        this.callLogRepository = callLogRepository;
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory(properties.getConnectTimeout(), properties.getReadTimeout()))
                .build();
    }

    public ZhiyoubaoGatewayResponse sendRawXml(String xmlMsg) {
        return sendRawXml(xmlMsg, "RAW_XML");
    }

    private ZhiyoubaoGatewayResponse sendRawXml(String xmlMsg, String transactionName) {
        ensureConfigured();
        String xml = requireText(xmlMsg, "智游宝 xmlMsg 不能为空");
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("xmlMsg", xml);
        form.add("sign", signXmlMessage(xml));

        Instant start = Instant.now();
        // 文件日志只记录脱敏后的请求/返回摘要，避免泄露身份证、手机号、私钥和 XML 原文。
        log.info("thirdparty.zhiyoubao.http.start transaction={} xmlSize={}", transactionName, xml.length());
        String responseBody = null;
        Map<String, Object> requestPayload = zhiyoubaoRequestPayload(transactionName, xml);
        log.info("thirdparty.zhiyoubao.http.request transaction={} requestPayload={}",
                transactionName, requestPayload);
        try {
            responseBody = restClient.post()
                    .uri(URI.create(requireText(properties.getGatewayUrl(), "智游宝网关地址未配置")))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .exchange((request, response) -> {
                        String body = StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);
                        if (response.getStatusCode().isError()) {
                            throw new BizException(
                                    "ZHIYOUBAO_HTTP_FAILED",
                                    "智游宝接口HTTP状态异常: " + response.getStatusCode().value()
                            );
                        }
                        return body;
                    });
            ZhiyoubaoGatewayResponse response = parseResponse(responseBody);
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            Map<String, Object> responsePayload = sanitizeResponse(response);
            String redactedResponseBody = redactXml(response.rawXml());
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    "ZHIYOUBAO",
                    transactionName,
                    properties.getGatewayUrl(),
                    "POST",
                    businessOrderNo(xml),
                    requestPayload,
                    responsePayload,
                    redactedResponseBody,
                    "SUCCESS",
                    response.code(),
                    null,
                    null,
                    elapsedMs
            ));
            log.info("thirdparty.zhiyoubao.http.success transaction={} code={} elapsedMs={}",
                    transactionName, response.code(), elapsedMs);
            log.info("thirdparty.zhiyoubao.http.response transaction={} responsePayload={} responseBody={}",
                    transactionName, responsePayload, redactedResponseBody);
            return response;
        } catch (RuntimeException exception) {
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            String redactedResponseBody = redactXml(responseBody);
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    "ZHIYOUBAO",
                    transactionName,
                    properties.getGatewayUrl(),
                    "POST",
                    businessOrderNo(xml),
                    requestPayload,
                    null,
                    redactedResponseBody,
                    "FAILED",
                    null,
                    exception.getClass().getSimpleName(),
                    exception.getMessage(),
                    elapsedMs
            ));
            log.error("thirdparty.zhiyoubao.http.failed transaction={} elapsedMs={} error={}",
                    transactionName,
                    elapsedMs,
                    exception.getMessage(),
                    exception);
            log.info("thirdparty.zhiyoubao.http.failed.payload transaction={} requestPayload={} responseBody={}",
                    transactionName, requestPayload, redactedResponseBody);
            throw exception;
        }
    }

    private Map<String, Object> zhiyoubaoRequestPayload(String transactionName, String xml) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("transactionName", transactionName);
        payload.put("gatewayUrl", properties.getGatewayUrl());
        payload.put("xmlSize", xml.length());
        payload.put("xmlMsg", redactXml(xml));
        payload.put("sign", "***");
        return payload;
    }

    private Map<String, Object> sanitizeFields(Map<String, String> fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (fields != null) {
            fields.forEach((key, value) -> payload.put(key, sensitiveField(key) ? "***" : value));
        }
        return payload;
    }

    private Map<String, Object> sanitizeResponse(ZhiyoubaoGatewayResponse response) {
        Map<String, Object> payload = sanitizeFields(response.fields());
        if (!response.ticketOrdersOrEmpty().isEmpty()) {
            payload.put("ticketOrders", response.ticketOrdersOrEmpty().stream()
                    .map(this::sanitizeFields)
                    .toList());
        }
        if (!response.scenicOrdersOrEmpty().isEmpty()) {
            payload.put("scenicOrders", response.scenicOrdersOrEmpty().stream()
                    .map(this::sanitizeFields)
                    .toList());
        }
        return payload;
    }

    private String businessOrderNo(String xml) {
        Matcher matcher = BUSINESS_ORDER_PATTERN.matcher(xml);
        if (matcher.find()) {
            return matcher.group(2);
        }
        return "";
    }

    private static String redactXml(String xml) {
        if (!StringUtils.hasText(xml)) {
            return xml;
        }
        return xml.replaceAll(
                "(?s)<(certificateNo|linkName|linkMobile|tel|userName|corpCode|couponCode|ticketCode|checkCode|orderCode)>.*?</\\1>",
                "<$1>***</$1>"
        );
    }

    private static boolean sensitiveField(String fieldName) {
        String normalized = fieldName == null ? "" : fieldName.toLowerCase();
        return normalized.contains("certificate")
                || normalized.contains("linkname")
                || normalized.contains("mobile")
                || normalized.contains("tel")
                || normalized.contains("username")
                || normalized.contains("couponcode")
                || normalized.contains("ticketcode")
                || normalized.contains("checkcode")
                || normalized.contains("sign");
    }

    public ZhiyoubaoGatewayResponse send(ZhiyoubaoGatewayRequest request) {
        String transactionName = requireText(request.transactionName(), "智游宝交易名不能为空");
        String xml = envelope(
                transactionName,
                request.payloadXml()
        );
        return sendRawXml(xml, transactionName);
    }

    public ZhiyoubaoGatewayResponse sendCode(ZhiyoubaoSendCodeRequest request) {
        return send(new ZhiyoubaoGatewayRequest(SEND_CODE_REQ, orderPayload(request)));
    }

    public ZhiyoubaoGatewayResponse queryCheckStatus(String orderCode) {
        return send(new ZhiyoubaoGatewayRequest(CHECK_STATUS_QUERY_REQ, orderCodePayload(orderCode)));
    }

    public ZhiyoubaoGatewayResponse cancelOrder(String orderCode) {
        return send(new ZhiyoubaoGatewayRequest(SEND_CODE_CANCEL_NEW_REQ, orderCodePayload(orderCode)));
    }

    public ZhiyoubaoGatewayResponse queryCodeImage(String orderCode) {
        return send(new ZhiyoubaoGatewayRequest(SEND_CODE_IMG_REQ, orderCodePayload(orderCode)));
    }

    public ZhiyoubaoGatewayResponse queryImgUrl(String orderCode) {
        return send(new ZhiyoubaoGatewayRequest(QUERY_IMG_URL_REQ, orderCodePayload(orderCode)));
    }

    public ZhiyoubaoGatewayResponse queryShortImgUrl(String orderCode) {
        return send(new ZhiyoubaoGatewayRequest(QUERY_SHORT_IMG_URL_REQ, orderCodePayload(orderCode)));
    }

    public ZhiyoubaoGatewayResponse sendSms(String orderCode, String templateCode) {
        return send(new ZhiyoubaoGatewayRequest(SEND_SM_REQ, orderCodeWithTemplatePayload(orderCode, templateCode)));
    }

    public ZhiyoubaoGatewayResponse sendMms(String orderCode, String templateCode) {
        return send(new ZhiyoubaoGatewayRequest(SEND_MMS_REQ, orderCodeWithTemplatePayload(orderCode, templateCode)));
    }

    public ZhiyoubaoGatewayResponse returnTicket(ZhiyoubaoReturnTicketRequest request) {
        String payload = tags("orderRequest",
                tags("returnTicket",
                        tag("orderCode", requireText(request.orderCode(), "智游宝退票缺少子订单号"))
                                + tag("returnNum", positive(request.returnNum(), "智游宝退票数量必须大于 0"))
                                + tag("thirdReturnCode", request.thirdReturnCode())
                )
        );
        return send(new ZhiyoubaoGatewayRequest(RETURN_TICKET_NUM_NEW_REQ, payload));
    }

    public ZhiyoubaoGatewayResponse batchReturnTickets(List<ZhiyoubaoReturnTicketItem> items) {
        if (items == null || items.isEmpty()) {
            throw new BizException("ZHIYOUBAO_REQUEST_INVALID", "智游宝批量退票明细不能为空");
        }
        String returnTickets = items.stream()
                .map(item -> tags("returnTicket",
                        tag("orderCode", requireText(item.orderCode(), "智游宝批量退票缺少子订单号"))
                                + tag("returnNum",
                                        positive(item.returnNum(), "智游宝批量退票数量必须大于 0"))
                ))
                .collect(Collectors.joining());
        return send(new ZhiyoubaoGatewayRequest(BATCH_RETURN_TICKET_NUM_NEW_REQ,
                tags("orderRequest", tags("returnTickets", returnTickets))));
    }

    public ZhiyoubaoGatewayResponse queryOrder(String orderCode) {
        return send(new ZhiyoubaoGatewayRequest(QUERY_ORDER_REQ, orderCodePayload(orderCode)));
    }

    public ZhiyoubaoGatewayResponse sendCustomSms(String mobile, String message) {
        String payload = tags("sm",
                tag("tel", requireText(mobile, "智游宝自定义短信缺少手机号"))
                        + tag("msg", requireText(message, "智游宝自定义短信缺少内容"))
        );
        return send(new ZhiyoubaoGatewayRequest(SM_REQ, payload));
    }

    public ZhiyoubaoGatewayResponse querySubOrderCheckRecord(String subOrderCode) {
        return send(new ZhiyoubaoGatewayRequest(QUERY_SUB_ORDER_CHECK_RECORD_REQ, orderCodePayload(subOrderCode)));
    }

    public ZhiyoubaoGatewayResponse cancelSpotOrder(String orderCode) {
        return send(new ZhiyoubaoGatewayRequest(CANCEL_SPOT_ORDER_REQ, orderCodePayload(orderCode)));
    }

    public ZhiyoubaoGatewayResponse queryRetreatStatus(String retreatBatchNo) {
        String payload = tags("orderRequest",
                tags("order",
                        tag("retreatBatchNo",
                                requireText(retreatBatchNo, "智游宝退票情况查询缺少退票批次号"))
                )
        );
        return send(new ZhiyoubaoGatewayRequest(QUERY_RETREAT_STATUS_REQ, payload));
    }

    /**
     * 使用智游宝发码验码指南中的交易模板验证电子券。
     */
    public ZhiyoubaoGatewayResponse verifyCoupon(ZhiyoubaoVerifyCouponRequest request) {
        String transactionName = requireText(
                defaultText(properties.getVerification().getTransactionName(), CHECK_STATUS_QUERY_REQ),
                "智游宝核销交易名未配置"
        );
        String template = requireText(
                defaultText(properties.getVerification().getPayloadTemplate(), DEFAULT_VERIFY_PAYLOAD_TEMPLATE),
                "智游宝核销 XML 模板未配置"
        );
        if (!template.contains("${couponCode}")) {
            throw new BizException(
                    "ZHIYOUBAO_VERIFY_TEMPLATE_INVALID",
                    "智游宝核销 XML 模板必须包含 ${couponCode}"
            );
        }
        String deviceNo = requireText(request.deviceNo(), "智游宝核销设备编号不能为空");
        String payload = template
                .replace("${couponCode}", escape(requireText(request.couponCode(), "智游宝核销券码不能为空")))
                .replace("${deviceNo}", escape(deviceNo))
                .replace("${deviceCode}", escape(deviceNo))
                .replace("${terminalNo}", escape(deviceNo));
        ZhiyoubaoGatewayResponse response = send(new ZhiyoubaoGatewayRequest(transactionName, payload));
        return normalizeVerificationResponse(response);
    }

    public String signXmlMessage(String xmlMsg) {
        ensureConfigured();
        return md5Hex("xmlMsg=" + xmlMsg + requireText(properties.getPrivateKey(), "智游宝私钥未配置"));
    }

    public boolean verifyCallbackOrderSign(String orderParamName, String orderCode, String sign) {
        String content = requireText(orderParamName, "智游宝回调订单参数名不能为空")
                + "="
                + requireText(orderCode, "智游宝回调订单号不能为空")
                + requireText(properties.getPrivateKey(), "智游宝私钥未配置");
        return md5Hex(content).equalsIgnoreCase(sign);
    }

    public boolean verifyCallbackRetreatSign(String orderCode, String sign) {
        String content = requireText(orderCode, "智游宝退票回调订单号不能为空")
                + requireText(properties.getPrivateKey(), "智游宝私钥未配置");
        return md5Hex(content).equalsIgnoreCase(sign);
    }

    private String envelope(String transactionName, String payloadXml) {
        ensureConfigured();
        return tags("PWBRequest",
                tag("transactionName", transactionName)
                        + tags("header",
                        tag("application", requireText(properties.getApplication(), "智游宝 application 未配置"))
                                + tag("requestTime", REQUEST_TIME_FORMATTER.format(LocalDateTime.now()))
                )
                        + tags("identityInfo",
                        tag("corpCode", requireText(properties.getCorpCode(), "智游宝企业码未配置"))
                                + tag("userName", requireText(properties.getUsername(), "智游宝用户名未配置"))
                )
                        + blankToEmpty(payloadXml)
        );
    }

    private String orderPayload(ZhiyoubaoSendCodeRequest request) {
        if (request.ticketOrders() == null || request.ticketOrders().isEmpty()) {
            throw new BizException("ZHIYOUBAO_REQUEST_INVALID", "智游宝下单子订单不能为空");
        }
        String ticketOrders = request.ticketOrders().stream()
                .map(this::ticketOrderXml)
                .collect(Collectors.joining());
        String order = tag("certificateNo", requireText(request.certificateNo(), "智游宝下单缺少身份证号"))
                + tag("linkName", requireText(request.linkName(), "智游宝下单缺少联系人"))
                + tag("linkMobile", requireText(request.linkMobile(), "智游宝下单缺少联系电话"))
                + tag("orderCode", requireText(request.orderCode(), "智游宝下单缺少订单编码"))
                + tag("orderPrice", money(request.orderPrice()))
                + tag("groupNo", request.groupNo())
                + tag("payMethod", request.payMethod())
                + tag("callbackUrl", requireText(
                        defaultText(request.callbackUrl(), properties.getOrderStatusCallbackUrl()),
                        "智游宝下单缺少订单状态回调地址"
                ))
                + tags("ticketOrders", ticketOrders);
        return tags("orderRequest", tags("order", order));
    }

    private String ticketOrderXml(ZhiyoubaoTicketOrder ticketOrder) {
        return tags("ticketOrder",
                tag("orderCode", requireText(ticketOrder.orderCode(), "智游宝子订单缺少编码"))
                        + credentialsXml(ticketOrder.credentials())
                        + tag("price", money(ticketOrder.price()))
                        + tag("quantity", positive(ticketOrder.quantity(), "智游宝票数量必须大于 0"))
                        + tag("totalPrice", money(ticketOrder.totalPrice()))
                        + tag("occDate",
                                ticketOrder.occurrenceDate() == null ? "" : ticketOrder.occurrenceDate().toString())
                        + tag("goodsCode", requireText(ticketOrder.goodsCode(), "智游宝子订单缺少商品编码"))
                        + tag("goodsName", requireText(ticketOrder.goodsName(), "智游宝子订单缺少商品名称"))
                        + tag("remark", ticketOrder.remark())
        );
    }

    private String credentialsXml(List<ZhiyoubaoCredential> credentials) {
        if (credentials == null || credentials.isEmpty()) {
            return "";
        }
        String body = credentials.stream()
                .filter(credential -> credential != null && StringUtils.hasText(credential.id()))
                .map(credential -> tags("credential",
                        tag("name", requireText(credential.name(), "智游宝实名游玩人姓名不能为空"))
                                + tag("idType", defaultText(credential.idType(), "id"))
                                + tag("id", requireText(credential.id(), "智游宝实名游玩人证件号不能为空"))
                ))
                .collect(Collectors.joining());
        if (!StringUtils.hasText(body)) {
            return "";
        }
        return tags("credentials", body);
    }

    private String orderCodePayload(String orderCode) {
        return tags("orderRequest",
                tags("order",
                        tag("orderCode", requireText(orderCode, "智游宝订单号不能为空"))
                )
        );
    }

    private String orderCodeWithTemplatePayload(String orderCode, String templateCode) {
        String templatePayload = StringUtils.hasText(templateCode)
                ? tag("tplCode", templateCode)
                : "";
        return tags("orderRequest",
                tags("order",
                        tag("orderCode", requireText(orderCode, "智游宝订单号不能为空"))
                                + templatePayload
                )
        );
    }

    ZhiyoubaoGatewayResponse parseResponse(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            throw new BizException("ZHIYOUBAO_EMPTY_RESPONSE", "智游宝接口返回为空");
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document document = factory.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(responseBody)));
            Element root = document.getDocumentElement();
            Map<String, String> fields = new LinkedHashMap<>();
            collectLeafFields(root, fields);
            List<Map<String, String>> ticketOrders = collectRepeatedLeafFields(document, "ticketOrder");
            List<Map<String, String>> scenicOrders = collectRepeatedLeafFields(document, "scenicOrder");
            return new ZhiyoubaoGatewayResponse(
                    fields.getOrDefault("transactionName", ""),
                    fields.getOrDefault("code", ""),
                    fields.getOrDefault("description", ""),
                    responseBody,
                    fields,
                    ticketOrders,
                    scenicOrders
            );
        } catch (Exception exception) {
            throw new BizException("ZHIYOUBAO_RESPONSE_INVALID", "智游宝接口返回 XML 格式不正确");
        }
    }

    private ZhiyoubaoGatewayResponse normalizeVerificationResponse(ZhiyoubaoGatewayResponse response) {
        if (response == null || !response.success()) {
            return response;
        }
        Map<String, String> fields = response.fields() == null ? Map.of() : response.fields();
        String checkStatus = blankToEmpty(fields.get("checkStatus")).trim();
        if ("checked".equalsIgnoreCase(checkStatus) || checkQuantityCompleted(fields)) {
            return new ZhiyoubaoGatewayResponse(
                    response.transactionName(),
                    "ZHIYOUBAO_COUPON_ALREADY_CHECKED",
                    "该券已在智游宝完成核销",
                    response.rawXml(),
                    fields
            );
        }
        return response;
    }

    private boolean checkQuantityCompleted(Map<String, String> fields) {
        int needCheckNum = parseNonNegativeInt(fields.get("needCheckNum"));
        int alreadyCheckNum = parseNonNegativeInt(fields.get("alreadyCheckNum"));
        return needCheckNum > 0 && alreadyCheckNum >= needCheckNum;
    }

    private int parseNonNegativeInt(String value) {
        if (!StringUtils.hasText(value)) {
            return -1;
        }
        try {
            return Math.max(Integer.parseInt(value.trim()), 0);
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private void collectLeafFields(Node node, Map<String, String> fields) {
        if (node.getNodeType() == Node.ELEMENT_NODE && leaf(node)) {
            fields.put(node.getNodeName(), node.getTextContent());
        }
        for (int index = 0; index < node.getChildNodes().getLength(); index++) {
            collectLeafFields(node.getChildNodes().item(index), fields);
        }
    }

    private List<Map<String, String>> collectRepeatedLeafFields(Document document, String elementName) {
        List<Map<String, String>> groups = new ArrayList<>();
        for (int index = 0; index < document.getElementsByTagName(elementName).getLength(); index++) {
            Map<String, String> fields = new LinkedHashMap<>();
            collectLeafFields(document.getElementsByTagName(elementName).item(index), fields);
            groups.add(fields);
        }
        return groups;
    }

    private boolean leaf(Node node) {
        for (int index = 0; index < node.getChildNodes().getLength(); index++) {
            if (node.getChildNodes().item(index).getNodeType() == Node.ELEMENT_NODE) {
                return false;
            }
        }
        return true;
    }

    private void ensureConfigured() {
        if (!properties.isEnabled()) {
            throw new BizException("ZHIYOUBAO_API_DISABLED", "智游宝接口未启用");
        }
        requireText(properties.getGatewayUrl(), "智游宝网关地址未配置");
        requireText(properties.getCorpCode(), "智游宝企业码未配置");
        requireText(properties.getUsername(), "智游宝用户名未配置");
        requireText(properties.getPrivateKey(), "智游宝私钥未配置");
    }

    private SimpleClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout);
        requestFactory.setReadTimeout(readTimeout == null ? Duration.ofSeconds(10) : readTimeout);
        return requestFactory;
    }

    private String md5Hex(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8))).toLowerCase();
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("ZHIYOUBAO_SIGN_FAILED", "生成智游宝签名失败");
        }
    }

    private static String tags(String name, String content) {
        return "<" + name + ">" + blankToEmpty(content) + "</" + name + ">";
    }

    private static String tag(String name, Object value) {
        return tags(name, escape(blankToEmpty(value == null ? "" : String.valueOf(value))));
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static String money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).stripTrailingZeros().toPlainString();
    }

    private static String positive(Integer value, String message) {
        if (value == null || value <= 0) {
            throw new BizException("ZHIYOUBAO_REQUEST_INVALID", message);
        }
        return String.valueOf(value);
    }

    private static String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ZHIYOUBAO_REQUEST_INVALID", message);
        }
        return value;
    }

    private static String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value : defaultValue;
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value;
    }
}
