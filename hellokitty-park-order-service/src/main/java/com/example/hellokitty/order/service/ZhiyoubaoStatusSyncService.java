package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncFailure;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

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
     * 同步近期未完成的智游宝票务订单，单次最多处理 1000 笔。
     */
    public ZhiyoubaoStatusSyncResult syncPendingOrders(int limit) {
        int resolvedLimit = Math.max(1, Math.min(limit <= 0 ? 100 : limit, 1000));
        List<String> orderNos = lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(resolvedLimit);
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
                orderNos.size(),
                syncedOrderNos.size(),
                failures.size(),
                syncedOrderNos,
                failures
        );
    }
}
