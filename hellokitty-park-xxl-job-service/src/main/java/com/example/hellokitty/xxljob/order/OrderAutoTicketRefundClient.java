package com.example.hellokitty.xxljob.order;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import com.example.hellokitty.xxljob.config.OrderAutoTicketRefundProperties;
import org.slf4j.MDC;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;

/**
 * 调用 order-service 执行未核销票务自动退款。
 */
@Component
public class OrderAutoTicketRefundClient {

    private static final ParameterizedTypeReference<ApiResponse<OrderAutoRefundResult>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    private final OrderAutoTicketRefundProperties properties;

    public OrderAutoTicketRefundClient(OrderAutoTicketRefundProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getOrderServiceBaseUrl())
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    String traceId = MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY);
                    if (StringUtils.hasText(traceId)) {
                        request.getHeaders().set(TraceIdConstants.TRACE_ID_HEADER, traceId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    public OrderAutoRefundResult refundNoShowTickets(LocalDate targetDate, Integer limit) {
        try {
            ApiResponse<OrderAutoRefundResult> response = restClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/order/jobs/tickets/no-show-refunds")
                            .queryParamIfPresent("targetDate", targetDate == null ? java.util.Optional.empty() : java.util.Optional.of(targetDate))
                            .queryParam("limit", limit == null || limit <= 0 ? properties.getDefaultLimit() : limit)
                            .build())
                    .retrieve()
                    .body(RESPONSE_TYPE);
            if (response == null || !response.success() || response.data() == null) {
                throw new BizException(
                        "XXL_ORDER_AUTO_REFUND_FAILED",
                        response == null ? "订单自动退款服务无响应" : response.message()
                );
            }
            return response.data();
        } catch (BizException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new BizException("XXL_ORDER_AUTO_REFUND_UNAVAILABLE", "订单自动退款服务暂不可用");
        }
    }
}
