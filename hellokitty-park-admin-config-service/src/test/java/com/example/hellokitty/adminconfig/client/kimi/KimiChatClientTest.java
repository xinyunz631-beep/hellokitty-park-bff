package com.example.hellokitty.adminconfig.client.kimi;

import com.example.hellokitty.common.error.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KimiChatClientTest {

    @Test
    void extractPriceChangesFailsWhenDisabled() {
        KimiApiProperties properties = new KimiApiProperties();
        KimiChatClient client = new KimiChatClient(properties);

        assertThatThrownBy(() -> client.extractPriceChanges("十一期间成人票涨到128", LocalDate.parse("2026-07-31"), "", null, null))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_DISABLED");
    }

    @Test
    void extractPriceChangesFailsWhenApiKeyBlank() {
        KimiApiProperties properties = new KimiApiProperties();
        properties.setEnabled(true);
        properties.setApiKey(" ");
        KimiChatClient client = new KimiChatClient(properties);

        assertThatThrownBy(() -> client.extractPriceChanges("十一期间成人票涨到128", LocalDate.parse("2026-07-31"), "", null, null))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_DISABLED");
    }

    @Test
    void chatCompletionsUrlUsesDefaultPathAndNormalizesLeadingSlash() {
        KimiApiProperties properties = new KimiApiProperties();
        properties.setBaseUrl("https://open.bigmodel.cn/api/paas/v4");

        assertThat(new KimiChatClient(properties).chatCompletionsUrl())
                .isEqualTo("https://open.bigmodel.cn/api/paas/v4/v1/chat/completions");

        properties.setChatPath("chat/completions");
        assertThat(new KimiChatClient(properties).chatCompletionsUrl())
                .isEqualTo("https://open.bigmodel.cn/api/paas/v4/chat/completions");
    }

    @Test
    void systemPromptIncludesCatalogSectionAndOralExamples() {
        KimiChatClient client = new KimiChatClient(new KimiApiProperties());

        String prompt = client.systemPrompt(
                LocalDate.parse("2026-07-31"),
                "门票目录：夜公园票(编码10822，票种：标准票)"
        );

        assertThat(prompt)
                .contains("以下是你能看到的真实商品目录")
                .contains("夜公园票(编码10822，票种：标准票)")
                .contains("必须从上方目录里选原文名称填写")
                .contains("今天/今晚/明天")
                .contains("帮我查询下")
                .contains("startDate\":\"2026-07-31");
    }

    @Test
    @SuppressWarnings("unchecked")
    void buildPayloadUsesVisionModelAndContentArrayWhenImagePresent() {
        KimiChatClient client = new KimiChatClient(new KimiApiProperties());

        Map<String, Object> payload = client.buildPayload(
                "改成181", LocalDate.parse("2026-07-31"), "目录", "aGVsbG8=", "image/png");

        assertThat(payload.get("model")).isEqualTo("glm-4v-plus");
        assertThat(payload.get("response_format")).isEqualTo(Map.of("type", "json_object"));
        List<Map<String, Object>> messages = (List<Map<String, Object>>) payload.get("messages");
        assertThat(messages).hasSize(2);
        Object content = messages.get(1).get("content");
        assertThat(content).isInstanceOf(List.class);
        List<Map<String, Object>> parts = (List<Map<String, Object>>) content;
        assertThat(parts).hasSize(2);
        assertThat(parts.get(0).get("type")).isEqualTo("image_url");
        assertThat((Map<String, Object>) parts.get(0).get("image_url"))
                .containsEntry("url", "data:image/png;base64,aGVsbG8=");
        assertThat(parts.get(1))
                .containsEntry("type", "text")
                .containsEntry("text", "改成181");

        Map<String, Object> textOnlyPayload = client.buildPayload(
                "改成181", LocalDate.parse("2026-07-31"), "目录", null, null);
        assertThat(textOnlyPayload.get("model")).isEqualTo("kimi-k2-0905-preview");
        List<Map<String, Object>> textOnlyMessages = (List<Map<String, Object>>) textOnlyPayload.get("messages");
        assertThat(textOnlyMessages.get(1).get("content")).isEqualTo("改成181");
    }

    @Test
    void readParseToleratesMarkdownCodeFence() throws Exception {
        KimiChatClient client = new KimiChatClient(new KimiApiProperties());
        String parseJson = "{\"supported\":true,\"intent\":\"PRICE_CHANGE\",\"summary\":\"十一期间成人票调整为128元\","
                + "\"reason\":null,\"queryTargetName\":null,\"queryDate\":null,"
                + "\"operations\":[{\"domain\":\"TICKET\",\"targetName\":\"成人票\",\"priceYuan\":128,"
                + "\"startDate\":\"2026-10-01\",\"endDate\":\"2026-10-07\"}]}";
        String fencedContent = "```json\n" + parseJson + "\n```";
        String responseBody = "{\"choices\":[{\"message\":{\"content\":"
                + new ObjectMapper().writeValueAsString(fencedContent) + "}}]}";

        KimiPriceChangeParse parse = client.readParse(responseBody);

        assertThat(parse.supported()).isTrue();
        assertThat(parse.intent()).isEqualTo("PRICE_CHANGE");
        assertThat(parse.queryIntent()).isFalse();
        assertThat(parse.summary()).isEqualTo("十一期间成人票调整为128元");
        assertThat(parse.safeOperations()).hasSize(1);
        assertThat(parse.safeOperations().get(0).domain()).isEqualTo("TICKET");
        assertThat(parse.safeOperations().get(0).priceYuan()).isEqualByComparingTo(new BigDecimal("128"));
    }

    @Test
    void readParseMapsQueryIntentFields() throws Exception {
        KimiChatClient client = new KimiChatClient(new KimiApiProperties());
        String parseJson = "{\"supported\":true,\"intent\":\"QUERY\",\"summary\":null,\"reason\":null,"
                + "\"queryTargetName\":\"夜公园票\",\"queryDate\":\"2026-07-31\",\"queryKind\":\"SOLD_OUT\","
                + "\"queryStartDate\":\"2026-10-01\",\"queryEndDate\":\"2026-10-07\",\"operations\":[]}";
        String responseBody = "{\"choices\":[{\"message\":{\"content\":"
                + new ObjectMapper().writeValueAsString(parseJson) + "}}]}";

        KimiPriceChangeParse parse = client.readParse(responseBody);

        assertThat(parse.queryIntent()).isTrue();
        assertThat(parse.soldOutQuery()).isTrue();
        assertThat(parse.queryTargetName()).isEqualTo("夜公园票");
        assertThat(parse.queryDate()).isEqualTo("2026-07-31");
        assertThat(parse.queryStartDate()).isEqualTo("2026-10-01");
        assertThat(parse.queryEndDate()).isEqualTo("2026-10-07");
        assertThat(parse.safeOperations()).isEmpty();
    }

    @Test
    void readParseMapsActionOperationFields() throws Exception {
        KimiChatClient client = new KimiChatClient(new KimiApiProperties());
        String parseJson = "{\"supported\":true,\"intent\":\"PRICE_CHANGE\",\"summary\":\"大床房十一停售\",\"reason\":null,"
                + "\"queryTargetName\":null,\"queryDate\":null,\"operations\":[{\"domain\":\"HOTEL\",\"action\":\"SET_SALE_STATUS\","
                + "\"targetName\":\"大床房\",\"roomTypeName\":\"大床房\",\"startDate\":\"2026-10-01\",\"endDate\":\"2026-10-07\","
                + "\"saleStatus\":\"OFF_SALE\",\"stockQuantity\":null,\"minLos\":2,\"maxLos\":5,"
                + "\"copyFromStartDate\":null,\"copyFromEndDate\":null}]}";
        String responseBody = "{\"choices\":[{\"message\":{\"content\":"
                + new ObjectMapper().writeValueAsString(parseJson) + "}}]}";

        KimiPriceChangeParse parse = client.readParse(responseBody);

        assertThat(parse.safeOperations()).hasSize(1);
        KimiPriceChangeParse.KimiPriceChangeOperation operation = parse.safeOperations().get(0);
        assertThat(operation.action()).isEqualTo("SET_SALE_STATUS");
        assertThat(operation.saleStatus()).isEqualTo("OFF_SALE");
        assertThat(operation.minLos()).isEqualTo(2);
        assertThat(operation.maxLos()).isEqualTo(5);
    }
}
