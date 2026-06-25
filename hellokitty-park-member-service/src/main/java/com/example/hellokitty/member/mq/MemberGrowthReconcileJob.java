package com.example.hellokitty.member.mq;

import com.example.hellokitty.member.dto.MemberPaymentPaidMessage;
import com.example.hellokitty.member.mapper.MemberGrowthMapper;
import com.example.hellokitty.member.service.MemberGrowthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * 补偿支付成功 MQ 漏消费的 CRM 成长值入账。
 */
@Component
public class MemberGrowthReconcileJob {

    private static final Logger log = LoggerFactory.getLogger(MemberGrowthReconcileJob.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private final MemberGrowthMapper memberGrowthMapper;

    private final MemberGrowthService memberGrowthService;

    private final boolean enabled;

    private final int batchSize;

    private final int lookbackDays;

    public MemberGrowthReconcileJob(
            MemberGrowthMapper memberGrowthMapper,
            MemberGrowthService memberGrowthService,
            @Value("${hellokitty.member.growth-reconcile.enabled:true}") boolean enabled,
            @Value("${hellokitty.member.growth-reconcile.batch-size:50}") int batchSize,
            @Value("${hellokitty.member.growth-reconcile.lookback-days:30}") int lookbackDays
    ) {
        this.memberGrowthMapper = memberGrowthMapper;
        this.memberGrowthService = memberGrowthService;
        this.enabled = enabled;
        this.batchSize = Math.max(1, batchSize);
        this.lookbackDays = Math.max(1, lookbackDays);
    }

    @Scheduled(
            fixedDelayString = "${hellokitty.member.growth-reconcile.fixed-delay-ms:300000}",
            initialDelayString = "${hellokitty.member.growth-reconcile.initial-delay-ms:60000}"
    )
    public void reconcilePaidOrderGrowth() {
        if (!enabled) {
            return;
        }
        OffsetDateTime since = OffsetDateTime.now(DEFAULT_ZONE).minusDays(lookbackDays);
        List<String> orderNos = memberGrowthMapper.findUnpostedPaidOrderNos(since, batchSize);
        if (orderNos.isEmpty()) {
            return;
        }
        int posted = 0;
        int skipped = 0;
        for (String orderNo : orderNos) {
            try {
                MemberGrowthService.GrowthPostingResult result = memberGrowthService.postPaymentGrowth(new MemberPaymentPaidMessage(
                        null,
                        orderNo,
                        null,
                        null,
                        0L,
                        null,
                        Map.of()
                ));
                if (result.posted()) {
                    posted++;
                } else {
                    skipped++;
                }
            } catch (Exception ex) {
                skipped++;
                log.warn("member.growth.reconcile.failed orderNo={} message={}", orderNo, ex.getMessage());
            }
        }
        log.info("member.growth.reconcile.completed total={} posted={} skipped={}", orderNos.size(), posted, skipped);
    }
}
