package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncFailure;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 主动查询智游宝订单详情并补偿同步本地核销状态。
 */
@Service
public class ZhiyoubaoStatusSyncService {

    private static final Logger log = LoggerFactory.getLogger(ZhiyoubaoStatusSyncService.class);

    private final OrderLifecycleMapper lifecycleMapper;

    private final UnifiedOrderService unifiedOrderService;

    public ZhiyoubaoStatusSyncService(
            OrderLifecycleMapper lifecycleMapper,
            UnifiedOrderService unifiedOrderService
    ) {
        this.lifecycleMapper = lifecycleMapper;
        this.unifiedOrderService = unifiedOrderService;
    }

    /**
     * 按游玩日期同步未完成的智游宝票务订单，单次最多处理 1000 笔。
     */
    public ZhiyoubaoStatusSyncResult syncPendingOrders(LocalDate startDate, LocalDate endDate, int limit) {
        LocalDate defaultDate = LocalDate.now().minusDays(1);
        LocalDate resolvedStartDate = startDate == null ? endDate : startDate;
        LocalDate resolvedEndDate = endDate == null ? startDate : endDate;
        if (resolvedStartDate == null) {
            resolvedStartDate = defaultDate;
        }
        if (resolvedEndDate == null) {
            resolvedEndDate = defaultDate;
        }
        if (resolvedEndDate.isBefore(resolvedStartDate)) {
            throw new BizException("ORDER_ZHIYOUBAO_SYNC_DATE_RANGE_INVALID", "结束日期不能早于开始日期");
        }
        int resolvedLimit = Math.max(1, Math.min(limit <= 0 ? 100 : limit, 1000));
        List<String> orderNos = lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(
                resolvedStartDate,
                resolvedEndDate,
                resolvedLimit
        );
        List<String> syncedOrderNos = new ArrayList<>();
        List<ZhiyoubaoStatusSyncFailure> failures = new ArrayList<>();
        for (String orderNo : orderNos) {
            try {
                ZhiyoubaoGatewayResponse response = unifiedOrderService.syncZhiyoubaoCheckStatus(orderNo);
                if (response == null || !response.success()) {
                    String code = response == null ? "ORDER_ZHIYOUBAO_QUERY_EMPTY" : response.code();
                    String message = response == null ? "智游宝订单详情无响应" : response.description();
                    failures.add(new ZhiyoubaoStatusSyncFailure(orderNo, code, message));
                    continue;
                }
                syncedOrderNos.add(orderNo);
            } catch (BizException exception) {
                log.warn("order.zhiyoubao.status-sync.failed orderNo={} code={} message={}",
                        orderNo, exception.code(), exception.getMessage());
                failures.add(new ZhiyoubaoStatusSyncFailure(orderNo, exception.code(), exception.getMessage()));
            } catch (RuntimeException exception) {
                log.warn("order.zhiyoubao.status-sync.failed orderNo={} error={}",
                        orderNo, exception.getMessage(), exception);
                failures.add(new ZhiyoubaoStatusSyncFailure(
                        orderNo,
                        "ORDER_ZHIYOUBAO_STATUS_SYNC_FAILED",
                        exception.getMessage()
                ));
            }
        }
        return new ZhiyoubaoStatusSyncResult(
                resolvedStartDate,
                resolvedEndDate,
                orderNos.size(),
                syncedOrderNos.size(),
                failures.size(),
                syncedOrderNos,
                failures
        );
    }
}
