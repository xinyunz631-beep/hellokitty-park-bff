package com.example.hellokitty.xxljob.job;

import com.example.hellokitty.xxljob.alert.XxlJobExecutionNotifier;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionSummaries;
import com.example.hellokitty.xxljob.inventory.InventoryReplenishmentResult;
import com.example.hellokitty.xxljob.inventory.InventoryReplenishmentService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * XXL-JOB 门票和酒店库存每日补足任务。
 */
@Component
public class InventoryReplenishmentJobHandler {

    private static final Logger log = LoggerFactory.getLogger(InventoryReplenishmentJobHandler.class);

    private final InventoryReplenishmentService replenishmentService;

    private final XxlJobExecutionNotifier alertNotifier;

    public InventoryReplenishmentJobHandler(
            InventoryReplenishmentService replenishmentService,
            XxlJobExecutionNotifier alertNotifier
    ) {
        this.replenishmentService = replenishmentService;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 每天 00:45 执行，把门票和酒店未来窗口库存补足到目标库存。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = inventoryReplenishmentJobHandler
     * Cron = 0 45 0 * * ?
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("inventoryReplenishmentJobHandler")
    public void inventoryReplenishmentJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        InventoryReplenishmentResult result = alertNotifier.execute(
                "inventoryReplenishmentJobHandler",
                "门票酒店库存补足",
                jobParam,
                () -> {
                    log.info("开始执行门票酒店库存补足任务 jobParam={}", jobParam);
                    XxlJobHelper.log("开始执行门票酒店库存补足任务，参数：{}", jobParam);
                    return replenishmentService.replenishByJobParam(jobParam);
                },
                XxlJobExecutionSummaries::inventoryReplenishment
        );
        XxlJobHelper.log(
                "门票酒店库存补足完成，targetStock={} hotelPriceCent={} ticketUpdated={} ticketInserted={} hotelRatePlanUpdated={} hotelInventoryUpdated={} hotelInventoryInserted={} batchNo={}",
                result.targetStock(),
                result.hotelPriceCent(),
                result.ticketUpdatedCount(),
                result.ticketInsertedCount(),
                result.hotelRatePlanUpdatedCount(),
                result.hotelInventoryUpdatedCount(),
                result.hotelInventoryInsertedCount(),
                result.batchNo()
        );
        log.info("门票酒店库存补足任务完成 result={}", result);
    }
}
