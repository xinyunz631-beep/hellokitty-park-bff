package com.example.hellokitty.xxljob.alert;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class XxlJobExecutionNotifierTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-07-06T05:10:00Z"), ZoneId.of("Asia/Shanghai"));

    @Test
    void executeShouldPublishSuccessAlertWithResultSummary() {
        CapturingAlertPublisher publisher = new CapturingAlertPublisher();
        XxlJobExecutionNotifier notifier = new XxlJobExecutionNotifier(publisher, clock);

        String result = notifier.execute(
                "holidaySyncJobHandler",
                "节假日同步",
                "2026,2027",
                () -> "SYNC_OK",
                value -> Map.of("savedCount", 2, "result", value)
        );

        assertThat(result).isEqualTo("SYNC_OK");
        assertThat(publisher.messages()).hasSize(1);
        XxlJobExecutionAlertMessage message = publisher.messages().getFirst();
        assertThat(message.jobHandler()).isEqualTo("holidaySyncJobHandler");
        assertThat(message.jobName()).isEqualTo("节假日同步");
        assertThat(message.jobParam()).isEqualTo("2026,2027");
        assertThat(message.status()).isEqualTo(XxlJobExecutionStatus.SUCCESS);
        assertThat(message.durationMillis()).isZero();
        assertThat(message.summary()).containsEntry("savedCount", 2);
        assertThat(message.summary()).containsEntry("result", "SYNC_OK");
        assertThat(message.errorType()).isNull();
        assertThat(message.errorMessage()).isNull();
    }

    @Test
    void executeShouldPublishFailureAlertAndRethrowOriginalException() {
        CapturingAlertPublisher publisher = new CapturingAlertPublisher();
        XxlJobExecutionNotifier notifier = new XxlJobExecutionNotifier(publisher, clock);
        IllegalStateException failure = new IllegalStateException("inventory sync failed");

        assertThatThrownBy(() -> notifier.execute(
                "shendaMallInventorySyncJobHandler",
                "深大库存/销量同步",
                "",
                () -> {
                    throw failure;
                },
                value -> Map.of()
        )).isSameAs(failure);

        assertThat(publisher.messages()).hasSize(1);
        XxlJobExecutionAlertMessage message = publisher.messages().getFirst();
        assertThat(message.status()).isEqualTo(XxlJobExecutionStatus.FAILED);
        assertThat(message.errorType()).isEqualTo("IllegalStateException");
        assertThat(message.errorMessage()).isEqualTo("inventory sync failed");
        assertThat(message.summary()).isEmpty();
    }

    private static final class CapturingAlertPublisher implements XxlJobAlertPublisher {

        private final List<XxlJobExecutionAlertMessage> messages = new ArrayList<>();

        @Override
        public void publish(XxlJobExecutionAlertMessage message) {
            messages.add(message);
        }

        private List<XxlJobExecutionAlertMessage> messages() {
            return messages;
        }
    }
}
