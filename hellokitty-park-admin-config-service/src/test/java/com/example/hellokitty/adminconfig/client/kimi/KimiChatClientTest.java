package com.example.hellokitty.adminconfig.client.kimi;

import com.example.hellokitty.common.error.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KimiChatClientTest {

    @Test
    void extractPriceChangesFailsWhenDisabled() {
        KimiApiProperties properties = new KimiApiProperties();
        KimiChatClient client = new KimiChatClient(properties);

        assertThatThrownBy(() -> client.extractPriceChanges("十一期间成人票涨到128", LocalDate.parse("2026-07-31"), ""))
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

        assertThatThrownBy(() -> client.extractPriceChanges("十一期间成人票涨到128", LocalDate.parse("2026-07-31"), ""))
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
                + "\"queryTargetName\":\"夜公园票\",\"queryDate\":\"2026-07-31\",\"operations\":[]}";
        String responseBody = "{\"choices\":[{\"message\":{\"content\":"
                + new ObjectMapper().writeValueAsString(parseJson) + "}}]}";

        KimiPriceChangeParse parse = client.readParse(responseBody);

        assertThat(parse.queryIntent()).isTrue();
        assertThat(parse.queryTargetName()).isEqualTo("夜公园票");
        assertThat(parse.queryDate()).isEqualTo("2026-07-31");
        assertThat(parse.safeOperations()).isEmpty();
    }
}
