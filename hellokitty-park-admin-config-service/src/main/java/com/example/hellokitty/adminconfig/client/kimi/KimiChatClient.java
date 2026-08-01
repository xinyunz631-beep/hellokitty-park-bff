package com.example.hellokitty.adminconfig.client.kimi;

import com.example.hellokitty.common.error.BizException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kimi(Moonshot) 聊天补全客户端，把自然语言调价需求解析为结构化 JSON。
 */
@Service
public class KimiChatClient {

    private static final Logger log = LoggerFactory.getLogger(KimiChatClient.class);

    private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";

    private final KimiApiProperties properties;

    private final RestClient restClient;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public KimiChatClient(KimiApiProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory(properties.getConnectTimeout(), properties.getReadTimeout()))
                .build();
    }

    public KimiPriceChangeParse extractPriceChanges(
            String instruction,
            LocalDate today,
            String catalogText,
            String imageBase64,
            String imageMediaType
    ) {
        if (!properties.isEnabled() || !StringUtils.hasText(properties.getApiKey())) {
            throw new BizException("ADMIN_AI_DISABLED", "AI 智能配置未启用或未配置 Kimi API Key");
        }
        String url = chatCompletionsUrl();
        Map<String, Object> payload = buildPayload(instruction, today, catalogText, imageBase64, imageMediaType);
        log.info("admin.ai.kimi.request model={} instructionSize={} image={}",
                payload.get("model"), instruction.length(), StringUtils.hasText(imageBase64));
        String responseBody;
        try {
            responseBody = restClient.post()
                    .uri(url)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException exception) {
            log.error("admin.ai.kimi.http.failed status={} error={}",
                    exception.getStatusCode().value(), exception.getResponseBodyAsString());
            throw new BizException(
                    "ADMIN_AI_REQUEST_FAILED",
                    "Kimi 接口HTTP状态异常: " + exception.getStatusCode().value()
            );
        } catch (RestClientException exception) {
            log.error("admin.ai.kimi.http.failed error={}", exception.getMessage());
            throw new BizException("ADMIN_AI_REQUEST_FAILED", "Kimi 接口调用失败，请稍后重试");
        }
        KimiPriceChangeParse parse = readParse(responseBody);
        log.info("admin.ai.kimi.success supported={} operations={}",
                parse.supported(), parse.safeOperations().size());
        return parse;
    }

    /**
     * 组装聊天补全请求体；带图片时切换视觉模型，user 消息 content 为图片+文本数组。
     */
    Map<String, Object> buildPayload(
            String instruction,
            LocalDate today,
            String catalogText,
            String imageBase64,
            String imageMediaType
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        boolean withImage = StringUtils.hasText(imageBase64);
        payload.put("model", withImage ? properties.getVisionModel() : properties.getModel());
        if (properties.getTemperature() != null) {
            payload.put("temperature", properties.getTemperature());
        }
        payload.put("response_format", Map.of("type", "json_object"));
        Object userContent = withImage
                ? List.of(
                        Map.of("type", "image_url",
                                "image_url", Map.of("url", "data:" + imageMediaType + ";base64," + imageBase64)),
                        Map.of("type", "text", "text", instruction)
                )
                : instruction;
        payload.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt(today, catalogText)),
                Map.of("role", "user", "content", userContent)
        ));
        return payload;
    }

    /**
     * 组装聊天补全接口地址：chat-path 为空回退默认路径，无前导斜杠时补上。
     */
    String chatCompletionsUrl() {
        String chatPath = StringUtils.hasText(properties.getChatPath())
                ? properties.getChatPath().trim()
                : CHAT_COMPLETIONS_PATH;
        if (!chatPath.startsWith("/")) {
            chatPath = "/" + chatPath;
        }
        return StringUtils.trimTrailingWhitespace(properties.getBaseUrl()) + chatPath;
    }

    KimiPriceChangeParse readParse(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            throw new BizException("ADMIN_AI_REQUEST_FAILED", "Kimi 接口返回为空");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (!content.isTextual() || !StringUtils.hasText(content.asText())) {
                throw new BizException("ADMIN_AI_REQUEST_FAILED", "Kimi 接口返回缺少 choices 内容");
            }
            return objectMapper.readValue(stripCodeFence(content.asText()), KimiPriceChangeParse.class);
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            log.error("admin.ai.kimi.response.invalid error={}", exception.getMessage());
            throw new BizException("ADMIN_AI_PARSE_FAILED", "AI 返回内容无法解析，请换个说法重试");
        }
    }

    /**
     * k3 等模型偶尔用 markdown 代码围栏包裹 JSON，解析前剥离首行围栏（``` 或 ```json）与结尾围栏。
     */
    private String stripCodeFence(String content) {
        String stripped = content.trim();
        if (!stripped.startsWith("```")) {
            return stripped;
        }
        int firstLineEnd = stripped.indexOf('\n');
        if (firstLineEnd < 0) {
            return stripped;
        }
        stripped = stripped.substring(firstLineEnd + 1).trim();
        if (stripped.endsWith("```")) {
            stripped = stripped.substring(0, stripped.length() - 3);
        }
        return stripped.trim();
    }

    String systemPrompt(LocalDate today, String catalogText) {
        String todayText = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
                + "（星期" + "一二三四五六日".charAt(today.getDayOfWeek().getValue() - 1) + "）";
        String catalogSection = StringUtils.hasText(catalogText)
                ? "\n以下是你能看到的真实商品目录：\n" + catalogText.trim() + "\n"
                : "";
        return """
                你是安吉HelloKitty乐园管理后台的调价需求解析助手。今天是%1$s。%2$s
                把管理员的自然语言调价需求解析成严格的 JSON，只处理以下三类价格变更：
                - TICKET：门票日历价格（需要日期范围）
                - HOTEL：酒店房价日历（需要日期范围）
                - MALL：商城商品 SKU 售价（不需要日期）
                输出 JSON 结构（不要输出任何其他文字）：
                {
                  "supported": true,
                  "intent": "PRICE_CHANGE 或 QUERY，纯查询时为 QUERY，否则 PRICE_CHANGE",
                  "summary": "一句中文解读，说明把什么改成多少钱、生效日期，供管理员复核",
                  "reason": "supported 为 false 时的中文原因，否则为 null",
                  "queryTargetName": "intent 为 QUERY 时的查询目标名称，否则为 null",
                  "queryDate": "查询涉及的日期 yyyy-MM-dd（如“今天多少钱”），否则为 null",
                  "operations": [
                    {
                      "domain": "TICKET 或 HOTEL 或 MALL",
                      "targetName": "需求中的目标名称原文，如 成人票/大床房/保温杯",
                      "productName": "门票商品名或商城商品名，能确定则填，否则为 null",
                      "skuName": "票种名或商城 SKU 规格名，能确定则填，否则为 null",
                      "hotelName": "酒店名，能确定则填，否则为 null",
                      "roomTypeName": "房型名，HOTEL 必填，否则为 null",
                      "ratePlanName": "价格计划名（如标准价），能确定则填，否则为 null",
                      "startDate": "yyyy-MM-dd，TICKET/HOTEL 必填，MALL 为 null",
                      "endDate": "yyyy-MM-dd，TICKET/HOTEL 必填，MALL 为 null",
                      "weekdays": "仅 HOTEL 可选，需求限定星期时给出 [1..7]，1 为周一，否则为 null",
                      "priceYuan": "目标价格，单位元，数字，最多两位小数"
                    }
                  ]
                }
                规则：
                1. 日期一律解析为绝对日期；相对日期以今天为基准，例如“十一期间”指当年 10 月 1 日到 10 月 7 日，若今年已过则取明年；“今天/今晚/明天”等口语一律转为对应绝对日期填入 startDate/endDate。
                2. 价格为调整后的人民币元金额（如 128、39.9），不是分差。
                3. 一条需求可包含多个 operations。
                4. 不是这三类价格变更、缺少价格或缺少必需日期时，supported 置 false，operations 置空数组，reason 说明缺少什么。
                5. 不要臆造商品编码、ID 或价格。
                6. productName/skuName 只在需求明确区分商品与票种（规格）时填写，否则留 null，把最具体的目标名称放 targetName。
                7. productName/skuName/hotelName/roomTypeName/ratePlanName 必须从上方目录里选原文名称填写；用户给出编码时按编码定位，并在 summary 中体现所用编码。
                8. 需求中夹杂的查询、寒暄等无关内容直接忽略，只提取价格变更；若夹带简单查询（如“有几个”），可在 summary 里用目录信息顺带简要回答（如“目录中有2个同名商品，编码10734/10822”）。
                9. 纯查询意图（有几个/有哪些/多少钱/现价多少/查一下，且没有改价要求）时 intent 置 QUERY，operations 置空数组，queryTargetName 填目标名称；混杂需求仍以提取 PRICE_CHANGE 为主（规则 8）。
                示例（示例日期按实际上文今天换算）：
                输入：把保温杯售价改成39.9
                输出：{"supported":true,"intent":"PRICE_CHANGE","summary":"把HelloKitty保温杯售价改成39.9元","reason":null,"queryTargetName":null,"queryDate":null,"operations":[{"domain":"MALL","targetName":"保温杯","productName":null,"skuName":null,"hotelName":null,"roomTypeName":null,"ratePlanName":null,"startDate":null,"endDate":null,"weekdays":null,"priceYuan":39.9}]}
                输入：10月1日到7日大床房房价调到688
                输出：{"supported":true,"intent":"PRICE_CHANGE","summary":"把大床房10月1日到7日房价调到688元","reason":null,"queryTargetName":null,"queryDate":null,"operations":[{"domain":"HOTEL","targetName":"大床房","productName":null,"skuName":null,"hotelName":null,"roomTypeName":"大床房","ratePlanName":null,"startDate":"2026-10-01","endDate":"2026-10-07","weekdays":null,"priceYuan":688}]}
                输入：夜公园票 票有几个 帮我查询下 我要改价 22 今天的价格改掉
                输出：{"supported":true,"intent":"PRICE_CHANGE","summary":"把夜公园票今天(%3$s)的价格改成22元；顺带回答：目录中有2个同名夜公园票，编码10734/10822，应用时请用编码区分","reason":null,"queryTargetName":null,"queryDate":null,"operations":[{"domain":"TICKET","targetName":"夜公园票","productName":null,"skuName":null,"hotelName":null,"roomTypeName":null,"ratePlanName":null,"startDate":"%3$s","endDate":"%3$s","weekdays":null,"priceYuan":22}]}
                输入：夜公园票有几个
                输出：{"supported":true,"intent":"QUERY","summary":null,"reason":null,"queryTargetName":"夜公园票","queryDate":null,"operations":[]}
                输入：今天成人票多少钱
                输出：{"supported":true,"intent":"QUERY","summary":null,"reason":null,"queryTargetName":"成人票","queryDate":"%3$s","operations":[]}"""
                .formatted(todayText, catalogSection, today.format(DateTimeFormatter.ISO_LOCAL_DATE));
    }

    private SimpleClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout == null ? Duration.ofSeconds(5) : connectTimeout);
        requestFactory.setReadTimeout(readTimeout == null ? Duration.ofSeconds(60) : readTimeout);
        return requestFactory;
    }
}
