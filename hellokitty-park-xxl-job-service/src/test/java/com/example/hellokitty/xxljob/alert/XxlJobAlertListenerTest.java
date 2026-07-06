package com.example.hellokitty.xxljob.alert;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;

class XxlJobAlertListenerTest {

    @Test
    void consumeShouldSendFeishuAlertFromMqJson() throws Exception {
        XxlJobAlertSender sender = mock(XxlJobAlertSender.class);
        XxlJobAlertListener listener = new XxlJobAlertListener(
                JsonMapper.builder().findAndAddModules().build(),
                sender
        );
        String json = JsonMapper.builder().findAndAddModules().build().writeValueAsString(message());

        listener.consume(json);

        var captor = forClass(XxlJobExecutionAlertMessage.class);
        verify(sender).send(captor.capture());
        assertThat(captor.getValue().jobHandler()).isEqualTo("shendaMallInventorySyncJobHandler");
        assertThat(captor.getValue().status()).isEqualTo(XxlJobExecutionStatus.SUCCESS);
        assertThat(captor.getValue().summary()).containsEntry("mallUpdatedCount", 6);
        assertThat(captor.getValue().startedAt().toInstant()).isEqualTo(message().startedAt().toInstant());
    }

    @Test
    void consumeShouldSwallowFeishuFailureSoMqPathDoesNotAffectJobs() throws Exception {
        XxlJobAlertSender sender = mock(XxlJobAlertSender.class);
        XxlJobExecutionAlertMessage message = message();
        doThrow(new IllegalStateException("feishu unavailable")).when(sender).send(any());
        XxlJobAlertListener listener = new XxlJobAlertListener(
                JsonMapper.builder().findAndAddModules().build(),
                sender
        );
        String json = JsonMapper.builder().findAndAddModules().build().writeValueAsString(message);

        assertThatCode(() -> listener.consume(json)).doesNotThrowAnyException();
    }

    private XxlJobExecutionAlertMessage message() {
        return new XxlJobExecutionAlertMessage(
                "HKP-XXL-20260706051000003",
                "PROD",
                "shendaMallInventorySyncJobHandler",
                "深大库存/销量同步",
                "",
                XxlJobExecutionStatus.SUCCESS,
                OffsetDateTime.parse("2026-07-06T00:30:00+08:00"),
                OffsetDateTime.parse("2026-07-06T00:30:02+08:00"),
                2000L,
                Map.of("mallUpdatedCount", 6),
                null,
                null
        );
    }
}
