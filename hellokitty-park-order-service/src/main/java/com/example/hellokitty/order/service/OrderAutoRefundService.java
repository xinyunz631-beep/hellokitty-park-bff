package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderAutoRefundFailure;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * 订单自动退款任务服务。
 */
@Service
public class OrderAutoRefundService {

    private static final Logger log = LoggerFactory.getLogger(OrderAutoRefundService.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private final OrderLifecycleMapper lifecycleMapper;

    private final UnifiedOrderService unifiedOrderService;

    public OrderAutoRefundService(
            OrderLifecycleMapper lifecycleMapper,
            UnifiedOrderService unifiedOrderService
    ) {
        this.lifecycleMapper = lifecycleMapper;
        this.unifiedOrderService = unifiedOrderService;
    }

    /**
     * 自动退款指定游玩日未核销的门票和快速通订单。
     */
    public OrderAutoRefundResult autoRefundUnverifiedTickets(LocalDate targetDate, int limit) {
        LocalDate resolvedDate = targetDate == null ? LocalDate.now(DEFAULT_ZONE).minusDays(1) : targetDate;
        int resolvedLimit = Math.max(1, Math.min(limit <= 0 ? 200 : limit, 1000));
        List<String> orderNos = lifecycleMapper.findAutoRefundableTicketOrderNos(resolvedDate, resolvedLimit);
        List<String> refundedOrderNos = new ArrayList<>();
        List<OrderAutoRefundFailure> failures = new ArrayList<>();
        for (String orderNo : orderNos) {
            try {
                unifiedOrderService.refundSystem(
                        orderNo,
                        new OrderRefundRequest(null, null, "AUTO_NO_SHOW_REFUND:" + resolvedDate),
                        "xxl-job"
                );
                refundedOrderNos.add(orderNo);
            } catch (BizException exception) {
                log.warn("order.auto-refund.no-show.failed orderNo={} code={} message={}",
                        orderNo, exception.code(), exception.getMessage());
                failures.add(new OrderAutoRefundFailure(orderNo, exception.code(), exception.getMessage()));
            } catch (RuntimeException exception) {
                log.warn("order.auto-refund.no-show.failed orderNo={} error={}",
                        orderNo, exception.getMessage(), exception);
                failures.add(new OrderAutoRefundFailure(orderNo, "ORDER_AUTO_REFUND_FAILED", exception.getMessage()));
            }
        }
        return new OrderAutoRefundResult(
                resolvedDate,
                orderNos.size(),
                refundedOrderNos.size(),
                failures.size(),
                refundedOrderNos,
                failures
        );
    }
}
