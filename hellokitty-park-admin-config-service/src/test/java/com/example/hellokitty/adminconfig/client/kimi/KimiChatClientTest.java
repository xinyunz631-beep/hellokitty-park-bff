package com.example.hellokitty.adminconfig.client.kimi;

import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KimiChatClientTest {

    @Test
    void extractPriceChangesFailsWhenDisabled() {
        KimiApiProperties properties = new KimiApiProperties();
        KimiChatClient client = new KimiChatClient(properties);

        assertThatThrownBy(() -> client.extractPriceChanges("十一期间成人票涨到128", LocalDate.parse("2026-07-31")))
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

        assertThatThrownBy(() -> client.extractPriceChanges("十一期间成人票涨到128", LocalDate.parse("2026-07-31")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_DISABLED");
    }
}
