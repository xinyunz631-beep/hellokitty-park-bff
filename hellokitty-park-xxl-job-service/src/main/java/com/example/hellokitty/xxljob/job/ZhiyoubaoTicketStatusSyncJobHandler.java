package com.example.hellokitty.xxljob.job;

import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionNotifier;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionSummaries;
import com.example.hellokitty.xxljob.order.OrderZhiyoubaoStatusSyncClient;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * XXL-JOB 智游宝待核销票务状态同步任务。
 */
@Component
public class ZhiyoubaoTicketStatusSyncJobHandler {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoTicketStatusSyncJobHandler.class);

    private final OrderZhiyoubaoStatusSyncClient syncClient;

    private final XxlJobExecutionNotifier alertNotifier;

    public ZhiyoubaoTicketStatusSyncJobHandler(
            OrderZhiyoubaoStatusSyncClient syncClient,
            XxlJobExecutionNotifier alertNotifier
    ) {
        this.syncClient = syncClient;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 每天 01:30 执行，默认同步上一自然日待核销门票。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = zhiyoubaoTicketStatusSyncJobHandler
     * Cron = 0 30 1 * * ?
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("zhiyoubaoTicketStatusSyncJobHandler")
    public void zhiyoubaoTicketStatusSyncJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        ZhiyoubaoStatusSyncResult result = alertNotifier.execute(
                "zhiyoubaoTicketStatusSyncJobHandler",
                "智游宝待核销票务状态同步",
                jobParam,
                () -> {
                    JobParam param = parseJobParam(jobParam);
                    log.info("开始执行智游宝待核销票务状态同步 startDate={} endDate={} limit={} jobParam={}",
                            param.startDate(), param.endDate(), param.limit(), jobParam);
                    XxlJobHelper.log("开始执行智游宝待核销票务状态同步，startDate={}，endDate={}，limit={}",
                            param.startDate(), param.endDate(), param.limit());
                    return syncClient.syncPendingTickets(param.startDate(), param.endDate(), param.limit());
                },
                XxlJobExecutionSummaries::zhiyoubaoStatusSync
        );
        XxlJobHelper.log(
                "智游宝待核销票务状态同步完成，startDate={} endDate={} candidateCount={} successCount={} failedCount={} syncedOrderNos={} failures={}",
                result.startDate(),
                result.endDate(),
                result.candidateCount(),
                result.successCount(),
                result.failedCount(),
                result.syncedOrderNos(),
                result.failures()
        );
        log.info("智游宝待核销票务状态同步完成 result={}", result);
    }

    static JobParam parseJobParam(String jobParam) {
        if (!StringUtils.hasText(jobParam)) {
            return new JobParam(null, null, null);
        }
        String text = jobParam.trim();
        if (!text.contains("=")) {
            LocalDate date = parseDate(text, "date");
            return new JobParam(date, date, null);
        }
        LocalDate startDate = null;
        LocalDate endDate = null;
        Integer limit = null;
        for (String token : text.split("[,;\\n]")) {
            String item = token.trim();
            int index = item.indexOf('=');
            if (index <= 0) {
                continue;
            }
            String key = item.substring(0, index).trim();
            String value = item.substring(index + 1).trim();
            if ("startDate".equalsIgnoreCase(key)) {
                startDate = parseDate(value, "startDate");
            } else if ("endDate".equalsIgnoreCase(key)) {
                endDate = parseDate(value, "endDate");
            } else if ("date".equalsIgnoreCase(key) || "targetDate".equalsIgnoreCase(key)) {
                LocalDate date = parseDate(value, "date");
                startDate = date;
                endDate = date;
            } else if ("limit".equalsIgnoreCase(key)) {
                limit = parseLimit(value);
            }
        }
        if (startDate == null && endDate != null) {
            startDate = endDate;
        } else if (startDate != null && endDate == null) {
            endDate = startDate;
        }
        if (startDate != null && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("endDate 不能早于 startDate");
        }
        return new JobParam(startDate, endDate, limit);
    }

    private static LocalDate parseDate(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(fieldName + " 必须使用 yyyy-MM-dd 格式");
        }
    }

    private static Integer parseLimit(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            int limit = Integer.parseInt(value.trim());
            if (limit <= 0) {
                throw new IllegalArgumentException("limit 必须大于 0");
            }
            return limit;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("limit 必须是整数");
        }
    }

    record JobParam(LocalDate startDate, LocalDate endDate, Integer limit) {
    }
}
