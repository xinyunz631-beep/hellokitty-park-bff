package com.example.hellokitty.xxljob.order;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import com.example.hellokitty.xxljob.config.ZhiyoubaoStatusSyncProperties;
import org.slf4j.MDC;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 调用 order-service 主动同步智游宝核销状态。
 */
@Component
public class OrderZhiyoubaoStatusSyncClient {

    private static final ParameterizedTypeReference<ApiResponse<ZhiyoubaoStatusSyncResult>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    private final ZhiyoubaoStatusSyncProperties properties;

    public OrderZhiyoubaoStatusSyncClient(ZhiyoubaoStatusSyncProperties properties) {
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

    public ZhiyoubaoStatusSyncResult syncPendingOrders(Integer limit) {
        int resolvedLimit = limit == null || limit <= 0 ? properties.getDefaultLimit() : limit;
        try {
            ApiResponse<ZhiyoubaoStatusSyncResult> response = restClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/order/jobs/tickets/zhiyoubao-status-sync")
                            .queryParam("limit", resolvedLimit)
                            .build())
                    .retrieve()
                    .body(RESPONSE_TYPE);
            if (response == null || !response.success() || response.data() == null) {
                throw new BizException(
                        "XXL_ORDER_ZHIYOUBAO_STATUS_SYNC_FAILED",
                        response == null ? "智游宝核销状态同步服务无响应" : response.message()
                );
            }
            return response.data();
        } catch (BizException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new BizException(
                    "XXL_ORDER_ZHIYOUBAO_STATUS_SYNC_UNAVAILABLE",
                    "智游宝核销状态同步服务暂不可用"
            );
        }
    }
}
