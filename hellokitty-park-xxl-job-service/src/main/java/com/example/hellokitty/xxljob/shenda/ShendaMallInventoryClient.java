package com.example.hellokitty.xxljob.shenda;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.tracing.TraceIdConstants;
import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import org.slf4j.MDC;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/**
 * 通过 thirdparty-service 调用深大 METHOD 接口。
 */
@Component
public class ShendaMallInventoryClient {

    private static final ParameterizedTypeReference<ApiResponse<ShendaMethodResponse>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public ShendaMallInventoryClient(ShendaMallInventorySyncProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getThirdpartyBaseUrl())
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

    public Map<String, Object> callMethod(String methodName, Map<String, Object> params) {
        try {
            ApiResponse<ShendaMethodResponse> response = restClient.post()
                    .uri("/api/thirdparty/order/shenda/methods/call")
                    .body(Map.of("methodName", methodName, "params", params == null ? Map.of() : params))
                    .retrieve()
                    .body(RESPONSE_TYPE);
            if (response == null || !response.success() || response.data() == null) {
                throw new BizException(
                        "XXL_SHENDA_METHOD_FAILED",
                        response == null ? "深大 METHOD 服务无响应" : response.message()
                );
            }
            return response.data().fields() == null ? Map.of() : response.data().fields();
        } catch (BizException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new BizException("XXL_SHENDA_METHOD_UNAVAILABLE", "深大 METHOD 服务暂不可用");
        }
    }

    public record ShendaMethodResponse(Map<String, Object> fields) {
    }
}
