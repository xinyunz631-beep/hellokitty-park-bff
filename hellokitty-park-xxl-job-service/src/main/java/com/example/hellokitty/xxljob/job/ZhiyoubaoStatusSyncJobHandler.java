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

/**
 * XXL-JOB 智游宝核销状态补偿同步任务。
 */
@Component
public class ZhiyoubaoStatusSyncJobHandler {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoStatusSyncJobHandler.class);

    private final OrderZhiyoubaoStatusSyncClient syncClient;

    private final XxlJobExecutionNotifier alertNotifier;

    public ZhiyoubaoStatusSyncJobHandler(
            OrderZhiyoubaoStatusSyncClient syncClient,
            XxlJobExecutionNotifier alertNotifier
    ) {
        this.syncClient = syncClient;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 每天 00:00 统一查询近期未完成智游宝票务订单，补偿回调遗漏的核销状态。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = zhiyoubaoStatusSyncJobHandler
     * Cron = 0 0 0 * * ?
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("zhiyoubaoStatusSyncJobHandler")
    public void zhiyoubaoStatusSyncJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        Integer limit = parseLimit(jobParam);
        ZhiyoubaoStatusSyncResult result = alertNotifier.execute(
                "zhiyoubaoStatusSyncJobHandler",
                "智游宝核销状态同步",
                jobParam,
                () -> {
                    log.info("开始执行智游宝核销状态同步任务 limit={} jobParam={}", limit, jobParam);
                    XxlJobHelper.log("开始执行智游宝核销状态同步任务，limit={}", limit);
                    return syncClient.syncPendingOrders(limit);
                },
                XxlJobExecutionSummaries::zhiyoubaoStatusSync
        );
        XxlJobHelper.log(
                "智游宝核销状态同步完成，candidateCount={} successCount={} failedCount={} syncedOrderNos={} failures={}",
                result.candidateCount(),
                result.successCount(),
                result.failedCount(),
                result.syncedOrderNos(),
                result.failures()
        );
        log.info("智游宝核销状态同步任务完成 result={}", result);
    }

    private Integer parseLimit(String jobParam) {
        if (!StringUtils.hasText(jobParam)) {
            return null;
        }
        String text = jobParam.trim();
        if (text.contains("=")) {
            text = text.substring(text.indexOf('=') + 1).trim();
        }
        try {
            int value = Integer.parseInt(text);
            if (value <= 0 || value > 1000) {
                throw new IllegalArgumentException("limit 必须在 1 到 1000 之间");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("limit 必须是整数");
        }
    }
}
