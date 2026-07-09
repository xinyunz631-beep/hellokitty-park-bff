package com.example.hellokitty.xxljob.job;

import com.example.hellokitty.xxljob.alert.XxlJobExecutionNotifier;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionSummaries;
import com.example.hellokitty.xxljob.holiday.HolidaySyncResult;
import com.example.hellokitty.xxljob.holiday.HolidaySyncService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * XXL-JOB 节假日同步任务。
 */
@Component
public class HolidaySyncJobHandler {

    private static final Logger log = LoggerFactory.getLogger(HolidaySyncJobHandler.class);

    private final HolidaySyncService holidaySyncService;

    private final XxlJobExecutionNotifier alertNotifier;

    public HolidaySyncJobHandler(HolidaySyncService holidaySyncService, XxlJobExecutionNotifier alertNotifier) {
        this.holidaySyncService = holidaySyncService;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 每天 02:30 执行，默认同步当前年和下一年。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = holidaySyncJobHandler
     * Cron = 0 30 2 * * ?
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("holidaySyncJobHandler")
    public void holidaySyncJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        HolidaySyncResult result = alertNotifier.execute(
                "holidaySyncJobHandler",
                "节假日同步",
                jobParam,
                () -> {
                    log.info("开始执行节假日同步任务 jobParam={}", jobParam);
                    XxlJobHelper.log("开始执行节假日同步任务，参数：{}", jobParam);
                    return holidaySyncService.syncByJobParam(jobParam);
                },
                XxlJobExecutionSummaries::holiday
        );

        XxlJobHelper.log(
                "节假日同步完成，years={} fetchedCount={} savedCount={} cacheCount={}",
                result.years(),
                result.fetchedCount(),
                result.savedCount(),
                result.cacheCount()
        );
        log.info("节假日同步任务完成 result={}", result);
    }
}
