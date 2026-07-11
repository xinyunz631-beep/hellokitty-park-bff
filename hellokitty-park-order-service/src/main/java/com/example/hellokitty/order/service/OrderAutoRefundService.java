package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderAutoRefundFailure;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
                OrderAutoRefundFailure zhiyoubaoFailure = verifyZhiyoubaoRefundable(orderNo);
                if (zhiyoubaoFailure != null) {
                    failures.add(zhiyoubaoFailure);
                    continue;
                }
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

    private OrderAutoRefundFailure verifyZhiyoubaoRefundable(String orderNo) {
        List<OrderLifecycleMapper.FulfillmentRow> fulfillments = lifecycleMapper.findFulfillments(
                orderNo,
                "TICKET",
                "ZHIYOUBAO"
        );
        if (fulfillments == null || fulfillments.isEmpty()) {
            return null;
        }
        try {
            ZhiyoubaoGatewayResponse response = unifiedOrderService.syncZhiyoubaoCheckStatus(orderNo);
            if (response == null || !response.success()) {
                return new OrderAutoRefundFailure(
                        orderNo,
                        "ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED",
                        firstNonBlank(response == null ? null : response.description(), "智游宝门票状态查询失败，已跳过自动退款")
                );
            }
            int alreadyCheckNum = zhiyoubaoAlreadyCheckNum(response);
            if (alreadyCheckNum > 0) {
                log.warn("order.auto-refund.no-show.zhiyoubao-already-verified orderNo={} alreadyCheckNum={}",
                        orderNo, alreadyCheckNum);
                return new OrderAutoRefundFailure(
                        orderNo,
                        "ORDER_ZHIYOUBAO_ALREADY_VERIFIED",
                        "智游宝门票已核销，不允许自动退款"
                );
            }
            return null;
        } catch (RuntimeException exception) {
            log.warn("order.auto-refund.no-show.zhiyoubao-status-query.failed orderNo={} error={}",
                    orderNo, exception.getMessage(), exception);
            return new OrderAutoRefundFailure(
                    orderNo,
                    "ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED",
                    firstNonBlank(exception.getMessage(), "智游宝门票状态查询失败，已跳过自动退款")
            );
        }
    }

    private int zhiyoubaoAlreadyCheckNum(ZhiyoubaoGatewayResponse response) {
        Map<String, String> fields = response.fields() == null ? Map.of() : response.fields();
        int fieldValue = parseNonNegativeInt(
                firstField(fields, "alreadyCheckNum", "usedNum", "useNum", "checkedNum", "checkNum"),
                0
        );
        return Math.max(fieldValue, sumXmlIntValues(response.rawXml(), "alreadyCheckNum"));
    }

    private String firstField(Map<String, String> fields, String... keys) {
        for (String key : keys) {
            String value = fields == null ? null : fields.get(key);
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private int sumXmlIntValues(String xml, String tagName) {
        if (!StringUtils.hasText(xml) || !StringUtils.hasText(tagName)) {
            return 0;
        }
        Matcher matcher = Pattern.compile("<" + tagName + ">(\\d+)</" + tagName + ">").matcher(xml);
        int sum = 0;
        while (matcher.find()) {
            sum += parseNonNegativeInt(matcher.group(1), 0);
        }
        return sum;
    }

    private int parseNonNegativeInt(String value, int defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Math.max(Integer.parseInt(value.trim()), 0);
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }
}
