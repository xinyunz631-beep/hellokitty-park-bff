package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncFailure;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncOrder;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
        List<ZhiyoubaoStatusSyncOrder> syncedOrders = new ArrayList<>();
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
                syncedOrders.add(toSyncOrder(orderNo, response));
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
                syncedOrders,
                failures
        );
    }

    private ZhiyoubaoStatusSyncOrder toSyncOrder(String orderNo, ZhiyoubaoGatewayResponse response) {
        VerificationCounts counts = verificationCounts(response.fields());
        if (!response.scenicOrdersOrEmpty().isEmpty()) {
            VerificationCounts scenicCounts = response.scenicOrdersOrEmpty().stream()
                    .map(this::verificationCounts)
                    .reduce(VerificationCounts.ZERO, VerificationCounts::add);
            if (scenicCounts.totalNum() > 0) {
                counts = scenicCounts;
            }
        }
        VerificationStatus status = verificationStatus(counts);
        return new ZhiyoubaoStatusSyncOrder(
                orderNo,
                status.code(),
                status.display(),
                counts.usedNum(),
                counts.totalNum(),
                counts.returnNum()
        );
    }

    private VerificationCounts verificationCounts(Map<String, String> fields) {
        return new VerificationCounts(
                nonNegativeInt(fields, "alreadyCheckNum", "usedNum", "useNum", "checkedNum", "checkNum"),
                nonNegativeInt(fields, "quantity", "totalNum", "total", "needCheckNum", "totalQuantity"),
                nonNegativeInt(fields, "returnNum", "retreatNum", "refundNum")
        );
    }

    private VerificationStatus verificationStatus(VerificationCounts counts) {
        if (counts.totalNum() > 0 && counts.usedNum() >= counts.totalNum()) {
            return new VerificationStatus("VERIFIED", "已核销");
        }
        if (counts.usedNum() > 0) {
            return new VerificationStatus("PARTIALLY_VERIFIED", "部分核销");
        }
        if (counts.returnNum() > 0) {
            return new VerificationStatus("REFUNDED", "已退票");
        }
        return new VerificationStatus("UNVERIFIED", "未核销");
    }

    private int nonNegativeInt(Map<String, String> fields, String... keys) {
        if (fields == null || fields.isEmpty()) {
            return 0;
        }
        for (String key : keys) {
            String value = fields.get(key);
            if (value == null || value.isBlank()) {
                continue;
            }
            try {
                return Math.max(Integer.parseInt(value.trim()), 0);
            } catch (NumberFormatException ignored) {
                // Try the next compatible field name.
            }
        }
        return 0;
    }

    private record VerificationCounts(int usedNum, int totalNum, int returnNum) {

        private static final VerificationCounts ZERO = new VerificationCounts(0, 0, 0);

        private VerificationCounts add(VerificationCounts other) {
            return new VerificationCounts(
                    usedNum + other.usedNum,
                    totalNum + other.totalNum,
                    returnNum + other.returnNum
            );
        }
    }

    private record VerificationStatus(String code, String display) {
    }
}
