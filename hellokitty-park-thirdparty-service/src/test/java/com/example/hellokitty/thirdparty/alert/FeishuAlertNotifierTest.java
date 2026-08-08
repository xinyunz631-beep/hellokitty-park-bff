package com.example.hellokitty.thirdparty.alert;

import com.example.hellokitty.thirdparty.config.alert.FeishuAlertProperties;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeishuAlertNotifierTest {

    @Test
    void mutesRepeatedErrorsWithinWindow() throws Exception {
        RecordingNotifier notifier = new RecordingNotifier(properties(10));

        notifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost:8050/sendinfo/jxcBill",
                "HKP20260808001", new RuntimeException("Connection refused"), 3001);
        assertTrue(notifier.awaitSent(1), "第一次错误应发送告警");

        // 窗口内同类错误（同厂商+操作+异常类型）只计数不再发送
        notifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost:8050/sendinfo/jxcBill",
                "HKP20260808002", new RuntimeException("Connection refused"), 3002);
        notifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost:8050/sendinfo/jxcBill",
                "HKP20260808003", new RuntimeException("Connection refused"), 3003);
        assertEquals(1, notifier.sent.size());

        String text = notifier.sent.get(0);
        assertTrue(text.contains("SHENDA"), text);
        assertTrue(text.contains("uploadBill"), text);
        assertTrue(text.contains("HKP20260808001"), text);
        assertTrue(text.contains("Connection refused"), text);
    }

    @Test
    void sendsAgainAfterWindowAndReportsSuppressedCount() throws Exception {
        AtomicLong now = new AtomicLong(1_000_000L);
        RecordingNotifier notifier = new RecordingNotifier(properties(10), now);

        notifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost/x",
                "HKP20260808001", new RuntimeException("Connection refused"), 10);
        assertTrue(notifier.awaitSent(1), "第一次错误应发送告警");

        // 窗口内 +1 分钟：同类错误被抑制
        now.addAndGet(60_000L);
        notifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost/x",
                "HKP20260808002", new RuntimeException("Connection refused"), 10);
        assertEquals(1, notifier.sent.size());

        // 窗口过后：再次发送并报告抑制条数
        now.addAndGet(10 * 60_000L);
        notifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost/x",
                "HKP20260808003", new RuntimeException("Connection refused"), 10);
        assertTrue(notifier.awaitSent(2), "窗口过后应再次发送");
        assertTrue(notifier.sent.get(1).contains("已抑制 1 条"), notifier.sent.get(1));
    }

    @Test
    void skipsWhenDisabledOrWebhookBlank() {
        FeishuAlertProperties disabled = properties(10);
        disabled.setEnabled(false);
        RecordingNotifier disabledNotifier = new RecordingNotifier(disabled);
        disabledNotifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost/x",
                "HKP20260808001", new RuntimeException("x"), 1);
        assertEquals(0, disabledNotifier.sent.size());

        FeishuAlertProperties blankUrl = properties(10);
        blankUrl.setWebhookUrl("");
        RecordingNotifier blankNotifier = new RecordingNotifier(blankUrl);
        blankNotifier.vendorCallFailed("SHENDA", "uploadBill", "http://shendahost/x",
                "HKP20260808001", new RuntimeException("x"), 1);
        assertEquals(0, blankNotifier.sent.size());
    }

    private static FeishuAlertProperties properties(int muteMinutes) {
        FeishuAlertProperties properties = new FeishuAlertProperties();
        properties.setEnabled(true);
        properties.setWebhookUrl("https://open.feishu.cn/open-apis/bot/v2/hook/hkp-test");
        properties.setMuteMinutes(muteMinutes);
        return properties;
    }

    /** 覆盖发送动作只记录文本，不走真实 webhook；时间源可注入。 */
    private static final class RecordingNotifier extends FeishuAlertNotifier {
        private final List<String> sent = new CopyOnWriteArrayList<>();
        private final AtomicLong now;

        RecordingNotifier(FeishuAlertProperties properties) {
            this(properties, new AtomicLong(System.currentTimeMillis()));
        }

        RecordingNotifier(FeishuAlertProperties properties, AtomicLong now) {
            super(properties, new ObjectMapper());
            this.now = now;
        }

        @Override
        long nowMillis() {
            return now.get();
        }

        @Override
        void sendSafely(String text) {
            sent.add(text);
        }

        boolean awaitSent(int expected) throws InterruptedException {
            long deadline = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < deadline) {
                if (sent.size() >= expected) {
                    return true;
                }
                TimeUnit.MILLISECONDS.sleep(20);
            }
            return false;
        }
    }
}
