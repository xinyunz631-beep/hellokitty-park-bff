package com.example.hellokitty.thirdparty.client.shenda;

import com.example.hellokitty.thirdparty.config.shenda.ShendaMobileApiProperties;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaConfirmOrderRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaLoginResponse;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaOrderLine;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaReturnGoodsRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaReturnLine;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaTryCalcOrderRequest;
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
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 深大/HS mobileapi 客户端。
 */
@Service
public class ShendaMobileApiClient {

    private static final Logger log = LoggerFactory.getLogger(ShendaMobileApiClient.class);

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ShendaMobileApiProperties properties;

    private final ObjectMapper objectMapper;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final RestClient restClient;

    private final Object tokenMonitor = new Object();

    private volatile CachedToken cachedToken;

    public ShendaMobileApiClient(ShendaMobileApiProperties properties,
                                 ObjectMapper objectMapper,
                                 ThirdPartyApiCallLogRepository callLogRepository) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.callLogRepository = callLogRepository;
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory(properties.getConnectTimeout(), properties.getReadTimeout()))
                .build();
    }

    /**
     * 强制登录并刷新本地 externalLoginKey 缓存。
     */
    public ShendaLoginResponse login() {
        log.info("thirdparty.shenda.login.start");
        ShendaLoginResponse response = doLogin();
        cacheToken(response);
        log.info("thirdparty.shenda.login.success tokenTtl={}", properties.getTokenTtl());
        return response;
    }

    public ShendaMobileApiResponse tryCalcOrder(ShendaTryCalcOrderRequest request) {
        MultiValueMap<String, String> form = orderForm(request.partyId(), request.productLines(),
                request.productStoreId(), request.storeType(), request.productPromoCodeId(),
                request.useActCoin(), request.useCardCoin());
        return postAuthenticated(properties.getEndpoints().getTryCalcOrder(), form);
    }

    public ShendaMobileApiResponse confirmOrder(ShendaConfirmOrderRequest request) {
        MultiValueMap<String, String> form = orderForm(request.partyId(), request.productLines(),
                request.productStoreId(), request.storeType(), request.productPromoCodeId(),
                request.useActCoin(), request.useCardCoin());
        form.add("billNum", requireText(request.billNum(), "深大下单缺少 billNum"));
        return postAuthenticated(properties.getEndpoints().getConfirmOrder(), form);
    }

    public ShendaMobileApiResponse tryCalcReturnGoods(ShendaReturnGoodsRequest request) {
        return postAuthenticated(properties.getEndpoints().getTryCalcReturnGoods(), returnForm(request));
    }

    public ShendaMobileApiResponse confirmReturnGoods(ShendaReturnGoodsRequest request) {
        return postAuthenticated(properties.getEndpoints().getConfirmReturnGoods(), returnForm(request));
    }

    private ShendaLoginResponse doLogin() {
        ensureEnabled();
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("USERNAME", requireText(properties.getUsername(), "深大登录账号未配置"));
        form.add("PASSWORD", requireText(properties.getPassword(), "深大登录密码未配置"));

        Map<String, Object> fields = postForm(properties.getEndpoints().getLogin(), form);
        String externalLoginKey = firstText(asText(fields.get("externalLoginKey")), asText(fields.get("_TOKEN_")));
        if (!StringUtils.hasText(externalLoginKey)) {
            throw new BizException("SHENDA_TOKEN_MISSING", "深大登录未返回 externalLoginKey");
        }
        return new ShendaLoginResponse(asText(fields.get("_TOKEN_")), externalLoginKey, fields);
    }

    private ShendaMobileApiResponse postAuthenticated(String path, MultiValueMap<String, String> form) {
        form.add("externalLoginKey", externalLoginKey());
        Map<String, Object> fields = postForm(path, form);
        return new ShendaMobileApiResponse(fields);
    }

    private Map<String, Object> postForm(String path, MultiValueMap<String, String> form) {
        ensureEnabled();
        URI uri = endpoint(path);
        Instant start = Instant.now();
        Map<String, Object> requestPayload = shendaRequestPayload(form);
        // 只记录路径、字段名和耗时，避免日志泄露账号、密码、token 和完整表单值。
        log.info("thirdparty.shenda.http.start path={} formKeys={}", path, form.keySet());
        try {
            String responseBody = restClient.post()
                    .uri(uri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(String.class);
            Map<String, Object> fields = parseJsonObject(responseBody);
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    "SHENDA",
                    shendaOperation(path),
                    path,
                    "POST",
                    shendaBusinessOrderNo(form),
                    requestPayload,
                    sanitizeMap(fields),
                    null,
                    "SUCCESS",
                    asText(fields.get("code")),
                    null,
                    null,
                    elapsedMs
            ));
            log.info("thirdparty.shenda.http.success path={} elapsedMs={} responseKeys={}",
                    path, elapsedMs, fields.keySet());
            return fields;
        } catch (RuntimeException exception) {
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    "SHENDA",
                    shendaOperation(path),
                    path,
                    "POST",
                    shendaBusinessOrderNo(form),
                    requestPayload,
                    null,
                    null,
                    "FAILED",
                    null,
                    exception.getClass().getSimpleName(),
                    exception.getMessage(),
                    elapsedMs
            ));
            log.warn("thirdparty.shenda.http.failed path={} elapsedMs={} error={}",
                    path, elapsedMs, exception.getMessage(), exception);
            throw exception;
        }
    }

    private Map<String, Object> shendaRequestPayload(MultiValueMap<String, String> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        form.forEach((key, values) -> payload.put(key, sensitiveKey(key) ? "***" : values));
        return payload;
    }

    private Map<String, Object> sanitizeMap(Map<String, Object> fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        fields.forEach((key, value) -> payload.put(key, sensitiveKey(key) ? "***" : value));
        return payload;
    }

    private String shendaOperation(String path) {
        ShendaMobileApiProperties.Endpoints endpoints = properties.getEndpoints();
        if (path.equals(endpoints.getLogin())) {
            return "login";
        }
        if (path.equals(endpoints.getTryCalcOrder())) {
            return "tryCalcOrder";
        }
        if (path.equals(endpoints.getConfirmOrder())) {
            return "confirmOrder";
        }
        if (path.equals(endpoints.getTryCalcReturnGoods())) {
            return "tryCalcReturn";
        }
        if (path.equals(endpoints.getConfirmReturnGoods())) {
            return "confirmReturn";
        }
        return path;
    }

    private String shendaBusinessOrderNo(MultiValueMap<String, String> form) {
        String billNum = form.getFirst("billNum");
        if (StringUtils.hasText(billNum)) {
            return billNum;
        }
        return form.getFirst("orderId");
    }

    private static boolean sensitiveKey(String key) {
        String normalizedKey = key == null ? "" : key.toLowerCase();
        return normalizedKey.contains("password")
                || normalizedKey.contains("token")
                || normalizedKey.contains("login")
                || normalizedKey.contains("key");
    }

    private MultiValueMap<String, String> orderForm(String partyId, List<ShendaOrderLine> productLines,
                                                   String productStoreId, String storeType,
                                                   String productPromoCodeId, BigDecimal useActCoin,
                                                   BigDecimal useCardCoin) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("partyId", requireText(partyId, "深大订单缺少会员 ID"));
        form.add("productInfo", orderProductInfo(productLines));
        form.add("productStoreId", requireText(productStoreId, "深大订单缺少店铺 ID"));
        form.add("storeType", requireText(storeType, "深大订单缺少店铺类型"));
        form.add("productPromoCodeId", blankToEmpty(productPromoCodeId));
        form.add("useActCoin", money(useActCoin));
        form.add("useCardCoin", money(useCardCoin));
        return form;
    }

    private MultiValueMap<String, String> returnForm(ShendaReturnGoodsRequest request) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("orderId", requireText(request.orderId(), "深大退货缺少订单号"));
        form.add("productInfo", returnProductInfo(request.productLines()));
        return form;
    }

    private String externalLoginKey() {
        CachedToken token = cachedToken;
        Instant now = Instant.now();
        if (token != null && token.expiresAt().isAfter(now)) {
            return token.externalLoginKey();
        }
        synchronized (tokenMonitor) {
            token = cachedToken;
            if (token != null && token.expiresAt().isAfter(now)) {
                return token.externalLoginKey();
            }
            log.info("thirdparty.shenda.token.refresh");
            return login().externalLoginKey();
        }
    }

    private void cacheToken(ShendaLoginResponse response) {
        Duration ttl = properties.getTokenTtl() == null ? Duration.ofMinutes(25) : properties.getTokenTtl();
        cachedToken = new CachedToken(response.externalLoginKey(), Instant.now().plus(ttl));
    }

    private String orderProductInfo(List<ShendaOrderLine> lines) {
        return requireLines(lines, "深大订单商品行不能为空").stream()
                .map(line -> String.join(",",
                        requireText(line.productId(), "深大订单商品行缺少商品 ID"),
                        requirePositive(line.quantity(), "深大订单商品数量必须大于 0"),
                        money(Objects.requireNonNull(line.unitPrice(), "深大订单商品行缺少单价")),
                        requireText(line.rowNo(), "深大订单商品行缺少行号")
                ))
                .collect(Collectors.joining("@@"));
    }

    private String returnProductInfo(List<ShendaReturnLine> lines) {
        return requireLines(lines, "深大退货商品行不能为空").stream()
                .map(line -> String.join(",",
                        requireText(line.productId(), "深大退货商品行缺少商品 ID"),
                        requirePositive(line.quantity(), "深大退货商品数量必须大于 0"),
                        requireText(line.rowNo(), "深大退货商品行缺少行号")
                ))
                .collect(Collectors.joining("@@"));
    }

    private Map<String, Object> parseJsonObject(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            throw new BizException("SHENDA_EMPTY_RESPONSE", "深大接口返回为空");
        }
        try {
            Map<String, Object> fields = objectMapper.readValue(responseBody, MAP_TYPE);
            return new LinkedHashMap<>(fields);
        } catch (JacksonException exception) {
            throw new BizException("SHENDA_RESPONSE_INVALID", "深大接口返回格式不正确");
        }
    }

    private URI endpoint(String path) {
        String baseUrl = requireText(properties.getBaseUrl(), "深大接口 base-url 未配置");
        return UriComponentsBuilder.fromUriString(baseUrl)
                .path(requireText(path, "深大接口路径未配置"))
                .build()
                .toUri();
    }

    private void ensureEnabled() {
        if (!properties.isEnabled()) {
            throw new BizException("SHENDA_API_DISABLED", "深大接口未启用");
        }
    }

    private SimpleClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout);
        requestFactory.setReadTimeout(readTimeout == null ? Duration.ofSeconds(10) : readTimeout);
        return requestFactory;
    }

    private static String money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).stripTrailingZeros().toPlainString();
    }

    private static String firstText(String first, String second) {
        return StringUtils.hasText(first) ? first : second;
    }

    private static String asText(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String blankToEmpty(String value) {
        return StringUtils.hasText(value) ? value : "";
    }

    private static String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("SHENDA_REQUEST_INVALID", message);
        }
        return value;
    }

    private static String requirePositive(Integer value, String message) {
        if (value == null || value <= 0) {
            throw new BizException("SHENDA_REQUEST_INVALID", message);
        }
        return String.valueOf(value);
    }

    private static <T> List<T> requireLines(List<T> lines, String message) {
        if (lines == null || lines.isEmpty()) {
            throw new BizException("SHENDA_REQUEST_INVALID", message);
        }
        return lines;
    }

    private record CachedToken(String externalLoginKey, Instant expiresAt) {
    }
}
