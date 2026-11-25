package com.example.hellokitty.xxljob.job;

import com.example.hellokitty.xxljob.alert.XxlJobExecutionNotifier;
import com.example.hellokitty.xxljob.alert.XxlJobExecutionSummaries;
import com.example.hellokitty.xxljob.coupon.CouponExpiryReminderResult;
import com.example.hellokitty.xxljob.coupon.CouponExpiryReminderService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * XXL-JOB 会员券到期前三天提醒任务。
 */
@Component
public class MemberCouponExpiryReminderJobHandler {

    private static final Logger log = LoggerFactory.getLogger(MemberCouponExpiryReminderJobHandler.class);

    private final CouponExpiryReminderService service;
    private final XxlJobExecutionNotifier alertNotifier;

    public MemberCouponExpiryReminderJobHandler(
            CouponExpiryReminderService service,
            XxlJobExecutionNotifier alertNotifier
    ) {
        this.service = service;
        this.alertNotifier = alertNotifier;
    }

    /**
     * 每天北京时间 09:00 扫描三天后到期的有效券并写入通知 outbox。
     *
     * <p>XXL-JOB Admin 推荐配置：
     * JobHandler = memberCouponExpiryReminderJobHandler
     * Cron = 0 0 9 * * ?
     * JobParam = 空
     * 路由策略 = 第一个
     * 阻塞处理 = 单机串行</p>
     */
    @XxlJob("memberCouponExpiryReminderJobHandler")
    public void memberCouponExpiryReminderJobHandler() {
        String jobParam = XxlJobHelper.getJobParam();
        CouponExpiryReminderResult result = alertNotifier.execute(
                "memberCouponExpiryReminderJobHandler",
                "会员券到期前三天提醒",
                jobParam,
                () -> {
                    log.info("开始扫描会员券到期提醒 jobParam={}", jobParam);
                    XxlJobHelper.log("开始扫描会员券到期提醒，提前天数=3，执行时间=09:00 Asia/Shanghai");
                    return service.prepare(jobParam);
                },
                XxlJobExecutionSummaries::couponExpiryReminder
        );
        XxlJobHelper.log(
                "会员券到期提醒扫描完成 targetDate={} candidateCount={} queuedCount={} dryRun={}",
                result.targetDate(),
                result.candidateCount(),
                result.queuedCount(),
                result.dryRun()
        );
        log.info("会员券到期提醒任务完成 result={}", result);
    }
}
