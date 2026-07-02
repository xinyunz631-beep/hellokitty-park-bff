package com.example.hellokitty.thirdparty.client.chuanglan;

import com.example.hellokitty.thirdparty.config.chuanglan.ChuanglanSmsProperties;
import com.example.hellokitty.thirdparty.dto.chuanglan.ChuanglanTicketIssueFailedSmsRequest;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ChuanglanSmsClientTest {

    @Test
    void sendTicketIssueFailedRequiresEnabled() {
        ChuanglanSmsClient client = new ChuanglanSmsClient(
                new ChuanglanSmsProperties(),
                new ObjectMapper(),
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThatThrownBy(() -> client.sendTicketIssueFailed(new ChuanglanTicketIssueFailedSmsRequest(
                "TKT202607020001",
                "13900000000",
                Map.of("param1", "TKT202607020001")
        ))).hasMessage("创蓝短信接口未启用");
    }

    @Test
    void ticketIssueFailedPayloadUsesTemplateParamsAndBusinessOrderUid() {
        ChuanglanSmsProperties properties = new ChuanglanSmsProperties();
        properties.setAccount("N100001");
        properties.setTemplateId("TPL100001");
        properties.setSignature("〖HelloKitty乐园〗");
        ChuanglanSmsClient client = new ChuanglanSmsClient(
                properties,
                new ObjectMapper(),
                mock(ThirdPartyApiCallLogRepository.class)
        );

        Map<String, Object> payload = client.ticketIssueFailedPayload(
                new ChuanglanTicketIssueFailedSmsRequest(
                        "TKT202607020001",
                        "13900000000",
                        Map.of("param1", "TKT202607020001")
                ),
                "abcdef0123456789abcdef0123456789",
                "1700000000"
        );

        assertThat(payload)
                .containsEntry("account", "N100001")
                .containsEntry("phoneNumbers", "13900000000")
                .containsEntry("templateId", "TPL100001")
                .containsEntry("signature", "〖HelloKitty乐园〗")
                .containsEntry("templateParamJson", "[{\"param1\":\"TKT202607020001\"}]")
                .containsEntry("uid", "TKT202607020001");
        assertThat(payload).doesNotContainKey("password");
    }

    @Test
    void signatureHeaderUsesChuanglanHmacRule() {
        ChuanglanSmsProperties properties = new ChuanglanSmsProperties();
        properties.setPassword("secret123");
        ChuanglanSmsClient client = new ChuanglanSmsClient(
                properties,
                new ObjectMapper(),
                mock(ThirdPartyApiCallLogRepository.class)
        );

        assertThat(client.signatureHeader("abcdef0123456789abcdef0123456789", "1700000000"))
                .isEqualTo("a8c7ebc3dec5f3862589c5d352f64cc25cca6991137f186c9f854f8429839ae0");
    }
}
