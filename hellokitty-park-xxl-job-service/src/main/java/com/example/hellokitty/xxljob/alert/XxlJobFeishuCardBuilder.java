package com.example.hellokitty.xxljob.alert;

import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 构建 XXL-JOB 飞书卡片内容。
 */
@Component
public class XxlJobFeishuCardBuilder {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(SHANGHAI);

    public Map<String, Object> build(XxlJobExecutionAlertMessage message) {
        String statusText = message.status() == XxlJobExecutionStatus.SUCCESS ? "成功" : "失败";
        String template = message.status() == XxlJobExecutionStatus.SUCCESS ? "green" : "red";
        StringBuilder content = new StringBuilder()
                .append("**环境**：").append(escape(message.environment())).append("\n")
                .append("**任务**：").append(escape(message.jobName())).append("\n")
                .append("**JobHandler**：`").append(escape(message.jobHandler())).append("`\n")
                .append("**状态**：").append(statusText).append("\n")
                .append("**参数**：").append(blankAsDash(message.jobParam())).append("\n")
                .append("**开始时间**：").append(TIME_FORMATTER.format(message.startedAt())).append("\n")
                .append("**结束时间**：").append(TIME_FORMATTER.format(message.finishedAt())).append("\n")
                .append("**耗时**：").append(message.durationMillis()).append(" ms\n")
                .append("**事件ID**：`").append(escape(message.eventId())).append("`");

        appendSummary(content, message.summary());
        appendError(content, message);

        return Map.of(
                "config", Map.of("wide_screen_mode", true),
                "header", Map.of(
                        "template", template,
                        "title", Map.of(
                                "tag", "plain_text",
                                "content", "XXL-JOB " + statusText + "：" + message.jobName()
                        )
                ),
                "elements", List.of(Map.of(
                        "tag", "div",
                        "text", Map.of(
                                "tag", "lark_md",
                                "content", trim(content.toString(), 7000)
                        )
                ))
        );
    }

    private void appendSummary(StringBuilder content, Map<String, Object> summary) {
        if (summary == null || summary.isEmpty()) {
            return;
        }
        content.append("\n\n**结果摘要**");
        summary.forEach((key, value) -> appendSummaryItem(content, key, value));
    }

    private void appendSummaryItem(StringBuilder content, String key, Object value) {
        content.append("\n- ")
                .append(escape(key))
                .append("：");
        if (value instanceof Collection<?> collection && !collection.isEmpty()) {
            for (Object item : collection) {
                content.append("\n  - ").append(formatSummaryValue(item));
            }
            return;
        }
        content.append(formatSummaryValue(value));
    }

    private String formatSummaryValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return formatSummaryMap(map);
        }
        return escape(String.valueOf(value));
    }

    private String formatSummaryMap(Map<?, ?> map) {
        Object productCode = map.get("productCode");
        Object goodsName = map.get("goodsName");
        Object stock = map.get("stock");
        if (productCode != null || goodsName != null || stock != null) {
            return "商品编码：" + escape(String.valueOf(productCode == null ? "" : productCode))
                    + "，商品名称：" + escape(String.valueOf(goodsName == null ? "" : goodsName))
                    + "，库存：" + escape(String.valueOf(stock == null ? "" : stock));
        }
        return map.entrySet().stream()
                .map(entry -> escape(String.valueOf(entry.getKey())) + "=" + escape(String.valueOf(entry.getValue())))
                .collect(Collectors.joining(", "));
    }

    private void appendError(StringBuilder content, XxlJobExecutionAlertMessage message) {
        if (message.status() != XxlJobExecutionStatus.FAILED) {
            return;
        }
        content.append("\n\n**异常类型**：").append(blankAsDash(message.errorType()))
                .append("\n**异常摘要**：").append(blankAsDash(trim(message.errorMessage(), 500)));
    }

    private String blankAsDash(String value) {
        return value == null || value.isBlank() ? "-" : escape(value);
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
    }

    private String trim(String value, int limit) {
        if (value == null || value.length() <= limit) {
            return value;
        }
        return value.substring(0, limit) + "...";
    }
}
