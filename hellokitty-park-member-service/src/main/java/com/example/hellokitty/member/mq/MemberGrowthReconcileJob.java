package com.example.hellokitty.member.mq;

import com.example.hellokitty.member.dto.MemberOrderRefundSucceededMessage;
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
            reconcileRefundGrowth();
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
        reconcileRefundGrowth();
    }

    private void reconcileRefundGrowth() {
        OffsetDateTime since = OffsetDateTime.now(DEFAULT_ZONE).minusDays(lookbackDays);
        List<MemberGrowthMapper.RefundOrderRow> refunds = memberGrowthMapper.findUnpostedRefundGrowthRows(since, batchSize);
        if (refunds.isEmpty()) {
            return;
        }
        int deducted = 0;
        int skipped = 0;
        for (MemberGrowthMapper.RefundOrderRow refund : refunds) {
            try {
                MemberGrowthService.GrowthPostingResult result = memberGrowthService.reverseRefundGrowth(new MemberOrderRefundSucceededMessage(
                        refund.refundNo(),
                        refund.orderNo(),
                        refund.sceneType(),
                        refund.refundAmountCent(),
                        refund.orderPayableAmountCent(),
                        refund.orderRefundStatus(),
                        firstNonNull(refund.completedAt(), refund.updatedAt(), OffsetDateTime.now(DEFAULT_ZONE)),
                        Map.of()
                ));
                if (result.posted()) {
                    deducted++;
                } else {
                    skipped++;
                }
            } catch (Exception ex) {
                skipped++;
                log.warn("member.growth.refund.reconcile.failed refundNo={} orderNo={} message={}",
                        refund.refundNo(), refund.orderNo(), ex.getMessage());
            }
        }
        log.info("member.growth.refund.reconcile.completed total={} deducted={} skipped={}",
                refunds.size(), deducted, skipped);
    }

    @SafeVarargs
    private final <T> T firstNonNull(T... values) {
        if (values == null) {
            return null;
        }
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
