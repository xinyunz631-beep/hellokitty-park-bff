package com.example.hellokitty.xxljob.job;

import com.example.hellokitty.xxljob.alert.XxlJobExecutionNotifier;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionSummaries;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncResult;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * XXL-JOB 深大商城/酒店库存同步任务。
 */
@Component
public class ShendaMallInventorySyncJobHandler {

    private static final Logger log = LoggerFactory.getLogger(ShendaMallInventorySyncJobHandler.class);

    private final ShendaMallInventorySyncService syncService;

    private final XxlJobExecutionNotifier alertNotifier;

    public ShendaMallInventorySyncJobHandler(
            ShendaMallInventorySyncService syncService,
            XxlJobExecutionNotifier alertNotifier
    ) {
        this.syncService = syncService;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 每天 00:30 执行，默认使用配置中的深大商城/酒店 METHOD 名称。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = shendaMallInventorySyncJobHandler
     * Cron = 0 30 0 * * ?
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("shendaMallInventorySyncJobHandler")
    public void shendaMallInventorySyncJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        ShendaMallInventorySyncResult result = alertNotifier.execute(
                "shendaMallInventorySyncJobHandler",
                "深大库存/销量同步",
                jobParam,
                () -> {
                    log.info("开始执行深大商城/酒店库存同步任务 jobParam={}", jobParam);
                    XxlJobHelper.log("开始执行深大商城/酒店库存同步任务，参数：{}", jobParam);
                    return syncService.syncByJobParam(jobParam);
                },
                XxlJobExecutionSummaries::shendaInventory
        );
        XxlJobHelper.log(
                "深大商城/酒店库存同步完成，mallMethodName={} mallFetched={} mallMatched={} mallUpdated={} mallSkipped={} h5SalesSource={} h5SalesFetched={} h5SalesMatched={} h5SalesUpdated={} h5SalesSkipped={} hotelMethodName={} hotelFetched={} hotelMatched={} hotelUpdated={} hotelSkipped={}",
                result.mallMethodName(),
                result.mallFetchedCount(),
                result.mallMatchedCount(),
                result.mallUpdatedCount(),
                result.mallSkippedCount(),
                result.h5SalesSource(),
                result.h5SalesFetchedCount(),
                result.h5SalesMatchedCount(),
                result.h5SalesUpdatedCount(),
                result.h5SalesSkippedCount(),
                result.hotelMethodName(),
                result.hotelFetchedCount(),
                result.hotelMatchedCount(),
                result.hotelUpdatedCount(),
                result.hotelSkippedCount()
        );
        log.info("深大商城/酒店库存同步任务完成 result={}", result);
    }
}
