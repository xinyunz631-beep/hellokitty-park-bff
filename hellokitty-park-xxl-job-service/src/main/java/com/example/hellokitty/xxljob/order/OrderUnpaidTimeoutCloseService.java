package com.example.hellokitty.xxljob.order;

import com.example.hellokitty.xxljob.mapper.OrderUnpaidTimeoutCloseMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 关闭当天超过支付窗口的未支付订单。
 */
@Service
public class OrderUnpaidTimeoutCloseService {

    private static final int DEFAULT_TIMEOUT_MINUTES = 30;

    private final OrderUnpaidTimeoutCloseMapper mapper;

    public OrderUnpaidTimeoutCloseService(OrderUnpaidTimeoutCloseMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional
    public OrderUnpaidTimeoutCloseResult closeExpiredTodayUnpaidOrders(String jobParam) {
        int timeoutMinutes = timeoutMinutes(jobParam);
        int eventCount = mapper.insertTimeoutCloseEvents(timeoutMinutes);
        int releasedInventoryLockCount = mapper.releaseInventoryLocks(timeoutMinutes);
        int releasedPromotionCouponCount = mapper.releasePromotionCoupons(timeoutMinutes);
        int releasedPromotionSnapshotCount = mapper.releasePromotionSnapshots(timeoutMinutes);
        int closedOrderCount = mapper.closeExpiredUnpaidOrders(timeoutMinutes);
        return new OrderUnpaidTimeoutCloseResult(
                timeoutMinutes,
                eventCount,
                releasedInventoryLockCount,
                releasedPromotionCouponCount,
                releasedPromotionSnapshotCount,
                closedOrderCount
        );
    }

    private int timeoutMinutes(String jobParam) {
        if (jobParam == null || jobParam.isBlank()) {
            return DEFAULT_TIMEOUT_MINUTES;
        }
        try {
            return Math.max(1, Integer.parseInt(jobParam.trim()));
        } catch (NumberFormatException exception) {
            return DEFAULT_TIMEOUT_MINUTES;
        }
    }
}
