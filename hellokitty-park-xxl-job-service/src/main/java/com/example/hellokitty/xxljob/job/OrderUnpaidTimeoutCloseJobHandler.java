package com.example.hellokitty.xxljob.job;

import com.example.hellokitty.xxljob.alert.XxlJobExecutionNotifier;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionSummaries;
import com.example.hellokitty.xxljob.order.OrderUnpaidTimeoutCloseResult;
import com.example.hellokitty.xxljob.order.OrderUnpaidTimeoutCloseService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * XXL-JOB 未支付订单超时关闭任务。
 */
@Component
public class OrderUnpaidTimeoutCloseJobHandler {

    private static final Logger log = LoggerFactory.getLogger(OrderUnpaidTimeoutCloseJobHandler.class);

    private final OrderUnpaidTimeoutCloseService closeService;

    private final XxlJobExecutionNotifier alertNotifier;

    public OrderUnpaidTimeoutCloseJobHandler(
            OrderUnpaidTimeoutCloseService closeService,
            XxlJobExecutionNotifier alertNotifier
    ) {
        this.closeService = closeService;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 定时扫描当天超过支付窗口仍未支付的订单并关闭。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = orderUnpaidTimeoutCloseJobHandler
     * Cron = 0 0 1 * * ?
     * JobParam = 30
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("orderUnpaidTimeoutCloseJobHandler")
    public void orderUnpaidTimeoutCloseJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        OrderUnpaidTimeoutCloseResult result = alertNotifier.execute(
                "orderUnpaidTimeoutCloseJobHandler",
                "未支付订单超时关闭",
                jobParam,
                () -> {
                    log.info("开始执行未支付订单超时关闭任务 jobParam={}", jobParam);
                    XxlJobHelper.log("开始执行未支付订单超时关闭任务，参数：{}", jobParam);
                    return closeService.closeExpiredTodayUnpaidOrders(jobParam);
                },
                XxlJobExecutionSummaries::unpaidClose
        );

        XxlJobHelper.log(
                "未支付订单超时关闭完成，timeoutMinutes={} closedOrderCount={} eventCount={} inventoryLocks={} promotionCoupons={} promotionSnapshots={}",
                result.timeoutMinutes(),
                result.closedOrderCount(),
                result.eventCount(),
                result.releasedInventoryLockCount(),
                result.releasedPromotionCouponCount(),
                result.releasedPromotionSnapshotCount()
        );
        log.info("未支付订单超时关闭任务完成 result={}", result);
    }
}
