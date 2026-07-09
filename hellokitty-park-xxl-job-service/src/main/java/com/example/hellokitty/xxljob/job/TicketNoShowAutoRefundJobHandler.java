package com.example.hellokitty.xxljob.job;

import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionNotifier;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionSummaries;
import com.example.hellokitty.xxljob.order.OrderAutoTicketRefundClient;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * XXL-JOB 未核销票务自动退款任务。
 */
@Component
public class TicketNoShowAutoRefundJobHandler {

    private static final Logger log = LoggerFactory.getLogger(TicketNoShowAutoRefundJobHandler.class);

    private final OrderAutoTicketRefundClient refundClient;

    private final XxlJobExecutionNotifier alertNotifier;

    public TicketNoShowAutoRefundJobHandler(
            OrderAutoTicketRefundClient refundClient,
            XxlJobExecutionNotifier alertNotifier
    ) {
        this.refundClient = refundClient;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 每天 02:00 执行，默认退款上一自然日未核销门票和快速通。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = ticketNoShowAutoRefundJobHandler
     * Cron = 0 0 2 * * ?
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("ticketNoShowAutoRefundJobHandler")
    public void ticketNoShowAutoRefundJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        OrderAutoRefundResult result = alertNotifier.execute(
                "ticketNoShowAutoRefundJobHandler",
                "未核销票务自动退款",
                jobParam,
                () -> {
                    JobParam param = parseJobParam(jobParam);
                    log.info("开始执行未核销票务自动退款任务 targetDate={} limit={} jobParam={}",
                            param.targetDate(), param.limit(), jobParam);
                    XxlJobHelper.log("开始执行未核销票务自动退款任务，targetDate={}，limit={}",
                            param.targetDate(), param.limit());
                    return refundClient.refundNoShowTickets(param.targetDate(), param.limit());
                },
                XxlJobExecutionSummaries::autoRefund
        );
        XxlJobHelper.log(
                "未核销票务自动退款完成，targetDate={} candidateCount={} successCount={} failedCount={} refundedOrderNos={} failures={}",
                result.targetDate(),
                result.candidateCount(),
                result.successCount(),
                result.failedCount(),
                result.refundedOrderNos(),
                result.failures()
        );
        log.info("未核销票务自动退款任务完成 result={}", result);
    }

    private JobParam parseJobParam(String jobParam) {
        if (!StringUtils.hasText(jobParam)) {
            return new JobParam(null, null);
        }
        String text = jobParam.trim();
        if (!text.contains("=")) {
            return new JobParam(parseDate(text), null);
        }
        LocalDate targetDate = null;
        Integer limit = null;
        for (String token : text.split("[,;\\n]")) {
            String item = token.trim();
            int index = item.indexOf('=');
            if (index <= 0) {
                continue;
            }
            String key = item.substring(0, index).trim();
            String value = item.substring(index + 1).trim();
            if ("targetDate".equalsIgnoreCase(key) || "date".equalsIgnoreCase(key)) {
                targetDate = parseDate(value);
            } else if ("limit".equalsIgnoreCase(key)) {
                limit = parseLimit(value);
            }
        }
        return new JobParam(targetDate, limit);
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("targetDate 必须使用 yyyy-MM-dd 格式");
        }
    }

    private Integer parseLimit(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("limit 必须是整数");
        }
    }

    private record JobParam(LocalDate targetDate, Integer limit) {
    }
}
