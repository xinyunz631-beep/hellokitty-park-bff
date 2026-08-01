package com.example.hellokitty.thirdparty.client.zhiyoubao;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.config.zhiyoubao.ZhiyoubaoApiProperties;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoCodeImageItem;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoCodeImagesResponse;
import com.example.hellokitty.thirdparty.dto.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通过智游宝短链/长链展示页解析全部入园二维码图片。
 */
@Service
public class ZhiyoubaoShortLinkCodeImageService {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoShortLinkCodeImageService.class);

    private static final Pattern SCENIC_BUTTON_PATTERN = Pattern.compile(
            "<div\\s+class=\"swiper-slide\\s+btn-scenic\"\\s+data-id=\"([^\"]+)\"\\s+"
                    + "data-gmcode=\"([^\"]+)\">\\s*([^<]*?)\\s*(?:<|$)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    private final ZhiyoubaoGatewayClient gatewayClient;

    private final ZhiyoubaoApiProperties properties;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final ObjectMapper objectMapper;

    private final RestClient pageRestClient;

    public ZhiyoubaoShortLinkCodeImageService(
            ZhiyoubaoGatewayClient gatewayClient,
            ZhiyoubaoApiProperties properties,
            ThirdPartyApiCallLogRepository callLogRepository,
            ObjectMapper objectMapper
    ) {
        this.gatewayClient = gatewayClient;
        this.properties = properties;
        this.callLogRepository = callLogRepository;
        this.objectMapper = objectMapper;
        Duration connectTimeout = properties.getConnectTimeout() == null
                ? Duration.ofSeconds(3)
                : properties.getConnectTimeout();
        Duration readTimeout = properties.getReadTimeout() == null
                ? Duration.ofSeconds(10)
                : properties.getReadTimeout();
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.pageRestClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * 查询智游宝主订单对应展示页上的全部入园码图片。
     */
    public ZhiyoubaoCodeImagesResponse queryCodeImages(String orderCode) {
        String normalizedOrderCode = requireText(orderCode, "智游宝订单号不能为空");
        Instant start = Instant.now();
        String shortUrl = "";
        String pageUrl = "";
        List<ZhiyoubaoCodeImageItem> items = List.of();
        RuntimeException failure = null;
        try {
            shortUrl = queryImageUrl(normalizedOrderCode, ZhiyoubaoGatewayClient.QUERY_SHORT_IMG_URL_REQ);
            pageUrl = queryImageUrl(normalizedOrderCode, ZhiyoubaoGatewayClient.QUERY_IMG_URL_REQ);
            String htmlSource = StringUtils.hasText(pageUrl) ? pageUrl : shortUrl;
            if (!StringUtils.hasText(htmlSource)) {
                throw new BizException("ZHIYOUBAO_CODE_PAGE_URL_EMPTY", "智游宝未返回二维码展示页链接");
            }
            if (!StringUtils.hasText(pageUrl)) {
                pageUrl = htmlSource;
            }
            String html = fetchText(htmlSource, pageUrl);
            List<ScenicButton> buttons = parseScenicButtons(html);
            if (buttons.isEmpty()) {
                throw new BizException("ZHIYOUBAO_CODE_PAGE_EMPTY", "智游宝二维码展示页未解析到入园码");
            }
            String origin = originOf(pageUrl);
            List<ZhiyoubaoCodeImageItem> parsed = new ArrayList<>();
            // 同一 scenic 按钮下 searchData.result 可能返回多张入园码（同商品买多张）。
            for (ScenicButton button : buttons) {
                for (ZhiyoubaoCodeImageItem item : fetchCodeImageItems(origin, pageUrl, button)) {
                    if (item != null && StringUtils.hasText(item.codeImage())
                            && !containsAssistCheckNo(parsed, item.assistCheckNo())) {
                        parsed.add(item);
                    }
                }
            }
            if (parsed.isEmpty()) {
                throw new BizException("ZHIYOUBAO_CODE_IMAGE_EMPTY", "智游宝二维码展示页未返回可用入园码图片");
            }
            items = List.copyOf(parsed);
            return new ZhiyoubaoCodeImagesResponse(normalizedOrderCode, shortUrl, pageUrl, items);
        } catch (RuntimeException exception) {
            failure = exception;
            throw exception;
        } finally {
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            Map<String, Object> requestPayload = new LinkedHashMap<>();
            requestPayload.put("orderCode", normalizedOrderCode);
            Map<String, Object> responsePayload = new LinkedHashMap<>();
            responsePayload.put("shortUrl", blankToEmpty(shortUrl));
            responsePayload.put("pageUrl", blankToEmpty(pageUrl));
            responsePayload.put("itemCount", items.size());
            List<Map<String, Object>> itemSummaries = new ArrayList<>();
            for (ZhiyoubaoCodeImageItem item : items) {
                Map<String, Object> summary = new LinkedHashMap<>();
                summary.put("title", blankToEmpty(item.title()));
                summary.put("orderDetailId", blankToEmpty(item.orderDetailId()));
                summary.put("assistCheckNo", blankToEmpty(item.assistCheckNo()));
                summary.put("checkStatus", blankToEmpty(item.checkStatus()));
                summary.put("codeImageLength", item.codeImage() == null ? 0 : item.codeImage().length());
                itemSummaries.add(summary);
            }
            responsePayload.put("items", itemSummaries);
            // 不落库 base64 原文，只保留摘要，避免 call log 膨胀和敏感图泄露。
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    "ZHIYOUBAO",
                    "QUERY_SHORT_LINK_CODE_IMAGES",
                    blankToEmpty(pageUrl),
                    "GET",
                    normalizedOrderCode,
                    requestPayload,
                    responsePayload,
                    null,
                    failure == null ? "SUCCESS" : "FAILED",
                    failure == null ? "0" : null,
                    failure == null ? null : failure.getClass().getSimpleName(),
                    failure == null ? null : failure.getMessage(),
                    elapsedMs
            ));
            if (failure == null) {
                log.info("thirdparty.zhiyoubao.shortlink.codes.success orderCode={} itemCount={} elapsedMs={}",
                        normalizedOrderCode, items.size(), elapsedMs);
            } else {
                log.warn("thirdparty.zhiyoubao.shortlink.codes.failed orderCode={} elapsedMs={} error={}",
                        normalizedOrderCode, elapsedMs, failure.getMessage());
            }
        }
    }

    private String queryImageUrl(String orderCode, String transactionName) {
        ZhiyoubaoGatewayResponse response = ZhiyoubaoGatewayClient.QUERY_SHORT_IMG_URL_REQ.equals(transactionName)
                ? gatewayClient.queryShortImgUrl(orderCode)
                : gatewayClient.queryImgUrl(orderCode);
        if (response == null || !response.success()) {
            return "";
        }
        return blankToEmpty(response.fields() == null ? null : response.fields().get("img"));
    }

    private List<ZhiyoubaoCodeImageItem> fetchCodeImageItems(String origin, String pageUrl, ScenicButton button) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("orderDetailId", button.orderDetailId());
        form.add("gmCode", button.gmCode());
        String searchUrl = origin + "/boss/gm/code/searchData.htm";
        String body = pageRestClient.post()
                .uri(URI.create(searchUrl))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .header("User-Agent", "HelloKittyPark-Thirdparty/1.0")
                .header("Referer", pageUrl)
                .body(form)
                .retrieve()
                .body(String.class);
        if (!StringUtils.hasText(body)) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            if (!root.path("isSuccess").asBoolean(false)) {
                return List.of();
            }
            JsonNode result = root.path("result");
            if (!result.isArray() || result.isEmpty()) {
                return List.of();
            }
            List<ZhiyoubaoCodeImageItem> items = new ArrayList<>();
            for (JsonNode node : result) {
                ZhiyoubaoCodeImageItem item = toCodeImageItem(origin, pageUrl, button, node);
                if (item != null && StringUtils.hasText(item.codeImage())
                        && !containsAssistCheckNo(items, item.assistCheckNo())) {
                    items.add(item);
                }
            }
            return List.copyOf(items);
        } catch (Exception exception) {
            log.warn("thirdparty.zhiyoubao.shortlink.item.failed orderDetailId={} error={}",
                    button.orderDetailId(), exception.getMessage());
            return List.of();
        }
    }

    private ZhiyoubaoCodeImageItem toCodeImageItem(
            String origin,
            String pageUrl,
            ScenicButton button,
            JsonNode node
    ) {
        if (node == null || node.isNull()) {
            return null;
        }
        String assistCheckNo = text(node, "assistCheckNo");
        String orderAuthId = text(node, "orderAuthId");
        String checkStatus = text(node, "checkStatus");
        String checkStatusStr = text(node, "checkStatusStr");
        String gmCode = firstText(text(node, "gmCode"), button.gmCode());
        if (!StringUtils.hasText(assistCheckNo) || !StringUtils.hasText(gmCode)) {
            return null;
        }
        String imageUrl = origin + "/boss/gmCheckCode.htm?" + gmCode + "@@" + assistCheckNo;
        byte[] imageBytes = pageRestClient.get()
                .uri(URI.create(imageUrl))
                .header("User-Agent", "HelloKittyPark-Thirdparty/1.0")
                .header("Referer", pageUrl)
                .exchange((request, response) -> {
                    if (response.getBody() == null) {
                        return new byte[0];
                    }
                    return response.getBody().readAllBytes();
                });
        if (imageBytes == null || imageBytes.length < 32) {
            return null;
        }
        return new ZhiyoubaoCodeImageItem(
                button.title(),
                button.orderDetailId(),
                orderAuthId,
                assistCheckNo,
                checkStatus,
                checkStatusStr,
                Base64.getEncoder().encodeToString(imageBytes)
        );
    }

    private static boolean containsAssistCheckNo(List<ZhiyoubaoCodeImageItem> items, String assistCheckNo) {
        if (!StringUtils.hasText(assistCheckNo) || items == null || items.isEmpty()) {
            return false;
        }
        for (ZhiyoubaoCodeImageItem item : items) {
            if (item != null && assistCheckNo.equals(item.assistCheckNo())) {
                return true;
            }
        }
        return false;
    }

    static List<ScenicButton> parseScenicButtons(String html) {
        if (!StringUtils.hasText(html)) {
            return List.of();
        }
        Matcher matcher = SCENIC_BUTTON_PATTERN.matcher(html);
        List<ScenicButton> buttons = new ArrayList<>();
        while (matcher.find()) {
            String orderDetailId = blankToEmpty(matcher.group(1));
            String gmCode = blankToEmpty(matcher.group(2));
            String title = blankToEmpty(matcher.group(3)).replaceAll("\\s+", " ").trim();
            if (StringUtils.hasText(orderDetailId) && StringUtils.hasText(gmCode)) {
                buttons.add(new ScenicButton(orderDetailId, gmCode, title));
            }
        }
        return List.copyOf(buttons);
    }

    private String fetchText(String url, String referer) {
        return pageRestClient.get()
                .uri(URI.create(url))
                .header("User-Agent", "HelloKittyPark-Thirdparty/1.0")
                .header("Referer", blankToEmpty(referer))
                .retrieve()
                .body(String.class);
    }

    private static String originOf(String url) {
        URI uri = URI.create(url);
        String scheme = blankToEmpty(uri.getScheme());
        String host = blankToEmpty(uri.getHost());
        if (!StringUtils.hasText(scheme) || !StringUtils.hasText(host)) {
            return "https://ifdist.zhiyoubao.com";
        }
        int port = uri.getPort();
        if (port > 0 && port != 80 && port != 443) {
            return scheme + "://" + host + ":" + port;
        }
        return scheme + "://" + host;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? "" : blankToEmpty(value.asText());
    }

    private static String firstText(String first, String second) {
        return StringUtils.hasText(first) ? first : blankToEmpty(second);
    }

    private static String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ZHIYOUBAO_REQUEST_INVALID", message);
        }
        return value.trim();
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    record ScenicButton(String orderDetailId, String gmCode, String title) {
    }
}
