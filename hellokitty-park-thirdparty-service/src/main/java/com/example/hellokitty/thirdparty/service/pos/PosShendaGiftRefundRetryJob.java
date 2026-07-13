package com.example.hellokitty.thirdparty.service.pos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 续跑 POS 礼品券深大退单、返券和本地退货落库任务。
 */
@Component
public class PosShendaGiftRefundRetryJob {

    private static final Logger log = LoggerFactory.getLogger(PosShendaGiftRefundRetryJob.class);

    private final PosMobileApiService posMobileApiService;

    public PosShendaGiftRefundRetryJob(PosMobileApiService posMobileApiService) {
        this.posMobileApiService = posMobileApiService;
    }

    @Scheduled(
            initialDelayString = "${hellokitty.thirdparty.pos-mobile-api.shenda-refund-retry-initial-delay-ms:30000}",
            fixedDelayString = "${hellokitty.thirdparty.pos-mobile-api.shenda-refund-retry-fixed-delay-ms:30000}"
    )
    public void retryPendingRefunds() {
        try {
            posMobileApiService.retryPendingShendaGiftRefunds();
        } catch (RuntimeException exception) {
            log.error("thirdparty.pos.shenda.refund.compensation.scan-failed error={}",
                    exception.getMessage(), exception);
        }
    }
}
